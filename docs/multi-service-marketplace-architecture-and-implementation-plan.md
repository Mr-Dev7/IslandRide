# IslandRide — Multi-Service Tourism Marketplace Expansion
## Architecture Assessment & Implementation Plan

**Document Version:** 1.0.0  
**Date:** November 16, 2026  
**Context:** Monolithic Spring Boot 4.1.2 + Angular 19 + MySQL 8.4 + Redis 7.4 (`D:\Rental app _ Andaman nicobar`, branch `main`)  
**Scope:** Architecture Impact Assessment, Multi-Service Domain Modeling, and Phased Implementation Plan (Strictly documentation; zero application or database modifications)

---

## 1. Existing System Assessment & Audit

### 1.1 Architectural Baseline
IslandRide is an enterprise monolithic application built with strict modular boundaries enforced by ArchUnit (`com.islandride.architecture.ModuleBoundaryArchitectureTest`). The system runs on Java 25 / Spring Boot 4.1.2 with Hibernate 7.4.13, MySQL 8.4, and Redis 7.4, with a modern Angular 19 standalone frontend.

```
+---------------------------------------------------------------------------------------------------+
|                                  SHARED PLATFORM INFRASTRUCTURE                                    |
|  +-----------------------+  +-----------------------+  +---------------------------------------+  |
|  |     identityaccess    |  |       geography       |  |             core.storage              |  |
|  | Single User, JWT,     |  | Islands, Hubs,        |  | Private Documents, ClamAV Antivirus,  |  |
|  | Dual Login, Google    |  | Coordinates           |  | S3/Local Quarantine & Scan Logs      |  |
|  +-----------------------+  +-----------------------+  +---------------------------------------+  |
|  +--------------------------------------------------+  +---------------------------------------+  |
|  |             commission & paymentfinance          |  |             notifications             |  |
|  | Phase 14 Double-Entry Ledger, Payouts, UTR,      |  | Transactional In-App Alerts,          |  |
|  | Bank Accounts, Escrow Deposits, Clawbacks        |  | Multi-channel Dispatch                |  |
|  +--------------------------------------------------+  +---------------------------------------+  |
+---------------------------------------------------------------------------------------------------+
                                                  |
                         +------------------------+------------------------+
                         |                                                 |
                         v                                                 v
+--------------------------------------------------+    +-------------------------------------------+
|             EXISTING SERVICE MODULES             |    |             PROPOSED SERVICE EXPANSION    |
|  - partner: Legal Business Entity, KYC Docs      |    |  - Cab Services: Chauffeur Trips, Fares   |
|  - inventory: Vehicles, Categories, Compliance   |    |  - Bus Services: Scheduled Routes, Seats  |
|  - availability: Holds, Calendars, Blocks        |    |  - Local Guides: Destinations, Packages   |
|  - booking: Self-Drive Rentals, Handover         |    |  - Island Events: Venues, 15-Day Window   |
+--------------------------------------------------+    +-------------------------------------------+
```

### 1.2 Feature Matrix Audit

| Module / Capability | Current Status | Repository Evidence / Affected Files | Assessment & Gap Analysis |
|---|---|---|---|
| **Unified Identity & Dual Auth** | **PARTIAL** | `AuthService.java`, `User.java`, `login.component.ts` | Dual login ("Continue as Tourist" vs "Continue as Partner") and Google OAuth are complete. Needs role/service onboarding expansion for Cabs, Buses, and Guides. |
| **Vehicle Rental Customer Journey** | **NEEDS CHANGE** | `PublicVehicleCatalogController.java`, `home.component.ts`, `vehicle-catalog.component.ts` | Currently vehicle-first (`/search`). Needs transition to island shop-first directory while retaining direct search as a secondary tab. |
| **Vehicle Categories & Fleet Specs** | **COMPLETE** | `VehicleCategory.java`, `Vehicle.java`, `VehicleCategoryService.java` | Database-driven category system supporting 2-wheelers (geared/gearless), cars, SUVs, and jeeps with JSON attributes. |
| **Self-Drive Vehicle Booking** | **COMPLETE** | `Booking.java`, `BookingOrchestrationService.java`, `InventoryHoldService.java` | Complete rental lifecycle with security deposit escrow, inventory holds, and state transitions. |
| **Partner Dashboard Foundation** | **PARTIAL** | `partner-dashboard.component.ts`, `partner-fleet-list.component.ts`, `partner-financials.component.ts` | Strong fleet management and Phase 14 financials. Lacks sections for Cabs, Buses, Guides, and Events. |
| **Pre-Booked Cabs** | **MISSING** | None | No entities, route fare models, trip types (one-way, round trip, hourly), or driver dispatch workflows exist. |
| **Bus Services** | **MISSING** | None | No route stops, schedules, seat layouts, or seat reservation engine exist. |
| **Local Guides** | **MISSING** | None | No guide profiles, destination catalogues, tour packages, or background check workflows exist. |
| **Island Events Marketplace** | **MISSING** | None | No event entities, 15-day publishing rule, risk-based safety review, or ticketing capacity engine exist. |
| **Business & KYC Verification** | **PARTIAL** | `Business.java`, `BusinessDocument.java`, `AdminManagementService.java` | Rental business KYC complete. Needs configurable document types for guides and event venue authorizations. |
| **Secure Media & Antivirus** | **COMPLETE** | `LocalMediaStorageService.java`, `AntivirusScanningService.java`, `MediaVisibility.PRIVATE` | Phase 13 storage with ClamAV scanning and private document security is 100% operational and ready to reuse. |
| **Settlements & Payouts Engine** | **COMPLETE** | `PartnerLedgerEntry.java`, `PartnerLedgerService.java`, `PayoutRequest.java` | Phase 14 double-entry ledger, multi-bank management, and payout workflows are fully operational and reusable for all 5 services. |
| **Admin Governance Console** | **PARTIAL** | `admin-fleet/`, `admin-management/`, `AdminVehicleModerationService.java` | Vehicle moderation and partner approvals exist. Needs queues for cabs, buses, guides, and event safety reviews. |
| **Notification Engine** | **COMPLETE** | `NotificationDispatchService.java`, `Notification.java` | Transactional in-app notification dispatch with categories and deep-links is ready for cross-service events. |

