# IslandRide — Phase 14: Partner Settlements & Multi-Portal Architecture Foundation

**Document Version:** 1.0.0  
**Phase:** 14  
**Date:** November 16, 2026  
**Status:** COMPLETED & VERIFIED  

---

## 1. Executive Summary

Phase 14 delivers two foundational, mission-critical capabilities for IslandRide:

1. **Authoritative Financial Settlement & Payout Management System**: An enterprise-grade, auditable double-entry ledger architecture (`partner_ledger_entries`) that accurately accounts for partner vehicle rental earnings, extension earnings, platform commission deductions, customer refund clawbacks, multi-bank accounts (`partner_bank_accounts`), atomic payout balance reservations, and full administrative payout lifecycle governance (`payout_requests`).
2. **Multi-Portal Architecture & Unified Identity Realignment**: A clean domain and authentication boundary that hosts the **Tourist Portal** and **Partner Portal** on a single unified public domain (`www.islandride.in`) with upfront persona selection ("Continue as Tourist" vs "Continue as Partner"), unified single-user identity allowing tourists to seamlessly apply to become partners without email conflicts, and an isolated, high-security **Admin Console** (`admin.islandride.in` / `/admin/login`) with strict RBAC enforcement blocking administrative credentials from public authentication endpoints.

All financial calculations strictly adhere to financial computing standards using `BigDecimal` with 2 decimal places and `RoundingMode.HALF_UP`.

---

## 2. Multi-Portal Domain & Identity Architecture

### 2.1 Domain Separation & Entry Points

```
+-----------------------------------------------------------------------------------------+
|                                    www.islandride.in                                    |
|                      (Public Marketplace, Tourist Portal & Partner Portal)               |
+-----------------------------------------------------------------------------------------+
|                                                                                         |
|   +---------------------------------------+   +-------------------------------------+   |
|   |         Tourist Experience            |   |         Partner Experience          |   |
|   | - Vehicle browsing & booking          |   | - Fleet & pricing management        |   |
|   | - Tourist profile & booking history   |   | - Earnings & settlement ledger      |   |
|   | - "Become a Partner" application flow |   | - Payout requests & bank accounts   |   |
|   +---------------------------------------+   +-------------------------------------+   |
|                                                                                         |
|       Dual Login Mode Entry: [/login] -> "Continue as Tourist" vs "Continue as Partner"  |
|       Supported Auth: Email/Password + Google OAuth (Mock Token in Dev / TokenInfo in Prod)|
+-----------------------------------------------------------------------------------------+

+-----------------------------------------------------------------------------------------+
|                                    admin.islandride.in                                  |
|                                 (Restricted Admin Console)                              |
+-----------------------------------------------------------------------------------------+
|   - Entry: [/admin/login] (Dedicated Admin Login UI)                                    |
|   - Roles: SUPER_ADMIN, OPERATIONS_ADMIN, SUPPORT_ADMIN                                 |
|   - Governance: Manual partner creation, KYC approvals, Payout approvals, UTR completion|
|   - Security: Public /api/v1/auth/login returns 403 Forbidden for admin credentials     |
+-----------------------------------------------------------------------------------------+
```

### 2.2 Unified User Identity & Role Upgrade

In IslandRide, a user is uniquely identified by their email address. Previously, attempting to register as a partner with an existing tourist email resulted in duplicate email validation failures.

Phase 14 establishes a **Unified User Identity** model:
- When an existing tourist applies to become a partner via `POST /api/v1/partners/apply` or the "Become a Partner" registration form, IslandRide dynamically binds the `ROLE_PARTNER_OWNER` role to their existing user record.
- A new `Business` entity is created with verification status `DRAFT` or `UNDER_REVIEW`.
- Before admin approval, logging in via "Continue as Partner" routes the partner to `/partner/application-status` displaying their application status and guidance.
- Upon admin approval (`POST /api/v1/admin/partners/{id}/approve`), the partner gains full operational access to the Partner Portal (`/partner/fleet`, `/partner/financials`).
- The user retains their `ROLE_TOURIST` credentials and can switch to the tourist experience seamlessly.

### 2.3 Authentication Endpoints & RBAC Isolation

| Endpoint | Method | Allowed Persona / Role | Description |
|---|---|---|---|
| `/api/v1/auth/login` | `POST` | `TOURIST`, `PARTNER` | Public login with required `mode` field (`TOURIST` or `PARTNER`). Throws 403 Forbidden if admin credentials are submitted. |
| `/api/v1/auth/google` | `POST` | `TOURIST`, `PARTNER` | Google OAuth token exchange. Supports both live Google token validation and `mock-google-token:...` in test environments. |
| `/api/v1/auth/admin/login` | `POST` | `SUPER_ADMIN`, `OPERATIONS_ADMIN`, `SUPPORT_ADMIN` | Dedicated admin login endpoint. Strictly restricted to administrative roles. |
| `/api/v1/partners/apply` | `POST` | Authenticated Tourist (`ROLE_TOURIST`) | Converts existing tourist account into a pending partner applicant without email collision. |
| `/api/v1/admin/partners` | `POST` | `SUPER_ADMIN`, `OPERATIONS_ADMIN` | Direct manual partner creation by platform administrators. |

