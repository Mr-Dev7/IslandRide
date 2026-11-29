# IslandRide — Realistic Demo Data & Account Validation Guide

This companion guide details the realistic domain records seeded by Flyway migration `V24` and the end-to-end verification steps across all 10 platform personas.

---

## 1. Core Architecture Principles

1. **Unified Identity with Portal Segregation**:
   - Both Tourists and Partners access `www.islandride.in` (port 4200/80).
   - Administrative roles (Super Admin, Operations Subadmin, Support Agent) are strictly isolated to `admin.islandride.in` (`/admin`).
   - Unified User accounts can hold both `ROLE_TOURIST` and `ROLE_PARTNER_OWNER` without collision.
2. **Transparent Realistic Evaluation Data**:
   - All evaluation reviews include the label `[VERIFIED DEMO REVIEW - FICTIONAL SAMPLE FOR SYSTEM EVALUATION]`.
   - All synthetic evaluation documents stream dynamically with watermarking `DEMO DOCUMENT – NOT VALID FOR OFFICIAL USE`.
   - Pricing models and turnaround buffers prevent booking conflicts and respect commercial transport guidelines in the Andaman & Nicobar Union Territory.

---

## 2. Seeded Partner Directory & Fleets

### A. Ocean Breeze Rentals (`rental.partner@islandride.in`)
- **Location**: Swaraj Dweep (Havelock) — Location ID: 3 (Havelock Jetty) & 6 (Radhanagar Road)
- **Fleet Size**: 5 Vehicles across 4 Seating/Category tiers
- **Fleet Manifest**:
  - `AN-01-E-2041`: Honda Activa 6G 110cc Scooter (2-Wheeler), ₹550/day
  - `AN-01-E-3502`: Royal Enfield Classic 350cc (2-Wheeler Cruiser), ₹1,200/day
  - `AN-01-H-4410`: Mahindra Thar 4x4 Hardtop Convertible (4-Seater Jeep), ₹4,500/day
  - `AN-01-J-7801`: Toyota Innova Crysta 2.4 VX (7-Seater MPV), ₹4,200/day
  - `AN-01-G-1205`: Force Urbania Luxury Van (12-Seater Group Transport), ₹6,800/day

### B. Andaman Island Cabs (`cab.partner@islandride.in`)
- **Location**: Port Blair (South Andaman) — Location ID: 1 (Airport Hub) & 2 (Phoenix Bay Jetty)
- **Cab Fleet**:
  - `AN-01-T-5501`: Swift Dzire AC Chauffeur Cab (Sedan, 4-Seater), ₹3,200/day, ₹450/hr
  - `AN-01-T-7702`: Toyota Innova Crysta Chauffeur Driven (SUV, 7-Seater), ₹5,200/day, ₹700/hr
  - `AN-01-T-9903`: Force Tempo Traveller 12-Seater AC Coach (Group Coach), ₹7,500/day, ₹1,000/hr
- **Drivers**:
  - Amit Kumar (`AN-DL-2018001099`, Badge: `PB-TAXI-042`)
  - Deepak Mondal (`AN-DL-2020042881`, Badge: `PB-TAXI-088`)

### C. Emerald Trails Guiding Co. (`guide.partner@islandride.in`)
- **Location**: Havelock Island (Radhanagar Hub)
- **Expertise**: Coral reef snorkeling, marine biology, and tropical rainforest heritage walks
- **Compliance Status**: Verified Directorate of Tourism badge (`AN-TG-2024-88`)

### D. Swaraj Beach Events & Banquets (`event.partner@islandride.in`)
- **Location**: Havelock Island (Vijayanagar Beach 5)
- **Facilities**: Beachfront banquet lawn, amphitheater, sunset wedding setups (capacity 350 guests)
- **Compliance Status**: Fire safety clearance and coastal zone event permissions verified

### E. Bay Island Transports & Rentals (`multiservice.partner@islandride.in`)
- **Location**: Port Blair (Aberdeen Bazaar Hub)
- **Capabilities**: Approved multi-service operator managing both self-drive rentals and private cabs

### F. Neil Eco Rentals (`pending.partner@islandride.in`)
- **Location**: Shaheed Dweep (Neil Island)
- **Application**: `APP-NEIL-2026-001` (Status: `UNDER_REVIEW`)
- **Document Audit**:
  - PAN Card: `APPROVED`
  - Panchayat Trade License: `REPLACEMENT_REQUESTED` (expired scan feedback provided)
  - Shopfront Photo: `PENDING`

---

## 3. Step-by-Step Login Credentials Matrix

| # | Role / Persona | Email | Password | Allowed Portal |
| :--- | :--- | :--- | :--- | :--- |
| 1 | Super Administrator | `superadmin@islandride.in` | `IslandRide@2026` | `/admin` |
| 2 | Verification Subadmin | `verification.admin@islandride.in` | `IslandRide@2026` | `/admin` |
| 3 | Support Agent Subadmin | `support.agent@islandride.in` | `IslandRide@2026` | `/admin` |
| 4 | Approved Rental Partner | `rental.partner@islandride.in` | `IslandRide@2026` | `/partner` |
| 5 | Approved Cab Partner | `cab.partner@islandride.in` | `IslandRide@2026` | `/partner` |
| 6 | Approved Guide Partner | `guide.partner@islandride.in` | `IslandRide@2026` | `/partner` |
| 7 | Approved Event Partner | `event.partner@islandride.in` | `IslandRide@2026` | `/partner` |
| 8 | Multi-Service Partner | `multiservice.partner@islandride.in` | `IslandRide@2026` | `/partner` |
| 9 | Pending Partner | `pending.partner@islandride.in` | `IslandRide@2026` | `/partner` |
| 10 | Tourist / Customer | `tourist@islandride.in` | `IslandRide@2026` | `/` (Public) |

