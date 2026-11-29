import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { CabService } from '../../core/services/cab.service';
import { AuthService } from '../../core/services/auth.service';
import { BookingStateService } from '../../core/services/booking-state.service';
import { CabCategory, CabQuoteResponse, CabVehicle, CabBooking } from '../../core/models/cab.models';

@Component({
  selector: 'app-cab-catalog',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="cabs-page">
      <!-- Hero Banner -->
      <header class="cabs-hero">
        <div class="hero-content">
          <span class="service-tag">IslandRide Private Transport</span>
          <h1>Pre-Booked Cabs & Group Charter</h1>
          <p>
            Private airport transfers, harbor pickups, sightseeing sedans, SUVs,
            and private charter coaches (Tempo Travellers, Minibuses & Buses) across Andaman.
          </p>
        </div>
      </header>

      <!-- Search & Filter Controls -->
      <section class="search-bar-section">
        <div class="search-bar-card">
          <div class="form-group">
            <label for="islandSelect">Island</label>
            <select id="islandSelect" [(ngModel)]="selectedIslandId" (change)="onFilterChange()">
              <option [ngValue]="1">South Andaman (Port Blair)</option>
              <option [ngValue]="2">Swaraj Dweep (Havelock)</option>
              <option [ngValue]="3">Shaheed Dweep (Neil)</option>
              <option [ngValue]="4">North Andaman (Diglipur)</option>
            </select>
          </div>

          <div class="form-group">
            <label for="passengerCount">Passengers</label>
            <select id="passengerCount" [(ngModel)]="passengerCount" (change)="onFilterChange()">
              <option [ngValue]="1">1 - 2 Passengers (Sedan / Hatchback)</option>
              <option [ngValue]="4">3 - 6 Passengers (SUV / MUV)</option>
              <option [ngValue]="10">7 - 15 Passengers (Tempo Traveller)</option>
              <option [ngValue]="20">16 - 28 Passengers (Minibus)</option>
              <option [ngValue]="35">29+ Passengers (Tourist Coach)</option>
            </select>
          </div>

          <div class="form-group">
            <label for="tripPurpose">Trip Purpose</label>
            <select id="tripPurpose" [(ngModel)]="tripPurpose">
              <option value="AIRPORT_TRANSFER">Airport Transfer (Veer Savarkar Airport)</option>
              <option value="JETTY_TRANSFER">Harbor / Jetty Transfer (Phoenix Bay / Havelock)</option>
              <option value="SIGHTSEEING">Full-Day Island Sightseeing</option>
              <option value="FULL_DAY_DISPOSAL">Chauffeur Disposal</option>
              <option value="WEDDING_OR_EVENT">Group Event / Conference Charter</option>
            </select>
          </div>

          <div class="form-group">
            <label for="durationType">Duration</label>
            <select id="durationType" [(ngModel)]="durationType">
              <option value="POINT_TO_POINT">Point-to-Point Transfer</option>
              <option value="HALF_DAY">Half-Day (4 Hours / 40 Km)</option>
              <option value="FULL_DAY">Full-Day (8 Hours / 100 Km)</option>
              <option value="MULTI_DAY">Multi-Day Touring</option>
            </select>
          </div>

          <button class="btn-calculate" (click)="calculateQuickQuote()">
            Calculate Quote
          </button>
        </div>

        <!-- Category Filters -->
        <div class="category-pills">
          <button
            class="pill-btn"
            [class.active]="selectedCategoryCode === null"
            (click)="selectCategory(null)"
          >
            All Categories
          </button>
          @for (cat of categories(); track cat.code) {
            <button
              class="pill-btn"
              [class.active]="selectedCategoryCode === cat.code"
              (click)="selectCategory(cat.code)"
            >
              {{ cat.name }} ({{ cat.minSeatingCapacity }}-{{ cat.maxSeatingCapacity }} Seats)
            </button>
          }
        </div>
      </section>

      <!-- Instant Authoritative Quote Card (if computed) -->
      @if (quote()) {
        <section class="quote-card-section">
          <div class="quote-card">
            <div class="quote-header">
              <div>
                <span class="quote-badge">Authoritative Quote</span>
                <h3>{{ quote()?.categoryName }} &bull; {{ durationType.replace('_', ' ') }}</h3>
              </div>
              <div class="quote-price">
                <span class="currency">₹</span>
                <span class="amount">{{ quote()?.totalAmount | number:'1.2-2' }}</span>
                <span class="tax-note">incl. 5% GST & Driver Allowance</span>
              </div>
            </div>

            <div class="quote-breakdown-grid">
              <div class="quote-item">
                <span class="label">Base Vehicle Hire:</span>
                <span class="value">₹{{ quote()?.baseHireAmount | number:'1.2-2' }}</span>
              </div>
              <div class="quote-item">
                <span class="label">Included Distance:</span>
                <span class="value">{{ quote()?.includedKm }} km</span>
              </div>
              <div class="quote-item">
                <span class="label">Driver Allowance:</span>
                <span class="value">₹{{ quote()?.driverAllowance | number:'1.2-2' }}</span>
              </div>
              <div class="quote-item">
                <span class="label">Taxes (GST 5%):</span>
                <span class="value">₹{{ quote()?.applicableTaxes | number:'1.2-2' }}</span>
              </div>
            </div>

            <div class="quote-actions">
              <button class="btn-book-now" (click)="openBookingModal(quote()?.categoryCode)">
                Book This {{ quote()?.categoryName }}
              </button>
            </div>
          </div>
        </section>
      }

      <!-- Booking Confirmation Notification (if placed) -->
      @if (lastConfirmedBooking()) {
        <section class="confirmation-banner">
          <div class="confirmation-inner">
            <div class="conf-icon">✅</div>
            <div class="conf-content">
              <h4>Trip Booking Confirmed!</h4>
              <p>Reference: <strong>{{ lastConfirmedBooking()?.bookingReference }}</strong></p>
              <p>
                Service: {{ lastConfirmedBooking()?.categoryName }} &bull;
                Pickup: {{ lastConfirmedBooking()?.pickupLocationName }} &bull;
                Destination: {{ lastConfirmedBooking()?.destinationName }}
              </p>
              <p class="conf-sub">Our local partner will assign a verified chauffeur and vehicle shortly.</p>
            </div>
            <button class="btn-dismiss" (click)="lastConfirmedBooking.set(null)">Done</button>
          </div>
        </section>
      }

      <!-- Fleet Catalog Results -->
      <section class="fleet-section">
        <div class="fleet-header">
          <h2>Available Vehicles & Group Charter</h2>
          <span class="count-badge">{{ vehicles().length }} verified options</span>
        </div>

        @if (isLoading()) {
          <div class="loading-state">
            <div class="spinner"></div>
            <p>Searching verified cabs and group charter transport...</p>
          </div>
        } @else if (vehicles().length === 0) {
          <div class="empty-state">
            <span class="empty-icon">🚖</span>
            <h3>No direct vehicle listings matching exact filters</h3>
            <p>You can still calculate an authoritative quote and book instant on-demand dispatch above!</p>
          </div>
        } @else {
          <div class="vehicles-grid">
            @for (veh of vehicles(); track veh.publicId) {
              <div class="vehicle-card">
                <div class="vehicle-image-wrap">
                  <img
                    [src]="veh.primaryImageUrl || 'https://images.unsplash.com/photo-1549399542-7e3f8b79c341?auto=format&fit=crop&w=600&q=80'"
                    [alt]="veh.title"
                    class="vehicle-img"
                  />
                  <span class="category-tag">{{ veh.categoryName }}</span>
                </div>

                <div class="vehicle-body">
                  <div class="biz-info">
                    <span class="biz-name">Operator: {{ veh.businessTradeName }}</span>
                  </div>
                  <h3 class="veh-title">{{ veh.title }}</h3>

                  <div class="veh-specs">
                    <span class="spec-pill">👥 {{ veh.seatingCapacity }} Seats</span>
                    <span class="spec-pill">🧳 {{ veh.luggageCapacity }} Bags</span>
                    <span class="spec-pill">❄️ {{ veh.acType }}</span>
                    <span class="spec-pill">⛽ {{ veh.fuelType }}</span>
                  </div>

                  <div class="pricing-row">
                    <div class="rates">
                      <span class="daily-rate">₹{{ veh.baseDailyRate | number:'1.0-0' }} <small>/day</small></span>
                      <span class="hourly-rate">₹{{ veh.baseHourlyRate | number:'1.0-0' }} <small>/hr</small></span>
                    </div>
                    <button class="btn-reserve" (click)="selectVehicleForBooking(veh)">
                      Reserve
                    </button>
                  </div>
                </div>
              </div>
            }
          </div>
        }
      </section>

      <!-- Booking Modal -->
      @if (isBookingModalOpen()) {
        <div class="modal-backdrop" (click)="closeBookingModal()">
          <div class="modal-dialog" (click)="$event.stopPropagation()">
            <div class="modal-header">
              <h3>Complete Cab & Charter Booking</h3>
              <button class="modal-close" (click)="closeBookingModal()">&times;</button>
            </div>

            <div class="modal-body">
              <div class="form-row">
                <div class="form-field">
                  <label>Full Name *</label>
                  <input type="text" [(ngModel)]="bookingName" placeholder="e.g. Ramesh Chandra" />
                </div>
                <div class="form-field">
                  <label>Phone Number *</label>
                  <input type="tel" [(ngModel)]="bookingPhone" placeholder="+91 98765 43210" />
                </div>
              </div>

              <div class="form-field">
                <label>Email Address *</label>
                <input type="email" [(ngModel)]="bookingEmail" placeholder="ramesh@example.com" />
              </div>

              <div class="form-row">
                <div class="form-field">
                  <label>Pickup Location *</label>
                  <input type="text" [(ngModel)]="bookingPickup" placeholder="e.g. Veer Savarkar Airport" />
                </div>
                <div class="form-field">
                  <label>Destination *</label>
                  <input type="text" [(ngModel)]="bookingDestination" placeholder="e.g. Symphony Palms Resort" />
                </div>
              </div>

              <div class="form-field">
                <label>Special Instructions / Flight Details</label>
                <textarea [(ngModel)]="bookingNotes" rows="2" placeholder="Flight number, ferry timing or extra luggage notes"></textarea>
              </div>

              <div class="booking-summary-box">
                <p><strong>Category:</strong> {{ bookingCategoryCode }}</p>
                <p><strong>Pickup Time:</strong> {{ getFormattedPickupTime() }}</p>
              </div>

              @if (bookingError()) {
                <div class="error-msg">{{ bookingError() }}</div>
              }
            </div>

            <div class="modal-footer">
              <button class="btn-cancel" (click)="closeBookingModal()">Cancel</button>
              <button class="btn-confirm" [disabled]="isSubmitting()" (click)="confirmBooking()">
                {{ isSubmitting() ? 'Confirming...' : 'Confirm Trip Booking' }}
              </button>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .cabs-page {
      max-width: 1200px;
      margin: 0 auto;
      padding: 1.5rem 1rem 4rem;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    }
    .cabs-hero {
      background: linear-gradient(135deg, #0d9488 0%, #0f766e 100%);
      color: #fff;
      border-radius: 1rem;
      padding: 2.5rem 2rem;
      margin-bottom: 2rem;
      text-align: center;
    }
    .service-tag {
      display: inline-block;
      background: rgba(255, 255, 255, 0.2);
      color: #fff;
      padding: 0.25rem 0.75rem;
      border-radius: 9999px;
      font-size: 0.8125rem;
      font-weight: 600;
      margin-bottom: 0.75rem;
      text-transform: uppercase;
      letter-spacing: 0.05em;
    }
    .cabs-hero h1 {
      font-size: 2.25rem;
      font-weight: 800;
      margin: 0 0 0.75rem;
    }
    .cabs-hero p {
      max-width: 720px;
      margin: 0 auto;
      font-size: 1.0625rem;
      opacity: 0.95;
      line-height: 1.5;
    }
    .search-bar-card {
      background: #fff;
      border: 1px solid #e2e8f0;
      border-radius: 0.75rem;
      padding: 1.25rem;
      box-shadow: 0 4px 6px -1px rgba(0,0,0,0.05);
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)) 160px;
      gap: 1rem;
      align-items: flex-end;
      margin-bottom: 1.25rem;
    }
    .form-group {
      display: flex;
      flex-direction: column;
      gap: 0.375rem;
    }
    .form-group label {
      font-size: 0.8125rem;
      font-weight: 600;
      color: #475569;
    }
    .form-group select, .form-group input {
      padding: 0.625rem;
      border: 1px solid #cbd5e1;
      border-radius: 0.375rem;
      font-size: 0.875rem;
    }
    .btn-calculate {
      background: #0d9488;
      color: #fff;
      border: none;
      padding: 0.625rem 1rem;
      border-radius: 0.375rem;
      font-weight: 600;
      cursor: pointer;
      transition: background 0.2s;
    }
    .btn-calculate:hover {
      background: #0f766e;
    }
    .category-pills {
      display: flex;
      flex-wrap: wrap;
      gap: 0.5rem;
      margin-bottom: 2rem;
    }
    .pill-btn {
      background: #f1f5f9;
      color: #475569;
      border: 1px solid #e2e8f0;
      padding: 0.4rem 0.85rem;
      border-radius: 9999px;
      font-size: 0.8125rem;
      font-weight: 500;
      cursor: pointer;
      transition: all 0.2s;
    }
    .pill-btn.active, .pill-btn:hover {
      background: #0d9488;
      color: #fff;
      border-color: #0d9488;
    }
    .quote-card-section {
      margin-bottom: 2rem;
    }
    .quote-card {
      background: #f0fdf4;
      border: 1px solid #86efac;
      border-radius: 0.75rem;
      padding: 1.5rem;
    }
    .quote-header {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      margin-bottom: 1rem;
    }
    .quote-badge {
      background: #22c55e;
      color: #fff;
      font-size: 0.75rem;
      font-weight: 700;
      padding: 0.2rem 0.5rem;
      border-radius: 0.25rem;
      text-transform: uppercase;
    }
    .quote-header h3 {
      margin: 0.375rem 0 0;
      color: #14532d;
    }
    .quote-price {
      text-align: right;
    }
    .quote-price .amount {
      font-size: 2rem;
      font-weight: 800;
      color: #15803d;
    }
    .quote-price .tax-note {
      display: block;
      font-size: 0.75rem;
      color: #166534;
    }
    .quote-breakdown-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(180px, 1fr));
      gap: 0.75rem;
      background: rgba(255, 255, 255, 0.6);
      padding: 0.75rem 1rem;
      border-radius: 0.5rem;
      margin-bottom: 1rem;
    }
    .quote-item .label {
      display: block;
      font-size: 0.75rem;
      color: #4b5563;
    }
    .quote-item .value {
      font-size: 0.9375rem;
      font-weight: 600;
      color: #111827;
    }
    .btn-book-now {
      background: #16a34a;
      color: #fff;
      border: none;
      padding: 0.75rem 1.5rem;
      border-radius: 0.375rem;
      font-weight: 700;
      cursor: pointer;
      font-size: 1rem;
    }
    .confirmation-banner {
      background: #ecfdf5;
      border: 1px solid #10b981;
      border-radius: 0.75rem;
      padding: 1.25rem;
      margin-bottom: 2rem;
    }
    .confirmation-inner {
      display: flex;
      align-items: flex-start;
      gap: 1rem;
    }
    .conf-icon {
      font-size: 2rem;
    }
    .conf-content h4 {
      margin: 0 0 0.25rem;
      color: #065f46;
    }
    .conf-content p {
      margin: 0.25rem 0;
      color: #047857;
      font-size: 0.875rem;
    }
    .conf-sub {
      font-size: 0.8125rem;
      opacity: 0.9;
    }
    .btn-dismiss {
      margin-left: auto;
      background: #10b981;
      color: #fff;
      border: none;
      padding: 0.4rem 0.8rem;
      border-radius: 0.375rem;
      font-weight: 600;
      cursor: pointer;
    }
    .fleet-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 1.25rem;
    }
    .count-badge {
      background: #e2e8f0;
      color: #475569;
      padding: 0.25rem 0.625rem;
      border-radius: 9999px;
      font-size: 0.75rem;
      font-weight: 600;
    }
    .vehicles-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
      gap: 1.5rem;
    }
    .vehicle-card {
      background: #fff;
      border: 1px solid #e2e8f0;
      border-radius: 0.75rem;
      overflow: hidden;
      box-shadow: 0 2px 4px rgba(0,0,0,0.04);
      display: flex;
      flex-direction: column;
    }
    .vehicle-image-wrap {
      position: relative;
      height: 170px;
    }
    .vehicle-img {
      width: 100%;
      height: 100%;
      object-fit: cover;
    }
    .category-tag {
      position: absolute;
      top: 0.5rem;
      right: 0.5rem;
      background: rgba(0,0,0,0.7);
      color: #fff;
      padding: 0.25rem 0.5rem;
      border-radius: 0.25rem;
      font-size: 0.75rem;
      font-weight: 600;
    }
    .vehicle-body {
      padding: 1.25rem;
      display: flex;
      flex-direction: column;
      flex: 1;
    }
    .biz-name {
      font-size: 0.75rem;
      color: #64748b;
      font-weight: 500;
    }
    .veh-title {
      font-size: 1.125rem;
      margin: 0.25rem 0 0.75rem;
      color: #0f172a;
    }
    .veh-specs {
      display: flex;
      flex-wrap: wrap;
      gap: 0.375rem;
      margin-bottom: 1rem;
    }
    .spec-pill {
      background: #f8fafc;
      border: 1px solid #e2e8f0;
      padding: 0.2rem 0.5rem;
      border-radius: 0.25rem;
      font-size: 0.6875rem;
      color: #475569;
    }
    .pricing-row {
      margin-top: auto;
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding-top: 0.75rem;
      border-top: 1px solid #f1f5f9;
    }
    .daily-rate {
      font-size: 1.125rem;
      font-weight: 700;
      color: #0d9488;
      display: block;
    }
    .hourly-rate {
      font-size: 0.75rem;
      color: #64748b;
    }
    .btn-reserve {
      background: #0d9488;
      color: #fff;
      border: none;
      padding: 0.5rem 1rem;
      border-radius: 0.375rem;
      font-weight: 600;
      cursor: pointer;
    }
    .empty-state {
      text-align: center;
      padding: 3rem 1rem;
      background: #f8fafc;
      border-radius: 0.75rem;
      color: #64748b;
    }
    .empty-icon {
      font-size: 3rem;
      display: block;
      margin-bottom: 0.5rem;
    }
    .modal-backdrop {
      position: fixed;
      inset: 0;
      background: rgba(0,0,0,0.5);
      display: flex;
      align-items: center;
      justify-content: center;
      z-index: 1000;
    }
    .modal-dialog {
      background: #fff;
      border-radius: 0.75rem;
      width: 90%;
      max-width: 550px;
      padding: 1.5rem;
      box-shadow: 0 20px 25px -5px rgba(0,0,0,0.1);
    }
    .modal-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 1.25rem;
    }
    .modal-close {
      background: none;
      border: none;
      font-size: 1.5rem;
      cursor: pointer;
    }
    .form-row {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 0.75rem;
      margin-bottom: 0.75rem;
    }
    .form-field {
      display: flex;
      flex-direction: column;
      gap: 0.25rem;
      margin-bottom: 0.75rem;
    }
    .form-field label {
      font-size: 0.8125rem;
      font-weight: 600;
      color: #334155;
    }
    .form-field input, .form-field textarea {
      padding: 0.5rem;
      border: 1px solid #cbd5e1;
      border-radius: 0.375rem;
      font-size: 0.875rem;
    }
    .booking-summary-box {
      background: #f1f5f9;
      padding: 0.75rem;
      border-radius: 0.375rem;
      font-size: 0.8125rem;
      margin-bottom: 1rem;
    }
    .booking-summary-box p {
      margin: 0.25rem 0;
    }
    .modal-footer {
      display: flex;
      justify-content: flex-end;
      gap: 0.75rem;
    }
    .btn-cancel {
      background: #f1f5f9;
      border: 1px solid #cbd5e1;
      padding: 0.5rem 1rem;
      border-radius: 0.375rem;
      cursor: pointer;
    }
    .btn-confirm {
      background: #0d9488;
      color: #fff;
      border: none;
      padding: 0.5rem 1.25rem;
      border-radius: 0.375rem;
      font-weight: 600;
      cursor: pointer;
    }
    .error-msg {
      color: #dc2626;
      font-size: 0.8125rem;
      margin-bottom: 0.75rem;
    }
  `]
})
export class CabCatalogComponent implements OnInit {
  private readonly cabService = inject(CabService);
  readonly authService = inject(AuthService);
  private readonly bookingStateService = inject(BookingStateService);
  private readonly router = inject(Router);

  categories = signal<CabCategory[]>([]);
  vehicles = signal<CabVehicle[]>([]);
  quote = signal<CabQuoteResponse | null>(null);
  lastConfirmedBooking = signal<CabBooking | null>(null);

  selectedIslandId = 1; // Port Blair default
  selectedCategoryCode: string | null = null;
  passengerCount = 1;
  tripPurpose = 'AIRPORT_TRANSFER';
  durationType = 'POINT_TO_POINT';

  isLoading = signal(false);
  isBookingModalOpen = signal(false);
  isSubmitting = signal(false);
  bookingError = signal<string | null>(null);

  // Booking Form State
  bookingCategoryCode = 'SEDAN';
  selectedVehiclePublicId: string | null = null;
  bookingName = '';
  bookingPhone = '';
  bookingEmail = '';
  bookingPickup = 'Veer Savarkar Airport';
  bookingDestination = 'City Hotel / Jetty';
  bookingNotes = '';

  ngOnInit(): void {
    this.loadCategories();
    this.searchFleet();
    this.restorePendingBooking();
  }

  private restorePendingBooking(): void {
    const pending = this.bookingStateService.getPendingBooking();
    if (pending && pending.serviceType === 'CAB') {
      if (pending.islandId) this.selectedIslandId = pending.islandId;
      if (pending.categoryCode) {
        this.selectedCategoryCode = pending.categoryCode;
        this.bookingCategoryCode = pending.categoryCode;
      }
      if (pending.vehiclePublicId) this.selectedVehiclePublicId = pending.vehiclePublicId;
      if (pending.tripPurpose) this.tripPurpose = pending.tripPurpose;
      if (pending.durationType) this.durationType = pending.durationType;
      if (pending.passengerCount) this.passengerCount = pending.passengerCount;
      if (pending.pickupLocationName) this.bookingPickup = pending.pickupLocationName;
      if (pending.destinationName) this.bookingDestination = pending.destinationName;
      if (pending.itineraryNotes) this.bookingNotes = pending.itineraryNotes;

      if (this.authService.isAuthenticated()) {
        const u = this.authService.currentUser();
        if (u) {
          this.bookingName = `${u.firstName || ''} ${u.lastName || ''}`.trim();
          this.bookingEmail = u.email || '';
          this.bookingPhone = u.phone || '';
        }
        this.isBookingModalOpen.set(true);
        this.calculateQuickQuote();
        this.bookingStateService.clearPendingBooking();
      }
    }
  }

  loadCategories(): void {
    this.cabService.getCategories().subscribe({
      next: (cats) => this.categories.set(cats),
      error: (err) => console.error('Failed to load categories', err),
    });
  }

  searchFleet(): void {
    this.isLoading.set(true);
    this.cabService.searchCabs(this.selectedIslandId, this.selectedCategoryCode || undefined, this.passengerCount).subscribe({
      next: (data) => {
        this.vehicles.set(data);
        this.isLoading.set(false);
      },
      error: () => this.isLoading.set(false),
    });
  }

  onFilterChange(): void {
    this.searchFleet();
  }

  selectCategory(code: string | null): void {
    this.selectedCategoryCode = code;
    this.searchFleet();
  }

  calculateQuickQuote(): void {
    const code = this.selectedCategoryCode || (this.passengerCount > 15 ? 'MINIBUS' : this.passengerCount > 6 ? 'TEMPO_TRAVELLER' : 'SEDAN');
    const now = new Date();
    const pickup = new Date(now.getTime() + 24 * 3600 * 1000).toISOString();
    const drop = new Date(now.getTime() + (24 + 4) * 3600 * 1000).toISOString();

    this.cabService.getQuote({
      islandId: this.selectedIslandId,
      categoryCode: code,
      tripPurpose: this.tripPurpose,
      durationType: this.durationType,
      pickupTime: pickup,
      returnTime: drop,
      passengerCount: this.passengerCount,
      estimatedExtraKm: 0,
    }).subscribe({
      next: (q) => this.quote.set(q),
      error: (err) => console.error('Quote calculation error', err),
    });
  }

  openBookingModal(categoryCode?: string): void {
    this.bookingCategoryCode = categoryCode || 'SEDAN';
    this.selectedVehiclePublicId = null;
    this.bookingError.set(null);
    if (this.authService.isAuthenticated()) {
      const u = this.authService.currentUser();
      if (u) {
        if (!this.bookingName) this.bookingName = `${u.firstName || ''} ${u.lastName || ''}`.trim();
        if (!this.bookingEmail) this.bookingEmail = u.email || '';
        if (!this.bookingPhone) this.bookingPhone = u.phone || '';
      }
    }
    this.isBookingModalOpen.set(true);
  }

  selectVehicleForBooking(veh: CabVehicle): void {
    this.bookingCategoryCode = veh.categoryCode;
    this.selectedVehiclePublicId = veh.publicId;
    this.bookingError.set(null);
    if (this.authService.isAuthenticated()) {
      const u = this.authService.currentUser();
      if (u) {
        if (!this.bookingName) this.bookingName = `${u.firstName || ''} ${u.lastName || ''}`.trim();
        if (!this.bookingEmail) this.bookingEmail = u.email || '';
        if (!this.bookingPhone) this.bookingPhone = u.phone || '';
      }
    }
    this.isBookingModalOpen.set(true);
  }

  closeBookingModal(): void {
    this.isBookingModalOpen.set(false);
  }

  getFormattedPickupTime(): string {
    const d = new Date(Date.now() + 24 * 3600 * 1000);
    return d.toLocaleDateString() + ' 09:00 AM';
  }

  confirmBooking(): void {
    if (!this.authService.isAuthenticated()) {
      // Save pending booking draft and redirect to login
      this.bookingStateService.savePendingBooking({
        serviceType: 'CAB',
        categoryCode: this.bookingCategoryCode,
        categoryName: this.categories().find((c) => c.code === this.bookingCategoryCode)?.name || this.bookingCategoryCode,
        vehiclePublicId: this.selectedVehiclePublicId || undefined,
        islandId: this.selectedIslandId,
        tripPurpose: this.tripPurpose,
        durationType: this.durationType,
        pickupLocationName: this.bookingPickup,
        destinationName: this.bookingDestination,
        passengerCount: this.passengerCount,
        itineraryNotes: this.bookingNotes,
        estimatedPrice: this.quote()?.totalAmount,
        returnUrl: '/cabs',
      });
      this.router.navigate(['/auth/login'], { queryParams: { returnUrl: '/cabs' } });
      return;
    }

    if (!this.bookingName.trim() || !this.bookingPhone.trim() || !this.bookingEmail.trim()) {
      this.bookingError.set('Please fill out name, phone and email to confirm your booking.');
      return;
    }

    this.isSubmitting.set(true);
    this.bookingError.set(null);

    const now = new Date();
    const pickup = new Date(now.getTime() + 24 * 3600 * 1000).toISOString();
    const drop = new Date(now.getTime() + (24 + 4) * 3600 * 1000).toISOString();

    this.cabService.createBooking({
      cabVehiclePublicId: this.selectedVehiclePublicId || undefined,
      categoryCode: this.bookingCategoryCode,
      islandId: this.selectedIslandId,
      tripPurpose: this.tripPurpose,
      durationType: this.durationType,
      pickupTime: pickup,
      returnTime: drop,
      pickupLocationName: this.bookingPickup,
      destinationName: this.bookingDestination,
      itineraryNotes: this.bookingNotes,
      passengerCount: this.passengerCount,
      luggageCount: Math.ceil(this.passengerCount * 0.75),
      customerName: this.bookingName.trim(),
      customerPhone: this.bookingPhone.trim(),
      customerEmail: this.bookingEmail.trim(),
    }).subscribe({
      next: (bkg) => {
        this.isSubmitting.set(false);
        this.isBookingModalOpen.set(false);
        this.lastConfirmedBooking.set(bkg);
        this.bookingStateService.clearPendingBooking();
        window.scrollTo({ top: 0, behavior: 'smooth' });
      },
      error: (err) => {
        this.isSubmitting.set(false);
        this.bookingError.set(err?.error?.message || 'Failed to place booking. Please check details.');
      },
    });
  }
}