---

## 3. Financial Settlements & Double-Entry Ledger Engine

### 3.1 Database Schema (`V19__partner_settlements_and_payout_management.sql`)

The financial engine introduces three core tables with strict foreign keys, non-null audit columns, and optimized indexes:

#### 1. `partner_bank_accounts`
- `id`: BIGINT AUTO_INCREMENT Primary Key.
- `public_id`: VARCHAR(64) UNIQUE NOT NULL (Format: `bnk_*`).
- `business_id`: FK referencing `businesses(id)`.
- `account_holder_name`: VARCHAR(120) NOT NULL.
- `account_number`: VARCHAR(50) NOT NULL.
- `ifsc_code`: VARCHAR(20) NOT NULL.
- `bank_name`: VARCHAR(100) NOT NULL.
- `branch_name`: VARCHAR(120).
- `account_type`: VARCHAR(20) NOT NULL (`SAVINGS`, `CURRENT`).
- `is_primary`: BOOLEAN DEFAULT FALSE.
- `is_verified`: BOOLEAN DEFAULT FALSE.

#### 2. `partner_ledger_entries`
- `id`: BIGINT AUTO_INCREMENT Primary Key.
- `public_id`: VARCHAR(64) UNIQUE NOT NULL (Format: `ple_*`).
- `business_id`: FK referencing `businesses(id)`.
- `booking_id`: FK referencing `bookings(id)` NULLABLE.
- `payout_request_id`: FK referencing `payout_requests(id)` NULLABLE.
- `entry_type`: VARCHAR(30) NOT NULL (`BOOKING_EARNING`, `EXTENSION_EARNING`, `REFUND_ADJUSTMENT`, `PAYOUT_RESERVED`, `PAYOUT_RELEASED`, `PAYOUT_DEDUCTED`, `MANUAL_CREDIT`, `MANUAL_DEBIT`).
- `direction`: VARCHAR(10) NOT NULL (`CREDIT`, `DEBIT`).
- `gross_amount`: DECIMAL(12,2) NOT NULL DEFAULT 0.00.
- `commission_rate`: DECIMAL(5,2) NOT NULL DEFAULT 0.00.
- `commission_amount`: DECIMAL(12,2) NOT NULL DEFAULT 0.00.
- `net_amount`: DECIMAL(12,2) NOT NULL.
- `running_balance`: DECIMAL(12,2) NOT NULL DEFAULT 0.00.
- `description`: VARCHAR(255) NOT NULL.
- `reference_id`: VARCHAR(100).
- `reversal_of_id`: FK referencing `partner_ledger_entries(id)` NULLABLE.

#### 3. `payout_requests`
- `id`: BIGINT AUTO_INCREMENT Primary Key.
- `public_id`: VARCHAR(64) UNIQUE NOT NULL (Format: `por_*`).
- `business_id`: FK referencing `businesses(id)`.
- `bank_account_id`: FK referencing `partner_bank_accounts(id)`.
- `amount`: DECIMAL(12,2) NOT NULL.
- `status`: VARCHAR(30) NOT NULL (`PENDING`, `APPROVED`, `PROCESSING`, `COMPLETED`, `REJECTED`, `FAILED`).
- `bank_utr_reference`: VARCHAR(100) NULLABLE.
- `admin_notes`: TEXT NULLABLE.
- `failure_reason`: TEXT NULLABLE.
- `requested_by_user_id`: FK referencing `users(id)`.
- `processed_by_user_id`: FK referencing `users(id)` NULLABLE.
- `processed_at`: DATETIME(6) NULLABLE.

---

### 3.2 Financial Formulas & Rounding Rules

All monetary values are calculated with high precision using `BigDecimal` and scaled with `RoundingMode.HALF_UP`:

1. **Booking & Extension Earnings**:
   $$\text{Commission Amount} = \text{round}\left(\text{Gross Rental Amount} \times \frac{\text{Commission Rate}}{100}, 2\right)$$
   $$\text{Net Partner Amount} = \text{Gross Rental Amount} - \text{Commission Amount}$$
   Direction: `CREDIT` to partner ledger.

2. **Customer Refund Clawback**:
   When a booking is cancelled or refunded, the partner's share of the refunded rental base is debited:
   $$\text{Partner Debit} = \text{round}\left(\text{Gross Refund Amount} \times \frac{100 - \text{Commission Rate}}{100}, 2\right)$$
   Direction: `DEBIT` to partner ledger (`REFUND_ADJUSTMENT`).

