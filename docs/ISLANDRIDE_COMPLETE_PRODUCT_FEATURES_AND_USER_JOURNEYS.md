# IslandRide — Master Product Features & Complete User Journeys
## The Authoritative Architectural, Functional and Operational Specification

**Platform Name:** IslandRide  
**Operating Region:** Andaman and Nicobar Islands, India  
**Target Hubs:** Sri Vijaya Puram (Port Blair), Swaraj Dweep (Havelock), Shaheed Dweep (Neil), Baratang, Rangat, Diglipur  
**Architecture:** Modular Monolith (Spring Boot 4 / Java 25, Angular 21, MySQL 8.4, Redis 7.4)  
**Document Revision:** 2.0 (Authoritative Four-Service Architecture)  

---

## Table of Contents
1. [Chapter 1 – Product Overview](#chapter-1--product-overview)
2. [Chapter 2 – User Roles & Authorization Matrix](#chapter-2--user-roles--authorization-matrix)
3. [Chapter 3 – Application Navigation & Sitemaps](#chapter-3--application-navigation--sitemaps)
4. [Chapter 4 – Customer User Journeys](#chapter-4--customer-user-journeys)
5. [Chapter 5 – Pre-Booked Cabs & Group Transport Business Workflow](#chapter-5--pre-booked-cabs--group-transport-business-workflow)
6. [Chapter 6 – Partner Onboarding Workflow](#chapter-6--partner-onboarding-workflow)
7. [Chapter 7 – Unified Partner Portal](#chapter-7--unified-partner-portal)
8. [Chapter 8 – Mandatory KYC, Verification & Compliance](#chapter-8--mandatory-kyc-verification--compliance)
9. [Chapter 9 – IslandRide Admin Portal](#chapter-9--islandride-admin-portal)
10. [Chapter 10 – Super Admin & Subadmin Authorization](#chapter-10--super-admin--subadmin-authorization)
11. [Chapter 11 – Financial Workflow & Visibility Rules](#chapter-11--financial-workflow--visibility-rules)
12. [Chapter 12 – End-to-End Booking Lifecycle](#chapter-12--end-to-end-booking-lifecycle)
13. [Chapter 13 – Island Events Management & Strict 15-Day Prior Window](#chapter-13--island-events-management--strict-15-day-prior-window)
14. [Chapter 14 – Multi-Channel Notification Dispatch](#chapter-14--multi-channel-notification-dispatch)
15. [Chapter 15 – Human-Readable Naming & Reference Conventions](#chapter-15--human-readable-naming--reference-conventions)
16. [Chapter 16 – Security, Tenant Isolation & Data Protection](#chapter-16--security-tenant-isolation--data-protection)
17. [Chapter 17 – Error Handling, Disruptions & Exception Workflows](#chapter-17--error-handling-disruptions--exception-workflows)
18. [Chapter 18 – System Architecture & Technology Stack](#chapter-18--system-architecture--technology-stack)
19. [Chapter 19 – API Specifications & Database Schemas](#chapter-19--api-specifications--database-schemas)
20. [Chapter 20 – Quality Assurance, Acceptance Tests & Verification](#chapter-20--quality-assurance-acceptance-tests--verification)
21. [Chapter 21 – Mobile OTP & Multi-Identifier Authentication](#chapter-21--mobile-otp--multi-identifier-authentication)
22. [Chapter 22 – In-Flight Booking State Restoration & Zero-Friction Public Browsing](#chapter-22--in-flight-booking-state-restoration--zero-friction-public-browsing)
23. [Chapter 23 – Mobile-First Bottom Navigation Bar & Responsive Ergonomics](#chapter-23--mobile-first-bottom-navigation-bar--responsive-ergonomics)
24. [Chapter 24 – Desktop & Mobile Header Architecture, Island Context & Navigation Matrix](#chapter-24--desktop--mobile-header-architecture-island-context--navigation-matrix)

---

## Chapter 1 – Product Overview

### 1.1 Purpose & Mission
IslandRide is the premier digital tourism services marketplace engineered specifically for the unique operational geography, maritime constraints, and regulatory environment of the Andaman and Nicobar Islands. 

Travelers in Andaman face unique challenges:
- Spotty mobile connectivity across remote coves.
- Strict inter-island ferry and ATR convoy schedules.
- Sudden tropical weather disturbances causing ferry cancellations.
- Fragmented local service operators lacking digital inventory systems.

IslandRide unifies verified local vendors onto one authoritative, transparent platform that safeguards tourists through ring-fenced security deposits and weather-reschedule guarantees while empowering local operators with modern digital fleet and booking management.

### 1.2 The Four Core Customer Services
IslandRide delivers exactly four customer-facing service verticals:

```mermaid
graph TD
    IR["IslandRide Tourism Marketplace"]
    IR --> S1["1. Vehicle Rentals<br/>(Self-Drive Scooters, Bikes, Cars, 4x4)"]
    IR --> S2["2. Pre-Booked Cabs & Group Transport<br/>(Hatchbacks, Sedans, SUVs, Tempo Travellers, Buses)"]
    IR --> S3["3. Local Guides<br/>(Heritage, Coral Snorkeling, Jungle Treks)"]
    IR --> S4["4. Island Events<br/>(Cultural Evenings, Galas, 15-Day Prior Notice)"]
```

#### Crucial Scope Rule Regarding Buses:
There is **NO separate public bus services product**. Buses, minibuses, and tempo travellers are vehicle categories under **Pre-Booked Cabs & Group Transport**. IslandRide provides private vehicle hire with a driver for individuals, families, and tourist groups (e.g., 12 tourists hiring a tempo traveller for 2 days for hotel pickup, sightseeing, and drop-off). It does not provide public transit ticketing, public bus route directories, or scheduled bus boarding passes.

### 1.3 Platform Ownership & Independence Principle
- **IslandRide is owned and operated exclusively by the IslandRide platform team.**
- **Partners** are independent service providers (rental operators, transport agencies, certified guides, event organizers) who utilize the platform to publish inventory and fulfill bookings.
- Partners **never** receive IslandRide administration privileges.
- IslandRide administrators manage the platform, verify compliance, oversee dispute resolution, and track IslandRide commission. Admins do not monitor private partner revenue or private partner profit margins.

---

## Chapter 2 – User Roles & Authorization Matrix

### 2.1 Role Definitions
1. **Tourist / Customer (`ROLE_TOURIST`)**: Public traveler discovering and booking services, making secure payments, managing reservations in *My Bookings*, receiving driver info, and presenting QR passes.
2. **Partner Owner (`ROLE_PARTNER_OWNER`)**: Verified business proprietor owning a partner business entity. Manages business storefront, legal compliance documents, bank accounts for settlements, service capabilities, staff, and overall business operations.
3. **Partner Manager (`ROLE_PARTNER_MANAGER`)**: Authorized operational manager who can add vehicles, assign drivers to cab bookings, update vehicle schedules, and manage bookings. Cannot modify bank payout details.
4. **Partner Staff (`ROLE_PARTNER_STAFF`)**: Field staff (handover executive, counter staff) authorized to inspect vehicles, record digital damage photos, verify customer driving licenses, and update trip statuses.
5. **Super Admin (`ROLE_SUPER_ADMIN`)**: Product owner representing IslandRide executive management. Holds full platform authority, creates subadmins, configures commission rates, reviews platform income, and oversees governance.
6. **Subadmin (`ROLE_OPERATIONS_ADMIN`, `ROLE_FINANCE_ADMIN`, `ROLE_SUPPORT_AGENT`)**: Internal IslandRide team members assigned granular permission groups by the Super Admin to execute day-to-day platform workflows.

### 2.2 Permissions Matrix

| Permission Group | Super Admin | Subadmin (Ops) | Subadmin (Finance) | Subadmin (Support) | Partner Owner | Tourist |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **Manage Subadmins & Roles** | Yes | No | No | No | No | No |
| **Platform Commission Rules** | Yes | No | View Only | No | No | No |
| **Partner KYC & Document Review**| Yes | Yes | No | No | No | No |
| **Vehicle & Driver Verification**| Yes | Yes | No | No | No | No |
| **Background Check Management** | Yes | Yes (Restricted)| No | No | No | No |
| **Event Verification & Approval** | Yes | Yes | No | No | No | No |
| **Customer Support & Disputes** | Yes | Yes | No | Yes | View Own Cases | View Own Cases |
| **IslandRide Commission Reports**| Yes | No | Yes | No | No | No |
| **Partner Private Earnings View**| No | No | No | No | Yes (Own Business)| No |
| **Manage Own Fleet & Drivers** | No | No | No | No | Yes | No |
| **Assign Driver / Vehicle to Trip**| No | No | No | No | Yes | No |
| **Book Services & Pay Online** | No | No | No | No | No | Yes |

---

## Chapter 3 – Application Navigation & Sitemaps

```mermaid
graph LR
    subgraph Public Portal
        Home["/ (Homepage)"]
        Shops["/shops (Shop Directory)"]
        ShopStore["/shops/:id (Storefront)"]
        Vehicles["/search (Vehicle Fleet)"]
        Cabs["/cabs (Cabs & Group Transport)"]
        Guides["/guides (Local Guides)"]
        Events["/events (Island Events)"]
        PartnerJoin["/become-a-partner (Partner Landing)"]
        Login["/auth/login"]
    end

    subgraph Customer Account
        CustDash["/tourist/bookings (My Bookings)"]
        CustProfile["/tourist/profile"]
        CustNotifs["/tourist/notifications"]
    end

    subgraph Partner Portal
        PartDash["/partner (Dashboard)"]
        PartShops["/partner/profile (Storefront & KYC)"]
        PartFleet["/partner/fleet (Rental Fleet)"]
        PartCabs["/partner/cabs (Cab Fleet & Drivers)"]
        PartTrips["/partner/trips (Cab Assignments)"]
        PartFinance["/partner/financials (Ledger & Payouts)"]
    end

    subgraph Admin Portal
        AdminDash["/admin/dashboard"]
        AdminCust["/admin/customers"]
        AdminPart["/admin/partners"]
        AdminVerif["/admin/verification"]
        AdminServices["/admin/services"]
        AdminBookings["/admin/bookings"]
        AdminEvents["/admin/events"]
        AdminFin["/admin/commission"]
        AdminSupport["/admin/support"]
        AdminSubadmins["/admin/subadmins"]
        AdminAudit["/admin/audit"]
    end
```

---

## Chapter 4 – Customer User Journeys

### 4.1 Journey 1: Vehicle Rentals (Shop-First Model)
The vehicle rental journey is structured around local island shops:

```mermaid
sequenceDiagram
    autonumber
    actor Customer as Tourist
    participant Directory as Shop Directory (/shops)
    participant Storefront as Shop Profile (/shops/:id)
    participant Backend as PublicCatalogService
    participant Booking as BookingService
    participant Gateway as Payment Gateway

    Customer->>Directory: Selects Island (e.g. Swaraj Dweep)
    Directory->>Backend: GET /api/v1/shops?islandId=2
    Backend-->>Directory: Returns all approved active shops (Directory Stability)
    Customer->>Directory: Selects "Ocean Breeze Rentals"
    Directory->>Storefront: Navigates to /shops/bus_hvl_001
    Storefront->>Backend: GET /api/v1/shops/bus_hvl_001 & GET /categories
    Backend-->>Storefront: Returns storefront, operating hubs & vehicle categories
    Customer->>Storefront: Filters by Category (Scooters) & Rental Dates
    Storefront->>Backend: GET /api/v1/shops/bus_hvl_001/vehicles?categoryId=1&startTime=...
    Backend-->>Storefront: Returns live available vehicles in shop
    Customer->>Storefront: Selects "Honda Activa 6G" -> Clicks "Book Vehicle"
    Storefront->>Customer: Opens Vehicle Detail & Pricing Breakdown
    Customer->>Booking: Submits booking with dates & pickup hub
    Booking->>Gateway: Initiates escrow payment + deposit hold
    Customer->>Gateway: Authorizes payment
    Gateway-->>Booking: Webhook confirmation
    Booking-->>Customer: Confirmed Booking: IR-BKG-2026-00125
```

#### Directory Stability Rule:
Selecting an island displays **every approved and active shop** on that island. A shop is **never hidden** simply because its fleet is temporarily booked or does not match a date filter. Availability filters operate exclusively *inside* the shop storefront profile.

---

## Chapter 5 – Pre-Booked Cabs & Group Transport Business Workflow

### 5.1 Business Concept
This vertical is a dedicated private tourism vehicle-hire and group transport service with an assigned driver.

It serves:
- Airport and harbor transfers (Veer Savarkar Airport, Phoenix Bay Jetty, Haddo Jetty, Havelock Jetty, Neil Jetty).
- Local sightseeing and custom day itineraries (Cellular Jail, Ross Island ferry hub, Chidiyatapu sunset, Radhanagar Beach, Kalapathar Beach).
- Outstation journeys along the Andaman Trunk Road (ATR) across tribal reserve transit checkpoints to Baratang Caves, Rangat, and Diglipur.
- Group transfers for families, corporate retreats, and tour groups requiring tempo travellers (12–17 seats), minibuses (20–26 seats), or full tourist buses (35–45 seats).

### 5.2 Vehicle Categories (Database-Driven)
Vehicle categories are configurable in the database and include:
1. `HATCHBACK` (Maruti WagonR, Swift) – 4 passengers, 2 bags
2. `SEDAN` (Maruti Dzire, Honda Amaze) – 4 passengers, 3 bags
3. `SUV` (Maruti Ertiga, Mahindra Scorpio) – 6 passengers, 4 bags
4. `MUV` (Toyota Rumion, Kia Carens) – 6 passengers, 4 bags
5. `PREMIUM_SUV` (Toyota Innova Crysta, Fortuner) – 7 passengers, 5 bags
6. `TEMPO_TRAVELLER` (Force Traveller 12/17 Seater) – 12–17 passengers, 12 bags
7. `MINIBUS` (Swaraj Mazda / Eicher 22–26 Seater) – 22–26 passengers, 20 bags
8. `TOURIST_BUS` (Tata / Ashok Leyland 35–45 Seater) – 35–45 passengers, 40 bags

### 5.3 Authoritative Pricing Architecture
The final price is calculated authoritatively by the backend using configurable components:
$$\text{Total Price} = \text{Base Hire Amount} + (\text{Extra Hours} \times \text{Hourly Rate}) + (\text{Extra KM} \times \text{KM Rate}) + \text{Driver Allowance} + \text{Applicable GST}$$

Components:
- **Base Hire Amount**: Covers package duration (e.g. 4-hour 40 km half-day, 8-hour 80 km full-day, multi-day).
- **Included Distance & Duration**: Specified in the vehicle listing (e.g. 80 km included).
- **Driver Daily Allowance**: Applied for multi-day trips or late evening transfers post 20:00.
- **Transparent Breakdown**: Displayed to the customer prior to payment confirmation. The frontend cannot override or discount pricing.

### 5.4 Driver & Vehicle Assignment Concurrency Safeguards
Partners assign a driver and vehicle from their fleet. The platform enforces strict transactional concurrency checks:
1. **Vehicle Conflict Check**:
   $$\text{Conflict exists if } \text{Booking.vehicle} = V \text{ AND } \text{Status} \notin \{\text{COMPLETED}, \text{CANCELLED}\} \text{ AND } (\text{NewStart} < \text{ExistingEnd} \land \text{NewEnd} > \text{ExistingStart})$$
2. **Driver Conflict Check**:
   $$\text{Conflict exists if } \text{Booking.driver} = D \text{ AND } \text{Status} \notin \{\text{COMPLETED}, \text{CANCELLED}\} \text{ AND } (\text{NewStart} < \text{ExistingEnd} \land \text{NewEnd} > \text{ExistingStart})$$
3. If a conflict is detected, the database transaction is aborted, and a descriptive error is returned: `"Driver [Name] is already assigned to active trip [Reference] during this time window."`

```mermaid
stateDiagram-v2
    [*] --> CONFIRMED: Customer Pays / Instant Book
    CONFIRMED --> DRIVER_ASSIGNED: Partner Assigns Driver & Cab
    DRIVER_ASSIGNED --> EN_ROUTE_PICKUP: Driver Departs for Pickup Hub
    EN_ROUTE_PICKUP --> IN_PROGRESS: Trip OTP Verified / Meter Started
    IN_PROGRESS --> COMPLETED: Trip Destination Reached & Settled
    CONFIRMED --> CANCELLED: Weather / Ferry Delay / Mutual Cancel
    DRIVER_ASSIGNED --> CANCELLED: Reassigned or Refunded
```

---

## Chapter 6 – Partner Onboarding Workflow

The partner onboarding workflow is unified across all services:
1. **Initiation**: Vendor visits `/become-a-partner`.
2. **Track Selection**: Chooses one or multiple initial capabilities (`RENTAL`, `CAB`, `GUIDE`, `EVENT_VENUE`).
3. **Identity Registration**: Provides owner legal name, email, phone, and secure password.
4. **Business Profile**: Provides trade name (storefront name), legal entity name, GSTIN (optional if $< 20\text{L}$), PAN number, and base island.
5. **Document Upload**:
   - Identity Proof (Aadhaar / Voter ID).
   - Commercial Registration / Andaman Trade License.
   - Bank Account Proof (Cancelled cheque / passbook).
   - Vehicle permits (for Cabs/Rentals) or Tour Guide license (for Guides).
6. **Consent & Verification Agreement**: Vendor grants explicit consent for digital document review and background validation.
7. **Status Pipeline**: Application enters `UNDER_REVIEW` state. Partner monitors progress at `/partner/application-status`.

---

## Chapter 7 – Unified Partner Portal

A vendor operates from a single login and dashboard regardless of services offered:
- **Common Modules**:
  - `Dashboard`: Consolidated operational telemetry, today's schedule, unread alerts.
  - `Business Profile & Storefront`: Update trade name, logo, banner, contact info, operating hubs.
  - `Verification & Documents`: Review submitted documents, upload expiry replacements.
  - `Financials & Payouts`: Double-entry earnings ledger, platform commission deduction records, bank settlement requests.
  - `Notifications`: Real-time booking alerts, document expiry warnings.
- **Dynamic Service Capabilities**:
  - If approved for `RENTAL`: Displays *Fleet Inventory*, *Vehicle Categories*, *Rental Handovers*.
  - If approved for `CAB`: Displays *Cab Fleet*, *Driver Management*, *Trip Assignments*, *Cab Pricing Rules*.
  - If approved for `GUIDE`: Displays *Guide Profile*, *Tour Packages*, *Calendar Availability*.
  - If approved for `EVENT_VENUE`: Displays *Venue Listings*, *Event Submissions*, *Door Check-in Scanner*.

---

## Chapter 8 – Mandatory KYC, Verification & Compliance

### 8.1 Verification Decoupling Principle
Approval is strictly compartmentalized:
$$\text{Business Verified} \centernot\implies \text{Vehicles Verified} \centernot\implies \text{Drivers Verified} \centernot\implies \text{Events Approved}$$

Every asset, driver, and event must possess its own valid, verified documents to be active.

### 8.2 Document Lifecycle & Expiry Guard
- Every compliance document records `issue_date` and `expiry_date`.
- If a vehicle's commercial permit or insurance reaches `expiry_date < \text{Today}`:
  - The vehicle is automatically marked `EXPIRED`.
  - The vehicle is immediately blocked from new bookings and trip assignments.
  - An urgent alert is dispatched to the partner dashboard.

### 8.3 Consent-Based Background Verification
- Guides and cab drivers submit explicit digital consent during registration.
- Administrators record background check requests, verification provider reference, criminal record clearance status, verification notes, and reviewer ID.
- Background check details are restricted exclusively to authorized administrators.

---

## Chapter 9 – IslandRide Admin Portal

The Admin Portal is the exclusive control room for IslandRide's product owner and internal staff:
- Accessible at `admin.islandride.in` (or `/admin/login`).
- Strictly isolated from partner and tourist portals.
- Sidebar Navigation:
  1. `Dashboard`: High-level operational metrics (total customers, active partners, pending verifications, total trips, open disputes).
  2. `Customers`: Search travelers by name, email, phone; view permitted history; handle lock/unlock.
  3. `Partners`: Review partner applications, inspect business profiles, grant/revoke service capabilities.
  4. `Verification & Documents`: Unified review queue for business KYC, vehicle permits, driver licenses, and background checks.
  5. `Services`: Manage vehicle categories, islands, service hubs, and platform visibility toggles.
  6. `Bookings`: Cross-service operational queue with filter by reference, status, and service vertical.
  7. `Events`: Review event submissions, check venue safety documents, enforce the 15-day prior publishing window.
  8. `Commission & Payments`: Platform commission ledger, fee policies, gateway reconciliations.
  9. `Complaints & Support`: Manage customer tickets, assign to subadmins, record resolution logs.
  10. `Reports`: Growth trends, booking volume by island, seasonal vehicle utilization.
  11. `Subadmin Management`: Super Admin interface to provision internal staff accounts and assign permission sets.
  12. `Settings`: System-wide settings (turnaround buffers, cancellation grace periods).
  13. `Audit Logs`: Immutable forensic log of every administrative decision, verification action, and permission update.

---

## Chapter 10 – Super Admin & Subadmin Authorization

### 10.1 Two-Tier Administration Architecture
1. **Super Admin**: The platform owner. Only Super Admin can:
   - Create, edit, and deactivate Subadmin accounts.
   - Configure platform commission rates and platform fee structures.
   - Modify system-wide settings and ownership credentials.
2. **Subadmin**: Internal operations and support staff.
   - A subadmin receives only the specific permission groups checked by the Super Admin.
   - A subadmin cannot grant themselves additional permissions.
   - A subadmin cannot create other subadmins or Super Admins.

### 10.2 Permission Groups
- `CUSTOMER_MANAGEMENT`
- `PARTNER_MANAGEMENT`
- `KYC_DOCUMENT_VERIFICATION`
- `BACKGROUND_VERIFICATION`
- `VEHICLE_DRIVER_VERIFICATION`
- `BOOKING_OPERATIONS`
- `SERVICE_MANAGEMENT`
- `EVENT_APPROVAL`
- `CUSTOMER_SUPPORT`
- `COMMISSION_REPORTS`
- `PLATFORM_ANALYTICS`
- `CONTENT_MANAGEMENT`

---

## Chapter 11 – Financial Workflow & Visibility Rules

### 11.1 Financial Separation Rules
- **Partner Finances**: Partners see only their own gross business earnings, commission deductions, adjustments, payouts, and bank settlement status.
- **IslandRide Platform Finances**: Super Admin and authorized finance subadmins inspect IslandRide platform commission, commission by vertical, transaction fee deductions, and platform reconciliation.
- **Strict Privacy Rule**: IslandRide admins **never** see private partner net profit or partner private business revenue dashboards.
- **Configurable Commission**: Commission is configured in the database per business or service category by Super Admin. Public and partner messaging does not hardcode fixed commission claims.

### 11.2 Authoritative Double-Entry Ledger
Every financial event generates an immutable record in `partner_ledger_entries`:
- `BOOKING_EARNING_CREDIT`: Net partner earnings credited upon booking completion.
- `PLATFORM_COMMISSION_DEDUCTION`: Platform commission recorded.
- `SECURITY_DEPOSIT_HELD`: Escrow hold recorded.
- `SECURITY_DEPOSIT_REFUNDED`: Escrow release recorded.
- `PAYOUT_DEBIT`: Dispatched bank payout.

---

## Chapter 12 – End-to-End Booking Lifecycle

```mermaid
flowchart TD
    A[Customer Selects Service] --> B[Browse Directory / Search Fleet]
    B --> C[Select Shop / Vehicle / Guide / Event]
    C --> D[Select Dates, Hubs & Itinerary]
    D --> E[Backend Authoritative Price Calculation]
    E --> F[Payment Gateway Initiation / Deposit Escrow]
    F --> G[Booking Confirmed & Reference Generated]
    G --> H{Service Vertical}
    H -->|Rental| I[Vehicle Handover & Digital Inspection]
    H -->|Cab / Group| J[Partner Assigns Driver & Cab -> Trip Executed]
    H -->|Guide| K[Guide Confirms Meeting Point & Conducts Tour]
    H -->|Event| L[Digital QR Ticket Issued -> Door Check-In Scan]
    I --> M[Return Inspection & Deposit Escrow Release]
    J --> N[Trip Completed & Ledger Credit Dispatched]
    K --> N
    L --> N
```

---

## Chapter 13 – Island Events Management & Strict 15-Day Prior Window

### 13.1 Strict 15-Calendar-Day Rule
To ensure guest safety, venue crowd control, and local authority clearances:
$$0 \le (\text{Event Date} - \text{Submission Date}) \le 15\text{ calendar days}$$

- **Validation**: Enforced strictly on backend submission and modification.
- **Example**: An event scheduled for December 20 can only be submitted between December 5 and December 20. Submission on December 4 is rejected by the backend with: `"Event submission opens exactly 15 calendar days prior to the event date."`
- **Approval Gate**: Events are published only after explicit administrator verification of venue permission and fire/safety NOC documents.

---

## Chapter 14 – Multi-Channel Notification Dispatch

The platform dispatches contextual notifications across three tiers:
1. **Customer**:
   - Booking confirmation with human-readable reference.
   - Cab trip driver assignment alert with driver name and phone.
   - Weather/ferry disruption alert with instant priority reschedule link.
   - Deposit release confirmation.
2. **Partner**:
   - New booking alert requiring handover preparation.
   - Document expiration warnings (30-day, 15-day, 1-day).
   - Settlement payout processing and bank transfer confirmation.
3. **Admin**:
   - New partner application requiring review.
   - Event submission pending review.
   - High-severity customer complaint escalation.

---

## Chapter 15 – Human-Readable Naming & Reference Conventions

Technical database primary keys (`id: 104`) are internal only. All customer, partner, and admin views display user-friendly names:
- **Bookings**: `IR-BKG-2026-00125` (Rentals), `IR-CAB-2026-00042` (Cabs), `IR-GDE-2026-00018` (Guides), `IR-EVT-2026-00089` (Events).
- **Vehicles**: Full descriptive titles: `"Toyota Innova Crysta (AN01AB1234)"`, `"Honda Activa 6G Scooter"`, `"Force Tempo Traveller 17-Seater"`.
- **Shops**: Trade names: `"Ocean Breeze Rentals"`, `"Radhanagar Scooter Hub"`.
- **Drivers**: Full verified names: `"Karthik Subramanian (Badge #4821)"`.
- **Customers**: `"Rajesh Sharma"`.

---

## Chapter 16 – Security, Tenant Isolation & Data Protection

- **Tenant Isolation**: Every partner query is scoped by `owner_user_id` or `partner_staff.business_id`. A partner attempting to read or update another business's inventory or bookings receives `403 Forbidden` or `404 Not Found`.
- **Document Protection**: Compliance documents and background checks are stored in secure storage (`/api/v1/partners/documents/{id}/download`). Direct unauthenticated S3/filesystem access is disabled.
- **Admin RBAC**: Spring Security `@PreAuthorize` guards all `/api/v1/admin/**` endpoints, cross-checking `UserPrincipal` role and subadmin permission sets.
- **Data Protection**: Sensitive PAN and bank account numbers are masked in standard UI responses (`XXXX-XXXX-1234`).

---

## Chapter 17 – Error Handling, Disruptions & Exception Workflows

### 17.1 Island Weather & Ferry Disruptions
If the Directorate of Shipping Services (DSS) suspends ferries due to weather:
1. Customer flags booking with `"Ferry Suspended"` via self-service.
2. Booking status transitions to `WEATHER_DISRUPTED`.
3. Customer receives the choice of:
   - Free date reschedule on resumption of ferry services.
   - 100% full refund with zero cancellation fee.

---

## Chapter 18 – System Architecture & Technology Stack

- **Backend**: Java 25 LTS, Spring Boot 4.1.2, Spring Security, Hibernate ORM 7.4.
- **Frontend**: Angular 21 Standalone Components, Reactive Signals, RxJS, SCSS with IslandRide Design System.
- **Database**: MySQL 8.4 LTS on Port 3307, Flyway Migrations V1–V22.
- **Cache & Coordination**: Redis 7.4 on Port 6379 for distributed rate-limiting and temporary hold locks.
- **Storage**: Local filesystem storage with ClamAV / DevMock antivirus scanning.

---

## Chapter 19 – API Specifications & Database Schemas

Major API Endpoints:
- `GET /api/v1/shops`: Public shop directory.
- `GET /api/v1/shops/{id}/vehicles`: Shop fleet catalog.
- `GET /api/v1/cabs`: Public cab search (Hatchbacks, Sedans, SUVs, Tempo Travellers, Minibuses, Buses).
- `POST /api/v1/cabs/quote`: Authoritative price quote.
- `POST /api/v1/cabs/bookings`: Reserve cab trip.
- `POST /api/v1/partners/cabs/trips/{id}/assign`: Assign driver and cab with concurrency lock.
- `GET /api/v1/admin/verification`: Unified KYC review queue.
- `POST /api/v1/admin/subadmins`: Provision subadmin account with permission set.

---

## Chapter 20 – Quality Assurance, Acceptance Tests & Verification

- **Full Suite Regression Requirement**: Every phase must verify all existing test suites without skipped tests or weakened assertions.
- **Targeted Integration Tests**:
  - `PublicShopCatalogIntegrationTest` (Directory stability, shop storefront).
  - `CabAndGroupTransportIntegrationTest` (Cab booking, authoritative quote, driver assignment concurrency).
  - `AdminVerificationAndSubadminIntegrationTest` (Subadmin permissions, KYC pipeline, background verification).
  - `MobileOtpAuthenticationIntegrationTest` (Mobile OTP dispatch, rate-limiting, cooldown enforcement, auto-provisioning).
- **Frontend Verification**: Karma test runner in ChromeHeadless and production Angular build (`ng build`).

---

## Chapter 21 – Mobile OTP & Multi-Identifier Authentication

### 21.1 Three Unified Customer Sign-In Modalities
To minimize drop-off for travelers booking on mobile devices in the Andaman archipelago, IslandRide provides three fully functional sign-in methods on a unified customer authentication interface:

1. **Mobile Number + OTP (Fast Sign-In / Instant Registration)**:
   - Primary flow for Indian and international tourists using active SIM cards.
   - Input format: Country code (+91 default) with 10-digit mobile number.
   - Security controls:
     - 60-second client and server-enforced cooldown timer before re-requesting OTP.
     - 5-minute strict OTP expiration window.
     - Rate-limited to 15 requests per 15-minute rolling window per IP.
     - Maximum 3 incorrect verification attempts before the OTP record is permanently invalidated.
     - OTP is hashed using SHA-256 before storage in the `mobile_otp_verifications` table (`V25` migration).
   - Auto-Provisioning: If the mobile number does not match an existing customer, IslandRide seamlessly auto-provisions a `ROLE_TOURIST` account without interrupting the booking journey.

2. **Mobile Number / Email + Password**:
   - Universal credential lookup: The identifier field dynamically accepts either a validated email address or a 10-digit mobile number.
   - Visibility Toggle: Interactive eye icon toggle allows travelers to reveal or obscure their password during input on touchscreen devices.
   - Timing Attack Defense: Consistent password hash verification time regardless of whether the account was found by email or phone.
   - Password recovery link: Self-service password reset flow.

3. **Continue with Google (OAuth 2.0 / OIDC)**:
   - Google Identity Services (GSI) one-tap and rendered button integration.
   - Server-side ID token verification validating audience, issuer, and signature against Google's public JWKS keys.
   - Existing account linking by verified email with automatic `ROLE_TOURIST` role assignment.

### 21.2 Strict Separation of Administrative Access
The IslandRide Admin Console is completely isolated from the customer-facing portal:
- **Dedicated Entry Point**: Admin and subadmin logins are exclusively served at `/admin/login` (or `admin.islandride.in`).
- **Zero Public Navigation Leakage**: The public header, footer, mobile bottom navigation, and hamburger menus **never** display links to `/admin/login`.
- **Strict Role Enforcement**: If a user with `ROLE_TOURIST` attempts to authenticate at `/admin/login`, access is strictly denied with an HTTP 403 / descriptive security error. Conversely, administrative accounts (`SUPER_ADMIN`, `OPERATIONS_ADMIN`, `FINANCE_ADMIN`, `SUPPORT_AGENT`) are barred from customer session endpoints.

---

## Chapter 22 – In-Flight Booking State Restoration & Zero-Friction Public Browsing

### 22.1 Zero-Friction Public Discovery Principle
Tourists must be able to explore all platform offerings without encountering an upfront login barrier:
- The public directory and search pages (`/shops`, `/shops/:id`, `/rentals`, `/rentals/search`, `/cabs`, `/guides`, `/events`) are completely open.
- Tourists can browse vehicle fleets, filter by island, view cab vehicle types, inspect guide qualifications, and read event itineraries anonymously.
- Route `/buses` automatically redirects to `/cabs` to uphold the authoritative 4-service model (where group transport vehicles like tempo travellers and buses reside under Pre-Booked Cabs).

### 22.2 Booking Interception & Seamless State Restoration
Authentication is requested **only** when the user commits to a booking action (e.g., clicking *"Confirm Trip Booking"*, *"Hold & Book"*, or *"Reserve Guide"*):

```mermaid
sequenceDiagram
    autonumber
    actor Customer as Unauthenticated Tourist
    participant Catalog as Public Service View (/cabs)
    participant StateService as BookingStateService
    participant Auth as Login Component (/auth/login)
    participant Backend as Booking API

    Customer->>Catalog: Selects Route, Pickup Date & Cab (e.g. Innova Crysta)
    Customer->>Catalog: Clicks "Confirm Trip Booking"
    Catalog->>StateService: savePendingBooking({ serviceType: 'CAB', payload, returnUrl: '/cabs' })
    StateService-->>StateService: Persists to Signal & LocalStorage ('islandride_pending_booking')
    Catalog->>Auth: Navigates to /auth/login?returnUrl=/cabs
    Customer->>Auth: Authenticates via Mobile OTP / Password / Google
    Auth->>StateService: getPendingBooking()
    Auth->>Catalog: Navigates to returnUrl (/cabs) with return flag
    Catalog->>StateService: Consumes pending booking draft
    Catalog->>Catalog: Re-populates trip details, re-opens booking modal & recalculates quote
    Customer->>Backend: One-click confirmation with prefilled profile details
```

This guarantees zero data loss, eliminating tourist frustration from lost search selections or re-entered trip dates.

---

## Chapter 23 – Mobile-First Bottom Navigation Bar & Responsive Ergonomics

### 23.1 Viewport Ergonomics & Touch Targets
IslandRide is engineered to deliver a native application feel in mobile web browsers across screens from 320px to 1440px+:
- **Touch Target Standard**: All interactive controls (buttons, inputs, category pills, date selectors, bottom sheet triggers) maintain a minimum hit area of $44\text{px} \times 44\text{px}$ in compliance with WCAG 2.1 AAA touch target guidelines.
- **Strict Viewport Containment**: Horizontal page jitter or horizontal scrollbars are eliminated via root-level constraints (`overflow-x: hidden`, `width: 100%`, `max-width: 100vw`).
- **Responsive Modals & Bottom Sheets**: Desktop center-aligned dialogs transform into swipeable bottom sheets on mobile viewports for effortless one-handed thumb interaction.

### 23.2 Native Mobile Bottom Navigation Bar
On viewport widths below $768\text{px}$, the top desktop header simplifies to brand identity and hamburger drawer, while a persistent thumb-friendly bottom navigation bar docks at the bottom of the screen:

| Navigation Item | Destination Route | Icon | Contextual Behavior |
| :--- | :--- | :--- | :--- |
| **Home** | `/` | Home Icon | Active indicator when on homepage |
| **Rentals** | `/rentals` | Key Icon | Deep links to vehicle rental discovery |
| **Cabs** | `/cabs` | Taxi Icon | Deep links to cabs & group transport catalog |
| **Guides** | `/guides` | Compass Icon | Deep links to local guide directory |
| **My Trips / Sign In** | `/tourist/bookings` or `/auth/login` | User/Suitcase Icon | Dynamic label and route based on auth status |

To prevent fixed navigation overlays from obscuring content or checkout call-to-actions, the public layout automatically injects `4.5rem` bottom padding on `.public-content` and `5.5rem` on `.public-footer` for mobile screens.

---

## Chapter 24 – Desktop & Mobile Header Architecture, Island Context & Navigation Matrix

### 24.1 Unified Desktop Customer Header Specification
To ensure seamless customer discovery, brand trust, and effortless role navigation, the customer header strictly implements the 10-item canonical arrangement across desktop and wide viewports:

1. **Brand Logo (`IslandRide`)**: Bold typography with `Andaman & Nicobar` geographical indicator.
2. **Island Location Selector**: Compact, high-visibility dropdown pill (`📍 All Andaman ▾`) bound reactively to `IslandContextService` and synced with `localStorage`. Selecting an island filters shop and rental searches globally without page reloads.
3. **Shops (`/shops`)**: Directory of verified physical rental operators.
4. **Vehicle Rentals (`/rentals`)**: 5-step guided search for self-drive scooters, bikes, sedans, SUVs, and 4x4s.
5. **Cabs & Group Transport (`/cabs`)**: Private point-to-point and day-hire cabs, tempo travellers, and coaches.
6. **Guides (`/guides`)**: Certified local guide discovery.
7. **Events (`/events`)**: Verified island events (subject to the 15-day prior notice window).
8. **Tourist Bookings (`/tourist/bookings`)**: Rendered for authenticated tourists; deep links to active reservations.
9. **Become a Partner (`/become-a-partner`)**: Outlined action button for visitors and tourists wishing to onboard service inventory.
10. **Account Profile Menu / Sign In**:
    - **Authenticated**: Displays user avatar circle with initials, user's first name, and a downward chevron. Clicking reveals an accessible floating dropdown menu containing user details, role badge, booking shortcuts, alerts, and isolated Sign Out.
    - **Unauthenticated**: Solid primary *"Sign In"* button (`/auth/login`). Sign In and Sign Out are **never** displayed simultaneously.

### 24.2 Responsive Viewport Matrix

| Viewport Category | Width Range | Header Behavior | Navigation Strategy |
| :--- | :--- | :--- | :--- |
| **Ultra-Wide Desktop** | $\ge 1440\text{px}$ | Full 10 items in single horizontal row | Generous 1.25rem spacing, `max-width: 1440px` |
| **Standard Desktop** | $1241\text{px} - 1439\text{px}$ | All 10 items in single row | Full labels, `max-width: 100%`, 0.75rem spacing |
| **Compact Desktop / Laptop**| $1025\text{px} - 1240\text{px}$ | Condensed labels without wrapping | "Vehicle Rentals" $\rightarrow$ "Rentals", "Cabs & Group Transport" $\rightarrow$ "Cabs", geo badge hidden |
| **Tablet Landscape / Portrait**| $768\text{px} - 1024\text{px}$ | Brand + Location + Profile Avatar + Hamburger | Secondary services collapse into mobile drawer; no squished nav |
| **Mobile Screen** | $320\text{px} - 767\text{px}$ | Mobile Header + Mobile Drawer + Bottom Nav | Fixed 5-tab bottom navigation (Home, Rentals, Cabs, Guides, My Trips / Sign In); 44px+ touch targets |

### 24.3 Cross-Portal Navigation & Header Role Isolation

| Portal | Route Guard | Topbar Design | Profile Dropdown Actions |
| :--- | :--- | :--- | :--- |
| **Customer / Public** | Public / Open | 10-Item Nav + Island Selector + Profile Menu | My Bookings, Trip Alerts, Partner Console (if partner), Sign Out |
| **Tourist Portal** | `ROLE_TOURIST` | Matching Unified Header with active Tourist Portal tag | My Bookings, Trip Alerts, Marketplace, Sign Out |
| **Partner Portal** | `ROLE_PARTNER_*` | Andaman Fleet Operations topbar + Notification Bell + Avatar | Business Profile & KYC, Financials & Payouts, Public Site, Sign Out |
| **Admin Portal** | `ROLE_ADMIN_*` | Operations Console topbar + Super Admin badge + Avatar | Verification Queue, Platform Audit Logs, Dedicated Sign Out |



