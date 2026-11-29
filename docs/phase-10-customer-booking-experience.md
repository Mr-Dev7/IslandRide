# IslandRide Phase 10 — Customer Booking Experience & Rental Operations

## 1. Executive Summary

Phase 10 delivers the complete end-to-end customer booking and rental operations lifecycle for IslandRide, a multi-vendor vehicle rental marketplace in the Andaman and Nicobar Islands (covering Port Blair, Havelock / Swaraj Dweep, and Neil / Shaheed Dweep).

Building upon the Phase 8 security architecture (IP/account rate limiting, trusted-proxy extraction, strict security headers) and Phase 9 partner workflows (vendor onboarding, vehicle fleet approval, offline blocks, and inspection handovers), Phase 10 provides tourists with a frictionless discovery, booking, management, and rental extension experience.

---

## 2. Customer Journey & Core Functional Modules

### 2.1 Vehicle Discovery & Dynamic Availability
- **Public Catalog Endpoint**: `GET /api/v1/public/vehicles`
- **Filtering & Search**:
  - Filter by Category (`CAR`, `SCOOTER`, `BIKE`, `SUV`), Transmission (`AUTOMATIC`, `MANUAL`), Fuel Type (`PETROL`, `DIESEL`, `ELECTRIC`), Location / Hub, and Price Range.
  - Date & Time range queries revalidate availability against partner offline blocks and active bookings.
  - Multi-tenant guard: Only `ACTIVE` vehicles belonging to `APPROVED` partner businesses are published.
- **Sorting & Pagination**: Standard Spring Data Pageable (`page`, `size`, `sort`) supporting price, rating, and creation date orderings.

### 2.2 Authoritative Quotation & Rental Policies
- **Quote Preview Endpoint**: `POST /api/v1/public/vehicles/{vehiclePublicId}/quote`
- **Pricing Calculation**:
  - Authoritative backend pricing calculated via `PricingService`.
  - 24-hour rental billing blocks with grace-period handling.
  - Granular breakdown: Base rental charge, security deposit (refundable), platform convenience fee, and GST.
  - Display of rental terms, cancellation tier policies, and island hub operating hours (07:00–21:00 IST).

### 2.3 Checkout, Hold Lock & Payment Lifecycle
- **Hold Lock Generation**: `POST /api/v1/bookings/hold` locks the vehicle inventory for 15 minutes in Redis and MySQL.
- **Customer Verification**: Validates tourist driver's license status and phone number before order confirmation.
- **Payment Gateway Order Creation**:
  - In `mock` mode: Immediately generates idempotent mock payment order with secure tokens.
  - In `razorpay` live mode: Creates authentic Razorpay order with server-side HMAC-SHA256 signature verification upon return.
- **Booking State Transition**: Transitions from `PENDING_PAYMENT` to `CONFIRMED` atomically with idempotency key enforcement.

### 2.4 Booking Lifecycle & Self-Service Management
- **Status Filter Groups**: `GET /api/v1/tourist/bookings?statusGroup={ALL|UPCOMING|ACTIVE|COMPLETED|CANCELLED}`
  - `UPCOMING`: `CONFIRMED`
  - `ACTIVE`: `IN_PROGRESS`
  - `COMPLETED`: `COMPLETED`
  - `CANCELLED`: `CANCELLED`
- **Booking Details**: `GET /api/v1/tourist/bookings/{bookingPublicId}` displays full operational handover state, vehicle details, billing breakdown, and inspection records.
- **Cancellation Preview & Execution**:
  - `GET /api/v1/tourist/bookings/{bookingPublicId}/cancellation-preview`: Live tier calculation (Full refund >48h prior, 50% refund 24-48h prior, 0% refund <24h prior).
  - `POST /api/v1/tourist/bookings/{bookingPublicId}/cancel`: Cancels booking, releases inventory, enqueues refund record, and triggers dual in-app alerts (to tourist and partner staff).

### 2.5 Rental Extension Request Workflow
- **Extension Preview**: `GET /api/v1/tourist/bookings/{bookingPublicId}/extension-preview?requestedEndTime=...`
  - Verifies vehicle calendar availability beyond current end time.
  - Re-evaluates 24-hour pricing blocks to display exact additional price delta (or ₹0 if within current 24h block).
  - Flags conflicts if vehicle is booked by another customer or scheduled for maintenance.