---

## 2. Updated Homepage Structure

The public homepage (`/`) must be re-architected from a rental-only search tool into a premium, comprehensive Andaman & Nicobar tourism gateway.

### 2.1 Visual & Functional Layout

```
+---------------------------------------------------------------------------------------------------+
|  HEADER NAVIGATION: [IslandRide Logo] | Rentals | Cabs | Buses | Guides | Events || Login | Partner|
+---------------------------------------------------------------------------------------------------+
|  HERO SECTION:                                                                                    |
|  - High-impact coastal imagery (Radhanagar Beach, Cellular Jail, Scuba Reefs)                    |
|  - Headline: "Everything Andaman — One Seamless Island Marketplace"                               |
|  - Island Selector Bar: [South Andaman (Port Blair)] [Swaraj Dweep (Havelock)] [Shaheed Dweep]    |
+---------------------------------------------------------------------------------------------------+
|  FIVE CORE SERVICE CARDS (Visually Distinct, Dynamic Counters & CTAs):                           |
|  +--------------------+ +--------------------+ +--------------------+ +------------------------+  |
|  |  Vehicle Rentals   | |  Pre-Booked Cabs   | |    Bus Services    | |      Local Guides      |  |
|  |  Scooters, Bikes & | |  Airport/Jetty     | |  Scheduled Island  | |  Certified Naturalists |  |
|  |  Jeeps from Shops  | |  Transfers & Trips | |  ATR Route Coaches | |  & Heritage Guides     |  |
|  |  [Explore Fleet]   | |  [Book a Cab]      | |  [View Routes]     | |  [Find a Guide]        |  |
|  +--------------------+ +--------------------+ +--------------------+ +------------------------+  |
|  +---------------------------------------------------------------------------------------------+  |
|  |  Island Events & Nightlife: Beach Festivals, DJ Nights, Food Fests & Cultural Shows          |  |
|  |  [Discover Upcoming Island Events]                                                           |  |
|  +---------------------------------------------------------------------------------------------+  |
+---------------------------------------------------------------------------------------------------+
|  POPULAR DESTINATIONS & ISLAND HUBS (Database-driven from geography module)                       |
|  - Port Blair (Cellular Jail, Corbyn's Cove) | Havelock (Radhanagar, Elephant Beach) | Neil      |
+---------------------------------------------------------------------------------------------------+
|  FEATURED & VERIFIED LOCAL PROVIDERS (Approved Partner Showcase)                                 |
|  - Top-rated rental agencies, verified cab fleets, top-rated tour guides                          |
+---------------------------------------------------------------------------------------------------+
|  UPCOMING ISLAND EVENTS PREVIEW (Dynamic events scheduled within current/next 15 days)            |
+---------------------------------------------------------------------------------------------------+
|  TOURIST TRUST & REVIEWS (Verified booking reviews, ring-fenced escrow deposits, ferry guarantees)|
+---------------------------------------------------------------------------------------------------+
|  FOOTER: Multi-Service Links, "Become a Partner (Rentals | Cabs/Buses | Guides)", Legal, Escrow   |
+---------------------------------------------------------------------------------------------------+
```

### 2.2 Strict Zero-Hardcoding Rules
- All dynamic data (providers, prices, reviews, routes, event listings, categories) must be fetched from backend REST APIs.
- When no events or buses are scheduled, the UI displays dedicated graceful empty states (e.g. *"No upcoming events scheduled on Shaheed Dweep currently. Check back soon."*). No dummy mock data may ever appear in production.

---

## 3. Customer Journeys for All Five Services

