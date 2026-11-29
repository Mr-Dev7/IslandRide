import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminManagementService } from '../../core/services/admin-management.service';
import { PageResponse, SupportTicketDetailDto, SupportTicketSummaryDto } from '../../core/models/admin.models';

@Component({
  selector: 'app-admin-support',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="admin-support-page">
      <div class="page-head">
        <div>
          <h2>Disputes, Complaints & Support Desk</h2>
          <p class="muted">Triage customer and partner tickets, coordinate ferry disruption overrides, log confidential staff notes, and resolve rental disputes.</p>
        </div>
      </div>

      <!-- FILTER & SEARCH BAR -->
      <div class="ir-card pad filter-bar">
        <div class="search-input-group">
          <input
            type="text"
            [(ngModel)]="searchQuery"
            (keyup.enter)="applyFilters()"
            placeholder="Search by ticket # (TKT-...), title, customer email..."
            class="ir-input"
          />
          <select [(ngModel)]="categoryFilter" (change)="applyFilters()" class="ir-input category-select">
            <option value="">All Categories</option>
            <option value="BOOKING">Booking & Itinerary</option>
            <option value="PAYMENT">Payment & Deposit</option>
            <option value="REFUND">Refund Request</option>
            <option value="PARTNER_DISPUTE">Partner Dispute</option>
            <option value="VEHICLE_CONDITION">Vehicle Condition / Breakdown</option>
            <option value="GENERAL_INQUIRY">General Inquiry</option>
          </select>
          <button (click)="applyFilters()" class="ir-btn ir-btn-primary">Filter</button>
          @if (searchQuery || categoryFilter || statusFilter) {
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

      <!-- TICKETS TABLE -->
      <div class="ir-card table-card">
        @if (loading()) {
          <div class="pad text-center">
            <div class="spinner"></div>
            <p class="muted">Loading support tickets...</p>
          </div>
        } @else if (tickets().length === 0) {
          <div class="pad text-center empty-state">
            <p>No support tickets match the current filters.</p>
          </div>
        } @else {
          <div class="table-responsive">
            <table class="ir-table">
              <thead>
                <tr>
                  <th>Ticket #</th>
                  <th>Category & Priority</th>
                  <th>Customer / User</th>
                  <th>Linked Booking</th>
                  <th>Status</th>
                  <th>Assigned Agent</th>
                  <th>Created</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                @for (t of tickets(); track t.ticketId) {
                  <tr>
                    <td>
                      <strong>{{ t.ticketNumber }}</strong>
                      <div class="ticket-title-preview text-truncate" title="{{ t.title }}">
                        {{ t.title }}
                      </div>
                    </td>
                    <td>
                      <span class="category-pill">{{ t.category }}</span>
                      <span class="priority-pill" [class]="'priority-' + t.priority.toLowerCase()">
                        {{ t.priority }}
                      </span>
                    </td>
                    <td>
                      <div>{{ t.userFullName }}</div>
                      <div class="text-muted small">{{ t.userEmail }}</div>
                    </td>
                    <td>
                      @if (t.bookingReference) {
                        <code>{{ t.bookingReference }}</code>
                      } @else {
                        <span class="text-muted">—</span>
                      }
                    </td>
                    <td>
                      <span class="status-pill" [class]="'status-' + t.status.toLowerCase()">
                        {{ t.status }}
                      </span>
                    </td>
                    <td>{{ t.assignedToName || 'Unassigned' }}</td>
                    <td class="small">{{ t.createdAt | date:'short' }}</td>
                    <td>
                      <button (click)="openTicketModal(t.publicId)" class="btn-action btn-open">
                        Open Thread
                      </button>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>

          <!-- PAGINATION -->
          <div class="pagination-bar pad">
            <span class="small text-muted">
              Showing {{ tickets().length }} of {{ totalElements() }} tickets (Page {{ currentPage() + 1 }} of {{ totalPages() || 1 }})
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

      <!-- TICKET DETAILS & CONVERSATION MODAL -->
      @if (activeTicket()) {
        <div class="modal-backdrop" (click)="closeTicketModal()">
          <div class="modal-card modal-xl" (click)="$event.stopPropagation()">
            <div class="modal-header">
              <div>
                <span class="ticket-header-num">{{ activeTicket()!.ticketNumber }}</span>
                <h3>{{ activeTicket()!.title }}</h3>
              </div>
              <button (click)="closeTicketModal()" class="btn-close">&times;</button>
            </div>

            <div class="modal-body ticket-modal-body">
              <!-- META INFO BAR -->
              <div class="ticket-meta-bar">
                <div>
                  <span class="meta-label">User:</span>
                  <strong>{{ activeTicket()!.userFullName }}</strong> ({{ activeTicket()!.userEmail }})
                </div>
                <div>
                  <span class="meta-label">Category:</span>
                  <span class="category-pill">{{ activeTicket()!.category }}</span>
                </div>
                <div>
                  <span class="meta-label">Priority:</span>
                  <span class="priority-pill" [class]="'priority-' + activeTicket()!.priority.toLowerCase()">
                    {{ activeTicket()!.priority }}
                  </span>
                </div>
                <div>
                  <span class="meta-label">Status:</span>
                  <span class="status-pill" [class]="'status-' + activeTicket()!.status.toLowerCase()">
                    {{ activeTicket()!.status }}
                  </span>
                </div>
                @if (activeTicket()!.bookingReference) {
                  <div>
                    <span class="meta-label">Booking Ref:</span>
                    <code>{{ activeTicket()!.bookingReference }}</code>
                  </div>
                }
              </div>

              <!-- RESOLUTION NOTES IF ANY -->
              @if (activeTicket()!.resolutionNotes) {
                <div class="resolution-banner">
                  <strong>Resolution Notes:</strong> {{ activeTicket()!.resolutionNotes }}
                  @if (activeTicket()!.resolvedAt) {
                    <div class="small text-muted mt-1">Resolved on {{ activeTicket()!.resolvedAt | date:'medium' }}</div>
                  }
                </div>
              }

              <!-- CONVERSATION THREAD -->
              <div class="messages-container">
                @for (msg of activeTicket()!.messages; track msg.messageId) {
                  <div class="msg-box" [class.msg-internal]="msg.isInternal">
                    <div class="msg-header">
                      <div class="msg-author">
                        <strong>{{ msg.senderName }}</strong>
                        <span class="sender-role-pill">{{ msg.senderRole }}</span>
                        @if (msg.isInternal) {
                          <span class="internal-tag">🔒 INTERNAL STAFF NOTE</span>
                        }
                      </div>
                      <span class="msg-time">{{ msg.createdAt | date:'short' }}</span>
                    </div>
                    <div class="msg-body">
                      {{ msg.messageText }}
                    </div>
                    @if (msg.attachmentUrl) {
                      <div class="msg-attachment">
                        <a [href]="msg.attachmentUrl" target="_blank" class="ir-btn ir-btn-outline btn-sm">
                          📎 View Attachment
                        </a>
                      </div>
                    }
                  </div>
                }
              </div>

              <!-- REPLY / INTERNAL NOTE FORM -->
              <div class="reply-section">
                <h4>Add Message / Internal Note</h4>
                <div class="form-group">
                  <textarea
                    [(ngModel)]="replyMessage"
                    rows="3"
                    placeholder="Type response to tourist or confidential staff note..."
                    class="ir-input"
                  ></textarea>
                </div>
                <div class="reply-controls">
                  <label class="internal-check-label">
                    <input type="checkbox" [(ngModel)]="replyIsInternal" />
                    <span>🔒 Staff-only internal note (Hidden from customer)</span>
                  </label>
                  <button
                    (click)="submitMessage()"
                    [disabled]="sendingMessage() || !replyMessage.trim()"
                    class="ir-btn ir-btn-primary"
                  >
                    {{ sendingMessage() ? 'Posting...' : (replyIsInternal ? 'Post Internal Note' : 'Send Reply') }}
                  </button>
                </div>
              </div>

              <!-- STATUS / WORKFLOW ACTION PANEL -->
              <div class="workflow-section">
                <h4>Update Ticket Workflow Status</h4>
                <div class="workflow-controls">
                  <select [(ngModel)]="targetStatus" class="ir-input status-select">
                    <option value="OPEN">OPEN</option>
                    <option value="UNDER_REVIEW">UNDER REVIEW</option>
                    <option value="WAITING_FOR_CUSTOMER">WAITING FOR CUSTOMER</option>
                    <option value="WAITING_FOR_PARTNER">WAITING FOR PARTNER</option>
                    <option value="IN_PROGRESS">IN PROGRESS</option>
                    <option value="RESOLVED">RESOLVED</option>
                    <option value="CLOSED">CLOSED</option>
                  </select>
                  <input
                    type="text"
                    [(ngModel)]="resolutionNotesInput"
                    placeholder="Resolution notes (required if resolving/closing)..."
                    class="ir-input resolution-input"
                  />
                  <button
                    (click)="submitStatusUpdate()"
                    [disabled]="updatingStatus()"
                    class="ir-btn ir-btn-primary"
                  >
                    {{ updatingStatus() ? 'Updating...' : 'Update Status' }}
                  </button>
                </div>
              </div>
            </div>

            <div class="modal-footer">
              <button (click)="closeTicketModal()" class="ir-btn ir-btn-outline">Close</button>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .admin-support-page { max-width: 1300px; margin: 0 auto; display: flex; flex-direction: column; gap: 1.25rem; }
    .page-head h2 { font-size: 1.5rem; font-weight: 700; color: var(--ir-navy); margin: 0 0 0.25rem 0; }
    .filter-bar { display: flex; flex-direction: column; gap: 1rem; background: var(--ir-surface); border: 1px solid var(--ir-border); border-radius: var(--ir-radius-md); }
    .search-input-group { display: flex; gap: 0.5rem; flex-wrap: wrap; }
    .search-input-group input { flex: 1; min-width: 240px; }
    .category-select { width: 200px; }
    .status-tabs { display: flex; gap: 0.5rem; flex-wrap: wrap; border-top: 1px solid var(--ir-border); padding-top: 0.75rem; }
    .tab-btn { background: none; border: 1px solid var(--ir-border); padding: 0.4rem 0.85rem; border-radius: 999px; font-size: 0.8rem; cursor: pointer; color: #64748b; font-weight: 500; }
    .tab-btn.active { background: var(--ir-navy); color: #fff; border-color: var(--ir-navy); }
    .table-card { background: var(--ir-surface); border: 1px solid var(--ir-border); border-radius: var(--ir-radius-md); overflow: hidden; }
    .ir-table { width: 100%; border-collapse: collapse; font-size: 0.875rem; }
    .ir-table th, .ir-table td { padding: 0.75rem 1rem; border-bottom: 1px solid var(--ir-border); text-align: left; }
    .ir-table th { background: #f8fafc; font-weight: 600; color: #475569; font-size: 0.75rem; text-transform: uppercase; letter-spacing: 0.04em; }
    .ticket-title-preview { max-width: 200px; font-size: 0.75rem; color: #64748b; }
    .category-pill { display: inline-block; font-size: 0.7rem; background: #e0f2fe; color: #0369a1; padding: 2px 6px; border-radius: 4px; font-weight: 500; margin-right: 0.25rem; }
    .priority-pill { display: inline-block; font-size: 0.7rem; padding: 2px 6px; border-radius: 4px; font-weight: 600; text-transform: uppercase; }
    .priority-low { background: #f1f5f9; color: #475569; }
    .priority-medium { background: #e0e7ff; color: #3730a3; }
    .priority-high { background: #ffedd5; color: #c2410c; }
    .priority-critical { background: #fee2e2; color: #b91c1c; }
    .status-pill { font-size: 0.75rem; font-weight: 600; padding: 2px 8px; border-radius: 12px; display: inline-block; }
    .status-open { background: #dbeafe; color: #1e40af; }
    .status-under_review { background: #fef3c7; color: #92400e; }
    .status-waiting_for_customer { background: #f3e8ff; color: #6b21a8; }
    .status-waiting_for_partner { background: #fed7aa; color: #9a3412; }
    .status-in_progress { background: #cffafe; color: #155e75; }
    .status-resolved { background: #dcfce7; color: #166534; }
    .status-closed { background: #f1f5f9; color: #475569; }
    .btn-action { border: 1px solid var(--ir-border); background: #fff; padding: 3px 8px; border-radius: 4px; font-size: 0.75rem; cursor: pointer; font-weight: 500; }
    .btn-open { color: var(--ir-teal); }
    .btn-action:hover { background: #f8fafc; }
    .pagination-bar { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.5rem; background: #fafafa; }
    .pager-buttons { display: flex; gap: 0.4rem; }
    .btn-sm { padding: 0.35rem 0.65rem; font-size: 0.8rem; }
    .modal-backdrop { position: fixed; inset: 0; background: rgba(0, 0, 0, 0.45); display: flex; align-items: center; justify-content: center; z-index: 1000; padding: 1rem; }
    .modal-card { background: #fff; border-radius: var(--ir-radius-md); max-width: 600px; width: 100%; box-shadow: var(--ir-shadow-lg); overflow: hidden; display: flex; flex-direction: column; }
    .modal-xl { max-width: 840px; }
    .modal-header { padding: 1rem 1.25rem; border-bottom: 1px solid var(--ir-border); display: flex; justify-content: space-between; align-items: flex-start; }
    .modal-header h3 { margin: 0; font-size: 1.15rem; color: var(--ir-navy); }
    .ticket-header-num { font-size: 0.75rem; font-weight: 700; color: var(--ir-teal); text-transform: uppercase; }
    .btn-close { background: none; border: none; font-size: 1.5rem; cursor: pointer; color: #64748b; }
    .ticket-modal-body { padding: 1.25rem; display: flex; flex-direction: column; gap: 1rem; max-height: 80vh; overflow-y: auto; }
    .ticket-meta-bar { display: flex; gap: 1rem; flex-wrap: wrap; background: #f8fafc; border: 1px solid #e2e8f0; padding: 0.75rem 1rem; border-radius: 6px; font-size: 0.825rem; }
    .meta-label { color: #64748b; font-size: 0.75rem; text-transform: uppercase; margin-right: 0.25rem; }
    .resolution-banner { background: #f0fdf4; border: 1px solid #bbf7d0; color: #166534; padding: 0.75rem 1rem; border-radius: 6px; font-size: 0.85rem; }
    .messages-container { display: flex; flex-direction: column; gap: 0.75rem; max-height: 320px; overflow-y: auto; padding: 0.5rem; border: 1px solid var(--ir-border); border-radius: 6px; background: #fafafa; }
    .msg-box { background: #fff; border: 1px solid #e2e8f0; padding: 0.75rem; border-radius: 6px; display: flex; flex-direction: column; gap: 0.35rem; }
    .msg-internal { background: #fffbeb !important; border-color: #fde68a !important; border-left: 4px solid #f59e0b !important; }
    .msg-header { display: flex; justify-content: space-between; font-size: 0.8rem; }
    .msg-author { display: flex; align-items: center; gap: 0.4rem; }
    .sender-role-pill { font-size: 0.65rem; background: #e2e8f0; padding: 1px 5px; border-radius: 3px; color: #475569; }
    .internal-tag { font-size: 0.65rem; background: #fef08a; color: #854d0e; padding: 1px 6px; border-radius: 3px; font-weight: 700; }
    .msg-time { color: #94a3b8; font-size: 0.75rem; }
    .msg-body { font-size: 0.85rem; color: #1e293b; line-height: 1.45; white-space: pre-line; }
    .msg-attachment { margin-top: 0.25rem; }
    .reply-section, .workflow-section { background: #f8fafc; border: 1px solid #e2e8f0; padding: 0.85rem; border-radius: 6px; display: flex; flex-direction: column; gap: 0.5rem; }
    .reply-section h4, .workflow-section h4 { margin: 0; font-size: 0.875rem; color: var(--ir-navy); }
    .reply-controls { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 0.5rem; }
    .internal-check-label { display: flex; align-items: center; gap: 0.4rem; font-size: 0.8rem; color: #854d0e; font-weight: 600; cursor: pointer; }
    .workflow-controls { display: flex; gap: 0.5rem; flex-wrap: wrap; }
    .status-select { width: 180px; }
    .resolution-input { flex: 1; min-width: 220px; }
    .modal-footer { padding: 0.85rem 1.25rem; border-top: 1px solid var(--ir-border); display: flex; justify-content: flex-end; gap: 0.5rem; background: #f8fafc; }
    .alert-danger { background: #fef2f2; border: 1px solid #fecaca; color: #b91c1c; border-radius: 6px; }
    .alert-success { background: #f0fdf4; border: 1px solid #bbf7d0; color: #15803d; border-radius: 6px; }
    .spinner { width: 28px; height: 28px; border: 3px solid rgba(22, 184, 166, 0.2); border-top-color: var(--ir-teal); border-radius: 50%; animation: spin 0.8s linear infinite; margin: 1rem auto; }
    @keyframes spin { to { transform: rotate(360deg); } }
  `],
})
export class AdminSupportComponent implements OnInit {
  private readonly adminService = inject(AdminManagementService);

  readonly tickets = signal<SupportTicketSummaryDto[]>([]);
  readonly loading = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);

  readonly totalElements = signal<number>(0);
  readonly totalPages = signal<number>(0);
  readonly currentPage = signal<number>(0);

  searchQuery = '';
  categoryFilter = '';
  statusFilter = '';

  readonly statusOptions = [
    { label: 'All Statuses', value: '' },
    { label: 'Open', value: 'OPEN' },
    { label: 'Under Review', value: 'UNDER_REVIEW' },
    { label: 'In Progress', value: 'IN_PROGRESS' },
    { label: 'Waiting for Customer', value: 'WAITING_FOR_CUSTOMER' },
    { label: 'Waiting for Partner', value: 'WAITING_FOR_PARTNER' },
    { label: 'Resolved', value: 'RESOLVED' },
    { label: 'Closed', value: 'CLOSED' },
  ];

  // Ticket Modal
  readonly activeTicket = signal<SupportTicketDetailDto | null>(null);
  replyMessage = '';
  replyIsInternal = false;
  readonly sendingMessage = signal<boolean>(false);

  targetStatus = 'UNDER_REVIEW';
  resolutionNotesInput = '';
  readonly updatingStatus = signal<boolean>(false);

  ngOnInit(): void {
    this.loadTickets();
  }

  loadTickets(): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    this.adminService
      .listSupportTickets({
        status: this.statusFilter || undefined,
        category: this.categoryFilter || undefined,
        search: this.searchQuery || undefined,
        page: this.currentPage(),
        size: 15,
      })
      .subscribe({
        next: (page: PageResponse<SupportTicketSummaryDto>) => {
          this.tickets.set(page.content || []);
          this.totalElements.set(page.totalElements || 0);
          this.totalPages.set(page.totalPages || 0);
          this.loading.set(false);
        },
        error: (err) => {
          this.errorMessage.set(err?.error?.message || 'Failed to load tickets.');
          this.loading.set(false);
        },
      });
  }

  applyFilters(): void {
    this.currentPage.set(0);
    this.loadTickets();
  }

  resetFilters(): void {
    this.searchQuery = '';
    this.categoryFilter = '';
    this.statusFilter = '';
    this.currentPage.set(0);
    this.loadTickets();
  }

  setStatusFilter(status: string): void {
    this.statusFilter = status;
    this.applyFilters();
  }

  goToPage(page: number): void {
    this.currentPage.set(page);
    this.loadTickets();
  }

  openTicketModal(publicId: string): void {
    this.adminService.getSupportTicket(publicId).subscribe({
      next: (ticket) => {
        this.activeTicket.set(ticket);
        this.targetStatus = ticket.status;
        this.resolutionNotesInput = ticket.resolutionNotes || '';
        this.replyMessage = '';
        this.replyIsInternal = false;
      },
      error: (err) => alert(err?.error?.message || 'Failed to fetch ticket thread.'),
    });
  }

  closeTicketModal(): void {
    this.activeTicket.set(null);
  }

  submitMessage(): void {
    const t = this.activeTicket();
    if (!t || !this.replyMessage.trim()) return;

    this.sendingMessage.set(true);
    this.adminService
      .addTicketMessage(t.publicId, this.replyMessage.trim(), undefined, this.replyIsInternal)
      .subscribe({
        next: (updated) => {
          this.sendingMessage.set(false);
          this.activeTicket.set(updated);
          this.replyMessage = '';
          this.replyIsInternal = false;
          this.loadTickets();
        },
        error: (err) => {
          this.sendingMessage.set(false);
          alert(err?.error?.message || 'Failed to send message.');
        },
      });
  }

  submitStatusUpdate(): void {
    const t = this.activeTicket();
    if (!t) return;

    this.updatingStatus.set(true);
    this.adminService
      .updateTicketStatus(t.publicId, this.targetStatus, this.resolutionNotesInput)
      .subscribe({
        next: (updated) => {
          this.updatingStatus.set(false);
          this.activeTicket.set(updated);
          this.successMessage.set(`Ticket ${t.ticketNumber} updated to ${this.targetStatus}.`);
          setTimeout(() => this.successMessage.set(null), 5000);
          this.loadTickets();
        },
        error: (err) => {
          this.updatingStatus.set(false);
          alert(err?.error?.message || 'Failed to update ticket status.');
        },
      });
  }
}

