import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CabService } from '../../core/services/cab.service';
import { CabBooking, CabCategory, CabDriver, CabVehicle } from '../../core/models/cab.models';

@Component({
  selector: 'app-partner-cab-fleet',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="partner-cab-page">
      <div class="header-row">
        <div>
          <h2>Cab & Group Transport Fleet</h2>
          <p class="sub-text">Manage private hire vehicles, charter coaches, drivers, and trip assignments</p>
        </div>
        <div class="btn-group">
          <button class="btn-primary" (click)="openVehicleModal()">+ Add Vehicle</button>
          <button class="btn-secondary" (click)="openDriverModal()">+ Register Driver</button>
        </div>
      </div>

      <!-- Tab Navigation -->
      <div class="tab-nav">
        <button class="tab-btn" [class.active]="activeTab() === 'TRIPS'" (click)="activeTab.set('TRIPS')">
          Trips & Bookings ({{ bookings().length }})
        </button>
        <button class="tab-btn" [class.active]="activeTab() === 'VEHICLES'" (click)="activeTab.set('VEHICLES')">
          Fleet Vehicles ({{ vehicles().length }})
        </button>
        <button class="tab-btn" [class.active]="activeTab() === 'DRIVERS'" (click)="activeTab.set('DRIVERS')">
          Drivers ({{ drivers().length }})
        </button>
      </div>

      <!-- Status Alert Message -->
      @if (alertMessage()) {
        <div class="alert-box" [class.error]="isAlertError()">
          {{ alertMessage() }}
          <button class="btn-close-alert" (click)="alertMessage.set(null)">&times;</button>
        </div>
      }

      <!-- TAB 1: TRIPS & ASSIGNMENTS -->
      @if (activeTab() === 'TRIPS') {
        <section class="trips-section">
          @if (bookings().length === 0) {
            <div class="empty-state">
              <span class="empty-icon">📋</span>
              <p>No cab trip bookings recorded yet.</p>
            </div>
          } @else {
            <div class="table-container">
              <table class="data-table">
                <thead>
                  <tr>
                    <th>Reference</th>
                    <th>Category</th>
                    <th>Customer</th>
                    <th>Pickup & Route</th>
                    <th>Schedule</th>
                    <th>Fare</th>
                    <th>Status</th>
                    <th>Assignment</th>
                    <th>Action</th>
                  </tr>
                </thead>
                <tbody>
                  @for (b of bookings(); track b.publicId) {
                    <tr>
                      <td class="font-mono"><strong>{{ b.bookingReference }}</strong></td>
                      <td>{{ b.categoryName }}</td>
                      <td>
                        <span class="d-block">{{ b.customerName }}</span>
                        <small class="text-muted">{{ b.customerPhone }}</small>
                      </td>
                      <td>
                        <span class="d-block">From: {{ b.pickupLocationName }}</span>
                        <small class="text-muted">To: {{ b.destinationName }}</small>
                      </td>
                      <td>
                        <span class="d-block">{{ b.pickupTime | date:'shortDate' }}</span>
                        <small class="text-muted">{{ b.pickupTime | date:'shortTime' }}</small>
                      </td>
                      <td>₹{{ b.totalAmount | number:'1.2-2' }}</td>
                      <td>
                        <span class="status-badge" [class]="b.tripStatus.toLowerCase()">
                          {{ b.tripStatus.replace('_', ' ') }}
                        </span>
                      </td>
                      <td>
                        @if (b.vehicleTitle && b.vehicleTitle !== 'Vehicle to be assigned') {
                          <span class="d-block font-sm">🚘 {{ b.vehicleTitle }} ({{ b.vehicleRegistrationNumber }})</span>
                          <span class="d-block font-sm">👤 {{ b.driverName }}</span>
                        } @else {
                          <span class="text-warning">Unassigned</span>
                        }
                      </td>
                      <td>
                        <button class="btn-action" (click)="openAssignModal(b)">
                          {{ b.vehicleTitle && b.vehicleTitle !== 'Vehicle to be assigned' ? 'Reassign' : 'Assign Chauffeur' }}
                        </button>
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          }
        </section>
      }

      <!-- TAB 2: VEHICLES -->
      @if (activeTab() === 'VEHICLES') {
        <section class="vehicles-section">
          <div class="cards-grid">
            @for (v of vehicles(); track v.publicId) {
              <div class="fleet-card">
                <div class="card-head">
                  <span class="category-pill">{{ v.categoryName }}</span>
                  <span class="verification-badge" [class]="v.verificationStatus.toLowerCase()">
                    {{ v.verificationStatus }}
                  </span>
                </div>
                <h3>{{ v.title }}</h3>
                <p class="reg-number font-mono">{{ v.registrationNumber }}</p>
                <div class="meta-row">
                  <span>👥 {{ v.seatingCapacity }} Seats</span>
                  <span>🧳 {{ v.luggageCapacity }} Bags</span>
                  <span>❄️ {{ v.acType }}</span>
                </div>
                <div class="rates-row">
                  <span>₹{{ v.baseDailyRate | number:'1.0-0' }} /day</span>
                  <span>₹{{ v.baseHourlyRate | number:'1.0-0' }} /hr</span>
                </div>
              </div>
            }
          </div>
        </section>
      }

      <!-- TAB 3: DRIVERS -->
      @if (activeTab() === 'DRIVERS') {
        <section class="drivers-section">
          <div class="cards-grid">
            @for (d of drivers(); track d.publicId) {
              <div class="fleet-card">
                <div class="card-head">
                  <span class="category-pill">Chauffeur</span>
                  <span class="verification-badge" [class]="d.verificationStatus.toLowerCase()">
                    {{ d.verificationStatus }}
                  </span>
                </div>
                <h3>{{ d.fullName }}</h3>
                <p class="phone-number">📞 {{ d.phone }}</p>
                <p class="license-info font-mono">Lic: {{ d.licenseNumber }}</p>
                <p class="lang-info">🗣️ {{ d.languagesSpoken || 'Hindi, English' }}</p>
              </div>
            }
          </div>
        </section>
      }

      <!-- ASSIGN MODAL (With concurrency conflict safety) -->
      @if (selectedBookingForAssign()) {
        <div class="modal-backdrop" (click)="selectedBookingForAssign.set(null)">
          <div class="modal-dialog" (click)="$event.stopPropagation()">
            <div class="modal-header">
              <h3>Assign Fleet & Driver to Trip</h3>
              <button class="modal-close" (click)="selectedBookingForAssign.set(null)">&times;</button>
            </div>
            <div class="modal-body">
              <p>Trip: <strong>{{ selectedBookingForAssign()?.bookingReference }}</strong></p>
              <p>Category Required: <strong>{{ selectedBookingForAssign()?.categoryName }}</strong></p>
              <p>Schedule: {{ selectedBookingForAssign()?.pickupTime | date:'medium' }}</p>

              <div class="form-field">
                <label>Select Vehicle *</label>
                <select [(ngModel)]="assignVehiclePublicId">
                  <option value="">-- Choose Vehicle --</option>
                  @for (v of vehicles(); track v.publicId) {
                    <option [value]="v.publicId">
                      {{ v.title }} ({{ v.registrationNumber }}) - {{ v.categoryName }}
                    </option>
                  }
                </select>
              </div>

              <div class="form-field">
                <label>Select Driver *</label>
                <select [(ngModel)]="assignDriverPublicId">
                  <option value="">-- Choose Driver --</option>
                  @for (d of drivers(); track d.publicId) {
                    <option [value]="d.publicId">
                      {{ d.fullName }} ({{ d.phone }})
                    </option>
                  }
                </select>
              </div>
            </div>
            <div class="modal-footer">
              <button class="btn-secondary" (click)="selectedBookingForAssign.set(null)">Cancel</button>
              <button class="btn-primary" (click)="executeAssignment()">Confirm Assignment</button>
            </div>
          </div>
        </div>
      }

      <!-- ADD VEHICLE MODAL -->
      @if (isVehicleModalOpen()) {
        <div class="modal-backdrop" (click)="isVehicleModalOpen.set(false)">
          <div class="modal-dialog" (click)="$event.stopPropagation()">
            <div class="modal-header">
              <h3>Register New Cab or Group Vehicle</h3>
              <button class="modal-close" (click)="isVehicleModalOpen.set(false)">&times;</button>
            </div>
            <div class="modal-body">
              <div class="form-field">
                <label>Vehicle Category *</label>
                <select [(ngModel)]="newVehCategoryCode">
                  @for (c of categories(); track c.code) {
                    <option [value]="c.code">{{ c.name }} ({{ c.minSeatingCapacity }}-{{ c.maxSeatingCapacity }} seats)</option>
                  }
                </select>
              </div>
              <div class="form-field">
                <label>Vehicle Display Title *</label>
                <input type="text" [(ngModel)]="newVehTitle" placeholder="e.g. Toyota Innova Crysta AC" />
              </div>
              <div class="form-row">
                <div class="form-field">
                  <label>Make *</label>
                  <input type="text" [(ngModel)]="newVehMake" placeholder="Toyota" />
                </div>
                <div class="form-field">
                  <label>Model *</label>
                  <input type="text" [(ngModel)]="newVehModel" placeholder="Innova Crysta" />
                </div>
              </div>
              <div class="form-row">
                <div class="form-field">
                  <label>Registration Number *</label>
                  <input type="text" [(ngModel)]="newVehReg" placeholder="AN01T1234" />
                </div>
                <div class="form-field">
                  <label>Seating Capacity *</label>
                  <input type="number" [(ngModel)]="newVehSeats" min="1" />
                </div>
              </div>
              <div class="form-row">
                <div class="form-field">
                  <label>Daily Hire Rate (₹) *</label>
                  <input type="number" [(ngModel)]="newVehDailyRate" min="500" />
                </div>
                <div class="form-field">
                  <label>Hourly Hire Rate (₹) *</label>
                  <input type="number" [(ngModel)]="newVehHourlyRate" min="100" />
                </div>
              </div>
            </div>
            <div class="modal-footer">
              <button class="btn-secondary" (click)="isVehicleModalOpen.set(false)">Cancel</button>
              <button class="btn-primary" (click)="saveVehicle()">Submit Vehicle for Review</button>
            </div>
          </div>
        </div>
      }

      <!-- ADD DRIVER MODAL -->
      @if (isDriverModalOpen()) {
        <div class="modal-backdrop" (click)="isDriverModalOpen.set(false)">
          <div class="modal-dialog" (click)="$event.stopPropagation()">
            <div class="modal-header">
              <h3>Register Professional Driver</h3>
              <button class="modal-close" (click)="isDriverModalOpen.set(false)">&times;</button>
            </div>
            <div class="modal-body">
              <div class="form-row">
                <div class="form-field">
                  <label>First Name *</label>
                  <input type="text" [(ngModel)]="newDrvFirst" placeholder="Suresh" />
                </div>
                <div class="form-field">
                  <label>Last Name *</label>
                  <input type="text" [(ngModel)]="newDrvLast" placeholder="Rao" />
                </div>
              </div>
              <div class="form-field">
                <label>Phone Number *</label>
                <input type="tel" [(ngModel)]="newDrvPhone" placeholder="+91 98765 43210" />
              </div>
              <div class="form-row">
                <div class="form-field">
                  <label>Driving License Number *</label>
                  <input type="text" [(ngModel)]="newDrvLicense" placeholder="DL-04-20220012345" />
                </div>
                <div class="form-field">
                  <label>License Expiry Date *</label>
                  <input type="date" [(ngModel)]="newDrvExpiry" />
                </div>
              </div>
              <div class="form-field">
                <label>Languages Spoken</label>
                <input type="text" [(ngModel)]="newDrvLanguages" placeholder="Hindi, English, Bengali" />
              </div>
            </div>
            <div class="modal-footer">
              <button class="btn-secondary" (click)="isDriverModalOpen.set(false)">Cancel</button>
              <button class="btn-primary" (click)="saveDriver()">Register Driver</button>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .partner-cab-page {
      padding: 1.5rem;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    }
    .header-row {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 1.5rem;
    }
    .header-row h2 {
      margin: 0 0 0.25rem;
      font-size: 1.5rem;
      color: #0f172a;
    }
    .sub-text {
      color: #64748b;
      margin: 0;
      font-size: 0.875rem;
    }
    .btn-group {
      display: flex;
      gap: 0.75rem;
    }
    .btn-primary {
      background: #0d9488;
      color: #fff;
      border: none;
      padding: 0.5rem 1rem;
      border-radius: 0.375rem;
      font-weight: 600;
      cursor: pointer;
    }
    .btn-secondary {
      background: #f1f5f9;
      color: #334155;
      border: 1px solid #cbd5e1;
      padding: 0.5rem 1rem;
      border-radius: 0.375rem;
      font-weight: 600;
      cursor: pointer;
    }
    .tab-nav {
      display: flex;
      gap: 0.5rem;
      border-bottom: 1px solid #e2e8f0;
      margin-bottom: 1.5rem;
    }
    .tab-btn {
      background: none;
      border: none;
      border-bottom: 2px solid transparent;
      padding: 0.625rem 1rem;
      font-size: 0.875rem;
      font-weight: 600;
      color: #64748b;
      cursor: pointer;
    }
    .tab-btn.active {
      color: #0d9488;
      border-bottom-color: #0d9488;
    }
    .alert-box {
      background: #ecfdf5;
      color: #065f46;
      border: 1px solid #10b981;
      border-radius: 0.375rem;
      padding: 0.75rem 1rem;
      margin-bottom: 1rem;
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
    .alert-box.error {
      background: #fef2f2;
      color: #991b1b;
      border-color: #f87171;
    }
    .btn-close-alert {
      background: none;
      border: none;
      font-size: 1.25rem;
      cursor: pointer;
    }
    .table-container {
      background: #fff;
      border: 1px solid #e2e8f0;
      border-radius: 0.5rem;
      overflow-x: auto;
    }
    .data-table {
      width: 100%;
      border-collapse: collapse;
      font-size: 0.8125rem;
      text-align: left;
    }
    .data-table th, .data-table td {
      padding: 0.75rem 1rem;
      border-bottom: 1px solid #e2e8f0;
    }
    .data-table th {
      background: #f8fafc;
      color: #475569;
      font-weight: 600;
    }
    .status-badge {
      display: inline-block;
      padding: 0.2rem 0.5rem;
      border-radius: 9999px;
      font-size: 0.6875rem;
      font-weight: 700;
      text-transform: uppercase;
    }
    .status-badge.confirmed { background: #dcfce7; color: #166534; }
    .status-badge.driver_assigned { background: #e0e7ff; color: #3730a3; }
    .status-badge.completed { background: #f1f5f9; color: #334155; }
    .status-badge.pending_dispatch { background: #fef3c7; color: #92400e; }
    .btn-action {
      background: #0d9488;
      color: #fff;
      border: none;
      padding: 0.35rem 0.75rem;
      border-radius: 0.25rem;
      font-size: 0.75rem;
      font-weight: 600;
      cursor: pointer;
    }
    .cards-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
      gap: 1rem;
    }
    .fleet-card {
      background: #fff;
      border: 1px solid #e2e8f0;
      border-radius: 0.5rem;
      padding: 1rem;
    }
    .card-head {
      display: flex;
      justify-content: space-between;
      margin-bottom: 0.5rem;
    }
    .category-pill {
      background: #f1f5f9;
      color: #475569;
      padding: 0.2rem 0.5rem;
      border-radius: 0.25rem;
      font-size: 0.75rem;
      font-weight: 600;
    }
    .verification-badge {
      font-size: 0.6875rem;
      font-weight: 700;
      padding: 0.2rem 0.4rem;
      border-radius: 0.25rem;
      text-transform: uppercase;
    }
    .verification-badge.approved { background: #dcfce7; color: #15803d; }
    .verification-badge.pending { background: #fef3c7; color: #b45309; }
    .meta-row, .rates-row {
      display: flex;
      gap: 0.75rem;
      font-size: 0.75rem;
      color: #64748b;
      margin-top: 0.5rem;
    }
    .rates-row {
      font-weight: 700;
      color: #0f172a;
    }
    .font-mono { font-family: monospace; }
    .d-block { display: block; }
    .font-sm { font-size: 0.75rem; }
    .text-muted { color: #64748b; }
    .text-warning { color: #d97706; font-weight: 600; }
    .empty-state {
      text-align: center;
      padding: 3rem 1rem;
      background: #f8fafc;
      border-radius: 0.5rem;
      color: #64748b;
    }
    .empty-icon { font-size: 2.5rem; display: block; margin-bottom: 0.5rem; }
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
      border-radius: 0.5rem;
      width: 90%;
      max-width: 500px;
      padding: 1.25rem;
    }
    .modal-header {
      display: flex;
      justify-content: space-between;
      margin-bottom: 1rem;
    }
    .modal-close {
      background: none;
      border: none;
      font-size: 1.5rem;
      cursor: pointer;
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
    .form-field input, .form-field select {
      padding: 0.5rem;
      border: 1px solid #cbd5e1;
      border-radius: 0.375rem;
      font-size: 0.875rem;
    }
    .form-row {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 0.75rem;
    }
    .modal-footer {
      display: flex;
      justify-content: flex-end;
      gap: 0.5rem;
      margin-top: 1rem;
    }
  `]
})
export class PartnerCabFleetComponent implements OnInit {
  private readonly cabService = inject(CabService);

  activeTab = signal<'TRIPS' | 'VEHICLES' | 'DRIVERS'>('TRIPS');
  categories = signal<CabCategory[]>([]);
  vehicles = signal<CabVehicle[]>([]);
  drivers = signal<CabDriver[]>([]);
  bookings = signal<CabBooking[]>([]);

  alertMessage = signal<string | null>(null);
  isAlertError = signal(false);

  // Assignment Modal
  selectedBookingForAssign = signal<CabBooking | null>(null);
  assignVehiclePublicId = '';
  assignDriverPublicId = '';

  // Add Vehicle Modal
  isVehicleModalOpen = signal(false);
  newVehCategoryCode = 'SEDAN';
  newVehTitle = '';
  newVehMake = '';
  newVehModel = '';
  newVehReg = '';
  newVehSeats = 4;
  newVehDailyRate = 3500;
  newVehHourlyRate = 600;

  // Add Driver Modal
  isDriverModalOpen = signal(false);
  newDrvFirst = '';
  newDrvLast = '';
  newDrvPhone = '';
  newDrvLicense = '';
  newDrvExpiry = '';
  newDrvLanguages = 'Hindi, English';

  ngOnInit(): void {
    this.loadCategories();
    this.loadVehicles();
    this.loadDrivers();
    this.loadBookings();
  }

  loadCategories(): void {
    this.cabService.getCategories().subscribe({
      next: (cats) => this.categories.set(cats),
    });
  }

  loadVehicles(): void {
    this.cabService.getPartnerVehicles().subscribe({
      next: (res) => this.vehicles.set(res.content || []),
    });
  }

  loadDrivers(): void {
    this.cabService.getPartnerDrivers().subscribe({
      next: (res) => this.drivers.set(res.content || []),
    });
  }

  loadBookings(): void {
    this.cabService.getPartnerBookings().subscribe({
      next: (res) => this.bookings.set(res.content || []),
    });
  }

  openAssignModal(booking: CabBooking): void {
    this.selectedBookingForAssign.set(booking);
    this.assignVehiclePublicId = '';
    this.assignDriverPublicId = '';
  }

  executeAssignment(): void {
    const bkg = this.selectedBookingForAssign();
    if (!bkg || !this.assignVehiclePublicId || !this.assignDriverPublicId) {
      this.showAlert('Please select both a vehicle and a driver.', true);
      return;
    }

    this.cabService.assignTrip(bkg.publicId, this.assignVehiclePublicId, this.assignDriverPublicId).subscribe({
      next: () => {
        this.selectedBookingForAssign.set(null);
        this.showAlert(`Chauffeur & vehicle successfully assigned to trip ${bkg.bookingReference}.`, false);
        this.loadBookings();
      },
      error: (err) => {
        const msg = err?.error?.message || 'Assignment failed: Potential schedule conflict.';
        this.showAlert(msg, true);
      },
    });
  }

  openVehicleModal(): void {
    this.isVehicleModalOpen.set(true);
  }

  saveVehicle(): void {
    if (!this.newVehTitle.trim() || !this.newVehReg.trim()) {
      this.showAlert('Vehicle title and registration number are required.', true);
      return;
    }

    this.cabService.registerVehicle({
      islandId: 1,
      categoryCode: this.newVehCategoryCode,
      title: this.newVehTitle.trim(),
      make: this.newVehMake.trim() || 'Toyota',
      model: this.newVehModel.trim() || 'Innova',
      modelYear: 2024,
      registrationNumber: this.newVehReg.trim().toUpperCase(),
      seatingCapacity: this.newVehSeats,
      luggageCapacity: Math.ceil(this.newVehSeats * 0.75),
      baseDailyRate: this.newVehDailyRate,
      baseHourlyRate: this.newVehHourlyRate,
    } as any).subscribe({
      next: () => {
        this.isVehicleModalOpen.set(false);
        this.showAlert('Vehicle submitted for compliance review and added to fleet.', false);
        this.loadVehicles();
      },
      error: (err) => {
        this.showAlert(err?.error?.message || 'Failed to register vehicle.', true);
      },
    });
  }

  openDriverModal(): void {
    this.isDriverModalOpen.set(true);
  }

  saveDriver(): void {
    if (!this.newDrvFirst.trim() || !this.newDrvPhone.trim() || !this.newDrvLicense.trim()) {
      this.showAlert('Driver name, phone and license number are required.', true);
      return;
    }

    this.cabService.registerDriver({
      firstName: this.newDrvFirst.trim(),
      lastName: this.newDrvLast.trim(),
      phone: this.newDrvPhone.trim(),
      licenseNumber: this.newDrvLicense.trim().toUpperCase(),
      licenseExpiryDate: this.newDrvExpiry || '2028-12-31',
      languagesSpoken: this.newDrvLanguages.trim(),
    } as any).subscribe({
      next: () => {
        this.isDriverModalOpen.set(false);
        this.showAlert('Driver registered and queued for verification check.', false);
        this.loadDrivers();
      },
      error: (err) => {
        this.showAlert(err?.error?.message || 'Failed to register driver.', true);
      },
    });
  }

  private showAlert(msg: string, isError: boolean): void {
    this.alertMessage.set(msg);
    this.isAlertError.set(isError);
  }
}

