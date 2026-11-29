import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { OnboardingService } from '../../core/services/onboarding.service';
import {
  DynamicRegistrationFormDto,
  DynamicFormFieldDto,
  DynamicDocumentRequirementDto,
  CreateFormDraftRequest,
  CreateFormFieldRequest,
  CreateDocumentRequirementRequest,
  DynamicFieldType,
  DynamicFieldSection,
  DynamicDocumentScope
} from '../../core/models/onboarding.models';

@Component({
  selector: 'app-admin-form-builder',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="form-builder-container">
      <header class="fb-header">
        <div>
          <h1>Dynamic Registration Form Builder</h1>
          <p class="fb-sub">
            Configure partner registration fields, mandatory compliance documents, and verification rules per service track without deploying code.
          </p>
        </div>

        <div class="service-selector">
          @for (svc of serviceTypes; track svc) {
            <button
              type="button"
              class="svc-pill"
              [class.active]="selectedService() === svc"
              (click)="selectService(svc)"
            >
              {{ getServiceLabel(svc) }}
            </button>
          }
        </div>
      </header>

      @if (errorMessage()) {
        <div class="alert alert-error">
          <span>{{ errorMessage() }}</span>
          <button type="button" class="btn-dismiss" (click)="errorMessage.set(null)">×</button>
        </div>
      }

      @if (successMessage()) {
        <div class="alert alert-success">
          <span>{{ successMessage() }}</span>
          <button type="button" class="btn-dismiss" (click)="successMessage.set(null)">×</button>
        </div>
      }

      <!-- Version Bar -->
      <section class="version-bar">
        <div class="version-info">
          <span class="label">Current Service:</span>
          <span class="badge badge-primary">{{ selectedService() }}</span>

          @if (activeForm()) {
            <span class="version-tag">Version {{ activeForm()!.version }}</span>
            @if (activeForm()!.isPublished) {
              <span class="badge badge-success">● Published & Active</span>
            } @else {
              <span class="badge badge-warning">Draft (Inactive)</span>
            }
          }
        </div>

        <div class="version-actions">
          <select
            class="version-select"
            [ngModel]="activeForm()?.publicId"
            (ngModelChange)="onSelectFormVersion($event)"
          >
            @for (f of currentServiceForms(); track f.publicId) {
              <option [value]="f.publicId">
                v{{ f.version }}: {{ f.title }} {{ f.isPublished ? '(Published)' : '(Draft)' }}
              </option>
            }
          </select>

          <button type="button" class="btn btn-secondary btn-sm" (click)="openDraftModal()">
            + New Draft Version
          </button>

          @if (activeForm() && !activeForm()!.isPublished) {
            <button type="button" class="btn btn-success btn-sm" (click)="publishForm()">
              ✓ Publish This Version
            </button>
          }
        </div>
      </section>

      <!-- Main Tabs -->
      <nav class="tabs-nav">
        <button
          type="button"
          class="tab-btn"
          [class.active]="activeTab() === 'fields'"
          (click)="activeTab.set('fields')"
        >
          Form Fields ({{ activeForm()?.fields?.length || 0 }})
        </button>
        <button
          type="button"
          class="tab-btn"
          [class.active]="activeTab() === 'documents'"
          (click)="activeTab.set('documents')"
        >
          Document Requirements ({{ activeForm()?.documentRequirements?.length || 0 }})
        </button>
        <button
          type="button"
          class="tab-btn"
          [class.active]="activeTab() === 'preview'"
          (click)="activeTab.set('preview')"
        >
          Applicant Preview
        </button>
      </nav>

      <!-- TAB 1: FORM FIELDS -->
      @if (activeTab() === 'fields') {
        <section class="tab-panel">
          <div class="panel-header">
            <div>
              <h3>Dynamic Input Fields</h3>
              <p>Fields rendered dynamically in the partner onboarding registration wizard.</p>
            </div>
            <button type="button" class="btn btn-primary btn-sm" (click)="openAddFieldModal()">
              + Add Field
            </button>
          </div>

          @if (!activeForm() || activeForm()!.fields.length === 0) {
            <div class="empty-state">
              <p>No fields configured for this form version yet.</p>
              <button type="button" class="btn btn-outline btn-sm" (click)="openAddFieldModal()">Add First Field</button>
            </div>
          } @else {
            <div class="table-responsive">
              <table class="fb-table">
                <thead>
                  <tr>
                    <th>Order</th>
                    <th>Field Key</th>
                    <th>Label</th>
                    <th>Type</th>
                    <th>Section</th>
                    <th>Mandatory</th>
                    <th>Options / Format</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  @for (field of activeForm()!.fields; track field.publicId) {
                    <tr>
                      <td class="font-mono">{{ field.displayOrder }}</td>
                      <td class="font-mono font-bold">{{ field.fieldKey }}</td>
                      <td>{{ field.label }}</td>
                      <td>
                        <span class="type-badge">{{ field.fieldType }}</span>
                      </td>
                      <td>
                        <span class="section-badge">{{ field.section }}</span>
                      </td>
                      <td>
                        @if (field.isMandatory) {
                          <span class="badge badge-danger">Required</span>
                        } @else {
                          <span class="badge badge-neutral">Optional</span>
                        }
                      </td>
                      <td>
                        @if (field.options && field.options.length > 0) {
                          <span class="options-summary">{{ field.options.length }} options</span>
                        } @else if (field.validationRegex) {
                          <code class="regex-code">{{ field.validationRegex }}</code>
                        } @else {
                          <span class="text-muted">—</span>
                        }
                      </td>
                      <td class="table-actions">
                        <button type="button" class="btn-icon" (click)="editField(field)" title="Edit">✎</button>
                        <button type="button" class="btn-icon danger" (click)="deleteField(field.publicId)" title="Delete">🗑</button>
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          }
        </section>
      }

      <!-- TAB 2: DOCUMENT REQUIREMENTS -->
      @if (activeTab() === 'documents') {
        <section class="tab-panel">
          <div class="panel-header">
            <div>
              <h3>Verification Document Checklist</h3>
              <p>Specific document proofs required from the partner before approval.</p>
            </div>
            <button type="button" class="btn btn-primary btn-sm" (click)="openAddDocModal()">
              + Add Document Requirement
            </button>
          </div>

          @if (!activeForm() || activeForm()!.documentRequirements.length === 0) {
            <div class="empty-state">
              <p>No document requirements configured for this form version yet.</p>
              <button type="button" class="btn btn-outline btn-sm" (click)="openAddDocModal()">Add First Requirement</button>
            </div>
          } @else {
            <div class="table-responsive">
              <table class="fb-table">
                <thead>
                  <tr>
                    <th>Order</th>
                    <th>Doc Code</th>
                    <th>Title & Description</th>
                    <th>Scope</th>
                    <th>Mandatory</th>
                    <th>Requires Expiry</th>
                    <th>Accepted Formats</th>
                    <th>Max Size</th>
                    <th>Actions</th>
                  </tr>
                </thead>
                <tbody>
                  @for (doc of activeForm()!.documentRequirements; track doc.publicId) {
                    <tr>
                      <td class="font-mono">{{ doc.displayOrder }}</td>
                      <td class="font-mono font-bold">{{ doc.documentCode }}</td>
                      <td>
                        <div class="doc-title">{{ doc.title }}</div>
                        @if (doc.description) {
                          <div class="doc-desc">{{ doc.description }}</div>
                        }
                      </td>
                      <td>
                        <span class="scope-badge">{{ doc.scope }}</span>
                      </td>
                      <td>
                        @if (doc.isMandatory) {
                          <span class="badge badge-danger">Mandatory</span>
                        } @else {
                          <span class="badge badge-neutral">Optional</span>
                        }
                      </td>
                      <td>
                        @if (doc.requiresExpiryDate) {
                          <span class="badge badge-warning">Expiry Date Required</span>
                        } @else {
                          <span class="text-muted">No</span>
                        }
                      </td>
                      <td><span class="format-tag">{{ doc.acceptedFormats }}</span></td>
                      <td>{{ formatFileSize(doc.maxFileSizeBytes) }}</td>
                      <td class="table-actions">
                        <button type="button" class="btn-icon" (click)="editDoc(doc)" title="Edit">✎</button>
                        <button type="button" class="btn-icon danger" (click)="deleteDoc(doc.publicId)" title="Delete">🗑</button>
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          }
        </section>
      }

      <!-- TAB 3: APPLICANT PREVIEW -->
      @if (activeTab() === 'preview') {
        <section class="tab-panel preview-panel">
          <div class="preview-card">
            <div class="preview-badge">LIVE SIMULATION</div>
            <h3>{{ activeForm()?.title }}</h3>
            <p class="preview-desc">{{ activeForm()?.description }}</p>

            <h4 class="preview-section-title">1. Dynamic Information Fields</h4>
            <div class="preview-fields-grid">
              @for (f of activeForm()?.fields; track f.publicId) {
                <div class="preview-field-box">
                  <label class="preview-label">
                    {{ f.label }}
                    @if (f.isMandatory) { <span class="required">*</span> }
                  </label>
                  @if (f.fieldType === 'TEXT' || f.fieldType === 'NUMBER' || f.fieldType === 'DATE') {
                    <input
                      [type]="f.fieldType === 'NUMBER' ? 'number' : (f.fieldType === 'DATE' ? 'date' : 'text')"
                      class="preview-input"
                      [placeholder]="f.placeholder || ''"
                      disabled
                    />
                  } @else if (f.fieldType === 'SELECT') {
                    <select class="preview-input" disabled>
                      <option value="">{{ f.placeholder || 'Select an option' }}</option>
                      @for (opt of f.options; track opt) {
                        <option>{{ opt }}</option>
                      }
                    </select>
                  } @else if (f.fieldType === 'TEXTAREA') {
                    <textarea class="preview-input" rows="2" [placeholder]="f.placeholder || ''" disabled></textarea>
                  } @else if (f.fieldType === 'CHECKBOX') {
                    <div class="preview-checkbox">
                      <input type="checkbox" disabled />
                      <span>{{ f.helpText || f.label }}</span>
                    </div>
                  }
                  @if (f.helpText && f.fieldType !== 'CHECKBOX') {
                    <span class="preview-help">{{ f.helpText }}</span>
                  }
                </div>
              }
            </div>

            <h4 class="preview-section-title">2. Required Document Uploads</h4>
            <div class="preview-docs-grid">
              @for (d of activeForm()?.documentRequirements; track d.publicId) {
                <div class="preview-doc-box">
                  <div class="doc-icon">📄</div>
                  <div class="doc-meta">
                    <div class="doc-name">
                      {{ d.title }}
                      @if (d.isMandatory) { <span class="required">*</span> }
                    </div>
                    <div class="doc-hint">
                      Formats: {{ d.acceptedFormats }} • Max: {{ formatFileSize(d.maxFileSizeBytes) }}
                    </div>
                    @if (d.requiresExpiryDate) {
                      <div class="expiry-hint">📅 Requires document expiry date</div>
                    }
                  </div>
                  <button type="button" class="btn btn-outline btn-xs" disabled>Choose File</button>
                </div>
              }
            </div>
          </div>
        </section>
      }

      <!-- MODAL: ADD / EDIT FIELD -->
      @if (showFieldModal()) {
        <div class="modal-backdrop">
          <div class="modal-card">
            <div class="modal-header">
              <h3>{{ editingFieldId ? 'Edit Dynamic Field' : 'Add Dynamic Field' }}</h3>
              <button type="button" class="btn-close" (click)="closeFieldModal()">×</button>
            </div>
            <form (ngSubmit)="saveField()" class="modal-form">
              <div class="form-row">
                <div class="form-group col-6">
                  <label>Field Key (unique identifier) *</label>
                  <input
                    type="text"
                    [(ngModel)]="fieldForm.fieldKey"
                    name="fieldKey"
                    required
                    [disabled]="!!editingFieldId"
                    placeholder="e.g. business_years"
                  />
                </div>
                <div class="form-group col-6">
                  <label>Label *</label>
                  <input
                    type="text"
                    [(ngModel)]="fieldForm.label"
                    name="label"
                    required
                    placeholder="e.g. Years in Rental Business"
                  />
                </div>
              </div>

              <div class="form-row">
                <div class="form-group col-4">
                  <label>Field Type *</label>
                  <select [(ngModel)]="fieldForm.fieldType" name="fieldType" required>
                    <option value="TEXT">TEXT</option>
                    <option value="NUMBER">NUMBER</option>
                    <option value="DATE">DATE</option>
                    <option value="SELECT">SELECT</option>
                    <option value="CHECKBOX">CHECKBOX</option>
                    <option value="TEXTAREA">TEXTAREA</option>
                  </select>
                </div>
                <div class="form-group col-4">
                  <label>Section *</label>
                  <select [(ngModel)]="fieldForm.section" name="section" required>
                    <option value="BUSINESS_INFO">BUSINESS_INFO</option>
                    <option value="OWNER_INFO">OWNER_INFO</option>
                    <option value="OPERATIONAL_INFO">OPERATIONAL_INFO</option>
                    <option value="COMPLIANCE_INFO">COMPLIANCE_INFO</option>
                  </select>
                </div>
                <div class="form-group col-4">
                  <label>Display Order</label>
                  <input type="number" [(ngModel)]="fieldForm.displayOrder" name="displayOrder" />
                </div>
              </div>

              <div class="form-group">
                <label>Placeholder</label>
                <input type="text" [(ngModel)]="fieldForm.placeholder" name="placeholder" placeholder="e.g. Enter completed years" />
              </div>

              <div class="form-group">
                <label>Help Text</label>
                <input type="text" [(ngModel)]="fieldForm.helpText" name="helpText" placeholder="e.g. Completed operations in Andaman & Nicobar" />
              </div>

              @if (fieldForm.fieldType === 'SELECT' || fieldForm.fieldType === 'CHECKBOX') {
                <div class="form-group">
                  <label>Options (comma-separated)</label>
                  <input
                    type="text"
                    [(ngModel)]="fieldOptionsRaw"
                    name="options"
                    placeholder="e.g. Port Blair, Havelock, Neil Island"
                  />
                </div>
              }

              <div class="form-group">
                <label>Validation Regex (optional)</label>
                <input type="text" [(ngModel)]="fieldForm.validationRegex" name="validationRegex" placeholder="e.g. ^[0-9]{10}$" />
              </div>

              <div class="form-checkbox">
                <label>
                  <input type="checkbox" [(ngModel)]="fieldForm.isMandatory" name="isMandatory" />
                  Mandatory Field (submission rejected if blank)
                </label>
              </div>

              <div class="modal-actions">
                <button type="button" class="btn btn-secondary" (click)="closeFieldModal()">Cancel</button>
                <button type="submit" class="btn btn-primary">Save Field</button>
              </div>
            </form>
          </div>
        </div>
      }

      <!-- MODAL: ADD / EDIT DOCUMENT REQUIREMENT -->
      @if (showDocModal()) {
        <div class="modal-backdrop">
          <div class="modal-card">
            <div class="modal-header">
              <h3>{{ editingDocId ? 'Edit Document Requirement' : 'Add Document Requirement' }}</h3>
              <button type="button" class="btn-close" (click)="closeDocModal()">×</button>
            </div>
            <form (ngSubmit)="saveDocumentRequirement()" class="modal-form">
              <div class="form-row">
                <div class="form-group col-6">
                  <label>Document Code *</label>
                  <input
                    type="text"
                    [(ngModel)]="docForm.documentCode"
                    name="documentCode"
                    required
                    [disabled]="!!editingDocId"
                    placeholder="e.g. trade_license"
                  />
                </div>
                <div class="form-group col-6">
                  <label>Title *</label>
                  <input
                    type="text"
                    [(ngModel)]="docForm.title"
                    name="title"
                    required
                    placeholder="e.g. Municipal Trade License"
                  />
                </div>
              </div>

              <div class="form-group">
                <label>Description</label>
                <textarea [(ngModel)]="docForm.description" name="description" rows="2" placeholder="Clear instructions for the applicant..."></textarea>
              </div>

              <div class="form-row">
                <div class="form-group col-4">
                  <label>Scope *</label>
                  <select [(ngModel)]="docForm.scope" name="scope" required>
                    <option value="BUSINESS">BUSINESS</option>
                    <option value="OWNER">OWNER</option>
                    <option value="VEHICLE">VEHICLE</option>
                    <option value="DRIVER">DRIVER</option>
                    <option value="GUIDE">GUIDE</option>
                    <option value="EVENT">EVENT</option>
                  </select>
                </div>
                <div class="form-group col-4">
                  <label>Accepted Formats</label>
                  <input type="text" [(ngModel)]="docForm.acceptedFormats" name="acceptedFormats" placeholder="PDF,JPG,PNG" />
                </div>
                <div class="form-group col-4">
                  <label>Display Order</label>
                  <input type="number" [(ngModel)]="docForm.displayOrder" name="displayOrder" />
                </div>
              </div>

              <div class="form-checkbox">
                <label>
                  <input type="checkbox" [(ngModel)]="docForm.isMandatory" name="isMandatory" />
                  Mandatory Document
                </label>
              </div>

              <div class="form-checkbox">
                <label>
                  <input type="checkbox" [(ngModel)]="docForm.requiresExpiryDate" name="requiresExpiryDate" />
                  Requires Document Expiry Date Validation
                </label>
              </div>

              <div class="modal-actions">
                <button type="button" class="btn btn-secondary" (click)="closeDocModal()">Cancel</button>
                <button type="submit" class="btn btn-primary">Save Requirement</button>
              </div>
            </form>
          </div>
        </div>
      }

      <!-- MODAL: NEW DRAFT VERSION -->
      @if (showDraftModal()) {
        <div class="modal-backdrop">
          <div class="modal-card">
            <div class="modal-header">
              <h3>Create New Form Version Draft</h3>
              <button type="button" class="btn-close" (click)="showDraftModal.set(false)">×</button>
            </div>
            <form (ngSubmit)="createDraft()" class="modal-form">
              <div class="form-group">
                <label>Form Version Title *</label>
                <input
                  type="text"
                  [(ngModel)]="draftTitle"
                  name="draftTitle"
                  required
                  placeholder="e.g. 2026 Updated Rental Operator Registration"
                />
              </div>

              <div class="form-group">
                <label>Description / Revision Notes</label>
                <textarea
                  [(ngModel)]="draftDesc"
                  name="draftDesc"
                  rows="3"
                  placeholder="Notes explaining updates in this version..."
                ></textarea>
              </div>

              <div class="modal-actions">
                <button type="button" class="btn btn-secondary" (click)="showDraftModal.set(false)">Cancel</button>
                <button type="submit" class="btn btn-primary">Create Draft</button>
              </div>
            </form>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .form-builder-container {
      padding: 1.5rem;
      max-width: 1300px;
      margin: 0 auto;
    }
    .fb-header {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      margin-bottom: 1.5rem;
      gap: 1rem;
      flex-wrap: wrap;
    }
    .fb-header h1 {
      font-size: 1.75rem;
      font-weight: 800;
      color: #0f172a;
      margin: 0 0 0.25rem 0;
    }
    .fb-sub {
      color: #64748b;
      font-size: 0.925rem;
      max-width: 700px;
      margin: 0;
    }
    .service-selector {
      display: flex;
      gap: 0.5rem;
      background: #f1f5f9;
      padding: 0.35rem;
      border-radius: 9999px;
    }
    .svc-pill {
      border: none;
      background: transparent;
      padding: 0.45rem 1rem;
      border-radius: 9999px;
      font-size: 0.85rem;
      font-weight: 600;
      color: #475569;
      cursor: pointer;
      transition: all 0.2s;
    }
    .svc-pill.active {
      background: #0284c7;
      color: #ffffff;
      box-shadow: 0 1px 3px rgba(0,0,0,0.1);
    }
    .alert {
      padding: 0.85rem 1.25rem;
      border-radius: 8px;
      margin-bottom: 1.25rem;
      display: flex;
      justify-content: space-between;
      align-items: center;
      font-size: 0.9rem;
    }
    .alert-error {
      background: #fef2f2;
      color: #991b1b;
      border: 1px solid #fecaca;
    }
    .alert-success {
      background: #f0fdf4;
      color: #166534;
      border: 1px solid #bbf7d0;
    }
    .btn-dismiss {
      background: none;
      border: none;
      font-size: 1.25rem;
      cursor: pointer;
      color: inherit;
    }
    .version-bar {
      display: flex;
      justify-content: space-between;
      align-items: center;
      background: #ffffff;
      border: 1px solid #e2e8f0;
      border-radius: 10px;
      padding: 0.85rem 1.25rem;
      margin-bottom: 1.5rem;
      flex-wrap: wrap;
      gap: 1rem;
    }
    .version-info {
      display: flex;
      align-items: center;
      gap: 0.75rem;
    }
    .version-info .label {
      font-weight: 600;
      color: #475569;
      font-size: 0.9rem;
    }
    .version-tag {
      font-weight: 700;
      color: #0f172a;
      font-size: 0.95rem;
    }
    .badge {
      display: inline-block;
      padding: 0.25rem 0.65rem;
      border-radius: 9999px;
      font-size: 0.75rem;
      font-weight: 700;
    }
    .badge-primary { background: #e0f2fe; color: #0369a1; }
    .badge-success { background: #dcfce7; color: #15803d; }
    .badge-warning { background: #fef3c7; color: #b45309; }
    .badge-danger { background: #fee2e2; color: #b91c1c; }
    .badge-neutral { background: #f1f5f9; color: #64748b; }
    .version-actions {
      display: flex;
      gap: 0.65rem;
      align-items: center;
    }
    .version-select {
      padding: 0.45rem 0.75rem;
      border-radius: 6px;
      border: 1px solid #cbd5e1;
      font-size: 0.85rem;
      background: #f8fafc;
    }
    .tabs-nav {
      display: flex;
      gap: 0.5rem;
      border-bottom: 2px solid #e2e8f0;
      margin-bottom: 1.25rem;
    }
    .tab-btn {
      background: none;
      border: none;
      padding: 0.75rem 1.25rem;
      font-size: 0.95rem;
      font-weight: 600;
      color: #64748b;
      cursor: pointer;
      border-bottom: 3px solid transparent;
      margin-bottom: -2px;
      transition: all 0.2s;
    }
    .tab-btn.active {
      color: #0284c7;
      border-bottom-color: #0284c7;
    }
    .tab-panel {
      background: #ffffff;
      border: 1px solid #e2e8f0;
      border-radius: 12px;
      padding: 1.5rem;
      box-shadow: 0 1px 3px rgba(0,0,0,0.05);
    }
    .panel-header {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      margin-bottom: 1.25rem;
    }
    .panel-header h3 {
      font-size: 1.15rem;
      font-weight: 700;
      margin: 0 0 0.25rem 0;
      color: #0f172a;
    }
    .panel-header p {
      font-size: 0.85rem;
      color: #64748b;
      margin: 0;
    }
    .table-responsive {
      overflow-x: auto;
    }
    .fb-table {
      width: 100%;
      border-collapse: collapse;
      font-size: 0.875rem;
    }
    .fb-table th {
      text-align: left;
      padding: 0.75rem 1rem;
      background: #f8fafc;
      color: #475569;
      font-weight: 700;
      border-bottom: 1px solid #e2e8f0;
    }
    .fb-table td {
      padding: 0.85rem 1rem;
      border-bottom: 1px solid #f1f5f9;
      color: #1e293b;
      vertical-align: middle;
    }
    .font-mono { font-family: monospace; }
    .font-bold { font-weight: 700; }
    .type-badge {
      background: #f0fdf4;
      color: #166534;
      font-size: 0.75rem;
      font-weight: 700;
      padding: 0.2rem 0.5rem;
      border-radius: 4px;
    }
    .section-badge {
      background: #eff6ff;
      color: #1d4ed8;
      font-size: 0.75rem;
      font-weight: 600;
      padding: 0.2rem 0.5rem;
      border-radius: 4px;
    }
    .scope-badge {
      background: #faf5ff;
      color: #7e22ce;
      font-size: 0.75rem;
      font-weight: 600;
      padding: 0.2rem 0.5rem;
      border-radius: 4px;
    }
    .format-tag {
      font-size: 0.75rem;
      background: #f1f5f9;
      padding: 0.2rem 0.4rem;
      border-radius: 4px;
      font-family: monospace;
    }
    .doc-title { font-weight: 700; color: #0f172a; }
    .doc-desc { font-size: 0.8rem; color: #64748b; margin-top: 0.15rem; }
    .table-actions {
      display: flex;
      gap: 0.4rem;
    }
    .btn-icon {
      background: #f1f5f9;
      border: none;
      padding: 0.4rem 0.6rem;
      border-radius: 6px;
      cursor: pointer;
      font-size: 0.9rem;
      color: #334155;
    }
    .btn-icon.danger {
      background: #fee2e2;
      color: #dc2626;
    }
    .btn {
      padding: 0.55rem 1.15rem;
      border-radius: 7px;
      font-weight: 600;
      cursor: pointer;
      border: none;
      font-size: 0.875rem;
      transition: all 0.2s;
    }
    .btn-sm { padding: 0.4rem 0.85rem; font-size: 0.8rem; }
    .btn-xs { padding: 0.25rem 0.6rem; font-size: 0.75rem; }
    .btn-primary { background: #0284c7; color: #ffffff; }
    .btn-secondary { background: #64748b; color: #ffffff; }
    .btn-success { background: #16a34a; color: #ffffff; }
    .btn-outline { background: transparent; border: 1px solid #cbd5e1; color: #475569; }
    .empty-state {
      text-align: center;
      padding: 3rem 1rem;
      color: #64748b;
    }
    /* Preview Simulator */
    .preview-card {
      max-width: 800px;
      margin: 0 auto;
      background: #f8fafc;
      border: 2px dashed #cbd5e1;
      border-radius: 12px;
      padding: 2rem;
      position: relative;
    }
    .preview-badge {
      position: absolute;
      top: -12px;
      right: 20px;
      background: #475569;
      color: #ffffff;
      font-size: 0.7rem;
      font-weight: 800;
      padding: 0.2rem 0.6rem;
      border-radius: 9999px;
      letter-spacing: 0.05em;
    }
    .preview-desc { color: #64748b; font-size: 0.9rem; margin-bottom: 1.5rem; }
    .preview-section-title {
      font-size: 1rem;
      font-weight: 700;
      color: #0f172a;
      border-bottom: 1px solid #e2e8f0;
      padding-bottom: 0.5rem;
      margin: 1.5rem 0 1rem 0;
    }
    .preview-fields-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
      gap: 1rem;
    }
    .preview-field-box {
      background: #ffffff;
      padding: 0.85rem;
      border-radius: 8px;
      border: 1px solid #e2e8f0;
    }
    .preview-label {
      display: block;
      font-size: 0.8rem;
      font-weight: 700;
      color: #334155;
      margin-bottom: 0.35rem;
    }
    .preview-input {
      width: 100%;
      padding: 0.5rem;
      border-radius: 6px;
      border: 1px solid #cbd5e1;
      font-size: 0.85rem;
      background: #f8fafc;
      box-sizing: border-box;
    }
    .preview-help {
      display: block;
      font-size: 0.75rem;
      color: #64748b;
      margin-top: 0.25rem;
    }
    .preview-docs-grid {
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
    }
    .preview-doc-box {
      display: flex;
      align-items: center;
      background: #ffffff;
      border: 1px solid #e2e8f0;
      border-radius: 8px;
      padding: 0.85rem 1rem;
      gap: 1rem;
    }
    .doc-icon { font-size: 1.5rem; }
    .doc-meta { flex: 1; }
    .doc-name { font-weight: 700; font-size: 0.9rem; color: #0f172a; }
    .doc-hint { font-size: 0.75rem; color: #64748b; }
    .expiry-hint { font-size: 0.75rem; color: #b45309; font-weight: 600; margin-top: 0.15rem; }
    .required { color: #dc2626; font-weight: bold; }
    /* Modals */
    .modal-backdrop {
      position: fixed;
      top: 0; left: 0; right: 0; bottom: 0;
      background: rgba(15, 23, 42, 0.6);
      display: flex;
      justify-content: center;
      align-items: center;
      z-index: 1000;
      padding: 1rem;
    }
    .modal-card {
      background: #ffffff;
      border-radius: 12px;
      width: 100%;
      max-width: 600px;
      box-shadow: 0 20px 25px -5px rgba(0, 0, 0, 0.1);
      overflow: hidden;
    }
    .modal-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 1.25rem 1.5rem;
      border-bottom: 1px solid #e2e8f0;
    }
    .modal-header h3 { margin: 0; font-size: 1.15rem; font-weight: 700; color: #0f172a; }
    .btn-close { background: none; border: none; font-size: 1.5rem; cursor: pointer; color: #64748b; }
    .modal-form { padding: 1.5rem; }
    .form-row { display: flex; gap: 1rem; margin-bottom: 1rem; }
    .col-6 { flex: 1; }
    .col-4 { flex: 1; }
    .form-group { margin-bottom: 1rem; }
    .form-group label { display: block; font-size: 0.8rem; font-weight: 700; color: #334155; margin-bottom: 0.35rem; }
    .form-group input, .form-group select, .form-group textarea {
      width: 100%;
      padding: 0.55rem 0.75rem;
      border: 1px solid #cbd5e1;
      border-radius: 6px;
      font-size: 0.875rem;
      box-sizing: border-box;
    }
    .form-checkbox { margin-bottom: 1rem; font-size: 0.85rem; font-weight: 600; color: #334155; }
    .modal-actions {
      display: flex;
      justify-content: flex-end;
      gap: 0.75rem;
      border-top: 1px solid #e2e8f0;
      padding-top: 1.25rem;
      margin-top: 1.5rem;
    }
  `]
})
export class AdminFormBuilderComponent implements OnInit {
  private onboardingService = inject(OnboardingService);

  readonly serviceTypes = ['RENTAL', 'CAB', 'GUIDE', 'EVENT_VENUE'];
  selectedService = signal<string>('RENTAL');
  allForms = signal<DynamicRegistrationFormDto[]>([]);
  activeForm = signal<DynamicRegistrationFormDto | null>(null);
  activeTab = signal<'fields' | 'documents' | 'preview'>('fields');

  isLoading = signal<boolean>(false);
  errorMessage = signal<string | null>(null);
  successMessage = signal<string | null>(null);

  // Modals
  showFieldModal = signal<boolean>(false);
  editingFieldId: string | null = null;
  fieldForm: CreateFormFieldRequest = this.emptyFieldForm();
  fieldOptionsRaw = '';

  showDocModal = signal<boolean>(false);
  editingDocId: string | null = null;
  docForm: CreateDocumentRequirementRequest = this.emptyDocForm();

  showDraftModal = signal<boolean>(false);
  draftTitle = '';
  draftDesc = '';

  ngOnInit(): void {
    this.loadForms();
  }

  loadForms(): void {
    this.isLoading.set(true);
    this.onboardingService.listForms().subscribe({
      next: (forms) => {
        this.allForms.set(forms);
        this.isLoading.set(false);
        this.refreshActiveForm();
      },
      error: (err) => {
        this.errorMessage.set(err.error?.message || 'Failed to load registration forms.');
        this.isLoading.set(false);
      }
    });
  }

  selectService(svc: string): void {
    this.selectedService.set(svc);
    this.refreshActiveForm();
  }

  currentServiceForms(): DynamicRegistrationFormDto[] {
    return this.allForms().filter(f => f.serviceType === this.selectedService());
  }

  refreshActiveForm(): void {
    const list = this.currentServiceForms();
    const published = list.find(f => f.isPublished);
    if (published) {
      this.activeForm.set(published);
    } else if (list.length > 0) {
      this.activeForm.set(list[0]);
    } else {
      this.activeForm.set(null);
    }
  }

  onSelectFormVersion(publicId: string): void {
    const found = this.allForms().find(f => f.publicId === publicId);
    if (found) {
      this.activeForm.set(found);
    }
  }

  publishForm(): void {
    const current = this.activeForm();
    if (!current) return;
    if (!confirm(`Are you sure you want to publish Version ${current.version} of this form? It will become active for all prospective ${current.serviceType} partners.`)) {
      return;
    }
    this.onboardingService.publishForm(current.publicId).subscribe({
      next: (pub) => {
        this.successMessage.set(`Successfully published Form Version ${pub.version}!`);
        this.loadForms();
      },
      error: (err) => this.errorMessage.set(err.error?.message || 'Failed to publish form.')
    });
  }

  // --- Field Handlers ---
  openAddFieldModal(): void {
    this.editingFieldId = null;
    this.fieldForm = this.emptyFieldForm();
    this.fieldOptionsRaw = '';
    this.showFieldModal.set(true);
  }

  editField(field: DynamicFormFieldDto): void {
    this.editingFieldId = field.publicId;
    this.fieldForm = {
      fieldKey: field.fieldKey,
      label: field.label,
      fieldType: field.fieldType,
      section: field.section,
      isMandatory: field.isMandatory,
      displayOrder: field.displayOrder,
      placeholder: field.placeholder,
      helpText: field.helpText,
      options: field.options,
      validationRegex: field.validationRegex
    };
    this.fieldOptionsRaw = field.options ? field.options.join(', ') : '';
    this.showFieldModal.set(true);
  }

  closeFieldModal(): void {
    this.showFieldModal.set(false);
  }

  saveField(): void {
    const current = this.activeForm();
    if (!current) return;

    if (this.fieldForm.fieldType === 'SELECT' || this.fieldForm.fieldType === 'CHECKBOX') {
      this.fieldForm.options = this.fieldOptionsRaw
        .split(',')
        .map(s => s.trim())
        .filter(s => s.length > 0);
    } else {
      this.fieldForm.options = undefined;
    }

    if (this.editingFieldId) {
      this.onboardingService.updateFormField(current.publicId, this.editingFieldId, this.fieldForm).subscribe({
        next: () => {
          this.successMessage.set('Field updated successfully.');
          this.closeFieldModal();
          this.loadForms();
        },
        error: (err) => this.errorMessage.set(err.error?.message || 'Failed to update field.')
      });
    } else {
      this.onboardingService.addFormField(current.publicId, this.fieldForm).subscribe({
        next: () => {
          this.successMessage.set('Field added successfully.');
          this.closeFieldModal();
          this.loadForms();
        },
        error: (err) => this.errorMessage.set(err.error?.message || 'Failed to add field.')
      });
    }
  }

  deleteField(fieldPublicId: string): void {
    const current = this.activeForm();
    if (!current) return;
    if (!confirm('Are you sure you want to delete this field?')) return;
    this.onboardingService.deleteFormField(current.publicId, fieldPublicId).subscribe({
      next: () => {
        this.successMessage.set('Field removed successfully.');
        this.loadForms();
      },
      error: (err) => this.errorMessage.set(err.error?.message || 'Failed to delete field.')
    });
  }

  // --- Document Requirement Handlers ---
  openAddDocModal(): void {
    this.editingDocId = null;
    this.docForm = this.emptyDocForm();
    this.showDocModal.set(true);
  }

  editDoc(doc: DynamicDocumentRequirementDto): void {
    this.editingDocId = doc.publicId;
    this.docForm = {
      documentCode: doc.documentCode,
      title: doc.title,
      description: doc.description,
      scope: doc.scope,
      isMandatory: doc.isMandatory,
      requiresExpiryDate: doc.requiresExpiryDate,
      acceptedFormats: doc.acceptedFormats,
      maxFileSizeBytes: doc.maxFileSizeBytes,
      displayOrder: doc.displayOrder
    };
    this.showDocModal.set(true);
  }

  closeDocModal(): void {
    this.showDocModal.set(false);
  }

  saveDocumentRequirement(): void {
    const current = this.activeForm();
    if (!current) return;

    if (this.editingDocId) {
      this.onboardingService.updateDocumentRequirement(current.publicId, this.editingDocId, this.docForm).subscribe({
        next: () => {
          this.successMessage.set('Document requirement updated successfully.');
          this.closeDocModal();
          this.loadForms();
        },
        error: (err) => this.errorMessage.set(err.error?.message || 'Failed to update document requirement.')
      });
    } else {
      this.onboardingService.addDocumentRequirement(current.publicId, this.docForm).subscribe({
        next: () => {
          this.successMessage.set('Document requirement added successfully.');
          this.closeDocModal();
          this.loadForms();
        },
        error: (err) => this.errorMessage.set(err.error?.message || 'Failed to add document requirement.')
      });
    }
  }

  deleteDoc(docPublicId: string): void {
    const current = this.activeForm();
    if (!current) return;
    if (!confirm('Are you sure you want to delete this document requirement?')) return;
    this.onboardingService.deleteDocumentRequirement(current.publicId, docPublicId).subscribe({
      next: () => {
        this.successMessage.set('Document requirement deleted.');
        this.loadForms();
      },
      error: (err) => this.errorMessage.set(err.error?.message || 'Failed to delete document requirement.')
    });
  }

  // --- Draft Handlers ---
  openDraftModal(): void {
    this.draftTitle = `${this.getServiceLabel(this.selectedService())} Registration v${(this.activeForm()?.version || 1) + 1}`;
    this.draftDesc = '';
    this.showDraftModal.set(true);
  }

  createDraft(): void {
    const req: CreateFormDraftRequest = {
      serviceType: this.selectedService(),
      title: this.draftTitle,
      description: this.draftDesc
    };
    this.onboardingService.createFormDraft(req).subscribe({
      next: (created) => {
        this.successMessage.set(`Created Form Version ${created.version} draft.`);
        this.showDraftModal.set(false);
        this.loadForms();
      },
      error: (err) => this.errorMessage.set(err.error?.message || 'Failed to create form draft.')
    });
  }

  getServiceLabel(svc: string): string {
    switch (svc) {
      case 'RENTAL': return 'Vehicle Rentals';
      case 'CAB': return 'Cabs & Transfers';
      case 'GUIDE': return 'Local Guides';
      case 'EVENT_VENUE': return 'Events & Venues';
      default: return svc;
    }
  }

  formatFileSize(bytes: number): string {
    if (!bytes) return '10 MB';
    const mb = bytes / (1024 * 1024);
    return `${mb.toFixed(0)} MB`;
  }

  private emptyFieldForm(): CreateFormFieldRequest {
    const count = this.activeForm()?.fields?.length || 0;
    return {
      fieldKey: '',
      label: '',
      fieldType: 'TEXT',
      section: 'BUSINESS_INFO',
      isMandatory: true,
      displayOrder: count + 1,
      placeholder: '',
      helpText: '',
      options: undefined,
      validationRegex: ''
    };
  }

  private emptyDocForm(): CreateDocumentRequirementRequest {
    const count = this.activeForm()?.documentRequirements?.length || 0;
    return {
      documentCode: '',
      title: '',
      description: '',
      scope: 'BUSINESS',
      isMandatory: true,
      requiresExpiryDate: false,
      acceptedFormats: 'PDF,JPG,PNG',
      maxFileSizeBytes: 10485760,
      displayOrder: count + 1
    };
  }
}