### 3.1 Service 1: Vehicle Rentals (Shop-First Journey)
```
Island Selection (e.g. Swaraj Dweep)
    --> Island Shop Directory (/shops?islandId=2) [Shows ALL approved & active shops on Havelock]
    --> Shop Profile (/shops/:shopPublicId) [Storefront bio, rating, operating hubs, hours]
    --> Shop Category Filter [Scooters (Gearless), Motorcycles (Geared), SUVs / 4x4]
    --> Shop Fleet List [Vehicle models with daily rates, security deposit, availability]
    --> Vehicle Details (/vehicles/:publicId) [Photos, specifications, pickup instructions]
    --> Booking Hold & Checkout (/tourist/checkout/:holdPublicId) [Deposit + Rental payment]
    --> Booking Confirmed (QR Voucher, In-App Notification)
```
*Directory Rule:* The island shop directory never filters out an approved shop due to vehicle unavailability or date selection. Direct vehicle search (`/search`) remains accessible as a secondary cross-fleet discovery tab.

---

### 3.2 Service 2: Pre-booked Cab Services
```
Cab Booking Entry (/cabs)
    --> Trip Selector [Trip Type: Point-to-Point One Way | Round Trip | Hourly Rental Package]
    --> Journey Inputs [Island, Pickup Hub/Address, Drop Hub/Address, Date, Pickup Time, Passengers]
    --> Available Cab Fleets & Vehicle Classes [Sedan (Dzire/Etios), SUV (Ertiga/Innova), Premium]
    --> Fare Breakdown [Fixed Route Fare OR Hourly Rate + GST + Tolls Included]
    --> Booking Request / Instant Confirmation [Customer details, flight/ferry number]
    --> Payment via Escrow Gateway
    --> Cab Confirmation (Driver assignment details dispatched via notification/SMS before trip)
```

---

### 3.3 Service 3: Bus Services (Scheduled & Route-Based)
```
Bus Service Entry (/buses)
    --> Route Search [Island/Zone, Origin Stop (e.g. Port Blair), Destination Stop (e.g. Diglipur), Date]
    --> Available Schedules [Bus Operator, Bus Type (AC Deluxe / Non-AC), Departure Time, Duration]
    --> Interactive Seat Selection [Visual seat layout, available vs booked seats]
    --> Boarding / Dropping Point Confirmation
    --> Passenger Manifest Entry [Passenger names, age, gender, contact number]
    --> Seat Lock & Payment [Atomic 10-minute hold on chosen seats]
    --> Confirmed Bus Ticket (E-Ticket with Seat Numbers and QR Code for Conductor Verification)
```

---

### 3.4 Service 4: Local Guide Marketplace
```
Local Guide Entry (/guides)
    --> Filter Guides [Island, Languages Spoken, Experience Level, Specialization, Date]
    --> Guide Profile Page (/guides/:guidePublicId)
        - Profile photo, biography, verified badges (Tourism License, Background Checked)
        - Managed Destinations & Attractions (e.g. Cellular Jail History, Coral Reef Snorkel Tour)
        - Tour Packages [Hourly (min 2 hrs) | Half-Day (4 hrs) | Full-Day (8 hrs) | Custom]
    --> Date & Slot Selection [Check guide working calendar]
    --> Tour Itinerary & Meeting Point Confirmation
    --> Booking & Payment
    --> Guide Booking Confirmation (Direct chat/contact details unlocked, itinerary confirmed)
```

---

### 3.5 Service 5: Island Events Marketplace
```
Event Discovery (/events)
    --> Filter Events [Island, Event Category (Live Music, DJ, Festival, Food), Venue, Date]
    --> Event Listing Cards [Cover photo, date/time, venue, category, starting price / free badge]
    --> Event Details Page (/events/:eventPublicId)
        - Event description, artist lineup, schedule
        - Venue address, GPS map pin, indoor/outdoor indicator
        - Entry terms, dress code, age restrictions (e.g. 18+ or 21+ for alcohol events)
        - Ticket Tiers (General Entry, VIP, Table Reservation) OR Free RSVP
        - Remaining Capacity Indicator
    --> Ticket Selection & Attendee Details [Name, email, mobile for each attendee]
    --> Atomic Capacity Check [Capacity locked during checkout]
    --> Payment (if paid) OR Instant RSVP (if free)
    --> Event Ticket Generated (Unique Booking ID + Secure QR Code for Venue Door Scan)
```

---

## 4. Provider Registration and Login Journeys

### 4.1 Public Provider Entry Page (`/become-a-partner`)
Accessible from the main header and footer, presenting three distinct onboarding tracks:

```
                                  /become-a-partner
                                          |
        +---------------------------------+---------------------------------+
        |                                 |                                 |
        v                                 v                                 v
+-----------------------+     +-----------------------+     +-----------------------+
| 1. Rental Partner     |     | 2. Cab & Bus Partner  |     | 3. Local Guide        |
| - Vehicle rental shops|     | - Commercial cabs,    |     | - Certified tour      |
| - Bike & car fleets   |     |   taxis & bus fleets  |     |   guides, naturalists |
| [Register Shop Fleet] |     | [Register Transport]  |     | [Register as Guide]   |
+-----------------------+     +-----------------------+     +-----------------------+
```

### 4.2 Unified Identity & Single-Account Architecture
- **Single Identity**: A user has one core `User` account. If an existing tourist applies to become a Cab Partner, the platform attaches `ROLE_PARTNER_OWNER` to their existing record without creating duplicate emails or accounts.
- **Single Business Entity for Multi-Service Providers**:
  - An eco-resort that offers rental scooters, runs a private airport shuttle (Cab), and hosts Saturday DJ nights (Events) registers **one** legal `Business` entity.
  - The business records its enabled service capabilities: `serviceTypes = [RENTAL, CAB, EVENT_VENUE]`.
  - All earnings consolidate into **one** Phase 14 double-entry ledger (`partner_ledger_entries`), and payouts transfer into the provider's registered bank account.

