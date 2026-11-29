import { CommonModule } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { AdminManagementService } from '../../core/services/admin-management.service';
import { PlatformOverviewDto } from '../../core/models/admin.models';

@Component({
  selector: 'app-admin-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="admin-dashboard-page">
      <div class="page-head">
        <div>
          <h2>Marketplace Governance & Platform Overview</h2>
          <p class="muted">Real-time aggregated metrics across Andaman vehicle rentals, fleet compliance, financial trust and customer operations.</p>
        </div>
        <div class="actions-row">
          <button (click)="loadMetrics()" [disabled]="loading()" class="ir-btn ir-btn-outline btn-refresh">
            {{ loading() ? 'Refreshing...' : '↻ Refresh Metrics' }}
          </button>
          @if (canModerateFleet()) {
            <a routerLink="/admin/fleet" class="ir-btn ir-btn-primary">Fleet Moderation</a>
            <a routerLink="/admin/partners" class="ir-btn ir-btn-outline">Partner KYC</a>
          }
        </div>
      </div>

      @if (loading() && !metrics()) {
        <div class="ir-card pad text-center">
          <div class="spinner"></div>
          <p class="muted">Loading real-time marketplace metrics...</p>
        </div>
      }

      @if (errorMessage()) {
        <div class="alert alert-danger pad">
          {{ errorMessage() }}
        </div>
      }

      @if (metrics(); as m) {
        <!-- KPI METRICS GRID -->
        <div class="metrics-grid">
          <div class="metric-card">
            <span class="metric-title">Total Rental Revenue</span>
            <span class="metric-value">₹{{ m.financialMetrics.totalRentalRevenue | number:'1.2-2' }}</span>
            <span class="metric-sub text-teal">Commissions: ₹{{ m.financialMetrics.platformCommissionsEarned | number:'1.2-2' }}</span>
          </div>

          <div class="metric-card">
            <span class="metric-title">Active Trips</span>
            <span class="metric-value text-teal">{{ m.bookingMetrics.activeTrips }}</span>
            <span class="metric-sub">Total Bookings: {{ m.bookingMetrics.totalBookings }}</span>
          </div>

          <div class="metric-card">
            <span class="metric-title">Active Vehicles</span>
            <span class="metric-value text-navy">{{ m.vehicleMetrics.activeVehicles }}</span>
            <span class="metric-sub" [class.text-amber]="m.vehicleMetrics.pendingModeration > 0">
              Pending Moderation: {{ m.vehicleMetrics.pendingModeration }}
            </span>
          </div>

          <div class="metric-card">
            <span class="metric-title">Verified Partners</span>
            <span class="metric-value text-teal">{{ m.partnerMetrics.approvedPartners }}</span>
            <span class="metric-sub" [class.text-amber]="m.partnerMetrics.pendingVerification > 0">
              Under Review: {{ m.partnerMetrics.pendingVerification }}
            </span>
          </div>

          <div class="metric-card">
            <span class="metric-title">Active Customers</span>
            <span class="metric-value">{{ m.customerMetrics.activeCustomers }}</span>
            <span class="metric-sub">New (30d): {{ m.customerMetrics.newCustomersLast30Days }}</span>
          </div>

          <div class="metric-card">
            <span class="metric-title">Security Deposits Held</span>
            <span class="metric-value text-amber">₹{{ m.financialMetrics.grossSecurityDepositsHeld | number:'1.2-2' }}</span>
            <span class="metric-sub">Ring-Fenced Trust Liability</span>
          </div>
        </div>

        <!-- CHARTS & DISTRIBUTION SECTION -->
        <div class="analytics-row">
          <!-- Category Distribution -->
          <div class="ir-card pad breakdown-card">
            <h3 class="section-title">Fleet by Category</h3>
            <div class="distribution-list">
              @for (item of m.categoryDistribution; track item.label) {
                <div class="dist-row">
                  <div class="dist-header">
                    <span class="dist-label">{{ item.label }}</span>
                    <span class="dist-count">{{ item.count }} ({{ item.percentage }}%)</span>
                  </div>
                  <div class="dist-progress-bar">
                    <div class="dist-progress-fill" [style.width.%]="item.percentage"></div>
                  </div>
                </div>
              }
              @if (m.categoryDistribution.length === 0) {
                <p class="muted">No vehicle categories listed yet.</p>
              }
            </div>
          </div>

          <!-- Partner Status Breakdown -->
          <div class="ir-card pad breakdown-card">
            <h3 class="section-title">Partner Verification Status</h3>
            <div class="distribution-list">
              @for (item of m.verificationStatusDistribution; track item.label) {
                <div class="dist-row">
                  <div class="dist-header">
                    <span class="dist-label">
                      <span class="status-indicator" [class]="'status-' + item.label.toLowerCase()"></span>
                      {{ item.label }}
                    </span>
                    <span class="dist-count">{{ item.count }} ({{ item.percentage }}%)</span>
                  </div>
                  <div class="dist-progress-bar">
                    <div class="dist-progress-fill bg-teal" [style.width.%]="item.percentage"></div>
                  </div>
                </div>
              }
              @if (m.verificationStatusDistribution.length === 0) {
                <p class="muted">No partners registered yet.</p>
              }
            </div>
          </div>

          <!-- Popular Pickup Locations -->
          <div class="ir-card pad breakdown-card">
            <h3 class="section-title">Popular Andaman Hubs</h3>
            <div class="distribution-list">
              @for (item of m.popularPickupLocations; track item.label) {
                <div class="dist-row">
                  <div class="dist-header">
                    <span class="dist-label">📍 {{ item.label }}</span>
                    <span class="dist-count">{{ item.count }} bookings</span>
                  </div>
                  <div class="dist-progress-bar">
                    <div class="dist-progress-fill bg-amber" [style.width.%]="item.percentage"></div>
                  </div>
                </div>
              }
              @if (m.popularPickupLocations.length === 0) {
                <p class="muted">No pickup data available yet.</p>
              }
            </div>
          </div>
        </div>

        <!-- 7-DAY BOOKING TREND -->
        <div class="ir-card pad trend-card">
          <h3 class="section-title">7-Day Booking Trends</h3>
          <div class="table-responsive">
            <table class="trend-table">
              <thead>
                <tr>
                  <th>Date</th>
                  <th>New Bookings</th>
                  <th>Rental Volume</th>
                </tr>
              </thead>
              <tbody>
                @for (trend of m.bookingTrendsLast7Days; track trend.periodLabel) {
                  <tr>
                    <td><strong>{{ trend.periodLabel }}</strong></td>
                    <td>
                      <span class="trend-badge">{{ trend.count }} trips</span>
                    </td>
                    <td>₹{{ trend.amount | number:'1.2-2' }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        </div>

        <!-- QUICK MANAGEMENT MODULE SHORTCUTS -->
        <div class="ir-card pad governance-links-card">
          <h3 class="section-title">Administrative Modules</h3>
          <div class="governance-grid">
            <div class="gov-card">
              <h4>👥 Customer Management</h4>
              <p>Audit registered tourist profiles, driving licenses, booking histories, and suspend/activate accounts.</p>
              <a routerLink="/admin/customers" class="link-btn">Manage Customers &rarr;</a>
            </div>

            <div class="gov-card">
              <h4>🏢 Partner KYC & Fleets</h4>
              <p>Verify partner trade licenses, GSTIN, review onboarding documentation, and manage merchant compliance.</p>
              <a routerLink="/admin/partners" class="link-btn">Review Partners &rarr;</a>
            </div>

            <div class="gov-card">
              <h4>🚗 Fleet Moderation</h4>
              <p>Examine vehicle registration papers, commercial permits, fitness certs, and grant island listing approval.</p>
              <a routerLink="/admin/fleet" class="link-btn">Moderation Queue &rarr;</a>
            </div>

            <div class="gov-card">
              <h4>🎫 Disputes & Support</h4>
              <p>Handle tourist and partner complaints, internal staff notes, ferry delay overrides, and ticket resolution.</p>
              <a routerLink="/admin/support" class="link-btn">Support Desk &rarr;</a>
            </div>

            <div class="gov-card">
              <h4>💰 Commissions & Ledger</h4>
              <p>Monitor platform commission deductions, partner receivables, ring-fenced deposits, and payment sweeps.</p>
              <a routerLink="/admin/commissions" class="link-btn">Commission Ledger &rarr;</a>
            </div>

            <div class="gov-card">
              <h4>⚙️ System Settings</h4>
              <p>Configure island operating hours, platform convenience fee, GST rates, and cancellation refund tiers.</p>
              <a routerLink="/admin/settings" class="link-btn">System Configuration &rarr;</a>
            </div>

            <div class="gov-card">
              <h4>📜 Platform Audit Logs</h4>
              <p>Inspect immutable activity logs, correlation IDs, administrative action traces, and before/after diffs.</p>
              <a routerLink="/admin/audit-logs" class="link-btn">View Audit Logs &rarr;</a>
            </div>

            <div class="gov-card">
              <h4>🏝️ Islands & Hubs</h4>
              <p>Manage Andaman and Nicobar delivery hubs, vehicle categories, and island-specific rental boundaries.</p>
              <a routerLink="/admin/catalog-config" class="link-btn">Catalog Settings &rarr;</a>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .admin-dashboard-page { max-width: 1300px; margin: 0 auto; display: flex; flex-direction: column; gap: 1.5rem; }
    .page-head {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 1rem;
      flex-wrap: wrap;
    }
    .page-head h2 {
      font-size: 1.625rem;
      font-weight: 700;
      color: var(--ir-navy);
      margin: 0 0 0.25rem 0;
    }
    .actions-row {
      display: flex;
      gap: 0.5rem;
      align-items: center;
      flex-wrap: wrap;
    }
    .btn-refresh { cursor: pointer; padding: 0.5rem 0.85rem; }
    .metrics-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(190px, 1fr));
      gap: 1rem;
    }
    .metric-card {
      background: var(--ir-surface);
      border: 1px solid var(--ir-border);
      border-radius: var(--ir-radius-md);
      padding: 1.25rem;
      display: flex;
      flex-direction: column;
      gap: 0.35rem;
      box-shadow: var(--ir-shadow-sm);
    }
    .metric-title {
      font-size: 0.75rem;
      text-transform: uppercase;
      font-weight: 600;
      color: #64748b;
      letter-spacing: 0.04em;
    }
    .metric-value {
      font-size: 1.5rem;
      font-weight: 700;
      color: var(--ir-navy);
    }
    .metric-sub {
      font-size: 0.75rem;
      color: #64748b;
    }
    .text-teal { color: var(--ir-teal) !important; }
    .text-navy { color: var(--ir-navy) !important; }
    .text-amber { color: #d97706 !important; }
    .bg-teal { background-color: var(--ir-teal) !important; }
    .bg-amber { background-color: #d97706 !important; }

    .analytics-row {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(320px, 1fr));
      gap: 1.25rem;
    }
    .breakdown-card {
      background: var(--ir-surface);
      border: 1px solid var(--ir-border);
      border-radius: var(--ir-radius-md);
      box-shadow: var(--ir-shadow-sm);
    }
    .section-title {
      font-size: 1.05rem;
      font-weight: 700;
      color: var(--ir-navy);
      margin: 0 0 1rem 0;
      padding-bottom: 0.5rem;
      border-bottom: 1px solid var(--ir-border);
    }
    .distribution-list {
      display: flex;
      flex-direction: column;
      gap: 0.85rem;
    }
    .dist-row { display: flex; flex-direction: column; gap: 0.25rem; }
    .dist-header {
      display: flex;
      justify-content: space-between;
      font-size: 0.825rem;
      color: #334155;
    }
    .dist-label { font-weight: 500; display: flex; align-items: center; gap: 0.4rem; }
    .dist-count { font-weight: 600; color: #64748b; }
    .dist-progress-bar {
      height: 6px;
      background: #e2e8f0;
      border-radius: 999px;
      overflow: hidden;
    }
    .dist-progress-fill {
      height: 100%;
      background: var(--ir-teal);
      border-radius: 999px;
      transition: width 0.3s ease;
    }
    .status-indicator {
      display: inline-block;
      width: 8px;
      height: 8px;
      border-radius: 50%;
    }
    .status-approved { background-color: #10b981; }
    .status-under_review { background-color: #f59e0b; }
    .status-draft { background-color: #94a3b8; }
    .status-suspended { background-color: #ef4444; }
    .status-rejected { background-color: #64748b; }

    .trend-card, .governance-links-card {
      background: var(--ir-surface);
      border: 1px solid var(--ir-border);
      border-radius: var(--ir-radius-md);
      box-shadow: var(--ir-shadow-sm);
    }
    .trend-table {
      width: 100%;
      border-collapse: collapse;
      font-size: 0.875rem;
    }
    .trend-table th, .trend-table td {
      padding: 0.65rem 0.75rem;
      border-bottom: 1px solid var(--ir-border);
      text-align: left;
    }
    .trend-table th {
      background: #f8fafc;
      font-weight: 600;
      color: #475569;
      font-size: 0.8rem;
      text-transform: uppercase;
      letter-spacing: 0.03em;
    }
    .trend-badge {
      background: rgba(22, 184, 166, 0.12);
      color: var(--ir-teal);
      padding: 2px 8px;
      border-radius: 12px;
      font-weight: 600;
      font-size: 0.8rem;
    }

    .governance-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
      gap: 1rem;
    }
    .gov-card {
      background: #f8fafc;
      border: 1px solid #e2e8f0;
      border-radius: var(--ir-radius-sm);
      padding: 1.15rem;
      display: flex;
      flex-direction: column;
      gap: 0.4rem;
    }
    .gov-card h4 {
      font-size: 0.95rem;
      font-weight: 700;
      color: var(--ir-navy);
      margin: 0;
    }
    .gov-card p {
      font-size: 0.8rem;
      color: var(--ir-charcoal);
      margin: 0;
      line-height: 1.4;
      flex: 1;
    }
    .link-btn {
      color: var(--ir-teal);
      font-size: 0.8rem;
      font-weight: 700;
      text-decoration: none;
      margin-top: 0.4rem;
      display: inline-block;
    }
    .link-btn:hover { text-decoration: underline; }
    .alert-danger { background: #fef2f2; border: 1px solid #fecaca; color: #b91c1c; border-radius: 6px; }
    .spinner {
      width: 28px;
      height: 28px;
      border: 3px solid rgba(22, 184, 166, 0.2);
      border-top-color: var(--ir-teal);
      border-radius: 50%;
      animation: spin 0.8s linear infinite;
      margin: 1rem auto;
    }
    @keyframes spin { to { transform: rotate(360deg); } }
  `],
})
export class AdminDashboardComponent implements OnInit {
  private readonly authService = inject(AuthService);
  private readonly adminService = inject(AdminManagementService);

  readonly metrics = signal<PlatformOverviewDto | null>(null);
  readonly loading = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);

  readonly canModerateFleet = computed(() => {
    const roles = this.authService.currentUser()?.roles ?? [];
    return roles.includes('ROLE_SUPER_ADMIN') || roles.includes('ROLE_OPERATIONS_ADMIN');
  });

  ngOnInit(): void {
    this.loadMetrics();
  }

  loadMetrics(): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    this.adminService.getDashboardMetrics().subscribe({
      next: (data) => {
        this.metrics.set(data);
        this.loading.set(false);
      },
      error: (err) => {
        this.errorMessage.set(err?.error?.message || 'Failed to load platform overview metrics.');
        this.loading.set(false);
      },
    });
  }
}
