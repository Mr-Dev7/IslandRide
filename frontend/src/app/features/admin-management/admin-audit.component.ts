import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminManagementService } from '../../core/services/admin-management.service';
import { AuditLogDto, PageResponse } from '../../core/models/admin.models';

@Component({
  selector: 'app-admin-audit',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="admin-audit-page">
      <div class="page-head">
        <div>
          <h2>Platform Audit Logs & Administrative Traces</h2>
          <p class="muted">Immutable forensic audit trail tracking all governance actions, status changes, privilege executions, and parameter modifications.</p>
        </div>
      </div>

      <!-- FILTER & SEARCH BAR -->
      <div class="ir-card pad filter-bar">
        <div class="filter-inputs">
          <input
            type="text"
            [(ngModel)]="searchQuery"
            (keyup.enter)="applyFilters()"
            placeholder="Search by correlation ID, actor email, or entity ID..."
            class="ir-input search-input"
          />

          <select [(ngModel)]="entityFilter" (change)="applyFilters()" class="ir-input filter-select">
            <option value="">All Entities</option>
            <option value="User">User</option>
            <option value="Business">Business</option>
            <option value="Vehicle">Vehicle</option>
            <option value="Booking">Booking</option>
            <option value="SupportTicket">SupportTicket</option>
            <option value="SystemSetting">SystemSetting</option>
          </select>

          <select [(ngModel)]="actionFilter" (change)="applyFilters()" class="ir-input filter-select">
            <option value="">All Actions</option>
            <option value="UPDATE_CUSTOMER_STATUS">UPDATE_CUSTOMER_STATUS</option>
            <option value="VERIFY_BUSINESS">VERIFY_BUSINESS</option>
            <option value="SUSPEND_BUSINESS">SUSPEND_BUSINESS</option>
            <option value="REACTIVATE_BUSINESS">REACTIVATE_BUSINESS</option>
            <option value="UPDATE_SYSTEM_SETTING">UPDATE_SYSTEM_SETTING</option>
            <option value="UPDATE_SUPPORT_TICKET_STATUS">UPDATE_SUPPORT_TICKET_STATUS</option>
            <option value="APPROVE_VEHICLE">APPROVE_VEHICLE</option>
            <option value="REJECT_VEHICLE">REJECT_VEHICLE</option>
            <option value="DISRUPTION_OVERRIDE">DISRUPTION_OVERRIDE</option>
          </select>

          <button (click)="applyFilters()" class="ir-btn ir-btn-primary">Filter</button>
          @if (searchQuery || entityFilter || actionFilter) {
            <button (click)="resetFilters()" class="ir-btn ir-btn-outline">Reset</button>
          }
        </div>
      </div>

      @if (errorMessage()) {
        <div class="alert alert-danger pad">{{ errorMessage() }}</div>
      }

      <!-- AUDIT LOGS TABLE -->
      <div class="ir-card table-card">
        @if (loading()) {
          <div class="pad text-center">
            <div class="spinner"></div>
            <p class="muted">Loading platform audit logs...</p>
          </div>
        } @else if (logs().length === 0) {
          <div class="pad text-center empty-state">
            <p>No audit trail records found matching criteria.</p>
          </div>
        } @else {
          <div class="table-responsive">
            <table class="ir-table">
              <thead>
                <tr>
                  <th>Timestamp</th>
                  <th>Action</th>
                  <th>Entity</th>
                  <th>Actor Email</th>
                  <th>Correlation ID</th>
                  <th>IP Address</th>
                  <th>Payload</th>
                </tr>
              </thead>
              <tbody>
                @for (log of logs(); track log.id) {
                  <tr>
                    <td class="small text-nowrap">
                      {{ log.createdAt | date:'short' }}
                    </td>
                    <td>
                      <span class="action-pill">{{ log.action }}</span>
                    </td>
                    <td>
                      <strong>{{ log.entityName }}</strong>
                      <div class="small text-muted">ID: <code>{{ log.entityId }}</code></div>
                    </td>
                    <td>
                      <div class="actor-email">{{ log.userEmail || 'System Process' }}</div>
                      @if (log.userId) {
                        <div class="small text-muted">User #{{ log.userId }}</div>
                      }
                    </td>
                    <td>
                      @if (log.correlationId) {
                        <code class="corr-id" title="{{ log.correlationId }}">{{ log.correlationId | slice:0:16 }}...</code>
                      } @else {
                        <span class="text-muted">—</span>
                      }
                    </td>
                    <td class="small">{{ log.ipAddress || '—' }}</td>
                    <td>
                      @if (log.oldValue || log.newValue) {
                        <button (click)="openDiffModal(log)" class="btn-action btn-inspect">
                          Inspect Diff
                        </button>
                      } @else {
                        <span class="text-muted small">No payload</span>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>

          <!-- PAGINATION -->
          <div class="pagination-bar pad">
            <span class="small text-muted">
              Showing {{ logs().length }} of {{ totalElements() }} audit records (Page {{ currentPage() + 1 }} of {{ totalPages() || 1 }})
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

      <!-- PAYLOAD DIFF MODAL -->
      @if (selectedLog()) {
        <div class="modal-backdrop" (click)="closeDiffModal()">
          <div class="modal-card modal-lg" (click)="$event.stopPropagation()">
            <div class="modal-header">
              <div>
                <span class="action-pill">{{ selectedLog()!.action }}</span>
                <h3>Audit Inspection — {{ selectedLog()!.entityName }} #{{ selectedLog()!.entityId }}</h3>
              </div>
              <button (click)="closeDiffModal()" class="btn-close">&times;</button>
            </div>
            <div class="modal-body">
              <div class="meta-row">
                <div><strong>Actor:</strong> {{ selectedLog()!.userEmail || 'System' }}</div>
                <div><strong>Timestamp:</strong> {{ selectedLog()!.createdAt | date:'medium' }}</div>
                <div><strong>Correlation ID:</strong> <code>{{ selectedLog()!.correlationId }}</code></div>
              </div>

              <div class="diff-container">
                <div class="diff-box">
                  <span class="diff-header text-danger">Previous State / Old Value</span>
                  <pre class="diff-content">{{ formatJson(selectedLog()!.oldValue) || '(none)' }}</pre>
                </div>
                <div class="diff-box">
                  <span class="diff-header text-success">Modified State / New Value</span>
                  <pre class="diff-content">{{ formatJson(selectedLog()!.newValue) || '(none)' }}</pre>
                </div>
              </div>
            </div>
            <div class="modal-footer">
              <button (click)="closeDiffModal()" class="ir-btn ir-btn-outline">Close</button>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .admin-audit-page { max-width: 1300px; margin: 0 auto; display: flex; flex-direction: column; gap: 1.25rem; }
    .page-head h2 { font-size: 1.5rem; font-weight: 700; color: var(--ir-navy); margin: 0 0 0.25rem 0; }
    .filter-bar { background: var(--ir-surface); border: 1px solid var(--ir-border); border-radius: var(--ir-radius-md); }
    .filter-inputs { display: flex; gap: 0.5rem; flex-wrap: wrap; }
    .search-input { flex: 1; min-width: 240px; }
    .filter-select { width: 190px; }
    .table-card { background: var(--ir-surface); border: 1px solid var(--ir-border); border-radius: var(--ir-radius-md); overflow: hidden; }
    .ir-table { width: 100%; border-collapse: collapse; font-size: 0.85rem; }
    .ir-table th, .ir-table td { padding: 0.7rem 0.85rem; border-bottom: 1px solid var(--ir-border); text-align: left; }
    .ir-table th { background: #f8fafc; font-weight: 600; color: #475569; font-size: 0.75rem; text-transform: uppercase; letter-spacing: 0.04em; }
    .action-pill { font-size: 0.7rem; font-weight: 600; padding: 2px 6px; border-radius: 4px; background: #e0f2fe; color: #0369a1; display: inline-block; }
    .actor-email { font-weight: 500; color: #1e293b; }
    .corr-id { font-size: 0.75rem; color: #64748b; }
    .btn-action { border: 1px solid var(--ir-border); background: #fff; padding: 3px 8px; border-radius: 4px; font-size: 0.75rem; cursor: pointer; font-weight: 500; }
    .btn-inspect { color: var(--ir-teal); }
    .btn-action:hover { background: #f8fafc; }
    .pagination-bar { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.5rem; background: #fafafa; }
    .pager-buttons { display: flex; gap: 0.4rem; }
    .btn-sm { padding: 0.35rem 0.65rem; font-size: 0.8rem; }
    .modal-backdrop { position: fixed; inset: 0; background: rgba(0, 0, 0, 0.45); display: flex; align-items: center; justify-content: center; z-index: 1000; padding: 1rem; }
    .modal-card { background: #fff; border-radius: var(--ir-radius-md); max-width: 600px; width: 100%; box-shadow: var(--ir-shadow-lg); overflow: hidden; display: flex; flex-direction: column; }
    .modal-lg { max-width: 760px; }
    .modal-header { padding: 1rem 1.25rem; border-bottom: 1px solid var(--ir-border); display: flex; justify-content: space-between; align-items: flex-start; }
    .modal-header h3 { margin: 0; font-size: 1.15rem; color: var(--ir-navy); }
    .btn-close { background: none; border: none; font-size: 1.5rem; cursor: pointer; color: #64748b; }
    .modal-body { padding: 1.25rem; display: flex; flex-direction: column; gap: 1rem; max-height: 80vh; overflow-y: auto; }
    .meta-row { display: flex; gap: 1rem; flex-wrap: wrap; background: #f8fafc; padding: 0.65rem 0.85rem; border-radius: 6px; font-size: 0.8rem; border: 1px solid #e2e8f0; }
    .diff-container { display: grid; grid-template-columns: 1fr 1fr; gap: 1rem; }
    .diff-box { display: flex; flex-direction: column; gap: 0.35rem; }
    .diff-header { font-size: 0.75rem; text-transform: uppercase; font-weight: 700; }
    .text-danger { color: #dc2626; }
    .text-success { color: #16a34a; }
    .diff-content { background: #0f172a; color: #f8fafc; padding: 0.75rem; border-radius: 6px; font-size: 0.8rem; max-height: 300px; overflow: auto; white-space: pre-wrap; word-break: break-all; margin: 0; }
    .modal-footer { padding: 0.85rem 1.25rem; border-top: 1px solid var(--ir-border); display: flex; justify-content: flex-end; gap: 0.5rem; background: #f8fafc; }
    .alert-danger { background: #fef2f2; border: 1px solid #fecaca; color: #b91c1c; border-radius: 6px; }
    .spinner { width: 28px; height: 28px; border: 3px solid rgba(22, 184, 166, 0.2); border-top-color: var(--ir-teal); border-radius: 50%; animation: spin 0.8s linear infinite; margin: 1rem auto; }
    @keyframes spin { to { transform: rotate(360deg); } }
  `],
})
export class AdminAuditComponent implements OnInit {
  private readonly adminService = inject(AdminManagementService);

  readonly logs = signal<AuditLogDto[]>([]);
  readonly loading = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);

  readonly totalElements = signal<number>(0);
  readonly totalPages = signal<number>(0);
  readonly currentPage = signal<number>(0);

  searchQuery = '';
  entityFilter = '';
  actionFilter = '';

  readonly selectedLog = signal<AuditLogDto | null>(null);

  ngOnInit(): void {
    this.loadLogs();
  }

  loadLogs(): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    this.adminService
      .listAuditLogs({
        action: this.actionFilter || undefined,
        entityName: this.entityFilter || undefined,
        search: this.searchQuery || undefined,
        page: this.currentPage(),
        size: 20,
      })
      .subscribe({
        next: (page: PageResponse<AuditLogDto>) => {
          this.logs.set(page.content || []);
          this.totalElements.set(page.totalElements || 0);
          this.totalPages.set(page.totalPages || 0);
          this.loading.set(false);
        },
        error: (err) => {
          this.errorMessage.set(err?.error?.message || 'Failed to load audit logs.');
          this.loading.set(false);
        },
      });
  }

  applyFilters(): void {
    this.currentPage.set(0);
    this.loadLogs();
  }

  resetFilters(): void {
    this.searchQuery = '';
    this.entityFilter = '';
    this.actionFilter = '';
    this.currentPage.set(0);
    this.loadLogs();
  }

  goToPage(page: number): void {
    this.currentPage.set(page);
    this.loadLogs();
  }

  openDiffModal(log: AuditLogDto): void {
    this.selectedLog.set(log);
  }

  closeDiffModal(): void {
    this.selectedLog.set(null);
  }

  formatJson(val?: string): string {
    if (!val) return '';
    try {
      const parsed = JSON.parse(val);
      return JSON.stringify(parsed, null, 2);
    } catch {
      return val;
    }
  }
}

