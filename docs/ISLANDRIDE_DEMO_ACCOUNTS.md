# IslandRide — Comprehensive Demo Accounts & Testing Guide

This document defines the 10 standard evaluation accounts configured for the IslandRide Andaman & Nicobar Tourism Marketplace. All demo credentials have been securely provisioned in the database with BCrypt encryption.

---

## 1. Quick Reference Credentials Table

**Universal Password for all Demo Accounts**: `IslandRide@2026`

| Persona / Role | Email | Password | Primary Portal | Role Key | Status & Notes |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **1. Super Administrator** | `superadmin@islandride.in` | `IslandRide@2026` | Admin Console (`/admin`) | `ROLE_SUPER_ADMIN` | Unrestricted platform authority; form builder, settlements, subadmins |
| **2. Verification Subadmin** | `verification.admin@islandride.in` | `IslandRide@2026` | Admin Console (`/admin`) | `ROLE_OPERATIONS_ADMIN` | Partner KYC & document approval; vehicle and driver compliance audits |
| **3. Support Agent Subadmin** | `support.agent@islandride.in` | `IslandRide@2026` | Admin Console (`/admin`) | `ROLE_SUPPORT_AGENT` | Read-only inspection; customer tickets and booking dispute escalation |
| **4. Approved Rental Partner** | `rental.partner@islandride.in` | `IslandRide@2026` | Partner Portal (`/partner`) | `ROLE_PARTNER_OWNER` | **Ocean Breeze Rentals** (Havelock); 5 active vehicles (Scooter to 12-Seater) |
| **5. Approved Cab Partner** | `cab.partner@islandride.in` | `IslandRide@2026` | Partner Portal (`/partner`) | `ROLE_PARTNER_OWNER` | **Andaman Island Cabs** (Port Blair); Sedan, SUV, Tempo Traveller, verified chauffeurs |
| **6. Approved Guide Partner** | `guide.partner@islandride.in` | `IslandRide@2026` | Partner Portal (`/partner`) | `ROLE_PARTNER_OWNER` | **Emerald Trails Guiding Co.** (Havelock); Marine biology & heritage guides |
| **7. Approved Event Partner** | `event.partner@islandride.in` | `IslandRide@2026` | Partner Portal (`/partner`) | `ROLE_PARTNER_OWNER` | **Swaraj Beach Events & Banquets** (Havelock); Beachfront banquet & retreats |
| **8. Multi-Service Partner** | `multiservice.partner@islandride.in` | `IslandRide@2026` | Partner Portal (`/partner`) | `ROLE_PARTNER_OWNER` | **Bay Island Transports & Rentals** (Port Blair); Approved for both Rentals & Cabs |
| **9. Pending Partner** | `pending.partner@islandride.in` | `IslandRide@2026` | Partner Portal (`/partner`) | `ROLE_PARTNER_OWNER` | **Neil Eco Rentals** (Neil Island); Application in `UNDER_REVIEW` with multi-state docs |
| **10. Tourist / Customer** | `tourist@islandride.in` | `IslandRide@2026` | Public Portal (`/`) | `ROLE_TOURIST` | **Arjun Mehta**; Verified DL, completed booking `BK-2026-DEMO-01`, published review |

---

## 2. Portal Architecture & Login Instructions

IslandRide operates a strict multi-portal architecture:

### A. Public & Partner Experience (`www.islandride.in` / `localhost:4200` or port 80)
- **Tourist Journey**:
  - Visit `/login` and select **"Continue as Tourist"**.
  - Login with `tourist@islandride.in` or click **"Continue with Google"** (or use the Dev Test Token modal).
  - Access self-service bookings at `/tourist/bookings` and `/rentals/search`.
- **Partner Journey**:
  - Visit `/login` and select **"Continue as Partner"**.
  - Login with any partner account (e.g. `rental.partner@islandride.in`).
  - Automatically redirected to `/partner/dashboard` to manage fleets, bookings, and settlements.
  - Non-registered users selecting "Continue as Partner" are routed to the 4-service onboarding at `/become-a-partner`.

### B. Admin Console (`admin.islandride.in` / `localhost:4200/admin`)
- Accessible strictly by administrative roles:
  - Super Admin: `superadmin@islandride.in`
  - Verification Subadmin: `verification.admin@islandride.in`
  - Support Agent: `support.agent@islandride.in`
- Regular tourist or partner accounts attempting admin login will receive an HTTP 403 Forbidden ("Admin access required").
- Conversely, administrative accounts attempting public tourist login are blocked with a clear message: `"Admin accounts are restricted to the Administrative Portal (admin.islandride.in)"`.

---

## 3. Seeded Demo Entities & Realistic Scenarios

### A. Partner: Ocean Breeze Rentals (Swaraj Dweep / Havelock)
- **Owner**: Rajesh Sharma (`rental.partner@islandride.in`)
- **Hub**: Havelock Jetty Hub (Location ID: 3) & Radhanagar Road Hub (Location ID: 6)
- **Active Fleet**:
  1. **Honda Activa 6G** (`AN-01-E-2041`): Scooter (2-Wheeler), ₹550/day, Instant booking.
  2. **Royal Enfield Classic 350** (`AN-01-E-3502`): Motorcycle (2-Wheeler), ₹1,200/day, Instant booking.
  3. **Mahindra Thar 4x4** (`AN-01-H-4410`): 4-Seater 4x4 Jeep, ₹4,500/day, Instant booking.
  4. **Toyota Innova Crysta** (`AN-01-J-7801`): 7-Seater Premium MPV, ₹4,200/day, Instant booking.
  5. **Force Urbania 12-Seater** (`AN-01-G-1205`): 12-Seater Touring Van, ₹6,800/day.