---

## 5. Dashboard Responsibilities

### 5.1 Unified Partner Dashboard (`/partner/*`)
Rather than creating separate, isolated dashboards, the existing Partner Dashboard is structured with role- and capability-gated navigation:

```
+---------------------------------------------------------------------------------------------------+
|  PARTNER DASHBOARD NAVIGATION                                                                     |
|  - Overview (/partner)                                [Common: Real-time KPIs & earnings summary] |
|  - Rentals (/partner/fleet, /partner/calendar)        [Visible if Business has RENTAL]            |
|  - Cabs (/partner/cabs, /partner/cab-trips)           [Visible if Business has CAB]               |
|  - Buses (/partner/buses, /partner/bus-schedules)     [Visible if Business has BUS]               |
|  - Guide Profile (/partner/guide)                     [Visible if Business has GUIDE]             |
|  - Events (/partner/events)                           [Visible if Business has EVENT_VENUE]       |
|  - Bookings (/partner/bookings)                       [Common: Filterable by service type]        |
|  - Financials & Payouts (/partner/financials)         [Common: Phase 14 Ledger, Bank, Payouts]    |
|  - Profile & Verification (/partner/profile)          [Common: Business KYC & Document Status]    |
+---------------------------------------------------------------------------------------------------+
```

### 5.2 Section Responsibilities
1. **Rental Management**: Fleet catalog, vehicle pricing plans, turnaround buffer, handover records.
2. **Cab Management**: Vehicle assignment, service areas, fixed route rates, hourly packages, trip logs.
3. **Bus Management**: Bus fleet, route definitions, stop schedules, seat layout configurations, manifest.
4. **Local Guide Management**: Bio, languages, managed destinations, tour packages, calendar availability.
5. **Events Management**: Event creation (strict 15-day window), venue proof, attendee lists, door scanner.
6. **Financials & Payouts**: Unified double-entry ledger displaying earnings from rentals, cab rides, bus tickets, guide fees, and event tickets with single-click withdrawal requests.

---

## 6. Admin KYC and Verification Workflows

### 6.1 Multi-Tier Decoupled Verification Framework
Provider approval is strictly decoupled from asset, vehicle, or event approval:

```
LEVEL 1: BUSINESS / LEGAL KYC
    --> Trade License, PAN, GSTIN, Owner Identity Proof (ClamAV scanned)
    --> Admin verifies legal entity (Approved -> Business can access provider features)

LEVEL 2: ASSET / LISTING VERIFICATION
    --> Vehicle Rentals: Individual RC Book, Commercial Insurance, Fitness, PUC
    --> Cabs: Taxi Permit, Commercial Insurance, Driver License, Police Verification
    --> Buses: State Transport Permit, Roadworthiness Certificate, Seating Certificate
    --> Local Guides: Tourism Department License, Police Background Check, ID
    --> Events: Venue Authorization, Fire Safety NOC, Police NOC, Sound/Excise Permits

LEVEL 3: PUBLIC DISCOVERY
    --> Listing is published only when BOTH Level 1 and Level 2 are in APPROVED status.
```

### 6.2 Admin Console Sections (`/admin/*`)
1. **Partners & KYC (`/admin/partners`)**: Filter by service type (`RENTAL`, `CAB`, `BUS`, `GUIDE`, `EVENT_VENUE`) and island.
2. **Vehicle Moderation (`/admin/fleet`)**: Review rentals, cabs, and buses with private document inspection.
3. **Guide Governance (`/admin/guides`)**: Review guide certifications and distinct background check records.
4. **Event Governance (`/admin/events`)**: Review event safety classifications, venue permissions, and compliance NOCs.

---

## 7. Event Publishing, Verification and Registration Workflows

### 7.1 Strict 15-Day Prior Publishing Window Rule
> [!IMPORTANT]
> **Core Publishing Rule**: Organizers may submit an event **only within the 15 calendar days immediately preceding the scheduled event date**.
>
> - **Formula**: $0 \le (\text{Event Start Date} - \text{Submission Date}) \le 15\text{ days}$.
> - **Example**: An event scheduled for **December 20** can be submitted anytime between **December 5 and December 20**. It **cannot** be submitted on December 4 or earlier.
> - **Backend Enforcement**: The API strictly enforces this rule on event creation, modification, and rescheduling. Frontend form validation provides immediate UI feedback, but the backend is authoritative.

```
       [Current Date] ------------------------> [Event Date: Day T]
                              |                       |
       <--- Blocked Submissions ---> | <--- Allowed Window (15 Days) ---> |
       (T - 16 days or earlier)      (T - 15 days to Day T)
```

### 7.2 Dynamic Event Creation — Zero Hardcoded Events
- Events exist **only** as database records created by verified venue/business owners.
- Zero mock or placeholder events in production.
- If no events are approved, the public UI displays a clean empty state.

