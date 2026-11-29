# IslandRide — Phase 11: Admin Control Panel & Platform Management Guide

## 1. Executive Overview
Phase 11 implements the central Administrative Control Panel and Platform Governance suite for IslandRide, Andaman & Nicobar's multi-vendor tourism vehicle rental marketplace. Building directly on the production foundation (Phase 8), partner experience (Phase 9), and customer booking workflows (Phase 10), Phase 11 equips platform administrators, operations managers, finance controllers, and customer support specialists with tools for marketplace oversight, partner compliance, dispute mediation, financial commission reconciliation, and operational configuration.

---

## 2. Platform Architecture & Role-Based Access Control (RBAC)

IslandRide enforces strict role-based access control (RBAC) across all administrative APIs:

| Role Name | Authority String | Primary Responsibilities |
|---|---|---|
| **Super Administrator** | `ROLE_SUPER_ADMIN` | Complete platform control, operational parameter mutations, customer suspension, partner verification and suspension, role assignments, audit log forensics. |
| **Operations Administrator** | `ROLE_OPERATIONS_ADMIN` | Fleet moderation queue, vehicle document verification, island hub configurations, partner onboarding reviews, disruption overrides (ferry delays/weather). |
| **Finance Administrator** | `ROLE_FINANCE_ADMIN` | Financial trust ledger, ring-fenced security deposit liabilities, platform commission reconciliations, partner receivable tracking, manual refund issuances. |
| **Support Agent** | `ROLE_SUPPORT_AGENT` | Customer and partner dispute resolution, support ticket triage, internal confidential deliberation notes, customer communications, booking lookup. |

Every administrative controller endpoint uses Spring Security `@PreAuthorize` annotations with least-privilege scoping to prevent horizontal privilege escalation.

---

## 3. Database Schema Changes & Migration

Migration script: `V17__platform_governance_and_support_settings.sql`

1. **Audit Logs Indexing**:
   - Added index on `audit_logs (action)` for fast forensic filtering.
2. **Support Ticket Enum Enhancements**:
   - Expanded `status` enum on `support_tickets` table to include `UNDER_REVIEW`, `WAITING_FOR_CUSTOMER`, and `WAITING_FOR_PARTNER`.
   - Expanded `category` enum on `support_tickets` to include `REFUND` and `PARTNER_DISPUTE`.
3. **Seeded System Settings**:
   - `platform.display.name`: "IslandRide Andaman Rentals" (STRING)
   - `platform.support.email`: "support@islandride.in" (STRING)
   - `platform.support.phone`: "+91 3192 234567" (STRING)
   - `rental.operating.hours.start`: "07:00" (STRING)
   - `rental.operating.hours.end`: "21:00" (STRING)
   - `convenience.fee.flat`: "99.00" (NUMBER)
   - `tax.gst.rate`: "18.0" (NUMBER)
   - `cancellation.refund.tier1.hours`: "48" (NUMBER)
   - `cancellation.refund.tier2.hours`: "24" (NUMBER)

---

## 4. Administrative Subsystems Implemented

### 4.1. Dashboard & Real-Time Metrics Aggregation
- **Endpoint**: `GET /api/v1/admin/dashboard/metrics`
- **Controller**: `AdminDashboardController`
- **Service**: `AdminDashboardService`
- **Metrics Covered**:
  - Customer Metrics (Total, Active, Suspended, New in last 30 days)
  - Partner Metrics (Total, Approved, Under Review, Suspended, Rejected)
  - Vehicle Metrics (Total, Active, Pending Moderation, Paused)
  - Booking Metrics (Total, Pending Approval, Active Trips, Completed, Cancelled)
  - Financial Metrics (Total Rental Revenue, Ring-Fenced Security Deposits Held, Platform Commissions Earned, Convenience Fees Collected, Refunded Amount)
  - Distribution breakdowns (Vehicle Category, Partner Verification Status, Popular Andaman Hubs)
  - 7-Day Rolling Booking Trends

### 4.2. Customer Account Management
- **Endpoints**:
  - `GET /api/v1/admin/customers` (paginated, search by name/email/phone, status filters)
  - `GET /api/v1/admin/customers/{userId}` (full profile, driving license status, lifetime metrics)
  - `GET /api/v1/admin/customers/{userId}/bookings` (paginated trip history)
  - `GET /api/v1/admin/customers/{userId}/payments` (transaction history)
  - `PATCH /api/v1/admin/customers/{userId}/status` (status transition with mandatory audit reason)
- **Security & Privacy**: Password hashes are never serialized or exposed. In-app notifications are dispatched to customers upon status changes.