- **Extension Submission**: `POST /api/v1/tourist/bookings/{bookingPublicId}/extensions`
  - Validates eligibility (only `CONFIRMED` or `IN_PROGRESS` bookings).
  - Persists `BookingExtensionRequest` with status `PENDING`.
  - Dispatches notifications to partner staff dashboard and tourist notification feed.

### 2.6 Customer Notification Hub
- **Endpoints**:
  - `GET /api/v1/tourist/notifications`: Paginated in-app alerts with category tags (`BOOKING_CONFIRMATION`, `BOOKING_CANCELLATION`, `RENTAL_START`, `RENTAL_COMPLETE`, `BOOKING_EXTENSION`).
  - `GET /api/v1/tourist/notifications/unread-count`: Fast badge count indicator.
  - `PATCH /api/v1/tourist/notifications/{publicId}/read`: Marks single alert as read.
  - `POST /api/v1/tourist/notifications/read-all`: Bulk mark all as read.
- **Frontend Integration**: Dedicated `/tourist/notifications` view with interactive read filters and real-time top-navigation unread badge pill.

### 2.7 Pickup & Return Operations Experience
- **Handover Transparency**: Clear inspection data presented in booking detail view:
  - Initial pickup odometer, fuel percentage, checklist conditions, and damage notes.
  - Return completion odometer, fuel return percentage, security deposit status (`REFUNDED` vs `FORFEITED`), and refund ledger tracking.

---

## 3. Security, Multi-Tenancy & Authorization Audit

1. **Role-Based Access Control (RBAC)**:
   - Tourist endpoints are strictly guarded by `@PreAuthorize("hasRole('TOURIST')")`.
   - Partner endpoints require `@PreAuthorize("hasAnyRole('PARTNER_OWNER', 'PARTNER_MANAGER', 'PARTNER_STAFF')")`.
   - Admin operations restricted to `ROLE_SUPER_ADMIN` and `ROLE_OPERATIONS_ADMIN`.
2. **BOLA / IDOR Protection**:
   - Every tourist booking lookup filters by `booking.getUserId().equals(principal.getId())`.
   - Unauthorized attempts return `404 NOT_FOUND` to prevent ID enumeration.
3. **Double-Booking & Race-Condition Prevention**:
   - Pessimistic locking combined with database uniqueness and overlapping-range queries (`startTime < requestedEnd AND endTime > requestedStart`).
4. **Rate Limiting & Anti-Abuse**:
   - IP-level and account-level rate limiting backed by Redis Lua atomic counters.
   - Client IP resolved via strict trusted-proxy validator (`ClientIpResolver`).

---

## 4. Known Production Limitations (Honest Disclosure)

1. **Local Filesystem Document Storage**:
   - Vehicle registration images and partner documents are stored on the local volume (`STORAGE_LOCAL_ROOT`). In multi-instance production environments, this must be migrated to AWS S3 or Google Cloud Storage.
2. **Rental Extension Additional Payment Collection**:
   - When an extension crosses into a new 24-hour billing cycle and incurs an additional fee, the current implementation records the price delta on the `BookingExtensionRequest` for partner approval, but does not initiate a secondary Razorpay checkout flow prior to approval.
3. **Asynchronous Antivirus Scanning on Uploads**:
   - Document uploads currently validate MIME types, extensions, and file magic bytes synchronously, but lack an asynchronous ClamAV / AWS GuardDuty scanning pipeline.

---

## 5. Verification & Test Metrics

- **Backend Unit & Integration Tests**: 250 / 250 tests passing (100% success rate, 0 failures, 0 errors).
- **Frontend Karma Unit Tests**: 104 / 104 tests passing (100% success rate, 0 failures).
- **Angular Production Build**: Successful, 0 errors, tree-shaken lazy bundles.
- **Docker Compose Configuration**: Validated and healthy across MySQL 8.4, Redis 7.4-Alpine, Spring Boot 4.1.2, and Nginx.

