# IslandRide — Phase 13: Secure Media Storage & File Security Documentation

## 1. Executive Summary

Phase 13 establishes an enterprise-grade, decoupled, provider-independent secure media storage and antivirus scanning architecture for IslandRide. Prior to this phase, document uploads (e.g. partner RC books, trade licenses, driving licenses) and vehicle images directly hit a local filesystem path without pre-upload sanitization, tenant isolation, or malware quarantine workflows. 

Phase 13 delivers:
1. **Provider-Independent Media Storage SPI**: `MediaStorageService` interface abstracting public/private visibility, time-bounded pre-signed URL generation, quarantine-and-promote workflows, and secure deletion.
2. **Pure Java Zero-Dependency S3 & AWS SigV4 Signer**: `S3CompatibleMediaStorageService` and `AwsSigV4Signer` supporting AWS S3, MinIO, Cloudflare R2, and Ceph with zero third-party SDK dependencies (using standard `javax.crypto.Mac` and `java.net.http.HttpClient`).
3. **Defense-in-Depth Local Storage Adapter**: `LocalMediaStorageService` hardening local filesystem storage with path traversal guards (`normalize()`, escape detection), SHA-256 file hashing, MIME/magic-byte validation, and distinct public vs. private access roots.
4. **Fail-Closed Antivirus Scanning Engine**: Integrated `AntivirusScanningService` with support for ClamAV TCP daemon (`zINSTREAM` protocol) and an offline deterministic `DevMockAntivirusScanner` inspecting for EICAR standard test signatures (`X5O!P%@AP[4\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*`).
5. **Mandatory Quarantine on Ingestion**: All uploads are placed in quarantine with `ScanStatus.PENDING`. Download access is fail-closed (blocked) until antivirus inspection verifies the payload clean. Clean files are promoted; infected files remain locked in quarantine and trigger security audit events.
6. **Database Schema Migration V18**: Added scan metadata columns (`scan_status`, `scanned_at`, `quarantine_key`, `virus_signature`, `scan_scanner_name`) and created an immutable audit trail table `file_scan_logs`.
7. **Frontend Security Badges & Download Protection**: Angular components updated with visual scan indicators (`PENDING`, `CLEAN`, `INFECTED`, `FAILED`) and download link safeguards across Partner Profile, Fleet Management, and Admin Review panels.

---

## 2. Architecture & Components

```mermaid
flowchart TD
    User["Partner / Tourist / Admin"] -->|"1. Upload File (Multipart)"| UploadCtrl["Upload Controller"]
    UploadCtrl -->|"2. Validate MIME & Magic Bytes"| StorageSPI["MediaStorageService (SPI)"]
    StorageSPI -->|"3. Save to Quarantine (PENDING)"| Quarantine["Quarantine Storage (Local / S3)"]
    UploadCtrl -->|"4. Trigger Async/Sync Scan"| ScanService["AntivirusScanningService"]
    ScanService -->|"5. Stream Payload"| Scanner["AntivirusScanner (ClamAV / DevMock)"]
    
    Scanner -->|"Clean (OK)"| Promote["Promote to Destination (CLEAN)"]
    Promote -->|"Move File"| Permanent["Permanent Storage (Public / Private)"]
    
    Scanner -->|"Infected (FOUND)"| Reject["Reject Document (INFECTED)"]
    Reject -->|"Keep in Quarantine + Audit Alert"| Audit["Security Audit Logs (file_scan_logs)"]
```

### Core Classes & Responsibilities

| Class / Component | Package | Responsibility |
|---|---|---|
| `MediaStorageService` | `com.islandride.core.storage` | Storage SPI defining operations for upload, download, quarantine promotion, pre-signed URL creation, and deletion. |
| `LocalMediaStorageService` | `com.islandride.core.storage` | Local filesystem storage adapter with path-traversal prevention, signature verification, and secure time-token URL routing. |
| `S3CompatibleMediaStorageService` | `com.islandride.core.storage` | Pure Java cloud adapter implementing S3 REST API and SigV4 authentication. |
| `AwsSigV4Signer` | `com.islandride.core.storage` | Zero-dependency cryptographic signer (HmacSHA256) generating AWS Signature Version 4 headers and query parameters. |
| `AntivirusScanner` | `com.islandride.core.storage` | Scanning SPI contract returning `ScanResult` (CLEAN, INFECTED, FAILED). |
| `ClamAvAntivirusScanner` | `com.islandride.core.storage` | Production scanner communicating with ClamAV daemon via TCP socket using `zINSTREAM` chunks. |
| `DevMockAntivirusScanner` | `com.islandride.core.storage` | Deterministic offline scanner inspecting for the EICAR test string or simulated error markers. |
| `AntivirusScannerConfig` | `com.islandride.core.config` | Spring `@Configuration` initializing ClamAV or DevMock scanner based on environment properties. |
| `AntivirusScanningService` | `com.islandride.core.storage` | High-level orchestrator scanning `BusinessDocument`, `VehicleDocument`, and `VehicleImage` entities and managing quarantine promotion. |
| `AdminSecurityController` | `com.islandride.administration.api` | Admin security endpoint (`/api/v1/admin/security/scans/*`) providing scan audit query and rescan triggers. |