### 7.3 Venue Authorization & Risk-Based Safety Verification

#### 1. Venue Verification
- Location matching: Address and GPS coordinates must match verified `BusinessLocation` records.
- External venues: Mandatory written consent/lease agreement from the property owner.

#### 2. Configurable Risk Classifications

| Risk Tier | Criteria | Typical Document Checklist | Review Protocol |
|---|---|---|---|
| **LOW RISK** | Small indoor events, acoustic music, workshops, capacity $< 50$, no alcohol. | Venue authorization, basic safety declaration. | Standard operational review. |
| **MEDIUM RISK** | Pub DJ nights, live bands, food festivals, capacity $50 - 200$, alcohol served. | Venue permission, Excise license (if alcohol), Police information letter. | Two-step operational review. |
| **HIGH RISK** | Outdoor concerts, beach gatherings, temporary stages, pyrotechnics, drones, capacity $> 200$. | Police NOC, Fire Safety NOC, Municipal/Panchayat NOC, Electrical Safety, CRZ clearance, Crowd & Evacuation Plan. | Mandatory Senior Admin review + physical venue check if required. |

### 7.4 Event Status Lifecycle

```
[DRAFT] --> [SUBMITTED] (Within 15-day window) 
               --> [UNDER_REVIEW] (Admin safety & venue inspection)
                     /           \
     (Admin Approves)             (Admin Rejects or Requests Info)
           /                               \
          v                                 v
    [APPROVED] --> [PUBLISHED]        [REJECTED] / [NEEDS_INFORMATION]
          |
    (If violations occur) --> [SUSPENDED] / [CANCELLED]
          |
    (All capacity booked) --> [SOLD_OUT]
          |
    (Event concludes)     --> [COMPLETED]
```

### 7.5 Real-Time Capacity & Concurrency Protection
- Each event specifies `maxCapacity`.
- When tickets are selected, an atomic reservation check executes in a database transaction (`totalBooked + requestedCount <= maxCapacity`).
- Free RSVPs and paid tickets both deduct from available capacity.
- Tickets generate a unique reference (`tkt_*`) and a cryptographically signed QR verification token for event staff door scanning.

---

## 8. Recommended Entity Relationships and Database Changes

### 8.1 New & Extended Database Schema

```mermaid
erDiagram
    businesses ||--o{ business_services : "provides"
    businesses ||--o{ cabs : "operates"
    businesses ||--o{ bus_routes : "manages"
    businesses ||--o{ guide_profiles : "employs"
    businesses ||--o{ events : "organizes"
    businesses ||--o{ partner_ledger_entries : "Phase 14 earnings"
    
    cabs ||--o{ cab_bookings : "fulfills"
    bus_routes ||--o{ bus_schedules : "schedules"
    bus_schedules ||--o{ bus_bookings : "reserves seats"
    guide_profiles ||--o{ guide_destinations : "covers"
    guide_profiles ||--o{ guide_packages : "offers"
    guide_profiles ||--o{ guide_bookings : "guides"
    events ||--o{ event_tickets : "issues"
```

### 8.2 Database Table Specifications

#### 1. `business_services` (Junction table for multi-service providers)
- `business_id` (BIGINT, FK to `businesses.id`)
- `service_type` (VARCHAR(30): `RENTAL`, `CAB`, `BUS`, `GUIDE`, `EVENT_VENUE`)
- `status` (`ACTIVE`, `PENDING_REVIEW`, `SUSPENDED`)

#### 2. Pre-booked Cabs Module
- **`cabs`**: `id`, `public_id`, `business_id`, `island_id`, `vehicle_category_id`, `make`, `model`, `model_year`, `registration_number`, `seating_capacity`, `luggage_capacity`, `ac_enabled`, `status` (`DRAFT`, `PENDING_REVIEW`, `ACTIVE`, `SUSPENDED`).
- **`cab_fare_rules`**: `id`, `business_id`, `island_id`, `origin_location_id`, `destination_location_id`, `trip_type` (`ONE_WAY`, `ROUND_TRIP`, `HOURLY`), `base_price`, `included_hours`, `included_km`, `extra_km_rate`.
- **`cab_bookings`**: `id`, `public_id`, `booking_reference`, `user_id`, `business_id`, `cab_id`, `trip_type`, `pickup_location_id`, `drop_location_id`, `pickup_datetime`, `return_datetime`, `fare_amount`, `gst_amount`, `total_amount`, `status` (`CONFIRMED`, `ASSIGNED`, `COMPLETED`, `CANCELLED`).

#### 3. Bus Services Module
- **`bus_routes`**: `id`, `public_id`, `business_id`, `island_id`, `name`, `code`, `origin_location_id`, `destination_location_id`, `distance_km`, `estimated_minutes`, `is_active`.
- **`bus_route_stops`**: `id`, `route_id`, `location_id`, `stop_sequence`, `arrival_offset_minutes`, `fare_from_origin`.
- **`bus_schedules`**: `id`, `public_id`, `route_id`, `bus_registration_number`, `departure_time`, `arrival_time`, `operating_days`, `total_seats`, `status`.
- **`bus_bookings`**: `id`, `public_id`, `schedule_id`, `user_id`, `travel_date`, `boarding_stop_id`, `dropping_stop_id`, `seat_numbers_json`, `passenger_count`, `total_amount`, `status`.

