import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminManagementService } from '../../core/services/admin-management.service';
import { AdminPartnerSummaryDto, PageResponse } from '../../core/models/admin.models';
import { AdminCreatePartnerRequest } from '../../core/models/auth.models';

@Component({
  selector: 'app-admin-partners',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="admin-partners-page">
      <div class="page-head">
        <div>
          <h2>Partner KYC & Fleet Governance</h2>
          <p class="muted">Examine Andaman vendor applications, inspect business registrations and tax documents, manage approval lifecycles, and enforce compliance.</p>
        </div>
        <div class="head-actions">
          <button (click)="openCreatePartnerModal()" class="ir-btn ir-btn-primary">
            + Create Partner Manually
          </button>
        </div>
      </div>

      <!-- FILTER & SEARCH BAR -->
      <div class="ir-card pad filter-bar">
        <div class="search-input-group">
          <input
            type="text"
            [(ngModel)]="searchQuery"
            (keyup.enter)="applyFilters()"
            placeholder="Search by business name, trade name, or owner email..."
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

      <!-- PARTNERS TABLE -->
      <div class="ir-card table-card">
        @if (loading()) {
          <div class="pad text-center">
            <div class="spinner"></div>
            <p class="muted">Loading partner directory...</p>
          </div>
        } @else if (partners().length === 0) {
          <div class="pad text-center empty-state">
            <p>No partner businesses found matching the specified filters.</p>
          </div>
        } @else {
          <div class="table-responsive">
            <table class="ir-table">
              <thead>
                <tr>
                  <th>Business / Trade Name</th>
                  <th>Island & Hub</th>
                  <th>Owner Contact</th>
                  <th>Fleet Size</th>
                  <th>Trips</th>
                  <th>KYC Status</th>
                  <th>Submitted</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (p of partners(); track p.businessId) {
                  <tr>
                    <td>
                      <strong>{{ p.businessName }}</strong>
                      @if (p.tradeName && p.tradeName !== p.businessName) {
                        <div class="text-muted small">dba: {{ p.tradeName }}</div>
                      }
                      <span class="type-tag">{{ p.businessType }}</span>
                    </td>
                    <td>
                      <div>🏝️ {{ p.islandName || 'Andaman' }}</div>
                      <div class="text-muted small">Hub: {{ p.hubLocation || 'Main Hub' }}</div>
                    </td>
                    <td>
                      <div>{{ p.ownerEmail }}</div>
                      <div class="text-muted small">{{ p.ownerPhone || 'No phone' }}</div>
                    </td>
                    <td><strong>{{ p.totalVehicles }}</strong> vehicles</td>
                    <td>{{ p.activeBookings }} active</td>
                    <td>
                      <span class="status-pill" [class]="'status-' + p.verificationStatus.toLowerCase()">
                        {{ p.verificationStatus }}
                      </span>
                      @if (p.rejectionReason) {
                        <div class="text-danger small mt-1" title="{{ p.rejectionReason }}">
                          Reason: {{ p.rejectionReason | slice:0:30 }}...
                        </div>
                      }
                    </td>
                    <td class="small">{{ p.submittedAt | date:'shortDate' }}</td>
                    <td>
                      <div class="actions-group">
                        <button (click)="openReviewModal(p.businessId)" class="btn-action btn-review" title="Review KYC">
                          Review
                        </button>
                        @if (p.verificationStatus === 'APPROVED') {
                          <button (click)="openSuspendModal(p)" class="btn-action btn-suspend" title="Suspend Partner">
                            Suspend
                          </button>
                        }
                        @if (p.verificationStatus === 'SUSPENDED') {
                          <button (click)="openReactivateModal(p)" class="btn-action btn-reactivate" title="Reactivate Partner">
                            Reactivate
                          </button>
                        }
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
              Showing {{ partners().length }} of {{ totalElements() }} partners (Page {{ currentPage() + 1 }} of {{ totalPages() || 1 }})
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

      <!-- REVIEW / KYC DETAILS MODAL -->
      @if (selectedPartner()) {
        <div class="modal-backdrop" (click)="closeReviewModal()">
          <div class="modal-card modal-lg" (click)="$event.stopPropagation()">
            <div class="modal-header">
              <h3>KYC Dossier — {{ selectedPartner()!.businessName }}</h3>
              <button (click)="closeReviewModal()" class="btn-close">&times;</button>
            </div>
            <div class="modal-body">
              <div class="detail-grid">
                <div class="detail-item">
                  <span class="detail-label">Legal Name:</span>
                  <span class="detail-value">{{ selectedPartner()!.businessName }}</span>
                </div>
                <div class="detail-item">
                  <span class="detail-label">Trade Name:</span>
                  <span class="detail-value">{{ selectedPartner()!.tradeName || 'N/A' }}</span>
                </div>
                <div class="detail-item">
                  <span class="detail-label">Business Type:</span>
                  <span class="detail-value">{{ selectedPartner()!.businessType }}</span>
                </div>
                <div class="detail-item">
                  <span class="detail-label">Current Status:</span>
                  <span class="status-pill" [class]="'status-' + selectedPartner()!.verificationStatus.toLowerCase()">
                    {{ selectedPartner()!.verificationStatus }}
                  </span>
                </div>
                <div class="detail-item">
                  <span class="detail-label">GSTIN / Tax ID:</span>
                  <span class="detail-value"><code>{{ selectedPartner()!.gstin || 'Unspecified' }}</code></span>
                </div>
                <div class="detail-item">
                  <span class="detail-label">PAN:</span>
                  <span class="detail-value"><code>{{ selectedPartner()!.pan || 'Unspecified' }}</code></span>
                </div>
                <div class="detail-item full-width">
                  <span class="detail-label">Registered Hub Address:</span>
                  <span class="detail-value">{{ selectedPartner()!.registeredAddress || 'No street address given' }}</span>
                </div>
              </div>

              <hr class="modal-divider" />

              <h4>Compliance Documents</h4>
              @if (selectedPartner()!.documents && selectedPartner()!.documents.length > 0) {
                <div class="documents-list">
                  @for (doc of selectedPartner()!.documents; track doc.documentId) {
                    <div class="doc-card">
                      <div>
                        <strong>{{ doc.documentType }}</strong>
                        <div class="small text-muted">Uploaded {{ doc.createdAt | date:'short' }}</div>
                      </div>
                      <div class="doc-actions">
                        <span class="badge" [class.badge-success]="doc.verificationStatus === 'VERIFIED'">
                          {{ doc.verificationStatus }}
                        </span>
                        @if (doc.scanStatus && doc.scanStatus !== 'CLEAN') {
                          <span class="badge" [class.badge-danger]="doc.scanStatus === 'INFECTED'" [class.badge-warning]="doc.scanStatus === 'PENDING' || doc.scanStatus === 'SCANNING'">
                            🛡️ {{ doc.scanStatus }}
                          </span>
                        }
                        @if (doc.fileUrl && (!doc.scanStatus || doc.scanStatus === 'CLEAN')) {
                          <a [href]="doc.fileUrl" target="_blank" class="ir-btn ir-btn-outline btn-sm">
                            Inspect Doc &rarr;
                          </a>
                        } @else if (doc.fileUrl) {
                          <span class="small text-danger" style="margin-left: 0.5rem;">[Scan: {{ doc.scanStatus }}]</span>
                        }
                      </div>
                    </div>
                  }
                </div>
              } @else {
                <p class="muted">No onboarding documents uploaded for this business yet.</p>
              }

              <!-- APPROVAL / REJECTION CONTROLS -->
              @if (selectedPartner()!.verificationStatus === 'UNDER_REVIEW' || selectedPartner()!.verificationStatus === 'DRAFT') {
                <hr class="modal-divider" />
                <h4>Compliance Decision</h4>
                <div class="decision-box">
                  <div class="form-group">
                    <label for="rejectionReason">Rejection Reason (required if rejecting)</label>
                    <textarea
                      id="rejectionReason"
                      [(ngModel)]="rejectionReason"
                      rows="2"
                      placeholder="Specify deficiency in GST, trade license, or Andaman permit..."
                      class="ir-input"
                    ></textarea>
                  </div>
                  <div class="decision-buttons">
                    <button
                      (click)="submitVerificationDecision('REJECTED')"
                      [disabled]="actionLoading() || !rejectionReason.trim()"
                      class="ir-btn ir-btn-danger"
                    >
                      Reject Application
                    </button>
                    <button
                      (click)="submitVerificationDecision('APPROVED')"
                      [disabled]="actionLoading()"
                      class="ir-btn ir-btn-primary"
                    >
                      Approve & Authorize Partner
                    </button>
                  </div>
                </div>
              }
            </div>
            <div class="modal-footer">
              <button (click)="closeReviewModal()" class="ir-btn ir-btn-outline">Close</button>
            </div>
          </div>
        </div>
      }

      <!-- SUSPEND PARTNER MODAL -->
      @if (partnerToSuspend()) {
        <div class="modal-backdrop" (click)="closeSuspendModal()">
          <div class="modal-card" (click)="$event.stopPropagation()">
            <div class="modal-header">
              <h3>Suspend Partner Business</h3>
              <button (click)="closeSuspendModal()" class="btn-close">&times;</button>
            </div>
            <div class="modal-body">
              <p>You are suspending <strong>{{ partnerToSuspend()!.businessName }}</strong>. This immediately halts vehicle bookings for their fleet.</p>

              <div class="form-group">
                <label for="suspensionReason">Mandatory Suspension Reason</label>
                <textarea
                  id="suspensionReason"
                  [(ngModel)]="suspensionReason"
                  rows="3"
                  placeholder="Specify regulatory violation, vehicle condition complaints, or license lapse..."
                  class="ir-input"
                ></textarea>
              </div>

              @if (actionError()) {
                <div class="alert alert-danger pad">{{ actionError() }}</div>
              }
            </div>
            <div class="modal-footer">
              <button (click)="closeSuspendModal()" [disabled]="actionLoading()" class="ir-btn ir-btn-outline">Cancel</button>
              <button
                (click)="submitSuspension()"
                [disabled]="actionLoading() || !suspensionReason || suspensionReason.trim().length < 5"
                class="ir-btn ir-btn-danger"
              >
                {{ actionLoading() ? 'Suspending...' : 'Confirm Suspension' }}
              </button>
            </div>
          </div>
        </div>
      }

      <!-- REACTIVATE PARTNER MODAL -->
      @if (partnerToReactivate()) {
        <div class="modal-backdrop" (click)="closeReactivateModal()">
          <div class="modal-card" (click)="$event.stopPropagation()">
            <div class="modal-header">
              <h3>Reactivate Partner Business</h3>
              <button (click)="closeReactivateModal()" class="btn-close">&times;</button>
            </div>
            <div class="modal-body">
              <p>Reactivate <strong>{{ partnerToReactivate()!.businessName }}</strong> to restore active listing and rental operations.</p>
              <div class="form-group">
                <label for="reactivateNote">Reactivation Audit Note (optional)</label>
                <textarea
                  id="reactivateNote"
                  [(ngModel)]="reactivateNote"
                  rows="2"
                  placeholder="Compliance verified and issue resolved..."
                  class="ir-input"
                ></textarea>
              </div>

              @if (actionError()) {
                <div class="alert alert-danger pad">{{ actionError() }}</div>
              }
            </div>
            <div class="modal-footer">
              <button (click)="closeReactivateModal()" [disabled]="actionLoading()" class="ir-btn ir-btn-outline">Cancel</button>
              <button (click)="submitReactivation()" [disabled]="actionLoading()" class="ir-btn ir-btn-primary">
                {{ actionLoading() ? 'Reactivating...' : 'Confirm Reactivation' }}
              </button>
            </div>
          </div>
        </div>
      }

      <!-- CREATE PARTNER MANUALLY MODAL -->
      @if (showCreatePartnerModal()) {
        <div class="modal-backdrop" (click)="closeCreatePartnerModal()">
          <div class="modal-card modal-lg" (click)="$event.stopPropagation()">
            <div class="modal-header">
              <h3>Create Partner Business Manually</h3>
              <button (click)="closeCreatePartnerModal()" class="btn-close">&times;</button>
            </div>
            <div class="modal-body">
              <p class="muted text-sm">Directly register and configure an Andaman vendor partner account and fleet business profile.</p>

              @if (createError()) {
                <div class="alert alert-danger pad mt-2">{{ createError() }}</div>
              }

              <div class="form-grid-2 mt-3">
                <div class="form-group">
                  <label>Owner Email *</label>
                  <input type="email" [(ngModel)]="createPartnerForm.ownerEmail" placeholder="partner@example.com" class="ir-input" />
                </div>
                <div class="form-group">
                  <label>Owner Phone *</label>
                  <input type="tel" [(ngModel)]="createPartnerForm.ownerPhone" placeholder="+91 98765 43210" class="ir-input" />
                </div>
                <div class="form-group">
                  <label>First Name *</label>
                  <input type="text" [(ngModel)]="createPartnerForm.ownerFirstName" placeholder="Vijay" class="ir-input" />
                </div>
                <div class="form-group">
                  <label>Last Name *</label>
                  <input type="text" [(ngModel)]="createPartnerForm.ownerLastName" placeholder="Kumar" class="ir-input" />
                </div>
                <div class="form-group">
                  <label>Legal Business Name *</label>
                  <input type="text" [(ngModel)]="createPartnerForm.legalName" placeholder="Andaman Waves Travels Pvt Ltd" class="ir-input" />
                </div>
                <div class="form-group">
                  <label>Trade / Brand Name *</label>
                  <input type="text" [(ngModel)]="createPartnerForm.tradeName" placeholder="Andaman Waves Rentals" class="ir-input" />
                </div>
                <div class="form-group">
                  <label>GSTIN</label>
                  <input type="text" [(ngModel)]="createPartnerForm.gstin" placeholder="35AAAAA0000A1Z5" class="ir-input" />
                </div>
                <div class="form-group">
                  <label>PAN Number</label>
                  <input type="text" [(ngModel)]="createPartnerForm.panNumber" placeholder="ABCDE1234F" class="ir-input" />
                </div>
                <div class="form-group">
                  <label>Platform Commission (%)</label>
                  <input type="number" [(ngModel)]="createPartnerForm.commissionRate" placeholder="15.0" class="ir-input" />
                </div>
                <div class="form-group checkbox-group">
                  <label class="checkbox-label">
                    <input type="checkbox" [(ngModel)]="createPartnerForm.autoVerify" />
                    <span>Auto-verify & Authorize Immediately</span>
                  </label>
                </div>
              </div>
            </div>
            <div class="modal-footer">
              <button (click)="closeCreatePartnerModal()" [disabled]="actionLoading()" class="ir-btn ir-btn-outline">Cancel</button>
              <button
                (click)="submitCreatePartner()"
                [disabled]="actionLoading() || !createPartnerForm.ownerEmail || !createPartnerForm.ownerPhone || !createPartnerForm.legalName || !createPartnerForm.tradeName"
                class="ir-btn ir-btn-primary"
              >
                {{ actionLoading() ? 'Creating...' : 'Create & Authorize Partner' }}
              </button>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .admin-partners-page { max-width: 1300px; margin: 0 auto; display: flex; flex-direction: column; gap: 1.25rem; }
    .page-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 1rem; flex-wrap: wrap; }
    .page-head h2 { font-size: 1.5rem; font-weight: 700; color: var(--ir-navy); margin: 0 0 0.25rem 0; }
    .form-grid-2 { display: grid; grid-template-columns: 1fr 1fr; gap: 1rem; }
    @media (max-width: 768px) { .form-grid-2 { grid-template-columns: 1fr; } }
    .checkbox-group { display: flex; align-items: center; padding-top: 1.5rem; }
    .checkbox-label { display: flex; align-items: center; gap: 0.5rem; cursor: pointer; font-size: 0.875rem; font-weight: 500; }
    .filter-bar {
      display: flex;
      flex-direction: column;
      gap: 1rem;
      background: var(--ir-surface);
      border: 1px solid var(--ir-border);
      border-radius: var(--ir-radius-md);
    }
    .search-input-group { display: flex; gap: 0.5rem; flex-wrap: wrap; }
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
    .ir-table { width: 100%; border-collapse: collapse; font-size: 0.875rem; }
    .ir-table th, .ir-table td { padding: 0.75rem 1rem; border-bottom: 1px solid var(--ir-border); text-align: left; }
    .ir-table th { background: #f8fafc; font-weight: 600; color: #475569; font-size: 0.75rem; text-transform: uppercase; letter-spacing: 0.04em; }
    .type-tag { font-size: 0.7rem; color: #64748b; text-transform: uppercase; letter-spacing: 0.03em; display: inline-block; }
    .status-pill { font-size: 0.75rem; font-weight: 600; padding: 2px 8px; border-radius: 12px; display: inline-block; }
    .status-approved { background: #dcfce7; color: #166534; }
    .status-under_review { background: #fef3c7; color: #92400e; }
    .status-draft { background: #f1f5f9; color: #475569; }
    .status-suspended { background: #fee2e2; color: #991b1b; }
    .status-rejected { background: #f3f4f6; color: #374151; }
    .actions-group { display: flex; gap: 0.4rem; }
    .btn-action { border: 1px solid var(--ir-border); background: #fff; padding: 3px 8px; border-radius: 4px; font-size: 0.75rem; cursor: pointer; font-weight: 500; }
    .btn-action:hover { background: #f8fafc; }
    .btn-review { color: var(--ir-navy); }
    .btn-suspend { color: #dc2626; border-color: #fecaca; }
    .btn-reactivate { color: #16a34a; border-color: #bbf7d0; }
    .ir-btn-danger { background: #dc2626; color: #fff; border: none; padding: 0.5rem 1rem; border-radius: 6px; cursor: pointer; font-weight: 600; }
    .ir-btn-danger:hover { background: #b91c1c; }
    .pagination-bar { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.5rem; background: #fafafa; }
    .pager-buttons { display: flex; gap: 0.4rem; }
    .btn-sm { padding: 0.35rem 0.65rem; font-size: 0.8rem; }
    .modal-backdrop { position: fixed; inset: 0; background: rgba(0, 0, 0, 0.45); display: flex; align-items: center; justify-content: center; z-index: 1000; padding: 1rem; }
    .modal-card { background: #fff; border-radius: var(--ir-radius-md); max-width: 580px; width: 100%; box-shadow: var(--ir-shadow-lg); overflow: hidden; display: flex; flex-direction: column; }
    .modal-lg { max-width: 720px; }
    .modal-header { padding: 1rem 1.25rem; border-bottom: 1px solid var(--ir-border); display: flex; justify-content: space-between; align-items: center; }
    .modal-header h3 { margin: 0; font-size: 1.15rem; color: var(--ir-navy); }
    .btn-close { background: none; border: none; font-size: 1.5rem; cursor: pointer; color: #64748b; }
    .modal-body { padding: 1.25rem; display: flex; flex-direction: column; gap: 1rem; max-height: 80vh; overflow-y: auto; }
    .detail-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 0.75rem; }
    .detail-item { display: flex; flex-direction: column; gap: 0.2rem; font-size: 0.85rem; }
    .detail-item.full-width { grid-column: 1 / -1; }
    .detail-label { color: #64748b; font-size: 0.75rem; text-transform: uppercase; font-weight: 600; }
    .modal-divider { border: none; border-top: 1px solid var(--ir-border); margin: 0.5rem 0; }
    .documents-list { display: flex; flex-direction: column; gap: 0.5rem; }
    .doc-card { display: flex; justify-content: space-between; align-items: center; background: #f8fafc; border: 1px solid #e2e8f0; padding: 0.75rem; border-radius: 6px; }
    .doc-actions { display: flex; align-items: center; gap: 0.5rem; }
    .decision-box { background: #fefce8; border: 1px solid #fef08a; padding: 1rem; border-radius: 6px; display: flex; flex-direction: column; gap: 0.75rem; }
    .decision-buttons { display: flex; justify-content: flex-end; gap: 0.75rem; }
    .form-group { display: flex; flex-direction: column; gap: 0.35rem; }
    .form-group label { font-size: 0.8rem; font-weight: 600; color: #334155; }
    .modal-footer { padding: 0.85rem 1.25rem; border-top: 1px solid var(--ir-border); display: flex; justify-content: flex-end; gap: 0.5rem; background: #f8fafc; }
    .alert-danger { background: #fef2f2; border: 1px solid #fecaca; color: #b91c1c; border-radius: 6px; }
    .alert-success { background: #f0fdf4; border: 1px solid #bbf7d0; color: #15803d; border-radius: 6px; }
    .spinner { width: 28px; height: 28px; border: 3px solid rgba(22, 184, 166, 0.2); border-top-color: var(--ir-teal); border-radius: 50%; animation: spin 0.8s linear infinite; margin: 1rem auto; }
    @keyframes spin { to { transform: rotate(360deg); } }
  `],
})
export class AdminPartnersComponent implements OnInit {
  private readonly adminService = inject(AdminManagementService);

  readonly partners = signal<AdminPartnerSummaryDto[]>([]);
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
    { label: 'Under Review', value: 'UNDER_REVIEW' },
    { label: 'Draft', value: 'DRAFT' },
    { label: 'Approved', value: 'APPROVED' },
    { label: 'Suspended', value: 'SUSPENDED' },
    { label: 'Rejected', value: 'REJECTED' },
  ];

  // Review Modal
  readonly selectedPartner = signal<any | null>(null);
  rejectionReason = '';

  // Suspension Modal
  readonly partnerToSuspend = signal<AdminPartnerSummaryDto | null>(null);
  suspensionReason = '';

  // Reactivate Modal
  readonly partnerToReactivate = signal<AdminPartnerSummaryDto | null>(null);
  reactivateNote = '';

  readonly actionLoading = signal<boolean>(false);
  readonly actionError = signal<string | null>(null);

  ngOnInit(): void {
    this.loadPartners();
  }

  loadPartners(): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    this.adminService
      .listPartnersPaginated({
        search: this.searchQuery || undefined,
        status: this.statusFilter || undefined,
        page: this.currentPage(),
        size: 15,
      })
      .subscribe({
        next: (page: PageResponse<AdminPartnerSummaryDto>) => {
          this.partners.set(page.content || []);
          this.totalElements.set(page.totalElements || 0);
          this.totalPages.set(page.totalPages || 0);
          this.loading.set(false);
        },
        error: (err) => {
          this.errorMessage.set(err?.error?.message || 'Failed to load partners.');
          this.loading.set(false);
        },
      });
  }

  applyFilters(): void {
    this.currentPage.set(0);
    this.loadPartners();
  }

  resetFilters(): void {
    this.searchQuery = '';
    this.statusFilter = '';
    this.currentPage.set(0);
    this.loadPartners();
  }

  setStatusFilter(status: string): void {
    this.statusFilter = status;
    this.applyFilters();
  }

  goToPage(page: number): void {
    this.currentPage.set(page);
    this.loadPartners();
  }

  openReviewModal(businessId: number): void {
    this.rejectionReason = '';
    this.adminService.getPartnerDetail(businessId).subscribe({
      next: (detail) => this.selectedPartner.set(detail),
      error: (err) => alert(err?.error?.message || 'Could not fetch partner details.'),
    });
  }

  closeReviewModal(): void {
    this.selectedPartner.set(null);
  }

  submitVerificationDecision(status: string): void {
    const partner = this.selectedPartner();
    if (!partner) return;

    this.actionLoading.set(true);
    this.adminService.verifyPartner(partner.businessId, status, this.rejectionReason).subscribe({
      next: () => {
        this.actionLoading.set(false);
        this.closeReviewModal();
        this.successMessage.set(`Successfully marked partner as ${status}.`);
        setTimeout(() => this.successMessage.set(null), 5000);
        this.loadPartners();
      },
      error: (err) => {
        this.actionLoading.set(false);
        alert(err?.error?.message || 'Verification update failed.');
      },
    });
  }

  openSuspendModal(partner: AdminPartnerSummaryDto): void {
    this.partnerToSuspend.set(partner);
    this.suspensionReason = '';
    this.actionError.set(null);
  }

  closeSuspendModal(): void {
    this.partnerToSuspend.set(null);
  }

  submitSuspension(): void {
    const p = this.partnerToSuspend();
    if (!p) return;

    this.actionLoading.set(true);
    this.adminService.suspendPartner(p.businessId, this.suspensionReason).subscribe({
      next: () => {
        this.actionLoading.set(false);
        this.closeSuspendModal();
        this.successMessage.set(`Partner ${p.businessName} suspended.`);
        setTimeout(() => this.successMessage.set(null), 5000);
        this.loadPartners();
      },
      error: (err) => {
        this.actionLoading.set(false);
        this.actionError.set(err?.error?.message || 'Failed to suspend partner.');
      },
    });
  }

  openReactivateModal(partner: AdminPartnerSummaryDto): void {
    this.partnerToReactivate.set(partner);
    this.reactivateNote = '';
    this.actionError.set(null);
  }

  closeReactivateModal(): void {
    this.partnerToReactivate.set(null);
  }

  submitReactivation(): void {
    const p = this.partnerToReactivate();
    if (!p) return;

    this.actionLoading.set(true);
    this.adminService.reactivatePartner(p.businessId, this.reactivateNote).subscribe({
      next: () => {
        this.actionLoading.set(false);
        this.closeReactivateModal();
        this.successMessage.set(`Partner ${p.businessName} reactivated.`);
        setTimeout(() => this.successMessage.set(null), 5000);
        this.loadPartners();
      },
      error: (err) => {
        this.actionLoading.set(false);
        this.actionError.set(err?.error?.message || 'Failed to reactivate partner.');
      },
    });
  }

  showCreatePartnerModal = signal(false);
  createError = signal<string | null>(null);
  createPartnerForm: AdminCreatePartnerRequest = {
    ownerEmail: '',
    ownerFirstName: '',
    ownerLastName: '',
    ownerPhone: '',
    legalName: '',
    tradeName: '',
    gstin: '',
    panNumber: '',
    commissionRate: 15.0,
    autoVerify: true,
  };

  openCreatePartnerModal(): void {
    this.createError.set(null);
    this.createPartnerForm = {
      ownerEmail: '',
      ownerFirstName: '',
      ownerLastName: '',
      ownerPhone: '',
      legalName: '',
      tradeName: '',
      gstin: '',
      panNumber: '',
      commissionRate: 15.0,
      autoVerify: true,
    };
    this.showCreatePartnerModal.set(true);
  }

  closeCreatePartnerModal(): void {
    this.showCreatePartnerModal.set(false);
  }

  submitCreatePartner(): void {
    this.actionLoading.set(true);
    this.createError.set(null);
    this.adminService.createPartnerManually(this.createPartnerForm).subscribe({
      next: () => {
        this.actionLoading.set(false);
        this.closeCreatePartnerModal();
        this.successMessage.set(`Partner ${this.createPartnerForm.legalName} created successfully.`);
        setTimeout(() => this.successMessage.set(null), 5000);
        this.loadPartners();
      },
      error: (err) => {
        this.actionLoading.set(false);
        this.createError.set(err?.error?.message || 'Failed to create partner.');
      },
    });
  }
}

