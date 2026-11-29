import { CommonModule } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { PartnerPortalService } from '../../core/services/partner-portal.service';
import { PartnerDashboardSummaryDto } from '../../core/models/partner.models';

@Component({
  selector: 'app-partner-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="dashboard-page">
      <!-- Loading State -->
      @if (loading()) {
        <div class="state-card loading-state">
          <div class="spinner"></div>
          <p>Loading partner operations console...</p>
        </div>
      }

      <!-- Error State -->
      @if (error()) {
        <div class="state-card error-state">
          <p class="error-msg">{{ error() }}</p>
          <button class="ir-btn ir-btn-outline" (click)="loadDashboard()">Retry</button>
        </div>
      }

      @if (!loading() && summary(); as s) {
        <!-- Top Operations Head -->
        <div class="ir-card pad header-card">
          <div class="page-head">
            <div>
              <div class="biz-title-row">
                <h2>{{ s.business.businessName }}</h2>
                <span
                  class="badge-status"
                  [ngClass]="'status-' + s.business.verificationStatus.toLowerCase()"
                >
                  {{ s.business.verificationStatus }}
                </span>
                @if (s.business.autoApprovalEnabled) {
                  <span class="badge-pill auto-approval-pill">⚡ Instant Booking Mode</span>
                }
              </div>
              <p class="muted">
                Commission Rate: {{ s.business.commissionRatePercentage }}% | Legal Entity: {{ s.business.legalName || 'N/A' }}
              </p>
            </div>
            <div class="actions-row">
              <a routerLink="/partner/fleet" class="ir-btn ir-btn-primary">Manage Fleet</a>
              @if (canWrite()) {
                <a routerLink="/partner/fleet/new" class="ir-btn ir-btn-outline">+ Add Vehicle</a>
              }
              <a routerLink="/partner/calendar" class="ir-btn ir-btn-outline">Calendar & Hubs</a>
              <a routerLink="/partner/profile" class="ir-btn ir-btn-outline">Business Profile & KYC</a>
            </div>
          </div>

          <!-- Actionable Alerts -->
          @if (s.alerts && s.alerts.length > 0) {
            <div class="alerts-container">
              @for (alert of s.alerts; track alert.title) {
                <div class="alert-banner" [ngClass]="'alert-' + alert.alertType.toLowerCase()">
                  <div class="alert-content">
                    <strong>{{ alert.title }}</strong>: {{ alert.message }}
                  </div>
                  <a [routerLink]="alert.actionUrl" class="alert-action-btn">Take Action →</a>
                </div>
              }
            </div>
          }

          <!-- Business & Verification Status Notice if not approved -->
          @if (s.business.verificationStatus !== 'APPROVED') {
            <div class="verification-notice">
              <span class="notice-icon">ℹ️</span>
              <div class="notice-text">
                <strong>Account Status: {{ s.business.verificationStatus }}</strong>
                @if (s.business.verificationStatus === 'DRAFT') {
                  <span> — Please upload your Trade License and PAN card in your Business Profile to submit for review.</span>
                } @else if (s.business.verificationStatus === 'UNDER_REVIEW') {
                  <span> — Your documents are currently being moderated by IslandRide administration.</span>
                } @else if (s.business.verificationStatus === 'REJECTED') {
                  <span> — Some documents were rejected. Please review feedback and resubmit corrected files.</span>
                }
              </div>
              <a routerLink="/partner/profile" class="ir-btn ir-btn-sm ir-btn-outline">Review Documents</a>
            </div>
          }
        </div>

        <!-- Section: Fleet & Vehicle Metrics -->
        <div class="section-title">
          <h3>Fleet Health & Inventory</h3>
          <a routerLink="/partner/fleet" class="view-link">View all {{ s.fleet.totalVehicles }} vehicles →</a>
        </div>
        <div class="kpi-grid">
          <div class="kpi-card">
            <span class="kpi-label">Active / Live</span>
            <span class="kpi-value val-teal">{{ s.fleet.activeVehicles }}</span>
            <span class="kpi-sub">Bookable by tourists</span>
          </div>
          <div class="kpi-card">
            <span class="kpi-label">Under Review</span>
            <span class="kpi-value val-navy">{{ s.fleet.pendingReviewVehicles }}</span>
            <span class="kpi-sub">Awaiting moderation</span>
          </div>
          <div class="kpi-card">
            <span class="kpi-label">Paused / Hidden</span>
            <span class="kpi-value">{{ s.fleet.pausedVehicles }}</span>
            <span class="kpi-sub">Temporarily unlisted</span>
          </div>
          <div class="kpi-card">
            <span class="kpi-label">In Maintenance</span>
            <span class="kpi-value val-coral">{{ s.fleet.maintenanceVehicles }}</span>
            <span class="kpi-sub">Blocked for service</span>
          </div>
          <div class="kpi-card">
            <span class="kpi-label">Expiring Docs (30d)</span>
            <span class="kpi-value" [class.val-coral]="s.fleet.expiringDocumentsCount > 0">{{ s.fleet.expiringDocumentsCount }}</span>
            <span class="kpi-sub">RC / Insurance / Permits</span>
          </div>
        </div>

        <!-- Section: Bookings & Operations -->
        <div class="section-title">
          <h3>Rentals & Handovers</h3>
          <a routerLink="/partner/bookings" class="view-link">Manage bookings →</a>
        </div>
        <div class="kpi-grid">
          <div class="kpi-card" [class.highlight-card]="s.bookings.pendingApprovalCount > 0">
            <span class="kpi-label">Pending Approval</span>
            <span class="kpi-value val-coral">{{ s.bookings.pendingApprovalCount }}</span>
            <span class="kpi-sub">Requires confirmation</span>
          </div>
          <div class="kpi-card">
            <span class="kpi-label">Upcoming Pickups</span>
            <span class="kpi-value val-teal">{{ s.bookings.confirmedUpcomingCount }}</span>
            <span class="kpi-sub">Ready for handover</span>
          </div>
          <div class="kpi-card">
            <span class="kpi-label">Active Ongoing</span>
            <span class="kpi-value val-navy">{{ s.bookings.activeOngoingCount }}</span>
            <span class="kpi-sub">Vehicles on road</span>
          </div>
          <div class="kpi-card">
            <span class="kpi-label">Completed</span>
            <span class="kpi-value">{{ s.bookings.completedCount }}</span>
            <span class="kpi-sub">Past successful rentals</span>
          </div>
          <div class="kpi-card" [class.highlight-card]="s.bookings.pendingExtensionRequestsCount > 0">
            <span class="kpi-label">Extension Requests</span>
            <span class="kpi-value val-coral">{{ s.bookings.pendingExtensionRequestsCount }}</span>
            <span class="kpi-sub">
              <a routerLink="/partner/extensions" class="sub-link">Review extensions</a>
            </span>
          </div>
        </div>

        <!-- Section: Availability & Offline Rentals -->
        <div class="section-title">
          <h3>Availability & Walk-in Blocks</h3>
          <a routerLink="/partner/calendar" class="view-link">Schedule calendar →</a>
        </div>
        <div class="kpi-grid">
          <div class="kpi-card">
            <span class="kpi-label">Offline Walk-in Rentals</span>
            <span class="kpi-value val-navy">{{ s.availability.totalOfflineBlocksCount }}</span>
            <span class="kpi-sub">Direct hotel & offline bookings</span>
          </div>
          <div class="kpi-card">
            <span class="kpi-label">Scheduled Maintenance</span>
            <span class="kpi-value">{{ s.availability.activeMaintenanceCount }}</span>
            <span class="kpi-sub">Servicing & repairs</span>
          </div>
        </div>

        <!-- Section: Financial Overview -->
        <div class="section-title">
          <h3>Financial Performance</h3>
          <a routerLink="/partner/financials" class="view-link">Detailed payout ledger →</a>
        </div>
        <div class="kpi-grid">
          <div class="kpi-card financial-card">
            <span class="kpi-label">Gross Bookings</span>
            <span class="kpi-value">₹{{ s.financials.grossBookingsAmount | number:'1.2-2' }}</span>
            <span class="kpi-sub">Total rental volume</span>
          </div>
          <div class="kpi-card financial-card">
            <span class="kpi-label">Platform Fee</span>
            <span class="kpi-value muted-val">₹{{ s.financials.platformCommissionAmount | number:'1.2-2' }}</span>
            <span class="kpi-sub">IslandRide commission</span>
          </div>
          <div class="kpi-card financial-card">
            <span class="kpi-label">Net Partner Earnings</span>
            <span class="kpi-value val-teal">₹{{ s.financials.netPartnerEarningsAmount | number:'1.2-2' }}</span>
            <span class="kpi-sub">Net revenue realized</span>
          </div>
          <div class="kpi-card financial-card">
            <span class="kpi-label">Pending Payout</span>
            <span class="kpi-value val-navy">₹{{ s.financials.pendingSettlementAmount | number:'1.2-2' }}</span>
            <span class="kpi-sub">Scheduled for bank transfer</span>
          </div>
          <div class="kpi-card financial-card">
            <span class="kpi-label">Balance Due / Receivables</span>
            <span class="kpi-value">₹{{ s.financials.receivablesOutstandingAmount | number:'1.2-2' }}</span>
            <span class="kpi-sub">Cash at counter pickups</span>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .dashboard-page { max-width: 1200px; margin: 0 auto; display: flex; flex-direction: column; gap: 1.5rem; }
    .header-card {
      background: var(--ir-surface);
      border: 1px solid var(--ir-border);
      border-radius: var(--ir-radius-md);
      box-shadow: var(--ir-shadow-sm);
    }
    .page-head {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      margin-bottom: 1rem;
      gap: 1rem;
      flex-wrap: wrap;
    }
    .biz-title-row {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      flex-wrap: wrap;
    }
    .biz-title-row h2 {
      font-size: 1.75rem;
      font-weight: 700;
      color: var(--ir-navy);
      margin: 0;
    }
    .badge-status {
      display: inline-block;
      padding: 0.25rem 0.65rem;
      border-radius: 9999px;
      font-size: 0.75rem;
      font-weight: 700;
      letter-spacing: 0.03em;
    }
    .status-approved { background: #dcfce7; color: #15803d; }
    .status-under_review { background: #fef9c3; color: #854d0e; }
    .status-draft { background: #f1f5f9; color: #475569; }
    .status-rejected { background: #fee2e2; color: #b91c1c; }
    .auto-approval-pill {
      background: #e0f2fe;
      color: #0369a1;
      font-size: 0.75rem;
      font-weight: 600;
      padding: 0.25rem 0.5rem;
      border-radius: 4px;
    }
    .actions-row {
      display: flex;
      gap: 0.5rem;
      align-items: center;
      flex-wrap: wrap;
    }
    .alerts-container {
      display: flex;
      flex-direction: column;
      gap: 0.5rem;
      margin-top: 1rem;
    }
    .alert-banner {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 0.75rem 1rem;
      border-radius: var(--ir-radius-sm);
      font-size: 0.875rem;
      gap: 1rem;
    }
    .alert-critical { background: #fee2e2; border: 1px solid #fca5a5; color: #991b1b; }
    .alert-warning { background: #fef3c7; border: 1px solid #fde68a; color: #92400e; }
    .alert-info { background: #e0f2fe; border: 1px solid #bae6fd; color: #075985; }
    .alert-action-btn {
      font-weight: 600;
      text-decoration: underline;
      white-space: nowrap;
      color: inherit;
    }
    .verification-notice {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      background: #fffbeb;
      border: 1px solid #fef3c7;
      border-radius: var(--ir-radius-sm);
      padding: 0.75rem 1rem;
      margin-top: 1rem;
      font-size: 0.875rem;
      color: #78350f;
    }
    .section-title {
      display: flex;
      justify-content: space-between;
      align-items: baseline;
      margin-top: 0.5rem;
    }
    .section-title h3 {
      font-size: 1.125rem;
      font-weight: 700;
      color: var(--ir-navy);
      margin: 0;
    }
    .view-link {
      font-size: 0.85rem;
      color: var(--ir-teal);
      font-weight: 600;
      text-decoration: none;
    }
    .view-link:hover { text-decoration: underline; }
    .kpi-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(210px, 1fr));
      gap: 1rem;
    }
    .kpi-card {
      background: var(--ir-surface);
      border: 1px solid var(--ir-border);
      border-radius: var(--ir-radius-sm);
      padding: 1.25rem;
      display: flex;
      flex-direction: column;
      gap: 0.35rem;
      box-shadow: var(--ir-shadow-sm);
    }
    .highlight-card {
      border: 1.5px solid var(--ir-coral);
      background: #fffafa;
    }
    .financial-card {
      background: #f8fafc;
    }
    .kpi-label {
      font-size: 0.75rem;
      font-weight: 700;
      text-transform: uppercase;
      letter-spacing: 0.04em;
      color: var(--ir-muted);
    }
    .kpi-value {
      font-size: 1.625rem;
      font-weight: 800;
      color: var(--ir-navy);
    }
    .val-teal { color: var(--ir-teal); }
    .val-navy { color: var(--ir-navy); }
    .val-coral { color: var(--ir-coral); }
    .muted-val { color: #64748b; }
    .kpi-sub {
      font-size: 0.75rem;
      color: var(--ir-muted);
    }
    .sub-link { color: var(--ir-coral); font-weight: 600; }
    .state-card {
      background: var(--ir-surface);
      padding: 2.5rem;
      text-align: center;
      border-radius: var(--ir-radius-md);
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
    .error-msg { color: #b91c1c; font-weight: 600; margin-bottom: 1rem; }
  `],
})
export class PartnerDashboardComponent implements OnInit {
  private readonly portalService = inject(PartnerPortalService);
  private readonly authService = inject(AuthService);

  summary = signal<PartnerDashboardSummaryDto | null>(null);
  loading = signal<boolean>(true);
  error = signal<string | null>(null);

  readonly canWrite = computed(() => {
    const roles = this.authService.currentUser()?.roles ?? [];
    const hasRole = roles.includes('ROLE_PARTNER_OWNER') || roles.includes('ROLE_PARTNER_MANAGER');
    return hasRole && this.summary()?.business.verificationStatus === 'APPROVED';
  });

  ngOnInit(): void {
    this.loadDashboard();
  }

  loadDashboard(): void {
    this.loading.set(true);
    this.error.set(null);
    this.portalService.getDashboard().subscribe({
      next: (data) => {
        this.summary.set(data);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(err.error?.detail || 'Unable to load partner dashboard data.');
        this.loading.set(false);
      },
    });
  }
}
