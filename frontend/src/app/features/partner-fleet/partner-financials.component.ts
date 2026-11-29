import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule, CurrencyPipe, DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { PartnerPayoutService } from '../../core/services/partner-payout.service';
import {
  PartnerFinancialSummaryDto,
  PartnerLedgerEntryDto,
  PayoutRequestDto,
  PartnerBankAccountDto,
} from '../../core/models/payout.models';

@Component({
  selector: 'app-partner-financials',
  standalone: true,
  imports: [CommonModule, CurrencyPipe, DatePipe, FormsModule],
  template: `
    <div class="financials-container">
      <div class="header-row">
        <div>
          <h2>Partner Settlements & Financials</h2>
          <p class="subtitle" *ngIf="summary()">
            Business: <strong>{{ summary()?.businessName }}</strong> &bull; Currency: {{ summary()?.currency }} &bull; Primary Bank: {{ summary()?.primaryBankAccountMasked }}
          </p>
        </div>
        <div class="header-actions">
          <button class="btn btn-secondary" (click)="loadAllData()" [disabled]="loading()">
            {{ loading() ? 'Refreshing...' : 'Refresh' }}
          </button>
          <button
            class="btn btn-primary"
            (click)="openPayoutModal()"
            [disabled]="loading() || !summary()?.eligibleForPayout"
          >
            Request Payout
          </button>
          <button class="btn btn-outline" (click)="openBankModal()">
            + Add Bank Account
          </button>
        </div>
      </div>

      <div *ngIf="errorMessage()" class="alert alert-error">
        {{ errorMessage() }}
      </div>

      <div *ngIf="successMessage()" class="alert alert-success">
        {{ successMessage() }}
      </div>

      <!-- KPI Balance Cards -->
      <div *ngIf="summary() as s" class="kpi-grid">
        <div class="card kpi-card highlight">
          <span class="kpi-label">Available Payout Balance</span>
          <span class="kpi-value text-success">{{ s.availablePayoutBalance | currency:s.currency:'symbol':'1.2-2' }}</span>
          <span class="kpi-sub">
            Min Payout: {{ s.minimumPayoutAmount | currency:s.currency:'symbol':'1.2-2' }} &bull;
            {{ s.eligibleForPayout ? 'Eligible to withdraw' : 'Below min threshold or unverified' }}
          </span>
        </div>

        <div class="card kpi-card">
          <span class="kpi-label">Total Gross Earnings</span>
          <span class="kpi-value text-primary">{{ s.totalGrossEarnings | currency:s.currency:'symbol':'1.2-2' }}</span>
          <span class="kpi-sub">Gross rental bookings & extensions</span>
        </div>

        <div class="card kpi-card">
          <span class="kpi-label">Platform Commission Deducted</span>
          <span class="kpi-value text-danger">-{{ s.totalCommissionDeducted | currency:s.currency:'symbol':'1.2-2' }}</span>
          <span class="kpi-sub">Accrued marketplace commission fees</span>
        </div>

        <div class="card kpi-card">
          <span class="kpi-label">Completed Disbursements</span>
          <span class="kpi-value text-muted">{{ s.totalPayoutsCompleted | currency:s.currency:'symbol':'1.2-2' }}</span>
          <span class="kpi-sub">Disbursed to partner bank account</span>
        </div>

        <div class="card kpi-card">
          <span class="kpi-label">In-Flight Reserved Funds</span>
          <span class="kpi-value text-accent">{{ s.reservedPayoutAmount | currency:s.currency:'symbol':'1.2-2' }}</span>
          <span class="kpi-sub">Locked in pending payout requests</span>
        </div>
      </div>

      <!-- Tabs Navigation -->
      <div class="tabs-nav">
        <button
          class="tab-btn"
          [class.active]="activeTab() === 'payouts'"
          (click)="activeTab.set('payouts')"
        >
          Payout Requests ({{ payouts().length }})
        </button>
        <button
          class="tab-btn"
          [class.active]="activeTab() === 'ledger'"
          (click)="activeTab.set('ledger')"
        >
          Financial Ledger Audit Trail ({{ ledger().length }})
        </button>
        <button
          class="tab-btn"
          [class.active]="activeTab() === 'banks'"
          (click)="activeTab.set('banks')"
        >
          Bank Accounts ({{ bankAccounts().length }})
        </button>
      </div>

      <!-- Tab Content: Payout Requests -->
      <div *ngIf="activeTab() === 'payouts'" class="card table-card">
        <div class="card-header">
          <h3>Payout Requests & Status History</h3>
        </div>
        <div class="table-responsive">
          <table class="data-table">
            <thead>
              <tr>
                <th>Request ID</th>
                <th>Amount</th>
                <th>Bank Account</th>
                <th>Status</th>
                <th>UTR / Transfer Ref</th>
                <th>Requested At</th>
                <th>Completed At</th>
                <th>Notes / Reason</th>
              </tr>
            </thead>
            <tbody>
              <tr *ngFor="let p of payouts()">
                <td class="font-mono">{{ p.publicId }}</td>
                <td class="font-semibold">{{ p.amount | currency:p.currency:'symbol':'1.2-2' }}</td>
                <td>{{ p.bankName }} ({{ p.accountNumberMasked }})</td>
                <td>
                  <span class="badge" [ngClass]="p.status.toLowerCase()">{{ p.status }}</span>
                </td>
                <td class="font-mono text-muted">{{ p.bankUtrReference || '—' }}</td>
                <td>{{ p.requestedAt | date:'short' }}</td>
                <td>{{ (p.completedAt | date:'short') || '—' }}</td>
                <td>{{ p.rejectionReason || p.failureReason || p.adminNotes || '—' }}</td>
              </tr>
              <tr *ngIf="payouts().length === 0">
                <td colspan="8" class="text-center text-muted pad-md">No payout requests submitted yet.</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      <!-- Tab Content: Financial Ledger Audit Trail -->
      <div *ngIf="activeTab() === 'ledger'" class="card table-card">
        <div class="card-header">
          <h3>Immutable Financial Ledger (Double-Entry Balance Records)</h3>
        </div>
        <div class="table-responsive">
          <table class="data-table">
            <thead>
              <tr>
                <th>Entry ID</th>
                <th>Type</th>
                <th>Direction</th>
                <th>Gross</th>
                <th>Commission</th>
                <th>Net Balance Effect</th>
                <th>Description</th>
                <th>Reference</th>
                <th>Timestamp</th>
              </tr>
            </thead>
            <tbody>
              <tr *ngFor="let entry of ledger()">
                <td class="font-mono">{{ entry.publicId }}</td>
                <td><span class="badge badge-outline">{{ entry.entryType }}</span></td>
                <td>
                  <span class="direction-badge" [class.credit]="entry.direction === 'CREDIT'" [class.debit]="entry.direction === 'DEBIT'">
                    {{ entry.direction }}
                  </span>
                </td>
                <td>{{ entry.grossAmount ? (entry.grossAmount | currency:entry.currency:'symbol':'1.2-2') : '—' }}</td>
                <td>{{ entry.commissionAmount ? ('-' + (entry.commissionAmount | currency:entry.currency:'symbol':'1.2-2')) : '—' }}</td>
                <td class="font-semibold" [class.text-success]="entry.direction === 'CREDIT'" [class.text-danger]="entry.direction === 'DEBIT'">
                  {{ entry.direction === 'CREDIT' ? '+' : '-' }}{{ entry.netAmount | currency:entry.currency:'symbol':'1.2-2' }}
                </td>
                <td>{{ entry.description }}</td>
                <td class="font-mono small text-muted">{{ entry.referenceId || entry.bookingReference || '—' }}</td>
                <td>{{ entry.createdAt | date:'short' }}</td>
              </tr>
              <tr *ngIf="ledger().length === 0">
                <td colspan="9" class="text-center text-muted pad-md">No ledger transactions recorded yet.</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      <!-- Tab Content: Bank Accounts -->
      <div *ngIf="activeTab() === 'banks'" class="card table-card">
        <div class="card-header">
          <h3>Registered Partner Bank Accounts for Disbursements</h3>
        </div>
        <div class="table-responsive">
          <table class="data-table">
            <thead>
              <tr>
                <th>Bank Name</th>
                <th>Account Holder</th>
                <th>Account Number</th>
                <th>IFSC Code</th>
                <th>Branch</th>
                <th>Primary</th>
                <th>Status</th>
              </tr>
            </thead>
            <tbody>
              <tr *ngFor="let b of bankAccounts()">
                <td><strong>{{ b.bankName }}</strong></td>
                <td>{{ b.accountHolderName }}</td>
                <td class="font-mono">{{ b.accountNumberMasked }}</td>
                <td class="font-mono">{{ b.ifscCode }}</td>
                <td>{{ b.branchName || '—' }}</td>
                <td>
                  <span *ngIf="b.isPrimary" class="badge badge-success">PRIMARY</span>
                  <span *ngIf="!b.isPrimary" class="text-muted">Secondary</span>
                </td>
                <td>
                  <span class="badge badge-verified">VERIFIED</span>
                </td>
              </tr>
              <tr *ngIf="bankAccounts().length === 0">
                <td colspan="7" class="text-center text-muted pad-md">No bank accounts registered. Please add a bank account.</td>
              </tr>
            </tbody>
          </table>
        </div>
      </div>

      <!-- Modal: Request Payout -->
      <div *ngIf="showPayoutModal()" class="modal-backdrop">
        <div class="modal-card">
          <div class="modal-header">
            <h3>Request Balance Payout</h3>
            <button class="modal-close" (click)="closePayoutModal()">&times;</button>
          </div>
          <div class="modal-body">
            <p class="muted small mb-md">
              Available balance: <strong>{{ summary()?.availablePayoutBalance | currency:'INR':'symbol':'1.2-2' }}</strong>.
              Min withdrawal: <strong>{{ summary()?.minimumPayoutAmount | currency:'INR':'symbol':'1.2-2' }}</strong>.
            </p>

            <div class="form-group mb-md">
              <label>Withdrawal Amount (₹)</label>
              <input
                type="number"
                class="ir-input"
                [(ngModel)]="payoutAmount"
                [min]="summary()?.minimumPayoutAmount ?? 500"
                [max]="summary()?.availablePayoutBalance ?? 0"
                placeholder="Enter amount"
              />
            </div>

            <div class="form-group mb-md">
              <label>Disbursement Bank Account</label>
              <select class="ir-input" [(ngModel)]="selectedBankPublicId">
                <option value="">Primary Account ({{ summary()?.primaryBankAccountMasked }})</option>
                <option *ngFor="let b of bankAccounts()" [value]="b.publicId">
                  {{ b.bankName }} ({{ b.accountNumberMasked }})
                </option>
              </select>
            </div>

            <div class="form-group mb-md">
              <label>Notes (Optional)</label>
              <textarea
                class="ir-input"
                rows="2"
                [(ngModel)]="payoutNotes"
                placeholder="Optional notes for admin finance review"
              ></textarea>
            </div>
          </div>
          <div class="modal-footer">
            <button class="btn btn-secondary" (click)="closePayoutModal()">Cancel</button>
            <button class="btn btn-primary" (click)="submitPayout()" [disabled]="submittingPayout() || !payoutAmount">
              {{ submittingPayout() ? 'Submitting...' : 'Confirm Payout Request' }}
            </button>
          </div>
        </div>
      </div>

      <!-- Modal: Add Bank Account -->
      <div *ngIf="showBankModal()" class="modal-backdrop">
        <div class="modal-card">
          <div class="modal-header">
            <h3>Add Verified Bank Account</h3>
            <button class="modal-close" (click)="closeBankModal()">&times;</button>
          </div>
          <div class="modal-body">
            <div class="form-group mb-sm">
              <label>Account Holder Name</label>
              <input type="text" class="ir-input" [(ngModel)]="newBank.accountHolderName" placeholder="As per passbook/cheque" />
            </div>

            <div class="form-group mb-sm">
              <label>Account Number</label>
              <input type="password" class="ir-input" [(ngModel)]="newBank.accountNumber" placeholder="Full account number" />
            </div>

            <div class="form-group mb-sm">
              <label>IFSC Code</label>
              <input type="text" class="ir-input font-mono" [(ngModel)]="newBank.ifscCode" placeholder="e.g. SBIN0000123" />
            </div>

            <div class="form-group mb-sm">
              <label>Bank Name</label>
              <input type="text" class="ir-input" [(ngModel)]="newBank.bankName" placeholder="e.g. State Bank of India" />
            </div>

            <div class="form-group mb-sm">
              <label>Branch Name</label>
              <input type="text" class="ir-input" [(ngModel)]="newBank.branchName" placeholder="e.g. Port Blair Main" />
            </div>

            <div class="form-group-checkbox mb-sm">
              <label>
                <input type="checkbox" [(ngModel)]="newBank.isPrimary" /> Set as primary payout account
              </label>
            </div>
          </div>
          <div class="modal-footer">
            <button class="btn btn-secondary" (click)="closeBankModal()">Cancel</button>
            <button class="btn btn-primary" (click)="submitBankAccount()" [disabled]="submittingBank() || !newBank.accountNumber || !newBank.ifscCode">
              {{ submittingBank() ? 'Saving...' : 'Save Bank Account' }}
            </button>
          </div>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .financials-container { max-width: 1240px; margin: 0 auto; padding: 1.5rem; }
    .header-row { display: flex; justify-content: space-between; align-items: center; margin-bottom: 1.5rem; gap: 1rem; flex-wrap: wrap; }
    .header-row h2 { font-size: 1.625rem; font-weight: 700; color: var(--ir-navy, #0f172a); margin: 0; }
    .subtitle { color: var(--ir-muted, #64748b); font-size: 0.875rem; margin-top: 0.25rem; }
    .header-actions { display: flex; gap: 0.75rem; flex-wrap: wrap; }

    .kpi-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(210px, 1fr)); gap: 1rem; margin-bottom: 1.5rem; }
    .card { background: #ffffff; border-radius: 8px; border: 1px solid var(--ir-border, #e2e8f0); padding: 1.25rem; box-shadow: 0 1px 3px rgba(0,0,0,0.05); }
    .kpi-card { display: flex; flex-direction: column; gap: 0.35rem; }
    .kpi-card.highlight { border-color: #0284c7; background: #f0f9ff; }
    .kpi-label { font-size: 0.75rem; font-weight: 700; text-transform: uppercase; color: #64748b; letter-spacing: 0.04em; }
    .kpi-value { font-size: 1.5rem; font-weight: 700; line-height: 1.2; }
    .kpi-sub { font-size: 0.75rem; color: #64748b; }

    .text-primary { color: #0f172a; }
    .text-success { color: #059669; }
    .text-danger { color: #dc2626; }
    .text-accent { color: #d97706; }
    .text-muted { color: #64748b; }
    .font-mono { font-family: monospace; font-size: 0.8125rem; }
    .font-semibold { font-weight: 600; }

    .tabs-nav { display: flex; gap: 0.5rem; margin-bottom: 1rem; border-bottom: 1px solid #e2e8f0; padding-bottom: 0.5rem; }
    .tab-btn { padding: 0.6rem 1rem; border: none; background: transparent; font-size: 0.875rem; font-weight: 600; color: #64748b; cursor: pointer; border-radius: 6px; }
    .tab-btn.active { background: #f1f5f9; color: #0284c7; }

    .table-card { margin-bottom: 1.5rem; padding: 0; overflow: hidden; }
    .card-header { padding: 1rem 1.25rem; border-bottom: 1px solid #e2e8f0; background: #f8fafc; }
    .card-header h3 { font-size: 1.05rem; font-weight: 700; color: #0f172a; margin: 0; }
    .table-responsive { overflow-x: auto; }
    .data-table { width: 100%; border-collapse: collapse; font-size: 0.875rem; }
    .data-table th, .data-table td { padding: 0.75rem 1rem; text-align: left; border-bottom: 1px solid #e2e8f0; }
    .data-table th { background: #f8fafc; font-weight: 600; color: #475569; font-size: 0.75rem; text-transform: uppercase; letter-spacing: 0.03em; }

    .badge { display: inline-block; padding: 0.2rem 0.5rem; border-radius: 4px; font-size: 0.75rem; font-weight: 600; text-transform: uppercase; }
    .badge.pending { background: #fef3c7; color: #b45309; }
    .badge.approved { background: #e0f2fe; color: #0369a1; }
    .badge.processing { background: #ede9fe; color: #6d28d9; }
    .badge.completed { background: #d1fae5; color: #065f46; }
    .badge.rejected, .badge.failed { background: #fee2e2; color: #991b1b; }
    .badge-outline { border: 1px solid #cbd5e1; background: #f8fafc; color: #475569; }
    .badge-success { background: #d1fae5; color: #065f46; }
    .badge-verified { background: #dbeafe; color: #1e40af; }

    .direction-badge { font-weight: bold; font-size: 0.75rem; padding: 0.15rem 0.4rem; border-radius: 4px; }
    .direction-badge.credit { background: #d1fae5; color: #065f46; }
    .direction-badge.debit { background: #fee2e2; color: #991b1b; }

    .btn { padding: 0.5rem 1rem; border-radius: 6px; font-weight: 600; cursor: pointer; border: none; min-height: 38px; display: inline-flex; align-items: center; justify-content: center; font-size: 0.875rem; }
    .btn-primary { background: #0284c7; color: #ffffff; }
    .btn-primary:hover:not(:disabled) { background: #0369a1; }
    .btn-secondary { background: #f1f5f9; color: #334155; border: 1px solid #cbd5e1; }
    .btn-outline { background: #ffffff; color: #0284c7; border: 1px solid #0284c7; }
    .btn:disabled { opacity: 0.5; cursor: not-allowed; }

    .alert { padding: 0.75rem 1rem; border-radius: 6px; margin-bottom: 1rem; font-size: 0.875rem; }
    .alert-error { background: #fee2e2; color: #991b1b; }
    .alert-success { background: #d1fae5; color: #065f46; }

    .modal-backdrop { position: fixed; inset: 0; background: rgba(0,0,0,0.5); display: flex; align-items: center; justify-content: center; z-index: 1000; padding: 1rem; }
    .modal-card { background: #ffffff; border-radius: 8px; width: 100%; max-width: 480px; box-shadow: 0 20px 25px -5px rgba(0,0,0,0.2); }
    .modal-header { display: flex; justify-content: space-between; align-items: center; padding: 1rem 1.25rem; border-bottom: 1px solid #e2e8f0; }
    .modal-header h3 { margin: 0; font-size: 1.15rem; color: #0f172a; }
    .modal-close { background: none; border: none; font-size: 1.5rem; cursor: pointer; color: #64748b; }
    .modal-body { padding: 1.25rem; }
    .modal-footer { padding: 0.75rem 1.25rem; border-top: 1px solid #e2e8f0; display: flex; justify-content: flex-end; gap: 0.75rem; }
    .form-group label { display: block; font-size: 0.85rem; font-weight: 500; color: #334155; margin-bottom: 0.25rem; }
    .ir-input { width: 100%; padding: 0.55rem; border: 1px solid #cbd5e1; border-radius: 6px; font-size: 0.875rem; }
    .mb-sm { margin-bottom: 0.75rem; }
    .mb-md { margin-bottom: 1rem; }
    .pad-md { padding: 1.5rem; }
  `]
})
export class PartnerFinancialsComponent implements OnInit {
  private readonly payoutService = inject(PartnerPayoutService);

