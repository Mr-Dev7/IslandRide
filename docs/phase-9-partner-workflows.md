# IslandRide Phase 9: Partner Workflows & Fleet Operations

## 1. Executive Summary

Phase 9 completes the multi-vendor partner experience for IslandRide, Andaman and Nicobar's premier tourism vehicle rental marketplace. Building upon the secure modular monolith architecture established in Phases 1–8, Phase 9 delivers end-to-end capabilities for vehicle fleet operators across Port Blair (South Andaman), Swaraj Dweep (Havelock), and Shaheed Dweep (Neil Island).

Key deliverables implemented:
1. **Partner Onboarding & KYC Compliance**: Multipart document upload (PAN, Andaman Trade License, GST, Owner ID Proof, Bank details), document verification status tracking (`PENDING`, `VERIFIED`, `REJECTED`), admin rejection feedback (`rejectionReason`), and resubmission workflow.
2. **Partner Operations Dashboard**: Real-time tenant-isolated aggregated metrics covering business status, fleet counts (active, review, paused, maintenance, rejected, expiring documents), bookings lifecycle counts (pending approval, upcoming, active, completed, extensions), availability metrics, and financial performance (gross, commission, net earnings, pending payouts, receivables due).
3. **Offline Rental Management & Unified Fleet Schedule**: Ability for fleet operators to block vehicles for direct hotel walk-ins (`OFFLINE_RENTAL`) with customer details (`customerName`, `customerPhone`, `offlineBookingReference`) while preserving platform concurrency protection to prevent double bookings. Unified fleet schedule endpoint combining online tourist bookings and offline blocks.
4. **Rental Duration Extensions Workflow**: Complete lifecycle allowing tourists to request rental duration extensions and partners to review server-calculated duration and price quotes, verify availability, and execute atomic approval/rejection with automatic reservation elongation and audit logging (`BookingModification`).
5. **Event-Driven Partner Notifications**: In-app operational notifications for business moderation, document review feedback, booking requests, extension submissions, and financial settlements with unread count tracking and bulk read operations.
6. **Responsive Angular Partner Console**: Production-ready Angular user interface components seamlessly integrated into the partner layout with responsive navigation, action alerts, status badges, and interactive modals.

---

## 2. Database Schema Migration (V16)

The migration `V16__partner_workflows_and_offline_rentals.sql` was applied cleanly and additively to `islandride_db`:

```sql
-- 1. Extend business_documents with public identifier, metadata, and audit tracking
ALTER TABLE business_documents
    ADD COLUMN public_id VARCHAR(36) NULL AFTER id,
    ADD COLUMN file_name VARCHAR(255) NULL AFTER document_url,
    ADD COLUMN mime_type VARCHAR(100) NULL AFTER file_name,
    ADD COLUMN file_size_bytes BIGINT UNSIGNED NULL AFTER mime_type;

UPDATE business_documents
SET public_id = CONCAT('bdoc_', REPLACE(UUID(), '-', ''))
WHERE public_id IS NULL;

ALTER TABLE business_documents
    MODIFY COLUMN public_id VARCHAR(36) NOT NULL,
    ADD UNIQUE KEY uk_bus_docs_public_id (public_id);

-- 2. Extend vehicle_unavailability for offline rentals outside the platform
ALTER TABLE vehicle_unavailability
    ADD COLUMN customer_name VARCHAR(120) NULL AFTER restriction_details,
    ADD COLUMN customer_phone VARCHAR(30) NULL AFTER customer_name,
    ADD COLUMN offline_booking_reference VARCHAR(60) NULL AFTER customer_phone;

-- 3. Create booking_extension_requests table for rental duration extensions
CREATE TABLE booking_extension_requests (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    public_id VARCHAR(36) NOT NULL,
    booking_id BIGINT UNSIGNED NOT NULL,
    requested_end_time DATETIME(6) NOT NULL,
    original_end_time DATETIME(6) NOT NULL,
    additional_hours INT NOT NULL DEFAULT 0,
    additional_price DECIMAL(10,2) NOT NULL DEFAULT 0.00,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    notes TEXT NULL,
    rejection_reason TEXT NULL,
    created_by_user_id BIGINT UNSIGNED NOT NULL,
    decided_by_user_id BIGINT UNSIGNED NULL,
    decided_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_booking_ext_public_id (public_id),
    INDEX idx_booking_ext_booking (booking_id, status),
    INDEX idx_booking_ext_status (status),
    CONSTRAINT fk_booking_ext_booking FOREIGN KEY (booking_id) REFERENCES bookings (id) ON DELETE CASCADE,
    CONSTRAINT fk_booking_ext_creator FOREIGN KEY (created_by_user_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT fk_booking_ext_decider FOREIGN KEY (decided_by_user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 4. Extend notifications table with category and reference tracking
ALTER TABLE notifications
    ADD COLUMN category VARCHAR(50) NULL AFTER body,
    ADD COLUMN reference_id VARCHAR(64) NULL AFTER category,
    ADD INDEX idx_notifications_user_category (user_id, category);
```