### B. Partner: Andaman Island Cabs (South Andaman / Port Blair)
- **Owner**: Sunil Verma (`cab.partner@islandride.in`)
- **Hub**: Port Blair Airport Hub (Location ID: 1) & Phoenix Bay Jetty (Location ID: 2)
- **Active Fleet**:
  1. **Swift Dzire AC** (`AN-01-T-5501`): Sedan Cab (4-Seater), ₹3,200/day or ₹450/hr.
  2. **Toyota Innova Crysta** (`AN-01-T-7702`): Premium SUV (7-Seater), ₹5,200/day or ₹700/hr.
  3. **Force Tempo Traveller** (`AN-01-T-9903`): Group Coach (12-Seater), ₹7,500/day or ₹1,000/hr.
- **Assigned Drivers**:
  1. **Amit Kumar** (`AN-DL-2018001099`, Badge: `PB-TAXI-042`, Languages: Hindi, English, Bengali).
  2. **Deepak Mondal** (`AN-DL-2020042881`, Badge: `PB-TAXI-088`, Languages: Hindi, Bengali, Tamil).

### C. Partner: Neil Eco Rentals (Shaheed Dweep / Neil Island) — Multi-State Onboarding Audit
- **Owner**: Tanvi Roy (`pending.partner@islandride.in`)
- **Application Reference**: `APP-NEIL-2026-001` (Status: `UNDER_REVIEW`)
- **Documents for Verification Inspection**:
  1. **Owner PAN Card** (`doc_demo_pan_7001`): `APPROVED` by Priya Nair.
  2. **Panchayat Trade License** (`doc_demo_lic_7002`): `REPLACEMENT_REQUESTED` — *"Uploaded trade permit expired on 31 March 2026. Please provide the renewed 2026-2027 commercial permit."*
  3. **Rental Shopfront Photograph** (`doc_demo_shop_7003`): `PENDING` review.
- **Secure File Viewer**: Opening any document in the Admin Portal streams raw PDF bytes dynamically via `/api/v1/admin/verification/documents/{publicId}/view` with an authentic watermark: `"DEMO DOCUMENT – NOT VALID FOR OFFICIAL USE"`.

### D. Completed Booking & Verified Customer Review
- **Customer**: Arjun Mehta (`tourist@islandride.in`)
- **Booking Reference**: `BK-2026-DEMO-01`
- **Vehicle**: Honda Activa 6G (Ocean Breeze Rentals)
- **Review**:
  - Rating: 5 Stars
  - Text: `[VERIFIED DEMO REVIEW - FICTIONAL SAMPLE FOR SYSTEM EVALUATION] Immaculate scooter in pristine condition! Picked it up directly at Havelock Jetty within 5 minutes of disembarking the ferry. Smooth ride all the way to Radhanagar and Kalapathar beach.`
  - Partner Response: *"Thank you Arjun! Glad you enjoyed your ride across Swaraj Dweep. We look forward to hosting you again on your next island holiday!"*

---

## 4. Step-by-Step Verification Workflows

### Test Scenario 1: Step-by-Step Dedicated Vehicle Rental Search
1. Open `http://localhost:4200/rentals` (or `/rentals/search`).
2. **Step 1 (Island)**: Select **Swaraj Dweep (Havelock)**.
3. **Step 2 (Dates)**: Select Pickup (tomorrow 09:00 AM) and Return (+2 days 09:00 AM).
4. **Step 3 (Duration)**: Observe automatic calculation displaying `48 Hours (2 Billable Days)`.
5. **Step 4 (Category)**: Choose **2-Wheeler (Scooters & Motorcycles)** or **7-Seater (SUVs / MUVs)**.
6. **Step 5 (Fleet Results)**: Confirm live available vehicles from Ocean Breeze Rentals display with instant pricing and verified shop badges.

### Test Scenario 2: Dynamic Partner Registration Form Builder
1. Sign in to `/admin` as `superadmin@islandride.in`.
2. Navigate to **Dynamic Forms** (`/admin/forms`).
3. Select any of the 4 service tabs: **Vehicle Rentals**, **Pre-Booked Cabs**, **Local Guides**, **Island Events**.
4. Test adding custom fields (e.g. `Text`, `Number`, `Dropdown`, `Checkbox`) or document requirements (`Mandatory`, `Requires Expiry Date`).
5. Open the **Live Application Preview** to verify real-time form rendering.

### Test Scenario 3: Partner KYC Document Review
1. Sign in to `/admin` as `verification.admin@islandride.in`.
2. Navigate to **Partner Onboarding Applications** (`/admin/verification`).
3. Locate application `APP-NEIL-2026-001` (Neil Eco Rentals).
4. Click **View Document** on the Trade License to open the secure PDF viewer.
5. Review the document status (`REPLACEMENT_REQUESTED`), verify the reviewer instructions, or approve/reject pending documents.