  readonly summary = signal<PartnerFinancialSummaryDto | null>(null);
  readonly payouts = signal<PayoutRequestDto[]>([]);
  readonly ledger = signal<PartnerLedgerEntryDto[]>([]);
  readonly bankAccounts = signal<PartnerBankAccountDto[]>([]);

  readonly loading = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);
  readonly activeTab = signal<'payouts' | 'ledger' | 'banks'>('payouts');

  readonly showPayoutModal = signal(false);
  readonly submittingPayout = signal(false);
  payoutAmount: number | null = null;
  selectedBankPublicId = '';
  payoutNotes = '';

  readonly showBankModal = signal(false);
  readonly submittingBank = signal(false);
  newBank = {
    accountHolderName: '',
    accountNumber: '',
    ifscCode: '',
    bankName: '',
    branchName: '',
    isPrimary: false
  };

  ngOnInit(): void {
    this.loadAllData();
  }

  loadAllData(): void {
    this.loading.set(true);
    this.errorMessage.set(null);

    this.payoutService.getFinancialSummary().subscribe({
      next: (s) => this.summary.set(s),
      error: (e) => this.errorMessage.set(e?.error?.message || 'Failed to load financial summary.')
    });

    this.payoutService.getPayoutRequests().subscribe({
      next: (p) => this.payouts.set(p.content || []),
      error: () => {}
    });

    this.payoutService.getLedgerEntries().subscribe({
      next: (l) => this.ledger.set(l.content || []),
      error: () => {}
    });

    this.payoutService.getBankAccounts().subscribe({
      next: (b) => {
        this.bankAccounts.set(b || []);
        this.loading.set(false);
      },
      error: () => this.loading.set(false)
    });
  }

  openPayoutModal(): void {
    const s = this.summary();
    this.payoutAmount = s?.availablePayoutBalance ?? 0;
    this.selectedBankPublicId = '';
    this.payoutNotes = '';
    this.showPayoutModal.set(true);
  }

  closePayoutModal(): void {
    this.showPayoutModal.set(false);
  }

  submitPayout(): void {
    if (!this.payoutAmount || this.payoutAmount <= 0) return;

    this.submittingPayout.set(true);
    this.errorMessage.set(null);
    this.successMessage.set(null);

    const idempotencyKey = 'por_' + Date.now() + '_' + Math.random().toString(36).substring(2, 8);

    this.payoutService.requestPayout({
      amount: this.payoutAmount,
      bankAccountPublicId: this.selectedBankPublicId || undefined,
      notes: this.payoutNotes || undefined
    }, idempotencyKey).subscribe({
      next: (req) => {
        this.submittingPayout.set(false);
        this.showPayoutModal.set(false);
        this.successMessage.set(`Payout request of ₹${req.amount} submitted successfully (Ref: ${req.publicId}). Balance reserved.`);
        this.loadAllData();
      },
      error: (err) => {
        this.submittingPayout.set(false);
        this.errorMessage.set(err?.error?.message || err?.error?.detail || 'Failed to submit payout request.');
      }
    });
  }

  openBankModal(): void {
    this.newBank = {
      accountHolderName: '',
      accountNumber: '',
      ifscCode: '',
      bankName: '',
      branchName: '',
      isPrimary: false
    };
    this.showBankModal.set(true);
  }

  closeBankModal(): void {
    this.showBankModal.set(false);
  }

  submitBankAccount(): void {
    this.submittingBank.set(true);
    this.errorMessage.set(null);
    this.successMessage.set(null);

    this.payoutService.addBankAccount(this.newBank).subscribe({
      next: (b) => {
        this.submittingBank.set(false);
        this.showBankModal.set(false);
        this.successMessage.set(`Bank account at ${b.bankName} added successfully.`);
        this.loadAllData();
      },
      error: (err) => {
        this.submittingBank.set(false);
        this.errorMessage.set(err?.error?.message || err?.error?.detail || 'Failed to add bank account.');
      }
    });
  }
}