#### 4. Local Guide Module
- **`guide_profiles`**: `id`, `public_id`, `business_id`, `user_id`, `island_id`, `languages_json`, `years_experience`, `bio`, `license_number`, `verification_status`, `background_check_status` (`CLEARED`, `PENDING`, `REJECTED`).
- **`guide_destinations`**: `id`, `guide_id`, `island_id`, `destination_name`, `description`, `duration_hours`, `photos_json`.
- **`guide_packages`**: `id`, `guide_id`, `package_type` (`HOURLY`, `HALF_DAY`, `FULL_DAY`), `price`, `max_group_size`.
- **`guide_bookings`**: `id`, `public_id`, `guide_id`, `user_id`, `booking_date`, `package_id`, `meeting_location`, `total_amount`, `status`.

#### 5. Island Events Module
- **`events`**: `id`, `public_id`, `business_id`, `venue_location_id`, `island_id`, `title`, `category_code`, `description`, `event_date`, `start_time`, `end_time`, `max_capacity`, `booked_attendees`, `is_free`, `ticket_price`, `age_restriction`, `dress_code`, `alcohol_served`, `risk_level` (`LOW`, `MEDIUM`, `HIGH`), `status` (`DRAFT`, `SUBMITTED`, `UNDER_REVIEW`, `APPROVED`, `PUBLISHED`, `REJECTED`, `SUSPENDED`, `SOLD_OUT`, `COMPLETED`), `submitted_at`, `approved_at`, `rejection_reason`.
- **`event_documents`**: `id`, `event_id`, `document_type` (`VENUE_PROOF`, `FIRE_NOC`, `POLICE_NOC`, `EXCISE_LICENSE`), `storage_key`, `scan_status`, `verification_status`.
- **`event_tickets`**: `id`, `public_id`, `ticket_reference`, `event_id`, `user_id`, `attendee_name`, `attendee_phone`, `attendee_email`, `ticket_count`, `total_paid`, `qr_verification_token`, `is_checked_in`, `checked_in_at`, `status`.

---

## 9. API Requirements & Reuse of Existing Endpoints

### 9.1 Existing APIs Reused As-Is
- **Authentication**: `POST /api/v1/auth/login`, `POST /api/v1/auth/google`, `POST /api/v1/auth/admin/login`.
- **Geography**: `GET /api/v1/locations/islands`, `GET /api/v1/locations/hubs`.
- **Phase 14 Settlements & Financials**:
  - `GET /api/v1/partners/payouts/summary`, `/ledger`, `/requests`, `/bank-accounts`.
  - `POST /api/v1/partners/payouts/requests`, `/bank-accounts`.
  - `GET /api/v1/admin/payouts`, `POST /api/v1/admin/payouts/{id}/approve`, `/process`, `/complete`.
- **Secure Media & Documents**:
  - `POST /api/v1/partners/documents` (antivirus quarantine and ClamAV scanning).
  - Private document downloads with tenant isolation guards.

### 9.2 New Service APIs Required

```
PUBLIC DISCOVERY APIS:
GET /api/v1/homepage/summary            -> Complete aggregated homepage data
GET /api/v1/cabs/fares/estimate         -> Fare calculation for origin, destination, trip type
GET /api/v1/cabs/available              -> Available cab types on island for date/time
GET /api/v1/buses/routes                -> Bus routes on island with stops
GET /api/v1/buses/schedules             -> Bus departure schedules & live seat availability
GET /api/v1/guides                      -> Filtered local guides directory
GET /api/v1/guides/{id}                 -> Detailed guide profile, destinations, packages
GET /api/v1/events                      -> Filtered upcoming events (published only)
GET /api/v1/events/{id}                 -> Complete event dossier, ticket availability

PARTNER PROVIDER APIS:
PUT /api/v1/partners/services           -> Enable service capabilities (CAB, BUS, GUIDE, EVENT)
CRUD /api/v1/partners/cabs              -> Cab fleet and fare rule management
CRUD /api/v1/partners/buses             -> Bus schedules and seat configurations
CRUD /api/v1/partners/guide-profile     -> Guide bio, languages, destinations, packages
POST /api/v1/partners/events            -> Submit event (enforces 15-day publishing rule)
GET /api/v1/partners/events/{id}/attendees -> Ticket sales and manifest with door scanner check-in

ADMIN GOVERNANCE APIS:
GET /api/v1/admin/events                -> Event review queue (filter by risk level, island)
POST /api/v1/admin/events/{id}/approve  -> Approves event for publication
POST /api/v1/admin/events/{id}/reject   -> Rejects event with mandatory reason
POST /api/v1/admin/events/{id}/suspend  -> Immediately unpublishes event
POST /api/v1/admin/guides/{id}/verify   -> Background verification and license review
```

---

## 10. Security, Tenant Isolation & Data Integrity

