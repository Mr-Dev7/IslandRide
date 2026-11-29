import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminManagementService } from '../../core/services/admin-management.service';
import { CustomerDetailDto, CustomerSummaryDto, PageResponse } from '../../core/models/admin.models';

@Component({
  selector: 'app-admin-customers',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="admin-customers-page">
      <div class="page-head">
        <div>
          <h2>Customer Account Management</h2>
          <p class="muted">Monitor registered tourists, review driving license verification, inspect trip histories, and enforce account governance.</p>
        </div>
      </div>

      <!-- FILTER & SEARCH BAR -->
      <div class="ir-card pad filter-bar">
        <div class="search-input-group">
          <input
            type="text"
            [(ngModel)]="searchQuery"
            (keyup.enter)="applyFilters()"
            placeholder="Search by name, email, or phone..."
            class="ir-input"
          />
          <button (click)="applyFilters()" class="ir-btn ir-btn-primary">Search</button>
          @if (searchQuery || statusFilter) {
            <button (click)="resetFilters()" class="ir-btn ir-btn-outline">Reset</button>
          }
        </div>

        <div class="status-tabs">
          @for (tab of statusOptions; track tab.value) {
            <button
              type="button"
              class="tab-btn"
              [class.active]="statusFilter === tab.value"
              (click)="setStatusFilter(tab.value)"
            >
              {{ tab.label }}
            </button>
          }
        </div>
      </div>

      @if (errorMessage()) {
        <div class="alert alert-danger pad">{{ errorMessage() }}</div>
      }

      @if (successMessage()) {
        <div class="alert alert-success pad">{{ successMessage() }}</div>
      }

      <!-- CUSTOMERS TABLE -->
      <div class="ir-card table-card">
        @if (loading()) {
          <div class="pad text-center">
            <div class="spinner"></div>
            <p class="muted">Loading customer records...</p>
          </div>
        } @else if (customers().length === 0) {
          <div class="pad text-center empty-state">
            <p>No customers found matching the search criteria.</p>
          </div>
        } @else {
          <div class="table-responsive">
            <table class="ir-table">
              <thead>
                <tr>
                  <th>Customer</th>
                  <th>Contact</th>
                  <th>Verification</th>
                  <th>Trips</th>
                  <th>Total Spent</th>
                  <th>Status</th>
                  <th>Joined</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (c of customers(); track c.userId) {
                  <tr>
                    <td>
                      <strong>{{ c.firstName }} {{ c.lastName }}</strong>
                      <span class="user-subid">ID #{{ c.userId }}</span>
                    </td>
                    <td>
                      <div>{{ c.email }}</div>
                      <div class="text-muted small">{{ c.phone || 'No phone' }}</div>
                    </td>
                    <td>
                      <div class="badges-row">
                        <span class="badge" [class.badge-success]="c.isEmailVerified" [class.badge-secondary]="!c.isEmailVerified">
                          {{ c.isEmailVerified ? 'Email Verified' : 'Email Unverified' }}
                        </span>
                        @if (c.phone) {
                          <span class="badge" [class.badge-success]="c.isPhoneVerified" [class.badge-secondary]="!c.isPhoneVerified">
                            {{ c.isPhoneVerified ? 'Phone Verified' : 'Phone Unverified' }}
                          </span>
                        }
                      </div>
                    </td>
                    <td><strong>{{ c.totalBookings }}</strong></td>
                    <td>₹{{ c.totalSpent | number:'1.2-2' }}</td>
                    <td>
                      <span class="status-pill" [class]="'status-' + c.status.toLowerCase()">
                        {{ c.status }}
                      </span>
                    </td>
                    <td class="small">{{ c.createdAt | date:'shortDate' }}</td>
                    <td>
                      <div class="actions-group">
                        <button (click)="openDetailModal(c.userId)" class="btn-action btn-view" title="View Profile">
                          View
                        </button>
                        <button (click)="openStatusModal(c)" class="btn-action btn-edit" title="Change Status">
                          Status
                        </button>
                      </div>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>

          <!-- PAGINATION -->
          <div class="pagination-bar pad">
            <span class="small text-muted">
              Showing {{ customers().length }} of {{ totalElements() }} customers (Page {{ currentPage() + 1 }} of {{ totalPages() || 1 }})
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

      <!-- CUSTOMER DETAIL MODAL -->
      @if (selectedCustomer()) {
        <div class="modal-backdrop" (click)="closeDetailModal()">
          <div class="modal-card" (click)="$event.stopPropagation()">
            <div class="modal-header">
              <h3>Customer Profile — {{ selectedCustomer()!.firstName }} {{ selectedCustomer()!.lastName }}</h3>
              <button (click)="closeDetailModal()" class="btn-close">&times;</button>
            </div>
            <div class="modal-body">
              <div class="detail-grid">
                <div class="detail-item">
                  <span class="detail-label">Email:</span>
                  <span class="detail-value">{{ selectedCustomer()!.email }}</span>
                </div>
                <div class="detail-item">
                  <span class="detail-label">Phone:</span>
                  <span class="detail-value">{{ selectedCustomer()!.phone || 'Not provided' }}</span>
                </div>
                <div class="detail-item">
                  <span class="detail-label">Account Status:</span>
                  <span class="status-pill" [class]="'status-' + selectedCustomer()!.status.toLowerCase()">
                    {{ selectedCustomer()!.status }}
                  </span>
                </div>
                <div class="detail-item">
                  <span class="detail-label">Joined Date:</span>
                  <span class="detail-value">{{ selectedCustomer()!.createdAt | date:'medium' }}</span>
                </div>
                <div class="detail-item">
                  <span class="detail-label">Total Completed Trips:</span>
                  <span class="detail-value"><strong>{{ selectedCustomer()!.totalBookings }}</strong></span>
                </div>
                <div class="detail-item">
                  <span class="detail-label">Lifetime Spend:</span>
                  <span class="detail-value text-teal"><strong>₹{{ selectedCustomer()!.totalSpent | number:'1.2-2' }}</strong></span>
                </div>
                <div class="detail-item full-width">
                  <span class="detail-label">Assigned Roles:</span>
                  <span class="detail-value">{{ selectedCustomer()!.roles.join(', ') }}</span>
                </div>
              </div>

              <hr class="modal-divider" />

              <h4>Driving License Verification</h4>
              @if (selectedCustomer()!.drivingLicenseNumber) {
                <div class="license-box">
                  <div><strong>License Number:</strong> {{ selectedCustomer()!.drivingLicenseNumber }}</div>
                  <div><strong>Status:</strong> {{ selectedCustomer()!.drivingLicenseStatus || 'VERIFIED' }}</div>
                  @if (selectedCustomer()!.drivingLicenseDocumentUrl) {
                    <div class="mt-2">
                      <a [href]="selectedCustomer()!.drivingLicenseDocumentUrl" target="_blank" class="ir-btn ir-btn-outline btn-sm">
                        View License Document &rarr;
                      </a>
                    </div>
                  }
                </div>
              } @else {
                <p class="muted">No driving license uploaded by tourist yet.</p>
              }
            </div>
            <div class="modal-footer">
              <button (click)="closeDetailModal()" class="ir-btn ir-btn-outline">Close</button>
            </div>
          </div>
        </div>
      }

      <!-- CHANGE STATUS MODAL -->
      @if (customerToUpdate()) {
        <div class="modal-backdrop" (click)="closeStatusModal()">
          <div class="modal-card" (click)="$event.stopPropagation()">
            <div class="modal-header">
              <h3>Update Customer Status</h3>
              <button (click)="closeStatusModal()" class="btn-close">&times;</button>
            </div>
            <div class="modal-body">
              <p>Updating account status for <strong>{{ customerToUpdate()!.email }}</strong>.</p>

              <div class="form-group">
                <label for="statusSelect">Target Status</label>
                <select id="statusSelect" [(ngModel)]="newStatus" class="ir-input">
                  <option value="ACTIVE">ACTIVE</option>
                  <option value="SUSPENDED">SUSPENDED</option>
                  <option value="INACTIVE">INACTIVE</option>
                </select>
              </div>

              <div class="form-group">
                <label for="statusReason">Mandatory Audit Reason (min 5 characters)</label>
                <textarea
                  id="statusReason"
                  [(ngModel)]="statusReason"
                  rows="3"
                  placeholder="Specify reason for governance audit trail (e.g., suspicious chargebacks, fraud dispute, customer request)..."
                  class="ir-input"
                ></textarea>
              </div>

              @if (modalError()) {
                <div class="alert alert-danger pad">{{ modalError() }}</div>
              }
            </div>
            <div class="modal-footer">
              <button (click)="closeStatusModal()" [disabled]="updatingStatus()" class="ir-btn ir-btn-outline">
                Cancel
              </button>
              <button
                (click)="submitStatusUpdate()"
                [disabled]="updatingStatus() || !statusReason || statusReason.trim().length < 5"
                class="ir-btn ir-btn-primary"
              >
                {{ updatingStatus() ? 'Saving...' : 'Apply Status Change' }}
              </button>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .admin-customers-page { max-width: 1300px; margin: 0 auto; display: flex; flex-direction: column; gap: 1.25rem; }
    .page-head h2 { font-size: 1.5rem; font-weight: 700; color: var(--ir-navy); margin: 0 0 0.25rem 0; }
    .filter-bar {
      display: flex;
      flex-direction: column;
      gap: 1rem;
      background: var(--ir-surface);
      border: 1px solid var(--ir-border);
      border-radius: var(--ir-radius-md);
    }
    .search-input-group {
      display: flex;
      gap: 0.5rem;
      flex-wrap: wrap;
    }
    .search-input-group input { flex: 1; min-width: 260px; }
    .status-tabs {
      display: flex;
      gap: 0.5rem;
      flex-wrap: wrap;
      border-top: 1px solid var(--ir-border);
      padding-top: 0.75rem;
    }
    .tab-btn {
      background: none;
      border: 1px solid var(--ir-border);
      padding: 0.4rem 0.85rem;
      border-radius: 999px;
      font-size: 0.8rem;
      cursor: pointer;
      color: #64748b;
      font-weight: 500;
    }
    .tab-btn.active {
      background: var(--ir-navy);
      color: #fff;
      border-color: var(--ir-navy);
    }
    .table-card {
      background: var(--ir-surface);
      border: 1px solid var(--ir-border);
      border-radius: var(--ir-radius-md);
      overflow: hidden;
    }
    .ir-table {
      width: 100%;
      border-collapse: collapse;
      font-size: 0.875rem;
    }
    .ir-table th, .ir-table td {
      padding: 0.75rem 1rem;
      border-bottom: 1px solid var(--ir-border);
      text-align: left;
    }
    .ir-table th {
      background: #f8fafc;
      font-weight: 600;
      color: #475569;
      font-size: 0.75rem;
      text-transform: uppercase;
      letter-spacing: 0.04em;
    }
    .user-subid { display: block; font-size: 0.75rem; color: #94a3b8; }
    .badges-row { display: flex; flex-direction: column; gap: 0.2rem; }
    .badge {
      display: inline-block;
      font-size: 0.7rem;
      padding: 2px 6px;
      border-radius: 4px;
      font-weight: 500;
      width: fit-content;
    }
    .badge-success { background: #dcfce7; color: #166534; }
    .badge-secondary { background: #f1f5f9; color: #64748b; }
    .status-pill {
      font-size: 0.75rem;
      font-weight: 600;
      padding: 2px 8px;
      border-radius: 12px;
      display: inline-block;
    }
    .status-active { background: #dcfce7; color: #166534; }
    .status-suspended { background: #fee2e2; color: #991b1b; }
    .status-pending_verification { background: #fef3c7; color: #92400e; }
    .status-inactive { background: #f1f5f9; color: #475569; }
    .actions-group { display: flex; gap: 0.4rem; }
    .btn-action {
      border: 1px solid var(--ir-border);
      background: #fff;
      padding: 3px 8px;
      border-radius: 4px;
      font-size: 0.75rem;
      cursor: pointer;
      font-weight: 500;
    }
    .btn-action:hover { background: #f8fafc; }
    .btn-view { color: var(--ir-navy); }
    .btn-edit { color: var(--ir-teal); }
    .pagination-bar {
      display: flex;
      justify-content: space-between;
      align-items: center;
      flex-wrap: wrap;
      gap: 0.5rem;
      background: #fafafa;
    }
    .pager-buttons { display: flex; gap: 0.4rem; }
    .btn-sm { padding: 0.35rem 0.65rem; font-size: 0.8rem; }
    .modal-backdrop {
      position: fixed;
      inset: 0;
      background: rgba(0, 0, 0, 0.45);
      display: flex;
      align-items: center;
      justify-content: center;
      z-index: 1000;
      padding: 1rem;
    }
    .modal-card {
      background: #fff;
      border-radius: var(--ir-radius-md);
      max-width: 560px;
      width: 100%;
      box-shadow: var(--ir-shadow-lg);
      overflow: hidden;
      display: flex;
      flex-direction: column;
    }
    .modal-header {
      padding: 1rem 1.25rem;
      border-bottom: 1px solid var(--ir-border);
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
    .modal-header h3 { margin: 0; font-size: 1.15rem; color: var(--ir-navy); }
    .btn-close { background: none; border: none; font-size: 1.5rem; cursor: pointer; color: #64748b; }
    .modal-body { padding: 1.25rem; display: flex; flex-direction: column; gap: 1rem; }
    .detail-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 0.75rem; }
    .detail-item { display: flex; flex-direction: column; gap: 0.2rem; font-size: 0.85rem; }
    .detail-item.full-width { grid-column: 1 / -1; }
    .detail-label { color: #64748b; font-size: 0.75rem; text-transform: uppercase; font-weight: 600; }
    .license-box { background: #f8fafc; border: 1px solid #e2e8f0; padding: 0.85rem; border-radius: 6px; font-size: 0.85rem; }
    .modal-divider { border: none; border-top: 1px solid var(--ir-border); margin: 0.5rem 0; }
    .form-group { display: flex; flex-direction: column; gap: 0.35rem; }
    .form-group label { font-size: 0.8rem; font-weight: 600; color: #334155; }
    .modal-footer {
      padding: 0.85rem 1.25rem;
      border-top: 1px solid var(--ir-border);
      display: flex;
      justify-content: flex-end;
      gap: 0.5rem;
      background: #f8fafc;
    }
    .alert-danger { background: #fef2f2; border: 1px solid #fecaca; color: #b91c1c; border-radius: 6px; }
    .alert-success { background: #f0fdf4; border: 1px solid #bbf7d0; color: #15803d; border-radius: 6px; }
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
export class AdminCustomersComponent implements OnInit {
  private readonly adminService = inject(AdminManagementService);

  readonly customers = signal<CustomerSummaryDto[]>([]);
  readonly loading = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);

  readonly totalElements = signal<number>(0);
  readonly totalPages = signal<number>(0);
  readonly currentPage = signal<number>(0);

  searchQuery = '';
  statusFilter = '';

  readonly statusOptions = [
    { label: 'All Statuses', value: '' },
    { label: 'Active', value: 'ACTIVE' },
    { label: 'Suspended', value: 'SUSPENDED' },
    { label: 'Pending Verification', value: 'PENDING_VERIFICATION' },
    { label: 'Inactive', value: 'INACTIVE' },
  ];

  // Details Modal
  readonly selectedCustomer = signal<CustomerDetailDto | null>(null);

  // Status Change Modal
  readonly customerToUpdate = signal<CustomerSummaryDto | null>(null);
  newStatus = 'ACTIVE';
  statusReason = '';
  readonly updatingStatus = signal<boolean>(false);
  readonly modalError = signal<string | null>(null);

  ngOnInit(): void {
    this.loadCustomers();
  }

  loadCustomers(): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    this.adminService
      .listCustomers({
        search: this.searchQuery || undefined,
        status: this.statusFilter || undefined,
        page: this.currentPage(),
        size: 15,
      })
      .subscribe({
        next: (page: PageResponse<CustomerSummaryDto>) => {
          this.customers.set(page.content || []);
          this.totalElements.set(page.totalElements || 0);
          this.totalPages.set(page.totalPages || 0);
          this.loading.set(false);
        },
        error: (err) => {
          this.errorMessage.set(err?.error?.message || 'Failed to load customer list.');
          this.loading.set(false);
        },
      });
  }

  applyFilters(): void {
    this.currentPage.set(0);
    this.loadCustomers();
  }

  resetFilters(): void {
    this.searchQuery = '';
    this.statusFilter = '';
    this.currentPage.set(0);
    this.loadCustomers();
  }

  setStatusFilter(status: string): void {
    this.statusFilter = status;
    this.applyFilters();
  }

  goToPage(page: number): void {
    this.currentPage.set(page);
    this.loadCustomers();
  }

  openDetailModal(userId: number): void {
    this.adminService.getCustomerDetail(userId).subscribe({
      next: (detail) => this.selectedCustomer.set(detail),
      error: (err) => alert(err?.error?.message || 'Could not fetch customer details.'),
    });
  }

  closeDetailModal(): void {
    this.selectedCustomer.set(null);
  }

  openStatusModal(customer: CustomerSummaryDto): void {
    this.customerToUpdate.set(customer);
    this.newStatus = customer.status;
    this.statusReason = '';
    this.modalError.set(null);
  }

  closeStatusModal(): void {
    this.customerToUpdate.set(null);
    this.modalError.set(null);
  }

  submitStatusUpdate(): void {
    const cust = this.customerToUpdate();
    if (!cust) return;

    this.updatingStatus.set(true);
    this.modalError.set(null);

    this.adminService.updateCustomerStatus(cust.userId, this.newStatus, this.statusReason).subscribe({
      next: () => {
        this.updatingStatus.set(false);
        this.closeStatusModal();
        this.successMessage.set(`Successfully updated status for ${cust.email} to ${this.newStatus}.`);
        setTimeout(() => this.successMessage.set(null), 5000);
        this.loadCustomers();
      },
      error: (err) => {
        this.updatingStatus.set(false);
        this.modalError.set(err?.error?.message || 'Failed to update customer status.');
      },
    });
  }
}