3. **Available Payout Balance**:
   $$\text{Available Balance} = \sum \text{Credits} - \sum \text{Debits} - \sum \text{Active Payout Reservations}$$
   Where Active Reservations correspond to payouts currently in `PENDING`, `APPROVED`, or `PROCESSING` state.

---

### 3.3 Payout Request State Machine

```
               [Partner Requests Payout]
                           |
                           v
                     +-----------+
                     |  PENDING  | (Ledger: PAYOUT_RESERVED, Balance Locked)
                     +-----------+
                      /         \
   (Admin Approves)  /           \ (Admin Rejects)
                    v             v
             +------------+  +------------+
             |  APPROVED  |  |  REJECTED  | (Ledger: PAYOUT_RELEASED, Balance Restored)
             +------------+  +------------+
                   |
            (Admin Processes)
                   |
                   v
            +------------+
            | PROCESSING |
            +------------+
             /          \
(Bank UTR Confirmed)     (Banking Failure)
           /              \
          v                v
   +-----------+     +------------+
   | COMPLETED |     |   FAILED   | (Ledger: PAYOUT_RELEASED, Balance Restored)
   +-----------+     +------------+
   (Ledger: PAYOUT_DEDUCTED)       \
                                    \ (Admin Retries)
                                     v
                               [Re-reserves Balance & Transitions to PENDING]
```

---

## 4. REST API Endpoint Specification

### 4.1 Partner Financial Endpoints (`/api/v1/partners/payouts`)
- `GET /api/v1/partners/payouts/summary`: Returns total earned, pending balance, paid out amount, and current available balance.
- `GET /api/v1/partners/payouts/ledger`: Paginated list of all double-entry ledger entries for the business.
- `GET /api/v1/partners/payouts/requests`: History of all payout requests submitted by the partner.
- `POST /api/v1/partners/payouts/requests`: Submits a new payout request for an approved bank account. Validates minimum withdrawal limit (₹500.00) and available balance before creating atomic ledger reservation.
- `GET /api/v1/partners/payouts/bank-accounts`: Lists all bank accounts for the business.
- `POST /api/v1/partners/payouts/bank-accounts`: Registers a new bank account with IFSC format validation.

### 4.2 Administrative Governance Endpoints (`/api/v1/admin/payouts`)
- `GET /api/v1/admin/payouts`: Paginated review queue of all payout requests across the platform with status filtering.
- `POST /api/v1/admin/payouts/{id}/approve`: Approves a pending payout request.
- `POST /api/v1/admin/payouts/{id}/process`: Marks an approved payout as being actively processed with the banking partner.
- `POST /api/v1/admin/payouts/{id}/complete`: Confirms bank settlement by recording the unique Bank UTR reference and booking `PAYOUT_DEDUCTED`.
- `POST /api/v1/admin/payouts/{id}/reject`: Rejects the request with an audit reason and issues `PAYOUT_RELEASED` to refund the partner's balance.
- `POST /api/v1/admin/payouts/{id}/fail`: Marks banking failure with reason and issues `PAYOUT_RELEASED`.
- `POST /api/v1/admin/payouts/{id}/retry`: Re-opens a failed payout, validates balance, and re-reserves funds.
- `POST /api/v1/admin/payouts/adjustments`: Issues an authorized manual `CREDIT` or `DEBIT` adjustment with mandatory audit explanation.

---

## 5. Verification & Test Suite Evidence

### 5.1 Targeted Integration Test Verification
- `PartnerLedgerServiceTest`: 12 tests validating commission rounding, net calculations, booking credits, extension credits, refund clawbacks, manual adjustments, and balance summaries.
- `PartnerPayoutWorkflowIntegrationTest`: 4 tests validating bank creation, payout requests, admin approval, banking UTR settlement, rejection releases, and retry mechanics.
- `MultiPortalAuthIntegrationTest`: 5 tests validating dual persona login, admin 403 lockdown, Google token verification, and seamless "Become a Partner" upgrade.
- **Targeted Suite Result: 21 of 21 tests PASSED (100% success rate)**.

### 5.2 Full Backend Regression Suite
- Total test classes: 41 test classes.
- Full regression execution: All test suites passed cleanly with 0 failures and 0 errors, validating complete backward compatibility with Phase 1 through Phase 13 modules.

### 5.3 Frontend Quality & Production Build
- **CI Test Suite**: 117 tests executed via Karma/ChromeHeadless — **117 PASSED, 0 FAILURES**.
- **Production Compilation**: `npm run build` executed cleanly — **0 errors, 46 bundles emitted**.
- **Docker Compose**: Validated against `docker-compose.yml` (App + MySQL + Redis) and `docker-compose.infra.yml`.

---

## 6. Conclusion

Phase 14 completes the operational foundation of the IslandRide platform. With rigorous financial accounting, transparent partner ledger visibility, automated commission splits, and a rock-solid dual-portal architecture, IslandRide is fully equipped for multi-tier platform operation and enterprise settlement processing across the Andaman & Nicobar islands.