1. **Strict Authoritative Backend Enforcement**:
   - The backend validates all pricing, available capacity, seat locks, event publishing windows, and status transitions. The frontend is never trusted for capacity or scheduling rules.
2. **Tenant Isolation**:
   - `TenantSecurityService.java` enforces that a partner can view or modify only listings, trips, schedules, and event tickets belonging to their authenticated `business_id`.
3. **Document Security & Zero Customer Leakage**:
   - All compliance documents (Police NOCs, Fire Safety certificates, Excise licenses, Driver licenses, RC books) are stored with `MediaVisibility.PRIVATE`.
   - Customers never receive raw storage keys or document download URLs.
4. **Door Check-In Security**:
   - Event tickets and bus tickets contain cryptographically signed tokens (`HMAC-SHA256`) preventing forgery during physical gate check-in.

---

## 11. Migration & Backward Compatibility

- **Preservation of Phase 1–14 Codebase**:
  - Existing self-drive rental bookings, holds, pricing configs, vehicle categories, and Phase 14 financial tables (`partner_ledger_entries`, `payout_requests`, `partner_bank_accounts`) are **100% preserved**.
- **Additive Migrations**:
  - Future schema changes must use forward-only Flyway migrations (`V20`, `V21`, etc.). Existing migration scripts (`V1` through `V19`) are never modified.
- **Provider Multi-Service Migration**:
  - Existing partner businesses automatically receive `RENTAL` in `business_services` during migration, ensuring existing vehicle fleet operations continue uninterrupted.

---

## 12. Existing Features to Reuse Without Modification

