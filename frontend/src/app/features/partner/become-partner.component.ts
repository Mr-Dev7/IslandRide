import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { CatalogService } from '../../core/services/catalog.service';
import { OnboardingService } from '../../core/services/onboarding.service';
import { IslandDto } from '../../core/models/vehicle.models';
import {
  DynamicRegistrationFormDto,
  DynamicDocumentRequirementDto,
  SubmittedDocumentRequest,
  SubmitApplicationRequest
} from '../../core/models/onboarding.models';

@Component({
  selector: 'app-become-partner',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="become-partner-container">
      <!-- Hero Banner -->
      <header class="bp-hero">
        <span class="bp-tag">Grow Your Tourism Business</span>
        <h1>Partner With IslandRide Across Andaman & Nicobar</h1>
        <p class="bp-hero-sub">
          Whether you run a scooter rental fleet in Havelock, drive a tourist cab in Port Blair, manage inter-island coaches, or guide travelers across pristine coral reefs — join the Andaman Islands' premier verified tourism marketplace.
        </p>

        <!-- Track Selection Cards -->
        <div class="track-cards">
          <div
            class="track-card"
            [class.selected]="selectedService === 'RENTAL'"
            (click)="selectService('RENTAL')"
          >
            <div class="track-icon">🛵</div>
            <h3>Vehicle Rentals</h3>
            <p>Self-drive scooters, bikes, cars & 4x4 jeeps for independent travelers.</p>
            <span class="select-indicator">{{ selectedService === 'RENTAL' ? 'Selected Track' : 'Select Track' }}</span>
          </div>

          <div
            class="track-card"
            [class.selected]="selectedService === 'CAB'"
            (click)="selectService('CAB')"
          >
            <div class="track-icon">🚖</div>
            <h3>Cabs & Transfers</h3>
            <p>Point-to-point airport, ferry jetty transfers & full-day sightseeing cabs.</p>
            <span class="select-indicator">{{ selectedService === 'CAB' ? 'Selected Track' : 'Select Track' }}</span>
          </div>

          <div
            class="track-card"
            [class.selected]="selectedService === 'GUIDE'"
            (click)="selectService('GUIDE')"
          >
            <div class="track-icon">🧭</div>
            <h3>Certified Local Guides</h3>
            <p>Historical, heritage, trekking & snorkeling guided experiences.</p>
            <span class="select-indicator">{{ selectedService === 'GUIDE' ? 'Selected Track' : 'Select Track' }}</span>
          </div>

          <div
            class="track-card"
            [class.selected]="selectedService === 'EVENT_VENUE'"
            (click)="selectService('EVENT_VENUE')"
          >
            <div class="track-icon">🎪</div>
            <h3>Events & Venues</h3>
            <p>Beach banquets, destination weddings, water sport arenas & island festivals.</p>
            <span class="select-indicator">{{ selectedService === 'EVENT_VENUE' ? 'Selected Track' : 'Select Track' }}</span>
          </div>
        </div>
      </header>

      <!-- Value Proposition Highlights -->
      <section class="benefits-grid">
        <div class="benefit-card">
          <div class="benefit-icon">📊</div>
          <h4>Competitive Commission</h4>
          <p>Transparent platform fees with double-entry ledger tracking. Retain maximum earnings on every booking.</p>
        </div>

        <div class="benefit-card">
          <div class="benefit-icon">💳</div>
          <h4>Weekly Direct Payouts</h4>
          <p>Automated NEFT/IMPS settlements directly to your verified Indian business bank account.</p>
        </div>

        <div class="benefit-card">
          <div class="benefit-icon">🛡️</div>
          <h4>Ferry & Weather Guard</h4>
          <p>Built-in weather delay protocols protect operators and guests from cyclone and jetty delays.</p>
        </div>

        <div class="benefit-card">
          <div class="benefit-icon">📱</div>
          <h4>Single Partner Console</h4>
          <p>Manage fleet availability, booking handovers, digital damage records, and payouts in one portal.</p>
        </div>
      </section>

      <!-- Onboarding Application Form Section -->
      <section class="form-section" id="application-form">
        <div class="form-card">
          <div class="form-header">
            <h2>Partner Application & Verification Form</h2>
            <p>
              Applying for: <strong class="highlight-track">{{ getTrackLabel(selectedService) }}</strong>
              @if (publishedForm()) {
                <span class="badge-ver">v{{ publishedForm()!.version }} active schema</span>
              }
            </p>
          </div>

          @if (errorMessage()) {
            <div class="alert-error">
              {{ errorMessage() }}
            </div>
          }

          @if (successMessage()) {
            <div class="alert-success">
              <h4>Application Submitted Successfully!</h4>
              <p>{{ successMessage() }}</p>
              <div class="success-actions">
                <a routerLink="/partner/verification" class="btn-portal">Go to Partner Dashboard</a>
              </div>
            </div>
          } @else {
            <form (ngSubmit)="submitApplication()" class="onboard-form">
              <!-- Service Track & Base Island -->
              <div class="form-section-title">1. Business Profile & Base Location</div>
              <div class="form-row">
                <div class="form-group">
                  <label for="bp-service">Service Track *</label>
                  <select
                    id="bp-service"
                    [(ngModel)]="selectedService"
                    (ngModelChange)="onServiceDropdownChange($event)"
                    name="serviceType"
                    class="form-control"
                    required
                  >
                    <option value="RENTAL">Vehicle Rentals (Scooters, Cars, Jeeps)</option>
                    <option value="CAB">Private Cabs & Transfers</option>
                    <option value="GUIDE">Local Tour Guide</option>
                    <option value="EVENT_VENUE">Event Venue / Host</option>
                  </select>
                </div>

                <div class="form-group">
                  <label for="bp-island">Primary Base Island *</label>
                  <select id="bp-island" [(ngModel)]="primaryIslandId" name="primaryIslandId" class="form-control" required>
                    <option [ngValue]="null" disabled>Select primary operating island</option>
                    @for (isl of islands(); track isl.id) {
                      <option [ngValue]="isl.id">{{ isl.displayAlias || isl.name }}</option>
                    }
                  </select>
                </div>
              </div>

              <!-- Business Names -->
              <div class="form-row">
                <div class="form-group">
                  <label for="bp-trade">Business Trade Name (Storefront Name) *</label>
                  <input
                    id="bp-trade"
                    type="text"
                    [(ngModel)]="tradeName"
                    name="tradeName"
                    class="form-control"
                    placeholder="e.g. Havelock Island Scooters or Bay Cabs"
                    required
                  />
                </div>

                <div class="form-group">
                  <label for="bp-legal">Legal Business / Proprietor Name *</label>
                  <input
                    id="bp-legal"
                    type="text"
                    [(ngModel)]="legalName"
                    name="legalName"
                    class="form-control"
                    placeholder="e.g. Havelock Rentals Private Limited"
                    required
                  />
                </div>
              </div>

              <!-- Phone & Tax IDs -->
              <div class="form-row">
                <div class="form-group">
                  <label for="bp-phone">Contact Phone Number *</label>
                  <input
                    id="bp-phone"
                    type="tel"
                    [(ngModel)]="phone"
                    name="phone"
                    class="form-control"
                    placeholder="+919876543210"
                    required
                  />
                </div>

                <div class="form-group">
                  <label for="bp-pan">PAN Number (Optional)</label>
                  <input
                    id="bp-pan"
                    type="text"
                    [(ngModel)]="panNumber"
                    name="panNumber"
                    class="form-control"
                    placeholder="e.g. ABCDE1234F"
                    maxlength="10"
                  />
                </div>

                <div class="form-group">
                  <label for="bp-gst">GSTIN (Optional)</label>
                  <input
                    id="bp-gst"
                    type="text"
                    [(ngModel)]="gstin"
                    name="gstin"
                    class="form-control"
                    placeholder="15-character GSTIN"
                    maxlength="15"
                  />
                </div>
              </div>

              <!-- ========================================================== -->
              <!-- 2. DYNAMIC INPUT FIELDS (Configured by IslandRide Admin)   -->
              <!-- ========================================================== -->
              @if (publishedForm() && publishedForm()!.fields.length > 0) {
                <div class="form-section-title">2. Operational Details ({{ getTrackLabel(selectedService) }})</div>
                <div class="dynamic-fields-container">
                  @for (field of publishedForm()!.fields; track field.publicId) {
                    <div class="form-group dynamic-field-item">
                      <label [for]="'fld_' + field.fieldKey">
                        {{ field.label }}
                        @if (field.isMandatory) { <span class="required">*</span> }
                      </label>

                      @if (field.fieldType === 'TEXT' || field.fieldType === 'NUMBER' || field.fieldType === 'DATE') {
                        <input
                          [id]="'fld_' + field.fieldKey"
                          [type]="field.fieldType === 'NUMBER' ? 'number' : (field.fieldType === 'DATE' ? 'date' : 'text')"
                          [(ngModel)]="dynamicFieldValues[field.fieldKey]"
                          [name]="'dyn_' + field.fieldKey"
                          class="form-control"
                          [placeholder]="field.placeholder || ''"
                          [required]="field.isMandatory"
                        />
                      } @else if (field.fieldType === 'SELECT') {
                        <select
                          [id]="'fld_' + field.fieldKey"
                          [(ngModel)]="dynamicFieldValues[field.fieldKey]"
                          [name]="'dyn_' + field.fieldKey"
                          class="form-control"
                          [required]="field.isMandatory"
                        >
                          <option value="">{{ field.placeholder || 'Select an option' }}</option>
                          @for (opt of field.options; track opt) {
                            <option [value]="opt">{{ opt }}</option>
                          }
                        </select>
                      } @else if (field.fieldType === 'TEXTAREA') {
                        <textarea
                          [id]="'fld_' + field.fieldKey"
                          [(ngModel)]="dynamicFieldValues[field.fieldKey]"
                          [name]="'dyn_' + field.fieldKey"
                          rows="3"
                          class="form-control"
                          [placeholder]="field.placeholder || ''"
                          [required]="field.isMandatory"
                        ></textarea>
                      } @else if (field.fieldType === 'CHECKBOX') {
                        <div class="form-checkbox">
                          <label>
                            <input
                              type="checkbox"
                              [(ngModel)]="dynamicFieldValues[field.fieldKey]"
                              [name]="'dyn_' + field.fieldKey"
                            />
                            {{ field.helpText || field.label }}
                          </label>
                        </div>
                      }

                      @if (field.helpText && field.fieldType !== 'CHECKBOX') {
                        <small class="field-hint">{{ field.helpText }}</small>
                      }
                    </div>
                  }
                </div>
              }

              <!-- ========================================================== -->
              <!-- 3. DYNAMIC DOCUMENTS CHECKLIST (Admin Configured)         -->
              <!-- ========================================================== -->
              @if (publishedForm() && publishedForm()!.documentRequirements.length > 0) {
                <div class="form-section-title">3. Required Verification Documents</div>
                <p class="section-sub">
                  Upload clear scanned copies or photos in accepted formats. All documents undergo strict KYC and compliance audit.
                </p>

                <div class="docs-upload-grid">
                  @for (doc of publishedForm()!.documentRequirements; track doc.publicId) {
                    <div class="doc-upload-card" [class.uploaded]="isDocUploaded(doc.documentCode)">
                      <div class="doc-card-header">
                        <div>
                          <strong class="doc-card-title">{{ doc.title }}</strong>
                          @if (doc.isMandatory) { <span class="required">*</span> }
                        </div>
                        <span class="scope-tag">{{ doc.scope }}</span>
                      </div>

                      @if (doc.description) {
                        <p class="doc-card-desc">{{ doc.description }}</p>
                      }

                      <div class="doc-card-specs">
                        <span>Formats: {{ doc.acceptedFormats }}</span>
                        <span>Max: {{ (doc.maxFileSizeBytes / (1024 * 1024)).toFixed(0) }}MB</span>
                      </div>

                      @if (doc.requiresExpiryDate) {
                        <div class="expiry-picker-box">
                          <label class="expiry-label">Document Expiry Date *</label>
                          <input
                            type="date"
                            [(ngModel)]="docExpiryDates[doc.documentCode]"
                            [name]="'exp_' + doc.documentCode"
                            class="form-control form-control-sm"
                            required
                          />
                        </div>
                      }

                      <div class="upload-action-box">
                        <label class="upload-file-btn">
                          {{ isDocUploaded(doc.documentCode) ? 'Change File' : 'Choose File' }}
                          <input
                            type="file"
                            (change)="onFileSelected($event, doc)"
                            [accept]="getAcceptAttribute(doc.acceptedFormats)"
                            class="hidden-file-input"
                          />
                        </label>

                        @if (isDocUploaded(doc.documentCode)) {
                          <span class="file-success-badge">
                            ✓ {{ getUploadedDocName(doc.documentCode) }}
                          </span>
                        }
                      </div>
                    </div>
                  }
                </div>
              }

              <!-- Unauthenticated User Fields -->
              @if (!authService.isAuthenticated()) {
                <div class="guest-account-section">
                  <div class="form-section-title">4. Account Credentials (For Partner Portal Access)</div>
                  <div class="form-row">
                    <div class="form-group">
                      <label for="bp-email">Business Owner Email *</label>
                      <input
                        id="bp-email"
                        type="email"
                        [(ngModel)]="email"
                        name="email"
                        class="form-control"
                        placeholder="owner@yourdomain.com"
                        required
                      />
                    </div>

                    <div class="form-group">
                      <label for="bp-pass">Account Password *</label>
                      <input
                        id="bp-pass"
                        type="password"
                        [(ngModel)]="password"
                        name="password"
                        class="form-control"
                        placeholder="Minimum 8 chars with letter & number"
                        required
                      />
                    </div>
                  </div>

                  <div class="form-row">
                    <div class="form-group">
                      <label for="bp-fn">Owner First Name *</label>
                      <input id="bp-fn" type="text" [(ngModel)]="firstName" name="firstName" class="form-control" required />
                    </div>
                    <div class="form-group">
                      <label for="bp-ln">Owner Last Name *</label>
                      <input id="bp-ln" type="text" [(ngModel)]="lastName" name="lastName" class="form-control" required />
                    </div>
                  </div>
                </div>
              }

              <div class="form-submit-row">
                <button type="submit" class="btn-submit" [disabled]="submitting()">
                  {{ submitting() ? 'Submitting Application & Documents...' : 'Submit Partner Application' }}
                </button>
                <p class="terms-note">
                  By applying, you agree to IslandRide's Partner Terms of Service and Andaman Tourism Safety Standards.
                </p>
              </div>
            </form>
          }
        </div>
      </section>
    </div>
  `,
  styles: [`
    .become-partner-container {
      max-width: 1180px;
      margin: 0 auto;
      padding: 1.5rem 1rem 4rem 1rem;
    }

    .bp-hero {
      background: linear-gradient(135deg, var(--ir-navy, #0f172a) 0%, #0d4b58 100%);
      color: #ffffff;
      padding: 3rem 2rem;
      border-radius: 16px;
      margin-bottom: 2.5rem;
      text-align: center;
      box-shadow: 0 10px 25px rgba(15, 23, 42, 0.15);
    }

    .bp-tag {
      display: inline-block;
      background: rgba(22, 184, 166, 0.2);
      color: #5eead4;
      border: 1px solid rgba(22, 184, 166, 0.4);
      padding: 0.25rem 0.85rem;
      border-radius: 9999px;
      font-size: 0.75rem;
      font-weight: 700;
      letter-spacing: 0.05em;
      text-transform: uppercase;
      margin-bottom: 1rem;
    }

    .bp-hero h1 {
      font-size: 2.25rem;
      font-weight: 800;
      letter-spacing: -0.025em;
      margin: 0 0 1rem 0;
      color: #ffffff;
    }

    .bp-hero-sub {
      color: #e2e8f0;
      max-width: 720px;
      margin: 0 auto 2.5rem auto;
      font-size: 1.05rem;
      line-height: 1.6;
    }

    .track-cards {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
      gap: 1.25rem;
      text-align: left;
    }

    .track-card {
      background: rgba(255, 255, 255, 0.08);
      border: 1.5px solid rgba(255, 255, 255, 0.15);
      border-radius: 12px;
      padding: 1.5rem;
      cursor: pointer;
      transition: all 0.2s ease;
      display: flex;
      flex-direction: column;
    }

    .track-card:hover {
      background: rgba(255, 255, 255, 0.14);
      transform: translateY(-2px);
    }

    .track-card.selected {
      background: rgba(20, 184, 166, 0.2);
      border-color: #14b8a6;
      box-shadow: 0 0 0 2px #14b8a6;
    }

    .track-icon { font-size: 2rem; margin-bottom: 0.75rem; }
    .track-card h3 { color: #ffffff; font-size: 1.15rem; font-weight: 700; margin: 0 0 0.5rem 0; }
    .track-card p { color: #cbd5e1; font-size: 0.85rem; line-height: 1.4; margin: 0 0 1rem 0; flex: 1; }
    .select-indicator {
      font-size: 0.75rem;
      font-weight: 700;
      color: #5eead4;
      text-transform: uppercase;
      letter-spacing: 0.05em;
    }

    .benefits-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
      gap: 1.5rem;
      margin-bottom: 3rem;
    }

    .benefit-card {
      background: #ffffff;
      border: 1px solid #e2e8f0;
      border-radius: 12px;
      padding: 1.5rem;
      box-shadow: 0 2px 4px rgba(0,0,0,0.02);
    }

    .benefit-icon { font-size: 1.75rem; margin-bottom: 0.5rem; }
    .benefit-card h4 { font-size: 1rem; font-weight: 700; color: #0f172a; margin: 0 0 0.35rem 0; }
    .benefit-card p { font-size: 0.85rem; color: #64748b; line-height: 1.4; margin: 0; }

    .form-card {
      background: #ffffff;
      border: 1px solid #e2e8f0;
      border-radius: 16px;
      padding: 2.5rem;
      box-shadow: 0 4px 6px -1px rgba(0,0,0,0.05);
    }

    .form-header { margin-bottom: 2rem; border-bottom: 1px solid #e2e8f0; padding-bottom: 1.25rem; }
    .form-header h2 { font-size: 1.5rem; font-weight: 800; color: #0f172a; margin: 0 0 0.25rem 0; }
    .highlight-track { color: #0284c7; }
    .badge-ver {
      display: inline-block;
      margin-left: 0.5rem;
      background: #e0f2fe;
      color: #0369a1;
      padding: 0.2rem 0.5rem;
      border-radius: 9999px;
      font-size: 0.75rem;
      font-weight: 700;
    }

    .form-section-title {
      font-size: 1.1rem;
      font-weight: 700;
      color: #0f172a;
      margin: 2rem 0 1rem 0;
      border-bottom: 1px solid #f1f5f9;
      padding-bottom: 0.5rem;
    }
    .section-sub { font-size: 0.85rem; color: #64748b; margin: -0.5rem 0 1rem 0; }

    .form-row {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(240px, 1fr));
      gap: 1.25rem;
      margin-bottom: 1.25rem;
    }

    .form-group label {
      display: block;
      font-size: 0.85rem;
      font-weight: 600;
      color: #334155;
      margin-bottom: 0.35rem;
    }

    .form-control {
      width: 100%;
      padding: 0.65rem 0.85rem;
      border: 1px solid #cbd5e1;
      border-radius: 8px;
      font-size: 0.9rem;
      background: #ffffff;
      box-sizing: border-box;
      transition: border-color 0.2s;
    }
    .form-control-sm { padding: 0.4rem 0.65rem; font-size: 0.825rem; }
    .form-control:focus { outline: none; border-color: #0284c7; }

    .dynamic-fields-container {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(280px, 1fr));
      gap: 1.25rem;
      margin-bottom: 1.5rem;
    }
    .field-hint { display: block; font-size: 0.75rem; color: #64748b; margin-top: 0.25rem; }

    .docs-upload-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(300px, 1fr));
      gap: 1.25rem;
      margin-bottom: 2rem;
    }

    .doc-upload-card {
      background: #f8fafc;
      border: 1.5px dashed #cbd5e1;
      border-radius: 12px;
      padding: 1.25rem;
      display: flex;
      flex-direction: column;
      gap: 0.75rem;
    }
    .doc-upload-card.uploaded {
      background: #f0fdf4;
      border-color: #86efac;
      border-style: solid;
    }
    .doc-card-header {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 0.5rem;
    }
    .doc-card-title { font-size: 0.95rem; font-weight: 700; color: #0f172a; }
    .scope-tag {
      font-size: 0.7rem;
      font-weight: 700;
      background: #e2e8f0;
      color: #334155;
      padding: 0.15rem 0.45rem;
      border-radius: 4px;
    }
    .doc-card-desc { font-size: 0.8rem; color: #64748b; margin: 0; line-height: 1.4; }
    .doc-card-specs { font-size: 0.75rem; color: #64748b; display: flex; gap: 1rem; }
    .expiry-picker-box { margin-top: 0.25rem; }
    .expiry-label { font-size: 0.75rem; font-weight: 700; color: #b45309; }

    .upload-action-box {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      margin-top: auto;
    }
    .upload-file-btn {
      background: #ffffff;
      border: 1px solid #cbd5e1;
      padding: 0.4rem 0.85rem;
      border-radius: 6px;
      font-size: 0.8rem;
      font-weight: 600;
      color: #334155;
      cursor: pointer;
      display: inline-block;
    }
    .hidden-file-input { display: none; }
    .file-success-badge { font-size: 0.75rem; color: #16a34a; font-weight: 700; word-break: break-all; }
    .required { color: #dc2626; font-weight: bold; }

    .form-submit-row {
      margin-top: 2rem;
      text-align: center;
      border-top: 1px solid #e2e8f0;
      padding-top: 1.5rem;
    }
    .btn-submit {
      background: #0284c7;
      color: #ffffff;
      border: none;
      padding: 0.85rem 2.5rem;
      border-radius: 8px;
      font-size: 1.05rem;
      font-weight: 700;
      cursor: pointer;
      box-shadow: 0 4px 6px -1px rgba(2, 132, 199, 0.3);
      transition: all 0.2s;
    }
    .btn-submit:hover:not(:disabled) { background: #0369a1; transform: translateY(-1px); }
    .btn-submit:disabled { opacity: 0.6; cursor: not-allowed; }
    .terms-note { font-size: 0.8rem; color: #64748b; margin-top: 0.75rem; }

    .alert-error {
      background: #fef2f2;
      border: 1px solid #fecaca;
      color: #991b1b;
      padding: 1rem;
      border-radius: 8px;
      margin-bottom: 1.5rem;
      font-size: 0.9rem;
    }
    .alert-success {
      background: #f0fdf4;
      border: 1px solid #bbf7d0;
      color: #166534;
      padding: 2rem;
      border-radius: 12px;
      text-align: center;
    }
    .alert-success h4 { font-size: 1.35rem; font-weight: 800; margin: 0 0 0.5rem 0; }
    .success-actions { margin-top: 1.5rem; }
    .btn-portal {
      display: inline-block;
      background: #0d9488;
      color: #ffffff;
      padding: 0.75rem 1.75rem;
      border-radius: 8px;
      font-weight: 700;
      text-decoration: none;
    }
  `]
})
export class BecomePartnerComponent implements OnInit {
  readonly authService = inject(AuthService);
  private readonly catalogService = inject(CatalogService);
  private readonly onboardingService = inject(OnboardingService);
  private readonly router = inject(Router);

  readonly islands = signal<IslandDto[]>([]);
  readonly publishedForm = signal<DynamicRegistrationFormDto | null>(null);
  readonly submitting = signal<boolean>(false);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);

  selectedService: string = 'RENTAL';
  primaryIslandId: number | null = null;
  tradeName: string = '';
  legalName: string = '';
  phone: string = '';
  panNumber: string = '';
  gstin: string = '';

  // Dynamic values
  dynamicFieldValues: Record<string, any> = {};
  uploadedDocuments: Record<string, SubmittedDocumentRequest> = {};
  docExpiryDates: Record<string, string> = {};

  // Non-logged-in guest account fields
  email: string = '';
  password: string = '';
  firstName: string = '';
  lastName: string = '';

  ngOnInit(): void {
    this.catalogService.getIslands().subscribe({
      next: (data) => {
        this.islands.set(data);
        if (data.length > 0 && !this.primaryIslandId) {
          this.primaryIslandId = data[0].id;
        }
      },
      error: () => this.islands.set([])
    });

    const user = this.authService.currentUser();
    if (user) {
      this.firstName = user.firstName || '';
      this.lastName = user.lastName || '';
      this.email = user.email || '';
      if (user.phone) this.phone = user.phone;
    }

    this.loadPublishedForm(this.selectedService);
  }

  selectService(service: string): void {
    this.selectedService = service;
    this.loadPublishedForm(service);
    const formEl = document.getElementById('application-form');
    if (formEl) {
      formEl.scrollIntoView({ behavior: 'smooth' });
    }
  }

  onServiceDropdownChange(service: string): void {
    this.loadPublishedForm(service);
  }

  loadPublishedForm(service: string): void {
    this.onboardingService.getPublishedForm(service).subscribe({
      next: (form) => {
        this.publishedForm.set(form);
        this.initDynamicForm(form);
      },
      error: () => {
        this.publishedForm.set(null);
      }
    });
  }

  initDynamicForm(form: DynamicRegistrationFormDto): void {
    this.dynamicFieldValues = {};
    for (const f of form.fields) {
      this.dynamicFieldValues[f.fieldKey] = f.fieldType === 'CHECKBOX' ? false : '';
    }
  }

  onFileSelected(event: any, docReq: DynamicDocumentRequirementDto): void {
    const file = event.target.files?.[0];
    if (!file) return;

    if (file.size > docReq.maxFileSizeBytes) {
      alert(`File size exceeds limit of ${(docReq.maxFileSizeBytes / (1024 * 1024)).toFixed(0)}MB.`);
      return;
    }

    // Prepare simulated secure document payload
    const simulatedUrl = `/uploads/${docReq.documentCode}_${Date.now()}_${file.name}`;
    this.uploadedDocuments[docReq.documentCode] = {
      documentCode: docReq.documentCode,
      documentTitle: docReq.title,
      fileUrl: simulatedUrl,
      fileName: file.name,
      fileSizeBytes: file.size,
      contentType: file.type || 'application/pdf',
      issueDate: new Date().toISOString().split('T')[0]
    };
  }

  isDocUploaded(docCode: string): boolean {
    return !!this.uploadedDocuments[docCode];
  }

  getUploadedDocName(docCode: string): string {
    return this.uploadedDocuments[docCode]?.fileName || 'Attached';
  }

  getAcceptAttribute(formats: string): string {
    return formats.split(',').map(f => '.' + f.trim().toLowerCase()).join(',');
  }

  getTrackLabel(service: string): string {
    switch (service) {
      case 'RENTAL': return 'Vehicle Rentals (Scooters, Bikes, Cars, Jeeps)';
      case 'CAB': return 'Private Cabs & Transfers';
      case 'GUIDE': return 'Certified Local Tour Guide';
      case 'EVENT_VENUE': return 'Event Venue & Host';
      default: return 'Tourism Partner';
    }
  }

  submitApplication(): void {
    this.errorMessage.set(null);
    this.successMessage.set(null);

    if (!this.tradeName.trim() || !this.legalName.trim() || !this.phone.trim()) {
      this.errorMessage.set('Please fill in all required business information.');
      return;
    }

    const form = this.publishedForm();
    if (!form) {
      this.errorMessage.set('Registration form is currently loading. Please try again.');
      return;
    }

    // Validate mandatory dynamic fields
    for (const f of form.fields) {
      if (f.isMandatory) {
        const val = this.dynamicFieldValues[f.fieldKey];
        if (val === undefined || val === null || val === '') {
          this.errorMessage.set(`Mandatory field required: ${f.label}`);
          return;
        }
      }
    }

    // Validate mandatory documents & expiry dates
    const docsPayload: SubmittedDocumentRequest[] = [];
    for (const req of form.documentRequirements) {
      const doc = this.uploadedDocuments[req.documentCode];
      if (req.isMandatory && !doc) {
        this.errorMessage.set(`Mandatory document required: ${req.title}`);
        return;
      }
      if (doc) {
        if (req.requiresExpiryDate) {
          const exp = this.docExpiryDates[req.documentCode];
          if (!exp) {
            this.errorMessage.set(`Expiry date is required for document: ${req.title}`);
            return;
          }
          doc.expiryDate = exp;
        }
        docsPayload.push(doc);
      }
    }

    const selectedIsland = this.islands().find(i => i.id === this.primaryIslandId);

    const payload: SubmitApplicationRequest = {
      serviceType: this.selectedService,
      formPublicId: form.publicId,
      businessName: this.tradeName.trim(),
      legalName: this.legalName.trim(),
      taxNumber: this.gstin ? this.gstin.trim() : undefined,
      registrationNumber: this.panNumber ? this.panNumber.trim() : undefined,
      islandCode: selectedIsland?.code || 'PORT_BLAIR',
      contactPhone: this.phone.trim(),
      fieldValues: this.dynamicFieldValues,
      documents: docsPayload
    };

    this.submitting.set(true);

    if (this.authService.isAuthenticated()) {
      this.onboardingService.submitApplication(payload).subscribe({
        next: (app) => {
          this.submitting.set(false);
          this.successMessage.set(
            `Application ${app.applicationReference} received! Our compliance operations team is reviewing your documents.`
          );
        },
        error: (err) => {
          this.submitting.set(false);
          this.errorMessage.set(err.error?.message || 'Failed to submit onboarding application.');
        }
      });
    } else {
      if (!this.email.trim() || !this.password || !this.firstName.trim() || !this.lastName.trim()) {
        this.submitting.set(false);
        this.errorMessage.set('Please provide email, password, and owner name for your new partner account.');
        return;
      }

      this.authService.registerPartner({
        email: this.email.trim(),
        password: this.password,
        firstName: this.firstName.trim(),
        lastName: this.lastName.trim(),
        phone: this.phone.trim(),
        tradeName: this.tradeName.trim(),
        legalName: this.legalName.trim(),
        panNumber: this.panNumber ? this.panNumber.trim() : undefined,
        gstin: this.gstin ? this.gstin.trim() : undefined,
        primaryIslandId: this.primaryIslandId ?? undefined,
        serviceType: this.selectedService
      }).subscribe({
        next: () => {
          // After registration, submit dynamic application
          this.onboardingService.submitApplication(payload).subscribe({
            next: (app) => {
              this.submitting.set(false);
              this.successMessage.set(
                `Your account and application ${app.applicationReference} have been submitted for verification!`
              );
            },
            error: () => {
              this.submitting.set(false);
              this.successMessage.set(
                'Partner account registered! Please sign in to finalize document checklist review.'
              );
            }
          });
        },
        error: (err) => {
          this.submitting.set(false);
          this.errorMessage.set(err.error?.message || 'Failed to register partner account.');
        }
      });
    }
  }
}
