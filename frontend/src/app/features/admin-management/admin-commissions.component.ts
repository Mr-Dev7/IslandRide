import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminManagementService } from '../../core/services/admin-management.service';
import { CommissionRecordDto, PageResponse, PartnerCommissionSummaryDto } from '../../core/models/admin.models';

@Component({
  selector: 'app-admin-commissions',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="admin-commissions-page">
      <div class="page-head">
        <div>
          <h2>Platform Commission & Partner Settlement Ledger</h2>
          <p class="muted">Audit marketplace platform commissions, review partner earnings breakdowns, track gross volume, and monitor pending receivables.</p>
        </div>
        <div class="actions-row">
          <button (click)="loadAllData()" [disabled]="loading()" class="ir-btn ir-btn-outline">
            {{ loading() ? 'Refreshing...' : '↻ Refresh Ledger' }}
          </button>
        </div>
      </div>

      @if (errorMessage()) {
        <div class="alert alert-danger pad">{{ errorMessage() }}</div>
      }

      <!-- PARTNER SUMMARIES SECTION -->
      <div class="ir-card pad partner-summary-card">
        <h3 class="section-title">Partner Commission & Receivables Summary</h3>
        @if (summariesLoading()) {
          <div class="pad text-center">
            <div class="spinner"></div>
            <p class="muted">Loading partner-wise summaries...</p>
          </div>
        } @else if (partnerSummaries().length === 0) {
          <p class="muted">No partner commission records found.</p>
        } @else {
          <div class="table-responsive">
            <table class="ir-table">
              <thead>
                <tr>
                  <th>Partner Business</th>
                  <th>Completed Trips</th>
                  <th>Gross Volume</th>
                  <th>Platform Commission</th>
                  <th>Partner Net Payout</th>
                  <th>Current Receivable</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                @for (s of partnerSummaries(); track s.businessId) {
                  <tr>
                    <td>
                      <strong>{{ s.businessTradeName }}</strong>
                      <span class="user-subid">Partner ID #{{ s.businessId }}</span>
                    </td>
                    <td><strong>{{ s.totalBookings }}</strong></td>
                    <td>₹{{ s.totalGrossRevenue | number:'1.2-2' }}</td>
                    <td class="text-teal"><strong>₹{{ s.totalCommission | number:'1.2-2' }}</strong></td>
                    <td>₹{{ s.totalPartnerPayout | number:'1.2-2' }}</td>
                    <td>
                      <span class="receivable-pill" [class.receivable-positive]="s.currentReceivable > 0">
                        ₹{{ s.currentReceivable | number:'1.2-2' }}
                      </span>
                    </td>
                    <td>
                      <button (click)="filterByPartner(s.businessId)" class="btn-action btn-filter">
                        {{ selectedBusinessId === s.businessId ? 'Filtered' : 'Filter Ledger' }}
                      </button>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </div>

      <!-- COMMISSIONS LEDGER -->
      <div class="ir-card table-card">
        <div class="card-head pad">
          <h3 class="section-title mb-0">Commission Transaction Records</h3>
          @if (selectedBusinessId) {
            <div class="filter-indicator">
              <span>Filtered by Partner ID #{{ selectedBusinessId }}</span>
              <button (click)="clearPartnerFilter()" class="btn-clear-filter">&times; Clear Filter</button>
            </div>
          }
        </div>

        @if (ledgerLoading()) {
          <div class="pad text-center">
            <div class="spinner"></div>
            <p class="muted">Loading commission transactions...</p>
          </div>
        } @else if (commissions().length === 0) {
          <div class="pad text-center empty-state">
            <p>No commission transactions found.</p>
          </div>
        } @else {
          <div class="table-responsive">
            <table class="ir-table">
              <thead>
                <tr>
                  <th>Booking Reference</th>
                  <th>Partner</th>
                  <th>Gross Amount</th>
                  <th>Commission Rate</th>
                  <th>Platform Fee</th>
                  <th>Partner Payout</th>
                  <th>Convenience Fee</th>
                  <th>Status</th>
                  <th>Timestamp</th>
                </tr>
              </thead>
              <tbody>
                @for (c of commissions(); track c.commissionId) {
                  <tr>
                    <td>
                      <code>{{ c.bookingReference }}</code>
                    </td>
                    <td>
                      <strong>{{ c.partnerName }}</strong>
                    </td>
                    <td>₹{{ c.grossRentalAmount | number:'1.2-2' }}</td>
                    <td>{{ c.commissionRate }}%</td>
                    <td class="text-teal">
                      <strong>₹{{ c.commissionAmount | number:'1.2-2' }}</strong>
                    </td>
                    <td>₹{{ c.partnerPayoutAmount | number:'1.2-2' }}</td>
                    <td>₹{{ c.convenienceFee | number:'1.2-2' }}</td>
                    <td>
                      <span class="status-pill status-accrued">{{ c.status }}</span>
                    </td>
                    <td class="small">{{ c.createdAt | date:'short' }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>

          <!-- PAGINATION -->
          <div class="pagination-bar pad">
            <span class="small text-muted">
              Showing {{ commissions().length }} of {{ totalElements() }} records (Page {{ currentPage() + 1 }} of {{ totalPages() || 1 }})
            </span>
            <div class="pager-buttons">
              <button
                [disabled]="currentPage() === 0"
                (click)="goToPage(currentPage() - 1)"
                class="ir-btn ir-btn-outline btn-sm"
              >
                Previous
              </button>
              <button
                [disabled]="currentPage() >= totalPages() - 1"
                (click)="goToPage(currentPage() + 1)"
                class="ir-btn ir-btn-outline btn-sm"
              >
                Next
              </button>
            </div>
          </div>
        }
      </div>
    </div>
  `,
  styles: [`
    .admin-commissions-page { max-width: 1300px; margin: 0 auto; display: flex; flex-direction: column; gap: 1.5rem; }
    .page-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 1rem; flex-wrap: wrap; }
    .page-head h2 { font-size: 1.5rem; font-weight: 700; color: var(--ir-navy); margin: 0 0 0.25rem 0; }
    .partner-summary-card, .table-card { background: var(--ir-surface); border: 1px solid var(--ir-border); border-radius: var(--ir-radius-md); box-shadow: var(--ir-shadow-sm); overflow: hidden; }
    .section-title { font-size: 1.05rem; font-weight: 700; color: var(--ir-navy); margin: 0 0 1rem 0; }
    .mb-0 { margin-bottom: 0 !important; }
    .card-head { display: flex; justify-content: space-between; align-items: center; border-bottom: 1px solid var(--ir-border); flex-wrap: wrap; gap: 0.5rem; }
    .filter-indicator { display: flex; align-items: center; gap: 0.5rem; font-size: 0.8rem; background: #e0f2fe; color: #0369a1; padding: 3px 8px; border-radius: 4px; font-weight: 500; }
    .btn-clear-filter { background: none; border: none; font-size: 0.8rem; font-weight: 700; color: #0369a1; cursor: pointer; }
    .btn-clear-filter:hover { text-decoration: underline; }
    .ir-table { width: 100%; border-collapse: collapse; font-size: 0.875rem; }
    .ir-table th, .ir-table td { padding: 0.75rem 1rem; border-bottom: 1px solid var(--ir-border); text-align: left; }
    .ir-table th { background: #f8fafc; font-weight: 600; color: #475569; font-size: 0.75rem; text-transform: uppercase; letter-spacing: 0.04em; }
    .user-subid { display: block; font-size: 0.75rem; color: #94a3b8; }
    .text-teal { color: var(--ir-teal) !important; }
    .receivable-pill { font-size: 0.8rem; font-weight: 600; padding: 2px 8px; border-radius: 12px; background: #f1f5f9; color: #475569; }
    .receivable-positive { background: #dcfce7; color: #166534; }
    .status-pill { font-size: 0.75rem; font-weight: 600; padding: 2px 8px; border-radius: 12px; display: inline-block; }
    .status-accrued { background: #dbeafe; color: #1e40af; }
    .btn-action { border: 1px solid var(--ir-border); background: #fff; padding: 3px 8px; border-radius: 4px; font-size: 0.75rem; cursor: pointer; font-weight: 500; }
    .btn-filter { color: var(--ir-teal); }
    .btn-action:hover { background: #f8fafc; }
    .pagination-bar { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.5rem; background: #fafafa; }
    .pager-buttons { display: flex; gap: 0.4rem; }
    .btn-sm { padding: 0.35rem 0.65rem; font-size: 0.8rem; }
    .alert-danger { background: #fef2f2; border: 1px solid #fecaca; color: #b91c1c; border-radius: 6px; }
    .spinner { width: 28px; height: 28px; border: 3px solid rgba(22, 184, 166, 0.2); border-top-color: var(--ir-teal); border-radius: 50%; animation: spin 0.8s linear infinite; margin: 1rem auto; }
    @keyframes spin { to { transform: rotate(360deg); } }
  `],
})
export class AdminCommissionsComponent implements OnInit {
  private readonly adminService = inject(AdminManagementService);

  readonly partnerSummaries = signal<PartnerCommissionSummaryDto[]>([]);
  readonly summariesLoading = signal<boolean>(false);

  readonly commissions = signal<CommissionRecordDto[]>([]);
  readonly ledgerLoading = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);

  readonly totalElements = signal<number>(0);
  readonly totalPages = signal<number>(0);
  readonly currentPage = signal<number>(0);

  selectedBusinessId: number | null = null;

  get loading(): () => boolean {
    return () => this.summariesLoading() || this.ledgerLoading();
  }

  ngOnInit(): void {
    this.loadAllData();
  }

  loadAllData(): void {
    this.loadSummaries();
    this.loadLedger();
  }

  loadSummaries(): void {
    this.summariesLoading.set(true);
    this.adminService.getPartnerCommissionSummaries().subscribe({
      next: (data) => {
        this.partnerSummaries.set(data || []);
        this.summariesLoading.set(false);
      },
      error: () => this.summariesLoading.set(false),
    });
  }

  loadLedger(): void {
    this.ledgerLoading.set(true);
    this.errorMessage.set(null);
    this.adminService
      .listCommissions({
        businessId: this.selectedBusinessId || undefined,
        page: this.currentPage(),
        size: 15,
      })
      .subscribe({
        next: (page: PageResponse<CommissionRecordDto>) => {
          this.commissions.set(page.content || []);
          this.totalElements.set(page.totalElements || 0);
          this.totalPages.set(page.totalPages || 0);
          this.ledgerLoading.set(false);
        },
        error: (err) => {
          this.errorMessage.set(err?.error?.message || 'Failed to load commissions ledger.');
          this.ledgerLoading.set(false);
        },
      });
  }

  filterByPartner(businessId: number): void {
    this.selectedBusinessId = businessId;
    this.currentPage.set(0);
    this.loadLedger();
  }

  clearPartnerFilter(): void {
    this.selectedBusinessId = null;
    this.currentPage.set(0);
    this.loadLedger();
  }

  goToPage(page: number): void {
    this.currentPage.set(page);
    this.loadLedger();
  }
}

