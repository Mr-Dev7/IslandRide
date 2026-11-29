import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AdminManagementService } from '../../core/services/admin-management.service';
import { SubadminUserDto } from '../../core/models/admin.models';

@Component({
  selector: 'app-admin-subadmins',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="subadmins-page">
      <div class="page-header">
        <div>
          <h2>Subadmin Governance & Granular Permissions</h2>
          <p class="subtitle">Super Admin provisioning of operational subadmins with strict privilege isolation</p>
        </div>
        <button class="btn-create" (click)="openCreateModal()">+ Provision Subadmin</button>
      </div>

      @if (alertMessage()) {
        <div class="alert-box" [class.error]="isAlertError()">
          {{ alertMessage() }}
          <button class="btn-close-alert" (click)="alertMessage.set(null)">&times;</button>
        </div>
      }

      <div class="table-card">
        @if (isLoading()) {
          <div class="loading-state">Loading subadmins...</div>
        } @else if (subadmins().length === 0) {
          <div class="empty-state">No subadmin accounts provisioned yet.</div>
        } @else {
          <table class="data-table">
            <thead>
              <tr>
                <th>Administrator</th>
                <th>Role</th>
                <th>Status</th>
                <th>Assigned Permissions</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              @for (sub of subadmins(); track sub.id) {
                <tr>
                  <td>
                    <strong>{{ sub.fullName }}</strong>
                    <div class="email-sub">{{ sub.email }}</div>
                    @if (sub.phone) { <div class="phone-sub">{{ sub.phone }}</div> }
                  </td>
                  <td>
                    <span class="role-badge">{{ sub.role.replace('ROLE_', '') }}</span>
                  </td>
                  <td>
                    <span class="status-badge" [class.active]="sub.isActive" [class.suspended]="!sub.isActive">
                      {{ sub.isActive ? 'Active' : 'Suspended' }}
                    </span>
                  </td>
                  <td>
                    <div class="permissions-chips">
                      @for (perm of sub.permissions; track perm) {
                        <span class="perm-chip">{{ perm.replace('_', ' ') }}</span>
                      }
                      @if (!sub.permissions || sub.permissions.length === 0) {
                        <span class="no-perms">No operational permissions granted</span>
                      }
                    </div>
                  </td>
                  <td>
                    <div class="actions-row">
                      <button class="btn-sm btn-edit" (click)="openEditModal(sub)">Edit Permissions</button>
                      <button
                        class="btn-sm"
                        [class.btn-suspend]="sub.isActive"
                        [class.btn-activate]="!sub.isActive"
                        (click)="toggleStatus(sub)"
                      >
                        {{ sub.isActive ? 'Suspend' : 'Activate' }}
                      </button>
                    </div>
                  </td>
                </tr>
              }
            </tbody>
          </table>
        }
      </div>

      <!-- PROVISION SUBADMIN MODAL -->
      @if (isCreateModalOpen()) {
        <div class="modal-backdrop" (click)="isCreateModalOpen.set(false)">
          <div class="modal-dialog" (click)="$event.stopPropagation()">
            <div class="modal-header">
              <h3>Provision New Subadmin Account</h3>
              <button class="modal-close" (click)="isCreateModalOpen.set(false)">&times;</button>
            </div>
            <div class="modal-body">
              <div class="form-row">
                <div class="form-field">
                  <label>Full Name *</label>
                  <input type="text" [(ngModel)]="newFullName" placeholder="e.g. Priya Sharma" />
                </div>
                <div class="form-field">
                  <label>Email Address *</label>
                  <input type="email" [(ngModel)]="newEmail" placeholder="priya.ops@islandride.in" />
                </div>
              </div>
              <div class="form-row">
                <div class="form-field">
                  <label>Initial Password *</label>
                  <input type="password" [(ngModel)]="newPassword" placeholder="Strong temporary password" />
                </div>
                <div class="form-field">
                  <label>Phone Number</label>
                  <input type="tel" [(ngModel)]="newPhone" placeholder="+91 98765 00000" />
                </div>
              </div>
              <div class="form-field">
                <label>Admin Role *</label>
                <select [(ngModel)]="newRole">
                  <option value="OPERATIONS_ADMIN">OPERATIONS_ADMIN - Fleet, Driver, KYC, Trips</option>
                  <option value="FINANCE_ADMIN">FINANCE_ADMIN - Settlements, Commissions, Payouts</option>
                  <option value="SUPPORT_AGENT">SUPPORT_AGENT - Customer Tickets & Trip Support</option>
                </select>
              </div>

              <div class="perms-section">
                <label class="perms-label">Granular Permission Checklist</label>
                <div class="perms-grid">
                  @for (p of availablePermissions; track p.key) {
                    <label class="perm-checkbox">
                      <input
                        type="checkbox"
                        [checked]="isPermSelected(p.key)"
                        (change)="togglePerm(p.key)"
                      />
                      <span>{{ p.label }}</span>
                    </label>
                  }
                </div>
              </div>
            </div>
            <div class="modal-footer">
              <button class="btn-cancel" (click)="isCreateModalOpen.set(false)">Cancel</button>
              <button class="btn-primary" (click)="submitCreateSubadmin()">Provision Account</button>
            </div>
          </div>
        </div>
      }

      <!-- EDIT PERMISSIONS MODAL -->
      @if (editingSubadmin()) {
        <div class="modal-backdrop" (click)="editingSubadmin.set(null)">
          <div class="modal-dialog" (click)="$event.stopPropagation()">
            <div class="modal-header">
              <h3>Edit Permissions: {{ editingSubadmin()?.fullName }}</h3>
              <button class="modal-close" (click)="editingSubadmin.set(null)">&times;</button>
            </div>
            <div class="modal-body">
              <p>Email: <strong>{{ editingSubadmin()?.email }}</strong> &bull; Role: {{ editingSubadmin()?.role }}</p>
              <div class="perms-grid">
                @for (p of availablePermissions; track p.key) {
                  <label class="perm-checkbox">
                    <input
                      type="checkbox"
                      [checked]="editPermsList.includes(p.key)"
                      (change)="toggleEditPerm(p.key)"
                    />
                    <span>{{ p.label }}</span>
                  </label>
                }
              </div>
            </div>
            <div class="modal-footer">
              <button class="btn-cancel" (click)="editingSubadmin.set(null)">Cancel</button>
              <button class="btn-primary" (click)="savePermissions()">Save Changes</button>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .subadmins-page {
      padding: 1.5rem;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    }
    .page-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 1.5rem;
    }
    .page-header h2 {
      margin: 0 0 0.25rem;
      font-size: 1.5rem;
      color: #0f172a;
    }
    .subtitle {
      color: #64748b;
      margin: 0;
      font-size: 0.875rem;
    }
    .btn-create {
      background: #0d9488;
      color: #fff;
      border: none;
      padding: 0.625rem 1.25rem;
      border-radius: 0.375rem;
      font-weight: 600;
      cursor: pointer;
    }
    .alert-box {
      background: #ecfdf5;
      color: #065f46;
      border: 1px solid #10b981;
      padding: 0.75rem 1rem;
      border-radius: 0.375rem;
      margin-bottom: 1rem;
      display: flex;
      justify-content: space-between;
    }
    .alert-box.error {
      background: #fef2f2;
      color: #991b1b;
      border-color: #f87171;
    }
    .btn-close-alert {
      background: none;
      border: none;
      font-size: 1.25rem;
      cursor: pointer;
    }
    .table-card {
      background: #fff;
      border: 1px solid #e2e8f0;
      border-radius: 0.5rem;
      overflow-x: auto;
    }
    .data-table {
      width: 100%;
      border-collapse: collapse;
      font-size: 0.8125rem;
      text-align: left;
    }
    .data-table th, .data-table td {
      padding: 0.75rem 1rem;
      border-bottom: 1px solid #e2e8f0;
      vertical-align: top;
    }
    .data-table th {
      background: #f8fafc;
      color: #475569;
      font-weight: 600;
    }
    .email-sub, .phone-sub {
      color: #64748b;
      font-size: 0.75rem;
    }
    .role-badge {
      display: inline-block;
      background: #e0e7ff;
      color: #3730a3;
      padding: 0.2rem 0.5rem;
      border-radius: 0.25rem;
      font-size: 0.75rem;
      font-weight: 600;
    }
    .status-badge {
      display: inline-block;
      padding: 0.2rem 0.5rem;
      border-radius: 9999px;
      font-size: 0.6875rem;
      font-weight: 700;
      text-transform: uppercase;
    }
    .status-badge.active { background: #dcfce7; color: #166534; }
    .status-badge.suspended { background: #fef2f2; color: #991b1b; }
    .permissions-chips {
      display: flex;
      flex-wrap: wrap;
      gap: 0.25rem;
      max-width: 400px;
    }
    .perm-chip {
      background: #f1f5f9;
      color: #334155;
      padding: 0.15rem 0.4rem;
      border-radius: 0.25rem;
      font-size: 0.6875rem;
    }
    .no-perms {
      color: #94a3b8;
      font-style: italic;
      font-size: 0.75rem;
    }
    .actions-row {
      display: flex;
      gap: 0.375rem;
    }
    .btn-sm {
      padding: 0.3rem 0.6rem;
      border-radius: 0.25rem;
      font-size: 0.75rem;
      font-weight: 600;
      cursor: pointer;
      border: 1px solid transparent;
    }
    .btn-edit { background: #f1f5f9; color: #334155; border-color: #cbd5e1; }
    .btn-suspend { background: #fee2e2; color: #991b1b; }
    .btn-activate { background: #dcfce7; color: #166534; }
    .modal-backdrop {
      position: fixed;
      inset: 0;
      background: rgba(0,0,0,0.5);
      display: flex;
      align-items: center;
      justify-content: center;
      z-index: 1000;
    }
    .modal-dialog {
      background: #fff;
      border-radius: 0.5rem;
      width: 90%;
      max-width: 600px;
      padding: 1.5rem;
      max-height: 90vh;
      overflow-y: auto;
    }
    .modal-header {
      display: flex;
      justify-content: space-between;
      margin-bottom: 1.25rem;
    }
    .modal-close {
      background: none;
      border: none;
      font-size: 1.5rem;
      cursor: pointer;
    }
    .form-row {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 0.75rem;
      margin-bottom: 0.75rem;
    }
    .form-field {
      display: flex;
      flex-direction: column;
      gap: 0.25rem;
      margin-bottom: 0.75rem;
    }
    .form-field label {
      font-size: 0.8125rem;
      font-weight: 600;
      color: #334155;
    }
    .form-field input, .form-field select {
      padding: 0.5rem;
      border: 1px solid #cbd5e1;
      border-radius: 0.375rem;
      font-size: 0.875rem;
    }
    .perms-section {
      margin-top: 1rem;
    }
    .perms-label {
      display: block;
      font-size: 0.8125rem;
      font-weight: 700;
      color: #1e293b;
      margin-bottom: 0.5rem;
    }
    .perms-grid {
      display: grid;
      grid-template-columns: 1fr 1fr;
      gap: 0.5rem;
      background: #f8fafc;
      padding: 0.75rem;
      border-radius: 0.375rem;
    }
    .perm-checkbox {
      display: flex;
      align-items: center;
      gap: 0.5rem;
      font-size: 0.75rem;
      color: #334155;
      cursor: pointer;
    }
    .modal-footer {
      display: flex;
      justify-content: flex-end;
      gap: 0.5rem;
      margin-top: 1.25rem;
    }
    .btn-cancel {
      background: #f1f5f9;
      border: 1px solid #cbd5e1;
      padding: 0.5rem 1rem;
      border-radius: 0.375rem;
      cursor: pointer;
    }
    .btn-primary {
      background: #0d9488;
      color: #fff;
      border: none;
      padding: 0.5rem 1.25rem;
      border-radius: 0.375rem;
      font-weight: 600;
      cursor: pointer;
    }
    .loading-state, .empty-state {
      padding: 2.5rem;
      text-align: center;
      color: #64748b;
    }
  `]
})
export class AdminSubadminsComponent implements OnInit {
  private readonly adminService = inject(AdminManagementService);

  subadmins = signal<SubadminUserDto[]>([]);
  isLoading = signal(false);
  alertMessage = signal<string | null>(null);
  isAlertError = signal(false);

  isCreateModalOpen = signal(false);
  editingSubadmin = signal<SubadminUserDto | null>(null);

  // New Subadmin Form
  newFullName = '';
  newEmail = '';
  newPassword = '';
  newPhone = '';
  newRole = 'OPERATIONS_ADMIN';
  selectedPermsList: string[] = ['KYC_DOCUMENT_VERIFICATION', 'VEHICLE_DRIVER_VERIFICATION', 'BOOKING_OPERATIONS'];
  editPermsList: string[] = [];

  readonly availablePermissions = [
    { key: 'CUSTOMER_MANAGEMENT', label: 'Customer Management & Verification' },
    { key: 'PARTNER_MANAGEMENT', label: 'Partner Onboarding & Profiles' },
    { key: 'KYC_DOCUMENT_VERIFICATION', label: 'Partner KYC & Document Review' },
    { key: 'BACKGROUND_VERIFICATION', label: 'Background & Identity Checks' },
    { key: 'VEHICLE_DRIVER_VERIFICATION', label: 'Vehicle & Driver Compliance' },
    { key: 'BOOKING_OPERATIONS', label: 'Booking & Dispatch Operations' },
    { key: 'SERVICE_MANAGEMENT', label: 'Multi-Service Catalog & Routes' },
    { key: 'EVENT_APPROVAL', label: 'Island Event Moderation (15-Day)' },
    { key: 'CUSTOMER_SUPPORT', label: 'Customer Support Tickets' },
    { key: 'COMMISSION_REPORTS', label: 'Platform Commission Reports' },
    { key: 'PLATFORM_ANALYTICS', label: 'System Analytics & Activity Logs' },
    { key: 'CONTENT_MANAGEMENT', label: 'Shop Content & Banner Moderation' },
  ];

  ngOnInit(): void {
    this.loadSubadmins();
  }

  loadSubadmins(): void {
    this.isLoading.set(true);
    this.adminService.listSubadmins().subscribe({
      next: (data) => {
        this.subadmins.set(data);
        this.isLoading.set(false);
      },
      error: (err) => {
        this.showAlert(err?.error?.message || 'Failed to load subadmins.', true);
        this.isLoading.set(false);
      },
    });
  }

  openCreateModal(): void {
    this.newFullName = '';
    this.newEmail = '';
    this.newPassword = '';
    this.newPhone = '';
    this.newRole = 'OPERATIONS_ADMIN';
    this.selectedPermsList = ['KYC_DOCUMENT_VERIFICATION', 'VEHICLE_DRIVER_VERIFICATION', 'BOOKING_OPERATIONS'];
    this.isCreateModalOpen.set(true);
  }

  isPermSelected(key: string): boolean {
    return this.selectedPermsList.includes(key);
  }

  togglePerm(key: string): void {
    if (this.selectedPermsList.includes(key)) {
      this.selectedPermsList = this.selectedPermsList.filter((k) => k !== key);
    } else {
      this.selectedPermsList.push(key);
    }
  }

  submitCreateSubadmin(): void {
    if (!this.newFullName.trim() || !this.newEmail.trim() || !this.newPassword.trim()) {
      this.showAlert('Name, email and password are required.', true);
      return;
    }

    this.adminService.createSubadmin({
      fullName: this.newFullName.trim(),
      email: this.newEmail.trim().toLowerCase(),
      password: this.newPassword,
      phone: this.newPhone.trim() || undefined,
      role: this.newRole,
      permissions: this.selectedPermsList,
    }).subscribe({
      next: () => {
        this.isCreateModalOpen.set(false);
        this.showAlert('Subadmin account successfully provisioned with designated permissions.', false);
        this.loadSubadmins();
      },
      error: (err) => {
        this.showAlert(err?.error?.message || 'Failed to create subadmin account.', true);
      },
    });
  }

  openEditModal(sub: SubadminUserDto): void {
    this.editingSubadmin.set(sub);
    this.editPermsList = [...(sub.permissions || [])];
  }

  toggleEditPerm(key: string): void {
    if (this.editPermsList.includes(key)) {
      this.editPermsList = this.editPermsList.filter((k) => k !== key);
    } else {
      this.editPermsList.push(key);
    }
  }

  savePermissions(): void {
    const sub = this.editingSubadmin();
    if (!sub) return;

    this.adminService.updateSubadminPermissions(sub.id, this.editPermsList).subscribe({
      next: () => {
        this.editingSubadmin.set(null);
        this.showAlert('Subadmin permissions updated successfully.', false);
        this.loadSubadmins();
      },
      error: (err) => {
        this.showAlert(err?.error?.message || 'Failed to update permissions.', true);
      },
    });
  }

  toggleStatus(sub: SubadminUserDto): void {
    this.adminService.toggleSubadminStatus(sub.id).subscribe({
      next: (res) => {
        this.showAlert(`Subadmin account ${res.fullName} is now ${res.isActive ? 'Active' : 'Suspended'}.`, false);
        this.loadSubadmins();
      },
      error: (err) => {
        this.showAlert(err?.error?.message || 'Failed to toggle status.', true);
      },
    });
  }

  private showAlert(msg: string, isError: boolean): void {
    this.alertMessage.set(msg);
    this.isAlertError.set(isError);
  }
}