---

## 3. Architecture & Tenant Security

IslandRide enforces strict multi-tenant isolation at the service and data layer:
1. **Security Context Resolution**: All partner requests authenticate via JWT carrying the authorized `businessId` claim. `TenantSecurityService.getAuthorizedBusinessIds()` extracts authorized business tenants without accepting untrusted client-supplied query parameters.
2. **Access Control**:
   - `ROLE_PARTNER_OWNER` & `ROLE_PARTNER_MANAGER`: Full management of fleet, pricing, business documents, booking approvals, offline blocks, and extension decisions.
   - `ROLE_PARTNER_STAFF`: Operational duties including handovers, returns, and inspection capture.
   - Cross-tenant access attempts immediately fail with HTTP 403 Forbidden.
3. **Document Privacy**: KYC documents and sensitive financial files are stored securely with randomized filenames (`doc_<uuid32>`) and served strictly through authenticated streaming endpoints (`/api/v1/partners/documents/{id}/download` and `/api/v1/admin/documents/{id}/download`).

---

## 4. API Endpoints Reference

### Partner Onboarding & Business Documents
- `GET /api/v1/partners/profile`: Retrieve business details and compliance documents.
- `POST /api/v1/partners/submit`: Transition business from `DRAFT` or `REJECTED` to `UNDER_REVIEW`.
- `GET /api/v1/partners/documents`: List uploaded business documents.
- `POST /api/v1/partners/documents`: Multipart upload for PAN, Trade License, GST, Owner ID.
- `GET /api/v1/partners/documents/{id}/download`: Authenticated document download stream.
- `DELETE /api/v1/partners/documents/{id}`: Delete unverified or rejected document.

### Partner Dashboard & Metrics
- `GET /api/v1/partners/dashboard`: Aggregated real-time metrics across business, fleet, bookings, availability, financials, and actionable alerts.

### Availability & Fleet Scheduling
- `GET /api/v1/partners/availability/schedule?from=...&to=...`: Unified schedule showing online bookings and offline blocks across all partner vehicles.
- `POST /api/v1/partners/vehicles/{id}/availability/blocks`: Create availability block (supports `OFFLINE_RENTAL`, `MAINTENANCE`, `DAMAGE_REPAIR`, etc.) with conflict detection.

### Rental Duration Extensions
- `POST /api/v1/tourist/bookings/{bookingPublicId}/extend`: Tourist submits extension request.
- `GET /api/v1/partners/bookings/extensions?status=...`: Partner lists extension requests.
- `GET /api/v1/partners/bookings/{bookingPublicId}/extensions`: List extension requests for specific booking.
- `POST /api/v1/partners/bookings/extensions/{id}/approve`: Partner approves extension request (canonical lock, atomic availability extension, price recalculation, notification).
- `POST /api/v1/partners/bookings/extensions/{id}/reject`: Partner rejects extension with mandatory reason.

### Partner Notifications
- `GET /api/v1/partners/notifications`: Paginated/sorted notification inbox.
- `GET /api/v1/partners/notifications/unread-count`: Unread counter for topbar badge.
- `PATCH /api/v1/partners/notifications/{id}/read`: Mark single notification as read.
- `POST /api/v1/partners/notifications/read-all`: Mark all notifications as read.