### 4.3. Partner Compliance & KYC Governance
- **Endpoints**:
  - `GET /api/v1/admin/partners/paginated` (paginated partner directory with status filter and search)
  - `GET /api/v1/admin/partners/{businessId}` (KYC dossier, GSTIN, PAN, documents, registered address)
  - `POST /api/v1/admin/partners/{businessId}/verify` (approve or reject with mandatory rejection reason)
  - `POST /api/v1/admin/partners/{businessId}/suspend` (suspend business with mandatory reason)
  - `POST /api/v1/admin/partners/{businessId}/reactivate` (reactivate business)
- **Audit Logging**: Every verification, suspension, and reactivation records an immutable audit log entry.

### 4.4. Disputes, Complaints & Support Desk
- **Endpoints**:
  - `GET /api/v1/admin/support/tickets` (paginated ticket list with category, status, and search filters)
  - `GET /api/v1/admin/support/tickets/{publicId}` (full thread with internal notes)
  - `POST /api/v1/admin/support/tickets/{publicId}/messages` (reply or staff internal note with `isInternal: true`)
  - `POST /api/v1/admin/support/tickets/{publicId}/assign` (assign ticket to agent)
  - `PATCH /api/v1/admin/support/tickets/{publicId}/status` (update status with resolution notes)
  - `POST /api/v1/tourist/support/tickets` (customer creates ticket)
  - `GET /api/v1/tourist/support/tickets/{publicId}` (customer views ticket; staff internal notes strictly stripped)
- **Data Privacy Guard**: The tourist view explicitly strips all messages flagged `isInternal = true`.

### 4.5. Commission Management & Partner Receivables
- **Endpoints**:
  - `GET /api/v1/admin/finance/commissions` (paginated commission ledger with booking ref, gross amount, commission rate, platform fee, net payout)
  - `GET /api/v1/admin/finance/commissions/partner-summary` (partner-level volume, gross revenue, commission, and outstanding receivables)
- **Historical Snapshot**: Each commission record preserves a snapshot of the commission rate at booking time.

### 4.6. System Configuration & Operational Parameters
- **Endpoints**:
  - `GET /api/v1/admin/settings` (lists all operational settings)
  - `GET /api/v1/admin/settings/{key}` (retrieves single setting)
  - `PUT /api/v1/admin/settings/{key}` (restricted to `ROLE_SUPER_ADMIN`; validates data type `NUMBER` and `BOOLEAN`; records audit log)

### 4.7. Platform Forensic Audit Logs
- **Endpoints**:
  - `GET /api/v1/admin/audit-logs` (paginated audit trail filtered by action, entity name, and search term)
- **Viewer**: Displays timestamp, actor email, action pill, entity name and ID, correlation ID, IP address, and payload diff between previous and new states.

---

## 5. Frontend Implementation (Angular 22)

The Angular frontend was updated with standalone components and responsive layouts:
- `admin-dashboard.component.ts`: Real-time KPI summary cards, SVG/CSS distribution bars, 7-day booking trends table, quick governance shortcuts.
- `admin-customers.component.ts`: Customer directory, status tabs, search bar, profile detail modal with driving license inspection, and status change modal with mandatory audit reason.
- `admin-partners.component.ts`: Vendor management directory, KYC review modal with document inspection links, approval/rejection decision box, and suspension/reactivation modals.
- `admin-support.component.ts`: Support desk with status and category filters, conversation thread modal with gold-highlighted staff-only internal notes, internal note toggle, and resolution workflow controls.
- `admin-settings.component.ts`: Controlled operational settings table, data type validation badges, Super Admin permission checks, and inline edit modal.
- `admin-audit.component.ts`: Forensic activity viewer, action/entity filters, search, and payload diff modal.
- `admin-commissions.component.ts`: Partner commission summary table, filterable transaction ledger with booking references, platform fees, and net payouts.
- `admin-layout.component.ts`: Role-aware sidebar navigation dynamically displaying links based on `canModerateFleet`, `canManageCustomers`, `canManagePartners`, `canManageFinance`, `canManageSupport`, `canManageSettings`, and `canViewAudit`.
- `app.routes.ts`: Registered child routes under `/admin` with `roleGuard`.

---

## 6. Test Suite & Verification Results

### Backend
- Total backend tests: **257/257 passed** (0 failures, 0 errors, 0 skipped).
- Command: `.\backend\mvnw.cmd -f backend/pom.xml test -DforkCount=0`
- Architecture: `ModuleBoundaryArchitectureTest` (3/3 passed).
- Admin Integration: `AdminGovernanceAndPlatformManagementIntegrationTest` (7/7 passed).

### Frontend
- Total frontend tests: **117/117 passed** (0 failures).
- Command: `npm --prefix frontend run test:ci` (using ChromeHeadless).
- Production Build: `npm --prefix frontend run build` (Generated bundles cleanly in 7.8s with 0 errors).

### Infrastructure
- Docker Compose configuration: `docker compose config` validated successfully.
- Git clean tree check: `git diff --check` passed with 0 formatting or whitespace violations.

