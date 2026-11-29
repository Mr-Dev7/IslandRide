import { CommonModule } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AdminManagementService } from '../../core/services/admin-management.service';
import { AuthService } from '../../core/services/auth.service';
import { SystemSettingDto } from '../../core/models/admin.models';

@Component({
  selector: 'app-admin-settings',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="admin-settings-page">
      <div class="page-head">
        <div>
          <h2>Platform Configuration & Operational Parameters</h2>
          <p class="muted">Manage island rental operating hours, tax brackets, platform convenience fees, and cancellation refund thresholds.</p>
        </div>
        <div class="actions-row">
          <button (click)="loadSettings()" [disabled]="loading()" class="ir-btn ir-btn-outline">
            {{ loading() ? 'Refreshing...' : '↻ Reload Settings' }}
          </button>
        </div>
      </div>

      @if (!isSuperAdmin()) {
        <div class="alert alert-warning pad">
          <strong>Read-Only Access:</strong> Modifying operational system settings requires the <code>ROLE_SUPER_ADMIN</code> platform privilege.
        </div>
      }

      @if (errorMessage()) {
        <div class="alert alert-danger pad">{{ errorMessage() }}</div>
      }

      @if (successMessage()) {
        <div class="alert alert-success pad">{{ successMessage() }}</div>
      }

      <!-- SETTINGS TABLE -->
      <div class="ir-card table-card">
        @if (loading()) {
          <div class="pad text-center">
            <div class="spinner"></div>
            <p class="muted">Loading system settings...</p>
          </div>
        } @else if (settings().length === 0) {
          <div class="pad text-center empty-state">
            <p>No system settings found.</p>
          </div>
        } @else {
          <div class="table-responsive">
            <table class="ir-table">
              <thead>
                <tr>
                  <th>Setting Key & Description</th>
                  <th>Data Type</th>
                  <th>Current Value</th>
                  <th>Last Modified</th>
                  <th>Modified By</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                @for (s of settings(); track s.settingKey) {
                  <tr>
                    <td>
                      <div class="setting-key"><code>{{ s.settingKey }}</code></div>
                      <div class="setting-desc">{{ s.description }}</div>
                    </td>
                    <td>
                      <span class="type-pill" [class]="'type-' + s.dataType.toLowerCase()">
                        {{ s.dataType }}
                      </span>
                    </td>
                    <td>
                      <span class="setting-val-display">
                        {{ s.isEncrypted ? '••••••••' : s.settingValue }}
                      </span>
                    </td>
                    <td class="small">{{ s.updatedAt | date:'short' }}</td>
                    <td class="small text-muted">{{ s.updatedByEmail || 'System Default' }}</td>
                    <td>
                      @if (isSuperAdmin()) {
                        <button (click)="openEditModal(s)" class="btn-action btn-edit">
                          Configure
                        </button>
                      } @else {
                        <span class="text-muted small">Locked</span>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </div>

      <!-- EDIT SETTING MODAL -->
      @if (editingSetting()) {
        <div class="modal-backdrop" (click)="closeEditModal()">
          <div class="modal-card" (click)="$event.stopPropagation()">
            <div class="modal-header">
              <h3>Configure Operational Parameter</h3>
              <button (click)="closeEditModal()" class="btn-close">&times;</button>
            </div>
            <div class="modal-body">
              <div class="form-group">
                <label>Setting Key</label>
                <input type="text" [value]="editingSetting()!.settingKey" disabled class="ir-input disabled-input" />
              </div>

              <div class="form-group">
                <label>Description</label>
                <p class="small text-muted">{{ editingSetting()!.description }}</p>
              </div>

              <div class="form-group">
                <label for="settingInput">
                  Value (Type: <strong>{{ editingSetting()!.dataType }}</strong>)
                </label>
                <input
                  id="settingInput"
                  type="text"
                  [(ngModel)]="editValue"
                  class="ir-input"
                  placeholder="Enter new parameter value..."
                />
                @if (editingSetting()!.dataType === 'NUMBER') {
                  <span class="small text-muted">Must be a valid numeric format (e.g., 99.00 or 24).</span>
                } @else if (editingSetting()!.dataType === 'BOOLEAN') {
                  <span class="small text-muted">Must be 'true' or 'false'.</span>
                }
              </div>

              @if (modalError()) {
                <div class="alert alert-danger pad">{{ modalError() }}</div>
              }
            </div>
            <div class="modal-footer">
              <button (click)="closeEditModal()" [disabled]="saving()" class="ir-btn ir-btn-outline">
                Cancel
              </button>
              <button (click)="saveSetting()" [disabled]="saving() || !editValue.trim()" class="ir-btn ir-btn-primary">
                {{ saving() ? 'Saving...' : 'Save & Record Audit Log' }}
              </button>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .admin-settings-page { max-width: 1300px; margin: 0 auto; display: flex; flex-direction: column; gap: 1.25rem; }
    .page-head { display: flex; justify-content: space-between; align-items: flex-start; gap: 1rem; flex-wrap: wrap; }
    .page-head h2 { font-size: 1.5rem; font-weight: 700; color: var(--ir-navy); margin: 0 0 0.25rem 0; }
    .table-card { background: var(--ir-surface); border: 1px solid var(--ir-border); border-radius: var(--ir-radius-md); overflow: hidden; }
    .ir-table { width: 100%; border-collapse: collapse; font-size: 0.875rem; }
    .ir-table th, .ir-table td { padding: 0.75rem 1rem; border-bottom: 1px solid var(--ir-border); text-align: left; }
    .ir-table th { background: #f8fafc; font-weight: 600; color: #475569; font-size: 0.75rem; text-transform: uppercase; letter-spacing: 0.04em; }
    .setting-key code { color: var(--ir-navy); font-weight: 600; font-size: 0.85rem; }
    .setting-desc { font-size: 0.75rem; color: #64748b; margin-top: 2px; }
    .type-pill { font-size: 0.7rem; font-weight: 600; padding: 2px 6px; border-radius: 4px; text-transform: uppercase; }
    .type-number { background: #eff6ff; color: #1d4ed8; }
    .type-boolean { background: #fdf4ff; color: #a21caf; }
    .type-string { background: #f1f5f9; color: #475569; }
    .setting-val-display { font-family: monospace; font-size: 0.9rem; font-weight: 600; color: #0f172a; }
    .btn-action { border: 1px solid var(--ir-border); background: #fff; padding: 3px 8px; border-radius: 4px; font-size: 0.75rem; cursor: pointer; font-weight: 500; }
    .btn-edit { color: var(--ir-teal); }
    .btn-action:hover { background: #f8fafc; }
    .modal-backdrop { position: fixed; inset: 0; background: rgba(0, 0, 0, 0.45); display: flex; align-items: center; justify-content: center; z-index: 1000; padding: 1rem; }
    .modal-card { background: #fff; border-radius: var(--ir-radius-md); max-width: 520px; width: 100%; box-shadow: var(--ir-shadow-lg); overflow: hidden; display: flex; flex-direction: column; }
    .modal-header { padding: 1rem 1.25rem; border-bottom: 1px solid var(--ir-border); display: flex; justify-content: space-between; align-items: center; }
    .modal-header h3 { margin: 0; font-size: 1.15rem; color: var(--ir-navy); }
    .btn-close { background: none; border: none; font-size: 1.5rem; cursor: pointer; color: #64748b; }
    .modal-body { padding: 1.25rem; display: flex; flex-direction: column; gap: 1rem; }
    .disabled-input { background: #f1f5f9; cursor: not-allowed; }
    .form-group { display: flex; flex-direction: column; gap: 0.35rem; }
    .form-group label { font-size: 0.8rem; font-weight: 600; color: #334155; }
    .modal-footer { padding: 0.85rem 1.25rem; border-top: 1px solid var(--ir-border); display: flex; justify-content: flex-end; gap: 0.5rem; background: #f8fafc; }
    .alert-warning { background: #fffbeb; border: 1px solid #fef3c7; color: #92400e; border-radius: 6px; }
    .alert-danger { background: #fef2f2; border: 1px solid #fecaca; color: #b91c1c; border-radius: 6px; }
    .alert-success { background: #f0fdf4; border: 1px solid #bbf7d0; color: #15803d; border-radius: 6px; }
    .spinner { width: 28px; height: 28px; border: 3px solid rgba(22, 184, 166, 0.2); border-top-color: var(--ir-teal); border-radius: 50%; animation: spin 0.8s linear infinite; margin: 1rem auto; }
    @keyframes spin { to { transform: rotate(360deg); } }
  `],
})
export class AdminSettingsComponent implements OnInit {
  private readonly adminService = inject(AdminManagementService);
  private readonly authService = inject(AuthService);

  readonly settings = signal<SystemSettingDto[]>([]);
  readonly loading = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);

  readonly isSuperAdmin = computed(() => {
    const roles = this.authService.currentUser()?.roles ?? [];
    return roles.includes('ROLE_SUPER_ADMIN');
  });

  // Edit Modal
  readonly editingSetting = signal<SystemSettingDto | null>(null);
  editValue = '';
  readonly saving = signal<boolean>(false);
  readonly modalError = signal<string | null>(null);

  ngOnInit(): void {
    this.loadSettings();
  }

  loadSettings(): void {
    this.loading.set(true);
    this.errorMessage.set(null);
    this.adminService.listSettings().subscribe({
      next: (data) => {
        this.settings.set(data || []);
        this.loading.set(false);
      },
      error: (err) => {
        this.errorMessage.set(err?.error?.message || 'Failed to load system settings.');
        this.loading.set(false);
      },
    });
  }

  openEditModal(s: SystemSettingDto): void {
    this.editingSetting.set(s);
    this.editValue = s.settingValue;
    this.modalError.set(null);
  }

  closeEditModal(): void {
    this.editingSetting.set(null);
  }

  saveSetting(): void {
    const s = this.editingSetting();
    if (!s) return;

    this.saving.set(true);
    this.modalError.set(null);

    this.adminService.updateSetting(s.settingKey, this.editValue).subscribe({
      next: (updated) => {
        this.saving.set(false);
        this.closeEditModal();
        this.successMessage.set(`Successfully updated parameter '${s.settingKey}' to '${updated.settingValue}'.`);
        setTimeout(() => this.successMessage.set(null), 5000);
        this.loadSettings();
      },
      error: (err) => {
        this.saving.set(false);
        this.modalError.set(err?.error?.message || 'Failed to update setting.');
      },
    });
  }
}