1. **Authentication & Identity**: [AuthService.java](file:///d:/Rental%20app%20_%20Andaman%20nicobar/backend/src/main/java/com/islandride/identityaccess/service/AuthService.java), [SecurityConfig.java](file:///d:/Rental%20app%20_%20Andaman%20nicobar/backend/src/main/java/com/islandride/core/config/SecurityConfig.java), JWT token providers.
2. **Secure Media & Antivirus Scanning**: [LocalMediaStorageService.java](file:///d:/Rental%20app%20_%20Andaman%20nicobar/backend/src/main/java/com/islandride/core/storage/LocalMediaStorageService.java), [AntivirusScanningService.java](file:///d:/Rental%20app%20_%20Andaman%20nicobar/backend/src/main/java/com/islandride/core/storage/AntivirusScanningService.java), ClamAV integration.
3. **Settlements & Payouts Engine**: [PartnerLedgerService.java](file:///d:/Rental%20app%20_%20Andaman%20nicobar/backend/src/main/java/com/islandride/commission/service/PartnerLedgerService.java), [PartnerPayoutService.java](file:///d:/Rental%20app%20_%20Andaman%20nicobar/backend/src/main/java/com/islandride/commission/service/PartnerPayoutService.java), [AdminPayoutManagementService.java](file:///d:/Rental%20app%20_%20Andaman%20nicobar/backend/src/main/java/com/islandride/commission/service/AdminPayoutManagementService.java).
4. **In-App Notification Dispatch**: [NotificationDispatchService.java](file:///d:/Rental%20app%20_%20Andaman%20nicobar/backend/src/main/java/com/islandride/notifications/service/NotificationDispatchService.java).
5. **Vehicle Moderation Engine**: [AdminVehicleModerationService.java](file:///d:/Rental%20app%20_%20Andaman%20nicobar/backend/src/main/java/com/islandride/inventory/service/AdminVehicleModerationService.java).

---

## 13. Missing Features and Required Modifications

1. **Homepage Experience**: [home.component.ts](file:///d:/Rental%20app%20_%20Andaman%20nicobar/frontend/src/app/features/home/home.component.ts) must be transformed from vehicle rental quick-search to a multi-service portal with five distinct service discovery cards.
2. **Shop-First Vehicle Rentals**: Transition from `/search` cross-fleet listing to island shop directory and shop storefront profiles.
3. **Pre-Booked Cabs Domain**: Complete backend entities, fare calculation service, cab booking engine, and partner cab management UI.
4. **Bus Services Domain**: Complete route management, stops, schedule engine, seat layout visualization, and seat reservation engine.
5. **Local Guides Domain**: Guide profiles, managed destinations, tour packages, background verification workflow, and booking system.
6. **Island Events Domain**: Event entity, strict 15-day prior publishing window validation, risk classification engine, venue authorization checks, free/paid ticketing with real-time capacity locks, and door scanner check-in.
7. **Unified Partner Dashboard Expansion**: Navigation updates in [partner-layout.component.ts](file:///d:/Rental%20app%20_%20Andaman%20nicobar/frontend/src/app/layouts/partner-layout/partner-layout.component.ts) to dynamically reveal sections based on enabled service capabilities.
8. **Admin Governance Hub**: Expansion in [admin-layout.component.ts](file:///d:/Rental%20app%20_%20Andaman%20nicobar/frontend/src/app/layouts/admin-layout/admin-layout.component.ts) to manage cab fleets, bus routes, guide background checks, and event safety reviews.

---

## 14. Consolidated Implementation Order

To maintain stability and avoid fragmented subphases, the expansion is organized into **five logical, sequential phases**:

```
+---------------------------------------------------------------------------------------------------+
| PHASE 15: Core Multi-Service Architecture, Homepage & Vehicle Rental Shop-First Realignment        |
| - Flyway migration for multi-service business capabilities and shop attributes                    |
| - Redesign public Homepage (Hero, 5 Service Cards, Islands, Empty States)                         |
| - Shop-First Rental Customer Journey (/shops, /shops/:id, shop categories, fleet)                 |
| - Multi-Service Provider Registration Entry (/become-a-partner)                                   |
+---------------------------------------------------------------------------------------------------+
                                                  |
                                                  v
+---------------------------------------------------------------------------------------------------+
| PHASE 16: Pre-Booked Cab Services & Bus Transport Marketplace                                     |
| - Cabs: Fleet, fixed route fares, hourly packages, trip types, booking engine                     |
| - Buses: Routes, stops, schedules, seat layout model, atomic seat reservation engine             |
| - Partner Dashboard: Cab & Bus management sections                                                |
| - Tourist Customer Journeys: /cabs and /buses checkout and e-tickets                              |
+---------------------------------------------------------------------------------------------------+
                                                  |
                                                  v
+---------------------------------------------------------------------------------------------------+
| PHASE 17: Local Guide Marketplace & Destination Discovery                                         |
| - Guide profiles, languages, tourism experience, and managed destinations                         |
| - Pricing packages (Hourly, Half-Day, Full-Day) & booking engine                                   |
| - Admin Guide Governance: License verification & distinct background check review                 |
| - Tourist Customer Journey: /guides directory, profile dossier, and booking checkout              |
+---------------------------------------------------------------------------------------------------+
                                                  |
                                                  v
+---------------------------------------------------------------------------------------------------+
| PHASE 18: Island Events Marketplace & Safety Governance                                           |
| - Events data model, categories, venue verification, and risk classifications (Low/Med/High)      |
| - Backend enforcement of strict 15-day prior publishing window                                    |
| - Partner Dashboard: Events section (create event, upload permissions, attendee lists)            |
| - Admin Event Governance: Safety review, compliance NOC inspection, approval queue                |
| - Tourist Journey: /events discovery, free RSVP / paid ticketing with atomic capacity locks       |
| - QR ticket generation and door check-in validation                                               |
+---------------------------------------------------------------------------------------------------+
                                                  |
                                                  v
+---------------------------------------------------------------------------------------------------+
| PHASE 19: End-to-End Integration, Security, Performance & Full Regression Verification            |
| - Full backend regression testing across all 305+ existing tests + new service test suites        |
| - Frontend CI tests and production build verification                                             |
| - Cross-browser, responsive tablet/mobile, and performance load verification                      |
+---------------------------------------------------------------------------------------------------+
```

---

## 15. Testing and Acceptance Criteria

1. **Homepage**: All 5 services are discoverable; no hardcoded listings exist; empty states render gracefully.
2. **Shop-First Rentals**: Shops remain permanently visible on their island; fleet filtering operates inside the shop profile.
3. **Cabs**: Fixed-route and hourly pricing models calculate correctly; trips reserve vehicles and issue driver alerts.
4. **Buses**: Interactive seat layouts prevent concurrent double-booking of the same seat; manifest records all passenger details.
5. **Local Guides**: Only approved guides with verified licenses appear publicly; tour packages book against guide working hours.
6. **Events**:
   - Backend strictly rejects event submissions $> 15$ days before event date ($T-16$ fails with HTTP 400).
   - Backend accepts submissions within the 15-day window ($T-15$ to $T$ succeeds).
   - High-risk events require enhanced manual admin review before public publication.
   - Event tickets enforce capacity limits and generate signed QR tokens.
7. **Financial Integrity**: All 5 services book earnings into Phase 14 `partner_ledger_entries` under the provider's `Business` entity and support single-click withdrawal requests.
8. **Regression**: 100% of existing Phase 1–14 test suites pass with zero regressions.

---

## 16. Architectural Risks and Unresolved Decisions

1. **Bus Seat Concurrency Under Peak Demand**:
   - *Risk*: Simultaneous checkout of the same bus seat on popular routes (e.g. Port Blair to Diglipur ATR express).
   - *Mitigation*: Implement an atomic 10-minute seat lock in Redis/database similar to the existing `InventoryHoldService` for rental vehicles.
2. **Guide Availability Overlaps**:
   - *Risk*: Booking a guide who is already reserved for a private full-day tour.
   - *Mitigation*: Introduce guide calendar blocks (`guide_unavailability`) that automatically lock dates upon confirmed bookings.
3. **Event Rescheduling Outside the 15-Day Window**:
   - *Decision*: If an organizer reschedules an approved event to a date further than 15 days in advance, the event must automatically unpublish and return to `UNDER_REVIEW` until the new 15-day window opens.
4. **Legal Compliance & Event Permissions in A&N Islands**:
   - *Finding*: Under Andaman & Nicobar Police Act and coastal CRZ regulations, outdoor beach gatherings and amplified sound require local Sub-Divisional Magistrate (SDM) and Police permissions. IslandRide's internal review must clearly state to organizers that platform approval does not replace official statutory government clearances.

