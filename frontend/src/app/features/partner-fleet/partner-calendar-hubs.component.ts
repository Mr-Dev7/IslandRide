import { CommonModule } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { CatalogService } from '../../core/services/catalog.service';
import { PartnerInventoryService } from '../../core/services/partner-inventory.service';
import { PartnerPortalService } from '../../core/services/partner-portal.service';
import {
  AvailabilityBlockDto,
  LocationDto,
  PartnerInventorySummaryDto,
  PartnerVehicleDto,
} from '../../core/models/vehicle.models';
import { PartnerFleetScheduleDto } from '../../core/models/partner.models';

interface EditableHubRow {
  location: LocationDto;
  enabled: boolean;
  primary: boolean;
  pickupAvailable: boolean;
  returnAvailable: boolean;
}

@Component({
  selector: 'app-partner-calendar-hubs',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="ir-page">
      <div class="page-head">
        <div>
          <h1>Fleet Schedule, Offline Rentals & Operating Hubs</h1>
          <p class="muted">
            Track real-time vehicle reservations, block units for offline hotel walk-ins, and configure operating pickup/return hubs in Andaman.
          </p>
        </div>
        <div class="actions-header">
          @if (canWrite()) {
            <button type="button" class="ir-btn ir-btn-teal" (click)="openOfflineModal()">
              + Block Offline Walk-in Rental
            </button>
          }
          <a routerLink="/partner/fleet" class="ir-btn ir-btn-outline">← Fleet Inventory</a>
        </div>
      </div>

      @if (message()) {
        <div class="ir-alert ir-alert-success">{{ message() }}</div>
      }
      @if (error()) {
        <div class="ir-alert ir-alert-error">{{ error() }}</div>
      }

      <!-- Unified Fleet Schedule Timeline -->
      <div class="ir-card pad mb-md">
        <div class="schedule-head">
          <div>
            <h3>Fleet Schedule Overview (Next 14 Days)</h3>
            <p class="muted small">Shows active and confirmed online bookings alongside offline walk-in rentals and maintenance holds.</p>
          </div>
          <div class="legend-row">
            <span class="legend-badge leg-booking">Online Booking</span>
            <span class="legend-badge leg-offline">Offline Rental</span>
            <span class="legend-badge leg-maint">Maintenance</span>
          </div>
        </div>

        @if (loadingSchedule()) {
          <p class="muted small">Loading schedule overview...</p>
        } @else if (!fleetSchedule() || fleetSchedule()!.vehicles.length === 0) {
          <p class="muted small mt-sm">No vehicles found in fleet schedule.</p>
        } @else {
          <div class="schedule-vehicles-list mt-sm">
            @for (v of fleetSchedule()!.vehicles; track v.vehiclePublicId) {
              <div class="vehicle-schedule-row">
                <div class="veh-info">
                  <strong>{{ v.vehicleName }}</strong>
                  <span class="veh-reg">{{ v.registrationNumber }}</span>
                  <span class="veh-cat">{{ v.categoryName }}</span>
                </div>
                <div class="entries-timeline">
                  @if (v.entries.length === 0) {
                    <span class="avail-badge">Available Throughout</span>
                  } @else {
                    @for (e of v.entries; track e.referenceId) {
                      <div class="timeline-entry" [ngClass]="'entry-' + e.entryType.toLowerCase()">
                        <span class="entry-type-label">{{ formatEntryType(e.entryType) }}</span>
                        <span class="entry-dates">{{ e.startTime | date:'shortDate' }} - {{ e.endTime | date:'shortDate' }}</span>
                        @if (e.customerName) {
                          <span class="entry-cust">{{ e.customerName }}</span>
                        }
                      </div>
                    }
                  }
                </div>
              </div>
            }
          </div>
        }
      </div>

      <!-- Upcoming Blocks Table -->
      <div class="ir-card pad mb-md">
        <div class="table-head-row">
          <h3>Upcoming Availability & Offline Blocks</h3>
        </div>
        @if (blocks().length === 0) {
          <p class="muted small mt-sm">No upcoming blocks across your fleet.</p>
        } @else {
          <div class="ir-table-wrap mt-sm">
            <table class="ir-table">
              <thead>
                <tr>
                  <th>Vehicle</th>
                  <th>Type</th>
                  <th>Start</th>
                  <th>End</th>
                  <th>Customer / Reference</th>
                  <th>Reason</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (b of blocks(); track b.publicId) {
                  <tr>
                    <td><a [routerLink]="['/partner/fleet', b.vehiclePublicId]">View Vehicle</a></td>
                    <td>
                      <span class="badge-type" [ngClass]="'badge-' + b.blockType.toLowerCase()">
                        {{ formatBlockType(b.blockType) }}
                      </span>
                    </td>
                    <td class="small">{{ b.startTime | date:'medium' }}</td>
                    <td class="small">{{ b.endTime | date:'medium' }}</td>
                    <td>
                      @if (b.customerName) {
                        <strong>{{ b.customerName }}</strong>
                        @if (b.customerPhone) {
                          <div class="small muted">{{ b.customerPhone }}</div>
                        }
                        @if (b.offlineBookingReference) {
                          <div class="small muted">Ref: {{ b.offlineBookingReference }}</div>
                        }
                      } @else {
                        <span class="muted">—</span>
                      }
                    </td>
                    <td>{{ b.reason }}</td>
                    <td>
                      @if (canWrite() && b.removable && b.status === 'ACTIVE') {
                        <button type="button" class="ir-btn ir-btn-danger ir-btn-sm" (click)="removeBlock(b)">Unblock</button>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </div>

      <!-- Partner Operating Hubs -->
      <div class="ir-card pad">
        <div class="page-head">
          <div>
            <h3>Partner Operating Hubs (Port Blair, Havelock & Neil)</h3>
            <p class="muted small">Enable hubs where your business offers pickup and return service.</p>
          </div>
          @if (canWrite()) {
            <button type="button" class="ir-btn ir-btn-primary ir-btn-sm" (click)="saveHubs()">Save Hub Configuration</button>
          }
        </div>

        <div class="ir-table-wrap">
          <table class="ir-table">
            <thead>
              <tr><th>Operating</th><th>Hub Name</th><th>Island</th><th>Primary</th><th>Pickup</th><th>Return</th></tr>
            </thead>
            <tbody>
              @for (row of hubRows(); track row.location.publicId) {
                <tr>
                  <td><input type="checkbox" [(ngModel)]="row.enabled" [disabled]="!canWrite()" /></td>
                  <td><strong>{{ row.location.name }}</strong><div class="muted small">{{ row.location.address }}</div></td>
                  <td>{{ row.location.islandName }}</td>
                  <td><input type="radio" name="primaryHub" [checked]="row.primary" [disabled]="!canWrite() || !row.enabled" (change)="setPrimary(row.location.publicId)" /></td>
                  <td><input type="checkbox" [(ngModel)]="row.pickupAvailable" [disabled]="!canWrite() || !row.enabled" /></td>
                  <td><input type="checkbox" [(ngModel)]="row.returnAvailable" [disabled]="!canWrite() || !row.enabled" /></td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </div>

      <!-- Offline Rental Modal -->
      @if (showOfflineModal()) {
        <div class="modal-backdrop">
          <div class="modal-card">
            <h3>Block Vehicle for Offline Walk-in Rental</h3>
            <p class="muted small">
              Reserve a vehicle for direct hotel guests or walk-in tourists. This immediately removes online availability on IslandRide to prevent double bookings.
            </p>

            <form (ngSubmit)="submitOfflineBlock()">
              <div class="form-group mb-sm">
                <label>Select Vehicle *</label>
                <select [(ngModel)]="selectedVehicleId" name="vehId" class="ir-select" required>
                  <option value="" disabled>-- Select a fleet vehicle --</option>
                  @for (v of partnerVehicles(); track v.publicId) {
                    <option [value]="v.publicId">{{ v.make }} {{ v.model }} ({{ v.registrationNumber }})</option>
                  }
                </select>
              </div>

              <div class="form-row-2 mb-sm">
                <div class="form-group">
                  <label>Customer Name *</label>
                  <input type="text" [(ngModel)]="offlineCustName" name="cName" placeholder="e.g. Ramesh Patel" class="ir-input" required />
                </div>
                <div class="form-group">
                  <label>Customer Phone *</label>
                  <input type="text" [(ngModel)]="offlineCustPhone" name="cPhone" placeholder="e.g. +91 9876543210" class="ir-input" required />
                </div>
              </div>

              <div class="form-row-2 mb-sm">
                <div class="form-group">
                  <label>Start Date & Time *</label>
                  <input type="datetime-local" [(ngModel)]="offlineStart" name="oStart" class="ir-input" required />
                </div>
                <div class="form-group">
                  <label>End Date & Time *</label>
                  <input type="datetime-local" [(ngModel)]="offlineEnd" name="oEnd" class="ir-input" required />
                </div>
              </div>

              <div class="form-row-2 mb-sm">
                <div class="form-group">
                  <label>Booking Reference / Room #</label>
                  <input type="text" [(ngModel)]="offlineRef" name="oRef" placeholder="e.g. WLK-9901 / Room 204" class="ir-input" />
                </div>
                <div class="form-group">
                  <label>Reason / Note</label>
                  <input type="text" [(ngModel)]="offlineReason" name="oReason" placeholder="Direct hotel guest rental" class="ir-input" />
                </div>
              </div>

              @if (modalError()) {
                <div class="modal-error mb-sm">{{ modalError() }}</div>
              }

              <div class="modal-actions">
                <button type="button" class="ir-btn ir-btn-outline" (click)="closeOfflineModal()">Cancel</button>
                <button
                  type="submit"
                  class="ir-btn ir-btn-teal"
                  [disabled]="busyModal() || !selectedVehicleId || !offlineCustName || !offlineCustPhone || !offlineStart || !offlineEnd"
                >
                  @if (busyModal()) {
                    Blocking...
                  } @else {
                    Confirm Offline Block
                  }
                </button>
              </div>
            </form>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .ir-page { max-width: 1200px; margin: 0 auto; display: flex; flex-direction: column; gap: 1.5rem; }
    h3 { font-size: 1.15rem; margin-bottom: 0.25rem; color: var(--ir-navy); }
    .page-head {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 1rem;
      flex-wrap: wrap;
    }
    .actions-header {
      display: flex;
      gap: 0.5rem;
      align-items: center;
    }
    .schedule-head {
      display: flex;
      justify-content: space-between;
      align-items: baseline;
      gap: 1rem;
      flex-wrap: wrap;
    }
    .legend-row {
      display: flex;
      gap: 0.5rem;
    }
    .legend-badge {
      font-size: 0.75rem;
      font-weight: 600;
      padding: 0.2rem 0.5rem;
      border-radius: 4px;
    }
    .leg-booking { background: #e0f2fe; color: #0369a1; }
    .leg-offline { background: #fef3c7; color: #92400e; }
    .leg-maint { background: #fee2e2; color: #991b1b; }
    .schedule-vehicles-list {
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
    }
    .vehicle-schedule-row {
      background: #f8fafc;
      border: 1px solid var(--ir-border);
      border-radius: 6px;
      padding: 0.85rem 1rem;
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 1.5rem;
      flex-wrap: wrap;
    }
    .veh-info {
      display: flex;
      align-items: baseline;
      gap: 0.5rem;
      min-width: 250px;
    }
    .veh-reg { font-size: 0.8rem; color: var(--ir-muted); font-weight: 600; }
    .veh-cat { font-size: 0.75rem; background: #e2e8f0; padding: 0.15rem 0.4rem; border-radius: 4px; }
    .entries-timeline {
      display: flex;
      gap: 0.5rem;
      flex-wrap: wrap;
      flex: 1;
      justify-content: flex-end;
    }
    .avail-badge {
      font-size: 0.8rem;
      color: #15803d;
      font-weight: 600;
      background: #f0fdf4;
      padding: 0.25rem 0.65rem;
      border-radius: 4px;
    }
    .timeline-entry {
      display: flex;
      flex-direction: column;
      padding: 0.35rem 0.65rem;
      border-radius: 4px;
      font-size: 0.75rem;
      border: 1px solid transparent;
    }
    .entry-booking { background: #e0f2fe; border-color: #bae6fd; color: #0369a1; }
    .entry-offline_rental { background: #fef3c7; border-color: #fde68a; color: #92400e; }
    .entry-maintenance { background: #fee2e2; border-color: #fca5a5; color: #991b1b; }
    .entry-type-label { font-weight: 700; text-transform: uppercase; font-size: 0.65rem; }
    .entry-dates { font-weight: 600; }
    .entry-cust { font-style: italic; color: #475569; }
    .badge-type {
      padding: 0.2rem 0.55rem;
      border-radius: 9999px;
      font-size: 0.75rem;
      font-weight: 600;
    }
    .badge-offline_rental { background: #fef3c7; color: #92400e; }
    .badge-maintenance { background: #fee2e2; color: #991b1b; }
    .badge-manual_block { background: #f1f5f9; color: #475569; }
    .badge-damage_repair { background: #fee2e2; color: #991b1b; }
    .badge-operational_restriction { background: #fef9c3; color: #854d0e; }
    .ir-btn-teal {
      background: var(--ir-teal);
      color: #ffffff;
      border: none;
      padding: 0.5rem 1rem;
      border-radius: 6px;
      font-weight: 600;
      cursor: pointer;
    }
    .ir-btn-teal:hover:not(:disabled) { background: #0f766e; }
    .modal-backdrop {
      position: fixed;
      inset: 0;
      background: rgba(0, 0, 0, 0.45);
      display: flex;
      align-items: center;
      justify-content: center;
      z-index: 1000;
    }
    .modal-card {
      background: #ffffff;
      border-radius: var(--ir-radius-md);
      padding: 1.5rem;
      width: 90%;
      max-width: 550px;
      box-shadow: var(--ir-shadow-lg);
      display: flex;
      flex-direction: column;
      gap: 1rem;
    }
    .form-group { display: flex; flex-direction: column; gap: 0.35rem; }
    .form-row-2 { display: grid; grid-template-columns: 1fr 1fr; gap: 1rem; }
    .form-group label { font-size: 0.8rem; font-weight: 600; color: #334155; }
    .ir-select, .ir-input {
      padding: 0.5rem 0.75rem;
      border: 1px solid #cbd5e1;
      border-radius: 6px;
      font-size: 0.875rem;
    }
    .modal-error { color: #b91c1c; font-size: 0.85rem; font-weight: 500; }
    .modal-actions { display: flex; justify-content: flex-end; gap: 0.5rem; margin-top: 0.5rem; }
    .mb-sm { margin-bottom: 0.75rem; }
    .mb-md { margin-bottom: 1.25rem; }
    .mt-sm { margin-top: 0.75rem; }
  `],
})
export class PartnerCalendarHubsComponent implements OnInit {
  private readonly partnerService = inject(PartnerInventoryService);
  private readonly portalService = inject(PartnerPortalService);
  private readonly catalogService = inject(CatalogService);
  private readonly authService = inject(AuthService);

  blocks = signal<AvailabilityBlockDto[]>([]);
  fleetSchedule = signal<PartnerFleetScheduleDto | null>(null);
  loadingSchedule = signal<boolean>(false);
  hubRows = signal<EditableHubRow[]>([]);
  summary = signal<PartnerInventorySummaryDto | null>(null);
  partnerVehicles = signal<PartnerVehicleDto[]>([]);
  message = signal<string | null>(null);
  error = signal<string | null>(null);

  // Modal State
  showOfflineModal = signal<boolean>(false);
  busyModal = signal<boolean>(false);
  modalError = signal<string | null>(null);
  selectedVehicleId = '';
  offlineCustName = '';
  offlineCustPhone = '';
  offlineStart = '';
  offlineEnd = '';
  offlineRef = '';
  offlineReason = 'Direct hotel guest walk-in rental';

  readonly canWrite = computed(() => {
    const roles = this.authService.currentUser()?.roles ?? [];
    const hasRole = roles.includes('ROLE_PARTNER_OWNER') || roles.includes('ROLE_PARTNER_MANAGER');
    return hasRole && this.summary()?.businessVerificationStatus === 'APPROVED';
  });

  ngOnInit(): void {
    this.partnerService.getSummary().subscribe({ next: (s) => this.summary.set(s) });
    this.loadBlocks();
    this.loadSchedule();
    this.loadHubs();
    this.loadVehicles();
  }

  loadBlocks(): void {
    this.partnerService.listUpcomingBlocks().subscribe({
      next: (d) => this.blocks.set(d),
      error: (err) => this.error.set(err?.error?.detail || 'Could not load upcoming calendar blocks.'),
    });
  }

  loadSchedule(): void {
    this.loadingSchedule.set(true);
    const start = new Date().toISOString();
    const end = new Date(Date.now() + 14 * 24 * 60 * 60 * 1000).toISOString();
    this.portalService.getFleetSchedule(start, end).subscribe({
      next: (res) => {
        this.fleetSchedule.set(res);
        this.loadingSchedule.set(false);
      },
      error: () => this.loadingSchedule.set(false),
    });
  }

  loadVehicles(): void {
    this.partnerService.listVehicles({ size: 100 }).subscribe({
      next: (page) => this.partnerVehicles.set(page.content),
    });
  }

  loadHubs(): void {
    this.catalogService.getHubs().subscribe({
      next: (allHubs) => {
        this.partnerService.getBusinessLocations().subscribe({
          next: (configured) => {
            const byPublicId = new Map(configured.map((c) => [c.location.publicId, c]));
            this.hubRows.set(
              allHubs.map((loc) => {
                const existing = byPublicId.get(loc.publicId);
                return {
                  location: loc,
                  enabled: !!existing,
                  primary: existing?.primary ?? false,
                  pickupAvailable: existing ? existing.pickupAvailable : true,
                  returnAvailable: existing ? existing.returnAvailable : true,
                };
              })
            );
          },
        });
      },
    });
  }

  setPrimary(locationPublicId: string): void {
    this.hubRows.update((rows) =>
      rows.map((r) => ({ ...r, primary: r.location.publicId === locationPublicId }))
    );
  }

  saveHubs(): void {
    this.error.set(null);
    this.message.set(null);
    const enabled = this.hubRows().filter((r) => r.enabled);
    this.partnerService
      .updateBusinessLocations({
        locations: enabled.map((r) => ({
          locationPublicId: r.location.publicId,
          primary: r.primary,
          pickupAvailable: r.pickupAvailable,
          returnAvailable: r.returnAvailable,
        })),
      })
      .subscribe({
        next: () => {
          this.message.set('Partner operating hubs updated.');
          this.loadHubs();
        },
        error: (err) => this.error.set(err?.error?.detail || 'Failed to update partner hubs.'),
      });
  }

  removeBlock(b: AvailabilityBlockDto): void {
    this.partnerService.removeBlock(b.vehiclePublicId, b.publicId).subscribe({
      next: () => {
        this.message.set('Block cancelled.');
        this.loadBlocks();
        this.loadSchedule();
      },
      error: (err) => this.error.set(err?.error?.detail || 'Failed to remove block.'),
    });
  }

  openOfflineModal(): void {
    this.showOfflineModal.set(true);
    this.modalError.set(null);
    this.selectedVehicleId = this.partnerVehicles()[0]?.publicId || '';
    const now = new Date();
    const plusTwoDays = new Date(Date.now() + 2 * 24 * 60 * 60 * 1000);
    this.offlineStart = now.toISOString().slice(0, 16);
    this.offlineEnd = plusTwoDays.toISOString().slice(0, 16);
    this.offlineCustName = '';
    this.offlineCustPhone = '';
    this.offlineRef = '';
    this.offlineReason = 'Direct hotel guest walk-in rental';
  }

  closeOfflineModal(): void {
    this.showOfflineModal.set(false);
  }

  submitOfflineBlock(): void {
    if (!this.selectedVehicleId || !this.offlineCustName || !this.offlineCustPhone) return;

    this.busyModal.set(true);
    this.modalError.set(null);

    this.portalService
      .createOfflineRental(this.selectedVehicleId, {
        startTime: new Date(this.offlineStart).toISOString(),
        endTime: new Date(this.offlineEnd).toISOString(),
        blockType: 'OFFLINE_RENTAL',
        reason: this.offlineReason || 'Direct hotel guest walk-in rental',
        customerName: this.offlineCustName,
        customerPhone: this.offlineCustPhone,
        offlineBookingReference: this.offlineRef || null,
      })
      .subscribe({
        next: () => {
          this.busyModal.set(false);
          this.showOfflineModal.set(false);
          this.message.set('Vehicle blocked for offline walk-in rental.');
          this.loadBlocks();
          this.loadSchedule();
        },
        error: (err) => {
          this.busyModal.set(false);
          this.modalError.set(
            err.error?.detail || 'Failed to create offline block. Vehicle may have conflicting reservations.'
          );
        },
      });
  }

  formatEntryType(type: string): string {
    switch (type) {
      case 'BOOKING': return 'Online Booking';
      case 'OFFLINE_RENTAL': return 'Offline Rental';
      case 'MAINTENANCE': return 'Maintenance';
      default: return type.replace(/_/g, ' ');
    }
  }

  formatBlockType(type: string): string {
    switch (type) {
      case 'OFFLINE_RENTAL': return 'Offline Rental';
      case 'MAINTENANCE': return 'Maintenance';
      case 'MANUAL_BLOCK': return 'Manual Block';
      case 'DAMAGE_REPAIR': return 'Damage Repair';
      default: return type.replace(/_/g, ' ');
    }
  }
}
