import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { PartnerPortalService } from '../../core/services/partner-portal.service';
import { BookingExtensionDto } from '../../core/models/partner.models';

@Component({
  selector: 'app-partner-extensions',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="extensions-page">
      <div class="page-header">
        <div>
          <h2>Booking Extension Requests</h2>
          <p class="muted">
            Review tourist requests to extend active or confirmed rental durations. Approvals automatically recalculate rental pricing and extend vehicle reservations.
          </p>
        </div>
        <div class="filter-pills">
          <button
            class="pill-btn"
            [class.active]="filterStatus() === ''"
            (click)="setFilter('')"
          >
            All
          </button>
          <button
            class="pill-btn"
            [class.active]="filterStatus() === 'PENDING'"
            (click)="setFilter('PENDING')"
          >
            Pending Review
          </button>
          <button
            class="pill-btn"
            [class.active]="filterStatus() === 'APPROVED'"
            (click)="setFilter('APPROVED')"
          >
            Approved
          </button>
          <button
            class="pill-btn"
            [class.active]="filterStatus() === 'REJECTED'"
            (click)="setFilter('REJECTED')"
          >
            Rejected
          </button>
        </div>
      </div>

      <!-- Loading State -->
      @if (loading()) {
        <div class="state-card">
          <div class="spinner"></div>
          <p>Loading rental extension requests...</p>
        </div>
      }

      <!-- Error State -->
      @if (error()) {
        <div class="alert-banner alert-critical">
          <span>{{ error() }}</span>
          <button class="ir-btn ir-btn-sm ir-btn-outline" (click)="loadExtensions()">Retry</button>
        </div>
      }

      <!-- Action Feedback -->
      @if (actionSuccess()) {
        <div class="alert-banner alert-success">
          {{ actionSuccess() }}
        </div>
      }

      @if (!loading() && extensions().length === 0) {
        <div class="state-card empty-card">
          <p class="muted">No extension requests found matching current filter.</p>
        </div>
      }

      <!-- Extensions List -->
      @if (!loading() && extensions().length > 0) {
        <div class="extensions-grid">
          @for (ext of extensions(); track ext.publicId) {
            <div class="ext-card" [class.ext-pending]="ext.status === 'PENDING'">
              <div class="ext-card-header">
                <div>
                  <span class="booking-ref">Booking Ref:</span>
                  <a [routerLink]="['/partner/bookings', ext.bookingPublicId]" class="booking-link">
                    {{ ext.bookingPublicId }}
                  </a>
                </div>
                <span class="badge-status" [ngClass]="'status-' + ext.status.toLowerCase()">
                  {{ ext.status }}
                </span>
              </div>

              <div class="ext-time-row">
                <div class="time-block">
                  <span class="time-label">Original Return</span>
                  <span class="time-val">{{ ext.originalEndTime | date:'medium' }}</span>
                </div>
                <div class="time-arrow">➔</div>
                <div class="time-block">
                  <span class="time-label">Requested Return</span>
                  <span class="time-val highlight-time">{{ ext.requestedEndTime | date:'medium' }}</span>
                </div>
              </div>

              <div class="ext-metrics-row">
                <div class="metric-item">
                  <span class="m-label">Additional Duration</span>
                  <span class="m-val">{{ ext.additionalHours }} Hours</span>
                </div>
                <div class="metric-item">
                  <span class="m-label">Additional Pricing Quote</span>
                  <span class="m-val val-price">₹{{ ext.additionalPrice | number:'1.2-2' }}</span>
                </div>
                <div class="metric-item">
                  <span class="m-label">Requested On</span>
                  <span class="m-val">{{ ext.createdAt | date:'short' }}</span>
                </div>
              </div>

              @if (ext.notes) {
                <div class="notes-box">
                  <strong>Tourist Reason:</strong> "{{ ext.notes }}"
                </div>
              }

              @if (ext.rejectionReason) {
                <div class="rejection-box">
                  <strong>Partner Reason for Rejection:</strong> {{ ext.rejectionReason }}
                </div>
              }

              <!-- Actions for Pending Requests -->
              @if (ext.status === 'PENDING') {
                <div class="ext-actions-row">
                  <button
                    class="ir-btn ir-btn-teal"
                    [disabled]="acting()"
                    (click)="approve(ext.publicId)"
                  >
                    Approve Extension
                  </button>
                  <button
                    class="ir-btn ir-btn-outline-danger"
                    [disabled]="acting()"
                    (click)="promptReject(ext.publicId)"
                  >
                    Reject Request
                  </button>
                </div>
              }
            </div>
          }
        </div>
      }

      <!-- Rejection Modal -->
      @if (rejectingId()) {
        <div class="modal-backdrop">
          <div class="modal-card">
            <h3>Reject Extension Request</h3>
            <p class="muted">
              Please specify the operational reason why this duration extension cannot be accommodated (e.g. vehicle already booked for subsequent pickup, scheduled maintenance, etc.).
            </p>
            <div class="form-group">
              <label>Rejection Reason *</label>
              <textarea
                [(ngModel)]="rejectionText"
                rows="3"
                class="ir-textarea"
                placeholder="Explain why the extension cannot be approved..."
              ></textarea>
            </div>
            <div class="modal-actions">
              <button class="ir-btn ir-btn-outline" (click)="cancelReject()">Cancel</button>
              <button
                class="ir-btn ir-btn-danger"
                [disabled]="!rejectionText.trim() || acting()"
                (click)="confirmReject()"
              >
                Confirm Rejection
              </button>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .extensions-page {
      max-width: 1100px;
      margin: 0 auto;
      display: flex;
      flex-direction: column;
      gap: 1.5rem;
    }
    .page-header {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 1rem;
      flex-wrap: wrap;
    }
    .page-header h2 {
      font-size: 1.625rem;
      font-weight: 700;
      color: var(--ir-navy);
      margin: 0 0 0.25rem 0;
    }
    .filter-pills {
      display: flex;
      gap: 0.5rem;
      background: #e2e8f0;
      padding: 0.25rem;
      border-radius: 9999px;
    }
    .pill-btn {
      border: none;
      background: transparent;
      padding: 0.4rem 0.85rem;
      border-radius: 9999px;
      font-size: 0.8rem;
      font-weight: 600;
      cursor: pointer;
      color: #475569;
    }
    .pill-btn.active {
      background: #ffffff;
      color: var(--ir-navy);
      box-shadow: 0 1px 3px rgba(0,0,0,0.1);
    }
    .extensions-grid {
      display: flex;
      flex-direction: column;
      gap: 1rem;
    }
    .ext-card {
      background: var(--ir-surface);
      border: 1px solid var(--ir-border);
      border-radius: var(--ir-radius-md);
      padding: 1.25rem 1.5rem;
      box-shadow: var(--ir-shadow-sm);
      display: flex;
      flex-direction: column;
      gap: 0.85rem;
    }
    .ext-pending {
      border-left: 4px solid var(--ir-teal);
    }
    .ext-card-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
    .booking-ref { font-size: 0.85rem; color: var(--ir-muted); margin-right: 0.4rem; }
    .booking-link { font-weight: 700; color: var(--ir-teal); text-decoration: none; }
    .booking-link:hover { text-decoration: underline; }
    .badge-status {
      padding: 0.2rem 0.6rem;
      border-radius: 9999px;
      font-size: 0.75rem;
      font-weight: 700;
    }
    .status-pending { background: #fef9c3; color: #854d0e; }
    .status-approved { background: #dcfce7; color: #15803d; }
    .status-rejected { background: #fee2e2; color: #b91c1c; }
    .status-expired { background: #f1f5f9; color: #64748b; }
    .status-cancelled { background: #f1f5f9; color: #64748b; }
    .ext-time-row {
      display: flex;
      align-items: center;
      gap: 1rem;
      background: #f8fafc;
      padding: 0.75rem 1rem;
      border-radius: 6px;
      flex-wrap: wrap;
    }
    .time-block { display: flex; flex-direction: column; gap: 0.15rem; }
    .time-label { font-size: 0.75rem; color: var(--ir-muted); font-weight: 600; text-transform: uppercase; }
    .time-val { font-size: 0.95rem; font-weight: 600; color: var(--ir-navy); }
    .highlight-time { color: var(--ir-teal); }
    .time-arrow { font-size: 1.25rem; color: var(--ir-muted); }
    .ext-metrics-row {
      display: flex;
      gap: 2rem;
      flex-wrap: wrap;
    }
    .metric-item { display: flex; flex-direction: column; gap: 0.15rem; }
    .m-label { font-size: 0.75rem; color: var(--ir-muted); font-weight: 600; text-transform: uppercase; }
    .m-val { font-size: 1rem; font-weight: 700; color: var(--ir-navy); }
    .val-price { color: #15803d; }
    .notes-box {
      font-size: 0.85rem;
      background: #f0fdf4;
      border: 1px solid #bbf7d0;
      padding: 0.6rem 0.85rem;
      border-radius: 6px;
      color: #166534;
    }
    .rejection-box {
      font-size: 0.85rem;
      background: #fef2f2;
      border: 1px solid #fecaca;
      padding: 0.6rem 0.85rem;
      border-radius: 6px;
      color: #991b1b;
    }
    .ext-actions-row {
      display: flex;
      gap: 0.75rem;
      margin-top: 0.5rem;
    }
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
    .ir-btn-outline-danger {
      border: 1px solid #ef4444;
      background: transparent;
      color: #ef4444;
      padding: 0.5rem 1rem;
      border-radius: 6px;
      font-weight: 600;
      cursor: pointer;
    }
    .ir-btn-outline-danger:hover:not(:disabled) { background: #fee2e2; }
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
      max-width: 500px;
      box-shadow: var(--ir-shadow-lg);
      display: flex;
      flex-direction: column;
      gap: 1rem;
    }
    .modal-card h3 { margin: 0; color: var(--ir-navy); }
    .ir-textarea {
      width: 100%;
      padding: 0.5rem;
      border: 1px solid #cbd5e1;
      border-radius: 6px;
      font-family: inherit;
    }
    .modal-actions {
      display: flex;
      justify-content: flex-end;
      gap: 0.5rem;
    }
    .alert-banner {
      padding: 0.75rem 1rem;
      border-radius: 6px;
      display: flex;
      justify-content: space-between;
      align-items: center;
      font-size: 0.875rem;
    }
    .alert-critical { background: #fee2e2; color: #991b1b; }
    .alert-success { background: #dcfce7; color: #166534; }
    .state-card {
      background: #ffffff;
      padding: 3rem;
      text-align: center;
      border-radius: 8px;
      border: 1px solid var(--ir-border);
    }
    .spinner {
      width: 32px;
      height: 32px;
      border: 3px solid #cbd5e1;
      border-top-color: var(--ir-teal);
      border-radius: 50%;
      animation: spin 0.8s linear infinite;
      margin: 0 auto 1rem;
    }
    @keyframes spin { to { transform: rotate(360deg); } }
  `],
})
export class PartnerExtensionsComponent implements OnInit {
  private readonly portalService = inject(PartnerPortalService);

  extensions = signal<BookingExtensionDto[]>([]);
  loading = signal<boolean>(true);
  error = signal<string | null>(null);
  filterStatus = signal<string>('PENDING');
  actionSuccess = signal<string | null>(null);

  acting = signal<boolean>(false);
  rejectingId = signal<string | null>(null);
  rejectionText = '';

  ngOnInit(): void {
    this.loadExtensions();
  }

  setFilter(status: string): void {
    this.filterStatus.set(status);
    this.loadExtensions();
  }

  loadExtensions(): void {
    this.loading.set(true);
    this.error.set(null);
    this.portalService.listExtensions(this.filterStatus()).subscribe({
      next: (list) => {
        this.extensions.set(list);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(err.error?.detail || 'Failed to load extension requests.');
        this.loading.set(false);
      },
    });
  }

  approve(publicId: string): void {
    if (!confirm('Approve this extension request? Vehicle calendar and price will be updated.')) {
      return;
    }
    this.acting.set(true);
    this.portalService.approveExtension(publicId).subscribe({
      next: (updated) => {
        this.acting.set(false);
        this.actionSuccess.set(`Extension approved for booking ${updated.bookingPublicId}.`);
        this.loadExtensions();
      },
      error: (err) => {
        this.acting.set(false);
        alert(err.error?.detail || 'Failed to approve extension.');
      },
    });
  }

  promptReject(publicId: string): void {
    this.rejectingId.set(publicId);
    this.rejectionText = '';
  }

  cancelReject(): void {
    this.rejectingId.set(null);
    this.rejectionText = '';
  }

  confirmReject(): void {
    const id = this.rejectingId();
    if (!id || !this.rejectionText.trim()) return;

    this.acting.set(true);
    this.portalService.rejectExtension(id, this.rejectionText.trim()).subscribe({
      next: (updated) => {
        this.acting.set(false);
        this.rejectingId.set(null);
        this.rejectionText = '';
        this.actionSuccess.set(`Extension rejected for booking ${updated.bookingPublicId}.`);
        this.loadExtensions();
      },
      error: (err) => {
        this.acting.set(false);
        alert(err.error?.detail || 'Failed to reject extension.');
      },
    });
  }
}

