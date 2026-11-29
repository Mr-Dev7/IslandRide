# IslandRide Partner Operations & Fleet Workflows Guide

This guide is designed for fleet operators, partners, and station managers managing tourism rental operations on IslandRide across Andaman and Nicobar Islands (Port Blair, Havelock, Neil Island).

---

## 1. Getting Started: Partner Onboarding & Business KYC

To begin accepting bookings on IslandRide, your business must complete vendor verification:

1. **Sign In to Partner Portal**: Navigate to `/partner` using your partner credentials.
2. **Access Business Profile & KYC**: Click **Business Profile & KYC** in the sidebar navigation or from the dashboard header banner.
3. **Verify Registered Details**: Review your Trade Name, Legal Entity Name, GSTIN, PAN, and Commission Rate.
4. **Upload Required Documents**:
   - **PAN Card**: Permanent Account Number of proprietor or company.
   - **Andaman Trade License**: Municipal Council (PBMC) or Panchayat trade permit.
   - **GST Registration Certificate**: Required for registered entities.
   - **Authorized Signatory ID Proof**: Aadhaar or Passport of business owner/manager.
   - **Bank Account Proof**: Cancelled cheque or passbook first page for payout settlements.
5. **Submit for Admin Review**:
   - Click **Submit Application for Review**.
   - Your account status will transition to `UNDER_REVIEW`.
   - IslandRide administration verifies document authenticity within 24 business hours.
6. **Handling Feedback / Resubmission**:
   - If any document is rejected, the status changes to `REJECTED` with specific admin feedback displayed in the rejection banner.
   - Delete the rejected file, upload a corrected, high-resolution copy, and click **Submit Application for Review** again.

---

## 2. Partner Operations Console (Dashboard)

The partner console provides real-time visibility into your business operations:
- **Actionable Alerts Banner**: Real-time notifications for incoming bookings requiring manual confirmation, pending duration extension requests, and vehicle documents expiring within 30 days.
- **Fleet Inventory Health**: Total vehicles, active live units, vehicles under review, paused units, maintenance holds, and expiring permits.
- **Rentals & Handovers**: Pending approval requests, upcoming confirmed pickups, active rentals currently on road, completed trips, and duration extension requests.
- **Availability & Walk-ins**: Count of vehicles blocked for offline hotel walk-ins and active maintenance holds.
- **Financial Performance**: Gross rental volume, IslandRide platform commission, net earnings realized, scheduled pending bank payouts, and cash receivables due at pickup counters.

---

## 3. Fleet Availability & Offline Walk-in Rentals

IslandRide supports multi-channel operations where partners receive direct walk-in guests at island hotels or ferry counters:

1. **Viewing Fleet Schedule**:
   - Go to **Calendar & Hubs** (`/partner/calendar`).
   - The **Fleet Schedule Overview** visually displays all vehicles with active online bookings, offline rentals, and maintenance holds over the next 14 days.
2. **Blocking a Vehicle for Offline Walk-in**:
   - Click **+ Block Offline Walk-in Rental**.
   - Select the vehicle from your active fleet.
   - Enter **Customer Name**, **Phone Number**, and **Offline Reference / Hotel Room Number** (e.g. `WLK-102 / Room 204`).
   - Specify Start and End Date/Time.
   - Click **Confirm Offline Block**.
   - The vehicle is immediately blocked from the online tourist marketplace to eliminate double bookings.
3. **Releasing an Offline Block**:
   - In the **Upcoming Availability & Offline Blocks** table, find the block and click **Unblock**. The unit returns to active marketplace inventory.

---

## 4. Booking Request Confirmation Mode

If your business operates in **Manual Approval Mode**:
1. When a tourist requests a vehicle, a notification is dispatched to your portal and an alert appears on your dashboard.
2. Go to **Bookings & Handovers** (`/partner/bookings`).
3. Click on the reservation in `AWAITING_PARTNER_APPROVAL` status.
4. Review tourist details, requested rental dates, and pickup hub.
5. Click **Approve Request** (reserves vehicle and prompts customer payment) or **Reject Request** (with reason).

---

## 5. Rental Handover & Return Inspection Lifecycle

### A. Vehicle Handover (Pickup)
1. When the tourist arrives at the designated hub (e.g., Port Blair Airport or Havelock Jetty), open the booking details.
2. Click **Record Pickup Handover**.
3. Verify the tourist's Driving License against the uploaded DL number.
4. Record current **Odometer Reading** (km) and **Fuel Percentage** (%).
5. Collect any remaining **Pickup Balance Due** (UPI QR / Cash) and record the transaction.
6. Collect the **Security Deposit** (Cash / Pre-auth) or mark waived if agreed.
7. Click **Confirm Handover**. The booking transitions to `ACTIVE`.

### B. Vehicle Return Inspection & Deposit Settlement
1. When the tourist returns the vehicle, click **Complete Vehicle Return Inspection**.
2. Record return **Odometer Reading** and **Fuel Level**.
3. Inspect for damages against the pickup condition checklist:
   - If undamaged: Check **Release Deposit Immediately** to settle full deposit refund.
   - If damage or excess fuel deficit is reported: Enter the **Damage Claim Amount** and notes.
4. Click **Complete Return**. The reservation transitions to `COMPLETED`.

---

## 6. Managing Tourist Extension Requests

Tourists exploring Andaman often wish to extend their rental duration (e.g., staying an extra day in Havelock for diving or sunset at Radhanagar):

1. The tourist submits an extension request from their booking console.
2. A notification appears in your partner inbox and under **Extension Requests** (`/partner/extensions`).
3. Review the request:
   - **Current Return Time** vs **Requested Extended Time**.
   - **Additional Hours** and **Server-calculated Additional Rental Price**.
   - **Tourist Notes / Reason**.
4. Check vehicle availability:
   - If the vehicle is free: Click **Approve Extension**. The platform automatically extends the reservation, updates total pricing, audits the change, and notifies the tourist.
   - If conflicting reservations or scheduled maintenance prevent the extension: Click **Reject Request**, enter the explanation, and submit.

---

## 7. Operating Island Hubs Configuration

Partners can configure which Andaman pickup and return hubs their business services:
1. Navigate to **Calendar & Hubs** (`/partner/calendar`).
2. Under **Partner Operating Hubs**, check the locations you support across Port Blair, Havelock Island, and Neil Island.
3. Designate your **Primary Hub**.
4. Configure separate **Pickup Available** and **Return Available** flags for flexible multi-hub operations.
5. Click **Save Hub Configuration**.