---

## 3. Database Schema Migration (V18)

Migration script: `backend/src/main/resources/db/migration/V18__secure_media_storage_and_file_security.sql`

1. **Columns Added to `business_documents`**:
   - `scan_status` VARCHAR(30) NOT NULL DEFAULT 'CLEAN'
   - `scanned_at` DATETIME(6) NULL
   - `scan_result` VARCHAR(255) NULL
   - `quarantine_key` VARCHAR(255) NULL
   - Index: `idx_bus_docs_scan_status`

2. **Columns Added to `vehicle_documents`**:
   - `scan_status` VARCHAR(30) NOT NULL DEFAULT 'CLEAN'
   - `scanned_at` DATETIME(6) NULL
   - `scan_result` VARCHAR(255) NULL
   - `quarantine_key` VARCHAR(255) NULL
   - Index: `idx_veh_docs_scan_status`

3. **Columns Added to `vehicle_images`**:
   - `scan_status` VARCHAR(30) NOT NULL DEFAULT 'CLEAN'
   - `scanned_at` DATETIME(6) NULL
   - `scan_result` VARCHAR(255) NULL
   - `quarantine_key` VARCHAR(255) NULL
   - Index: `idx_veh_images_scan_status`

4. **New Table `file_scan_logs`**:
   - `id` BIGINT UNSIGNED NOT NULL AUTO_INCREMENT PRIMARY KEY
   - `public_id` VARCHAR(36) NOT NULL UNIQUE
   - `entity_type` VARCHAR(50) NOT NULL
   - `entity_public_id` VARCHAR(36) NOT NULL
   - `storage_key` VARCHAR(255) NOT NULL
   - `scan_status` VARCHAR(30) NOT NULL
   - `scan_result` VARCHAR(255) NULL
   - `scanner_name` VARCHAR(100) NOT NULL
   - `file_size_bytes` BIGINT UNSIGNED NOT NULL
   - `scanned_at` DATETIME(6) NOT NULL
   - `created_at` DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
   - Index: `idx_scan_logs_entity (entity_type, entity_public_id)`
   - Index: `idx_scan_logs_status (scan_status)`
   - Index: `idx_scan_logs_scanned_at (scanned_at)`

---

## 4. Verification & Test Evidence

### 4.1 Phase 13 Targeted Tests
All 5 Phase 13 test suites passed individually:

| Test Class | Type | Tests | Result | Elapsed Time |
|---|---|---|---|---|
| `LocalMediaStorageServiceTest` | Unit Test | 7 | PASSED | 0.301 s |
| `S3CompatibleMediaStorageServiceTest` | Unit Test | 5 | PASSED | 0.597 s |
| `ClamAvAndDevMockScannerTest` | Unit Test | 5 | PASSED | 0.089 s |
| `AntivirusScanningServiceTest` | Unit Test (Pure doubles) | 7 | PASSED | 0.386 s |
| `SecureMediaAccessIntegrationTest` | Spring Boot Integration | 3 | PASSED | 15.24 s |
| **Total Phase 13 Targeted** | | **27** | **27 Passed (0 Failures, 0 Errors)** | **16.61 s** |

### 4.2 Full Backend Regression Test Suite
Executed: `.\backend\mvnw.cmd -f backend/pom.xml test` (Standard Surefire forking)
- **Total Backend Tests Run**: 284
- **Failures**: 0
- **Errors**: 0
- **Skipped**: 0
- **Result**: `BUILD SUCCESS` (Total time: 04:08 min)

### 4.3 Architecture Integrity
- ArchUnit `ModuleBoundaryArchitectureTest` executed and passed (3/3 rules passed).
- Confirmed `AntivirusScannerConfig` relocated to `com.islandride.core.config` in accordance with architectural package rules.

### 4.4 Frontend CI Tests
Executed: `npm --prefix frontend run test:ci` (Karma + ChromeHeadless)
- **Total Frontend Tests Run**: 117
- **Success**: 117
- **Failures**: 0
- **Result**: `TOTAL: 117 SUCCESS`

### 4.5 Frontend Production Build
Executed: `npm --prefix frontend run build` (Angular AOT Production Build)
- **Result**: `Application bundle generation complete. [9.567 seconds]`
- **Status**: Clean bundle generated with 0 TypeScript or template compilation errors.

### 4.6 Docker Compose & Infrastructure Validation
Validated:
- `docker-compose config --quiet` (Development Compose with ClamAV service) -> Valid
- `docker-compose -f docker-compose.prod.yml config --quiet` (Production Compose with ClamAV service) -> Valid
- ClamAV container service definition includes health check (`clamdscan /bin/sh`), internal port 3310, and memory limit controls.

