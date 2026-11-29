import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AdminManagementService } from '../../core/services/admin-management.service';
import { OnboardingService } from '../../core/services/onboarding.service';
import { VerificationCaseDto } from '../../core/models/admin.models';
import {
  PartnerOnboardingApplicationSummaryDto,
  PartnerOnboardingApplicationDetailDto,
  PartnerOnboardingDocumentDto,
  ReviewApplicationRequest,
  ReviewDocumentRequest,
  DocumentVerificationStatus,
  OnboardingApplicationStatus
} from '../../core/models/onboarding.models';

@Component({
  selector: 'app-admin-verification',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="verification-page">
      <div class="page-header">
        <div>
          <h2>Partner KYC & Compliance Verification Hub</h2>
          <p class="subtitle">
            Centralized evaluation for dynamic partner onboarding applications, document proof verification, and decoupled operational compliance cases.
          </p>
        </div>

        <div class="section-switch">
          <button
            type="button"
            class="switch-btn"
            [class.active]="activeSection() === 'applications'"
            (click)="switchSection('applications')"
          >
            Onboarding Applications (Dynamic)
          </button>
          <button
            type="button"
            class="switch-btn"
            [class.active]="activeSection() === 'compliance_cases'"
            (click)="switchSection('compliance_cases')"
          >
            Compliance & Inspection Cases
          </button>
        </div>
      </div>

      @if (alertMessage()) {
        <div class="alert-box" [class.error]="isAlertError()">
          <span>{{ alertMessage() }}</span>
          <button class="btn-close-alert" (click)="alertMessage.set(null)">&times;</button>
        </div>
      }

      <!-- ==================================================================== -->
      <!-- SECTION 1: DYNAMIC ONBOARDING APPLICATIONS                           -->
      <!-- ==================================================================== -->
      @if (activeSection() === 'applications') {
        <!-- Filters Bar -->
        <div class="filter-bar">
          <div class="filter-group">
            <span class="filter-label">Service Track:</span>
            <select
              [ngModel]="selectedAppService()"
              (ngModelChange)="onServiceFilterChange($event)"
              class="filter-select"
            >
              <option value="ALL">All Services</option>
              <option value="RENTAL">Vehicle Rentals</option>
              <option value="CAB">Cabs & Transfers</option>
              <option value="GUIDE">Local Guides</option>
              <option value="EVENT_VENUE">Events & Venues</option>
            </select>
          </div>

          <div class="filter-tabs">
            <button class="filter-btn" [class.active]="selectedAppStatus() === 'ALL'" (click)="filterAppStatus('ALL')">All</button>
            <button class="filter-btn" [class.active]="selectedAppStatus() === 'SUBMITTED'" (click)="filterAppStatus('SUBMITTED')">Submitted</button>
            <button class="filter-btn" [class.active]="selectedAppStatus() === 'UNDER_REVIEW'" (click)="filterAppStatus('UNDER_REVIEW')">Under Review</button>
            <button class="filter-btn" [class.active]="selectedAppStatus() === 'ADDITIONAL_INFO_REQUIRED'" (click)="filterAppStatus('ADDITIONAL_INFO_REQUIRED')">Info Required</button>
            <button class="filter-btn" [class.active]="selectedAppStatus() === 'APPROVED'" (click)="filterAppStatus('APPROVED')">Approved</button>
            <button class="filter-btn" [class.active]="selectedAppStatus() === 'REJECTED'" (click)="filterAppStatus('REJECTED')">Rejected</button>
          </div>
        </div>

        <div class="table-card">
          @if (isLoadingApps()) {
            <div class="loading-state">Loading onboarding applications...</div>
          } @else if (applications().length === 0) {
            <div class="empty-state">No partner onboarding applications match the selected criteria.</div>
          } @else {
            <table class="data-table">
              <thead>
                <tr>
                  <th>Application Ref</th>
                  <th>Applicant</th>
                  <th>Business / Trade</th>
                  <th>Service Track</th>
                  <th>Form Ver</th>
                  <th>Documents</th>
                  <th>Status</th>
                  <th>Submitted</th>
                  <th>Actions</th>
                </tr>
              </thead>
              <tbody>
                @for (app of applications(); track app.publicId) {
                  <tr>
                    <td class="font-mono"><strong>{{ app.applicationReference }}</strong></td>
                    <td>
                      <div><strong>{{ app.applicantName }}</strong></div>
                      <small class="text-muted">{{ app.applicantEmail }}</small>
                    </td>
                    <td>
                      @if (app.businessName) {
                        <strong>{{ app.businessName }}</strong>
                      } @else {
                        <span class="text-muted">New Registration</span>
                      }
                    </td>
                    <td>
                      <span class="track-badge" [class]="app.serviceType.toLowerCase()">{{ app.serviceType }}</span>
                    </td>
                    <td>v{{ app.formVersionNumber }}</td>
                    <td>
                      <span class="doc-counter" [class.all-done]="app.approvedDocumentsCount === app.totalDocumentsCount && app.totalDocumentsCount > 0">
                        {{ app.approvedDocumentsCount }} / {{ app.totalDocumentsCount }} verified
                      </span>
                      @if (app.rejectedDocumentsCount > 0) {
                        <small class="text-danger d-block">{{ app.rejectedDocumentsCount }} issue(s)</small>
                      }
                    </td>
                    <td>
                      <span class="status-badge" [class]="app.status.toLowerCase()">
                        {{ app.status.replace('_', ' ') }}
                      </span>
                    </td>
                    <td>
                      <span>{{ app.submittedAt | date:'mediumDate' }}</span>
                      <small class="text-muted d-block">{{ app.submittedAt | date:'shortTime' }}</small>
                    </td>
                    <td>
                      <button class="btn-action" (click)="openApplicationModal(app.publicId)">
                        Review Application
                      </button>
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          }
        </div>
      }

      <!-- ==================================================================== -->
      <!-- SECTION 2: COMPLIANCE & INSPECTION CASES                             -->
      <!-- ==================================================================== -->
      @if (activeSection() === 'compliance_cases') {
        <div class="filter-tabs">
          <button class="filter-btn" [class.active]="selectedStatus() === 'ALL'" (click)="filterStatus('ALL')">All Cases</button>
          <button class="filter-btn" [class.active]="selectedStatus() === 'PENDING'" (click)="filterStatus('PENDING')">Pending Queue</button>
          <button class="filter-btn" [class.active]="selectedStatus() === 'APPROVED'" (click)="filterStatus('APPROVED')">Approved</button>
          <button class="filter-btn" [class.active]="selectedStatus() === 'REJECTED'" (click)="filterStatus('REJECTED')">Rejected</button>
        </div>

        <div class="table-card">
          @if (isLoading()) {
            <div class="loading-state">Loading verification cases...</div>
          } @else if (cases().length === 0) {
            <div class="empty-state">No verification cases found matching status: {{ selectedStatus() }}.</div>
          } @else {
            <table class="data-table">
              <thead>
                <tr>
                  <th>Case Ref</th>
                  <th>Target Entity</th>
                  <th>Verification Type</th>
                  <th>Partner Business</th>
                  <th>Status</th>
                  <th>Submitted</th>
                  <th>Reviewer Notes</th>
                  <th>Action</th>
                </tr>
              </thead>
              <tbody>
                @for (c of cases(); track c.publicId) {
                  <tr>
                    <td class="font-mono"><strong>{{ c.publicId }}</strong></td>
                    <td>
                      <span class="entity-badge">{{ c.targetEntityType }}</span>
                      <strong class="d-block">{{ c.targetEntityName }}</strong>
                    </td>
                    <td>
                      <span class="type-pill">{{ c.verificationType.replace('_', ' ') }}</span>
                    </td>
                    <td>
                      <strong>{{ c.businessTradeName }}</strong>
                      <div class="legal-sub font-sm text-muted">{{ c.businessLegalName }}</div>
                    </td>
                    <td>
                      <span class="status-badge" [class]="c.status.toLowerCase()">
                        {{ c.status }}
                      </span>
                    </td>
                    <td>
                      <span class="d-block">{{ c.createdAt | date:'shortDate' }}</span>
                      <small class="text-muted">{{ c.createdAt | date:'shortTime' }}</small>
                    </td>
                    <td>
                      @if (c.reviewerNotes) {
                        <span class="font-sm">{{ c.reviewerNotes }}</span>
                      } @else {
                        <span class="text-muted font-sm">Pending evaluation</span>
                      }
                      @if (c.reviewedByAdminEmail) {
                        <div class="font-sm text-muted">By: {{ c.reviewedByAdminEmail }}</div>
                      }
                    </td>
                    <td>
                      @if (c.status === 'PENDING' || c.status === 'IN_REVIEW') {
                        <button class="btn-action" (click)="openReviewModal(c)">Review Case</button>
                      } @else {
                        <button class="btn-action btn-revisit" (click)="openReviewModal(c)">Revisit</button>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          }
        </div>
      }

      <!-- ==================================================================== -->
      <!-- MODAL: APPLICATION DETAIL & VERIFICATION WORKSPACE                    -->
      <!-- ==================================================================== -->
      @if (reviewingApplication()) {
        <div class="modal-backdrop">
          <div class="modal-card wide-modal">
            <div class="modal-header">
              <div>
                <h3>Onboarding Application: {{ reviewingApplication()!.applicationReference }}</h3>
                <span class="track-badge" [class]="reviewingApplication()!.serviceType.toLowerCase()">
                  {{ reviewingApplication()!.serviceType }}
                </span>
                <span class="status-badge" [class]="reviewingApplication()!.status.toLowerCase()">
                  {{ reviewingApplication()!.status.replace('_', ' ') }}
                </span>
              </div>
              <button class="btn-close" (click)="reviewingApplication.set(null)">&times;</button>
            </div>

            <div class="modal-body">
              <!-- Meta summary -->
              <div class="app-meta-grid">
                <div><strong>Applicant:</strong> {{ reviewingApplication()!.applicantName }} ({{ reviewingApplication()!.applicantEmail }})</div>
                <div><strong>Business:</strong> {{ reviewingApplication()!.businessName || 'New Storefront' }}</div>
                <div><strong>Form Version:</strong> {{ reviewingApplication()!.formVersionTitle }} (v{{ reviewingApplication()!.formVersionNumber }})</div>
                <div><strong>Submitted:</strong> {{ reviewingApplication()!.submittedAt | date:'medium' }}</div>
              </div>

              <!-- Dynamic Fields Submitted -->
              <div class="section-box">
                <h4>Submitted Dynamic Registration Fields</h4>
                @if (objectKeys(reviewingApplication()!.submittedFields).length === 0) {
                  <p class="text-muted">No dynamic fields were required for this submission.</p>
                } @else {
                  <div class="fields-view-grid">
                    @for (key of objectKeys(reviewingApplication()!.submittedFields); track key) {
                      <div class="field-view-item">
                        <span class="field-key">{{ formatFieldLabel(key) }}</span>
                        <span class="field-val">{{ reviewingApplication()!.submittedFields[key] }}</span>
                      </div>
                    }
                  </div>
                }
              </div>

              <!-- Uploaded Documents Review -->
              <div class="section-box">
                <h4>Uploaded Verification Documents Checklist</h4>
                <table class="doc-review-table">
                  <thead>
                    <tr>
                      <th>Document</th>
                      <th>File & Link</th>
                      <th>Expiry Date</th>
                      <th>Status</th>
                      <th>Decision & Feedback</th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (doc of reviewingApplication()!.documents; track doc.publicId) {
                      <tr>
                        <td>
                          <strong>{{ doc.documentTitle }}</strong>
                          <small class="d-block text-muted font-mono">{{ doc.documentCode }}</small>
                        </td>
                        <td>
                          <a [href]="'/api/v1/admin/verification/documents/' + doc.publicId + '/view'" target="_blank" class="doc-file-link">
                            📄 {{ doc.fileName || 'View Document' }}
                          </a>
                          @if (doc.fileSizeBytes) {
                            <small class="text-muted d-block">{{ formatBytes(doc.fileSizeBytes) }}</small>
                          }
                        </td>
                        <td>
                          @if (doc.expiryDate) {
                            <span [class.text-danger]="isExpired(doc.expiryDate)">
                              {{ doc.expiryDate | date:'mediumDate' }}
                              @if (isExpired(doc.expiryDate)) {
                                <strong class="d-block">(EXPIRED)</strong>
                              }
                            </span>
                          } @else {
                            <span class="text-muted">—</span>
                          }
                        </td>
                        <td>
                          <span class="status-badge" [class]="doc.verificationStatus.toLowerCase()">
                            {{ doc.verificationStatus.replace('_', ' ') }}
                          </span>
                          @if (doc.rejectionReason) {
                            <div class="feedback-text danger">Reason: {{ doc.rejectionReason }}</div>
                          }
                          @if (doc.replacementInstructions) {
                            <div class="feedback-text warning">Instructions: {{ doc.replacementInstructions }}</div>
                          }
                        </td>
                        <td>
                          <div class="doc-actions">
                            <button
                              type="button"
                              class="btn-doc approve"
                              [disabled]="doc.verificationStatus === 'APPROVED'"
                              (click)="approveDocument(doc.publicId)"
                            >
                              ✓ Approve
                            </button>
                            <button
                              type="button"
                              class="btn-doc reject"
                              (click)="promptRejectDoc(doc.publicId)"
                            >
                              ✗ Reject
                            </button>
                            <button
                              type="button"
                              class="btn-doc replacement"
                              (click)="promptReplaceDoc(doc.publicId)"
                            >
                              ↻ Re-upload
                            </button>
                          </div>
                        </td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>

              <!-- Overall Application Decision -->
              <div class="section-box decision-box">
                <h4>Application Final Evaluation</h4>
                <div class="form-row">
                  <div class="form-group col-4">
                    <label>Overall Decision *</label>
                    <select [(ngModel)]="appDecision" class="form-control">
                      <option value="APPROVED">APPROVE Application & Activate Service</option>
                      <option value="ADDITIONAL_INFO_REQUIRED">Request Additional Information / Replacement</option>
                      <option value="REJECTED">REJECT Application</option>
                    </select>
                  </div>
                  <div class="form-group col-8">
                    <label>Reviewer Notes / Instructions</label>
                    <input
                      type="text"
                      [(ngModel)]="appReviewerNotes"
                      class="form-control"
                      placeholder="Feedback dispatched in notification to partner..."
                    />
                  </div>
                </div>

                @if (appDecision === 'REJECTED') {
                  <div class="form-group">
                    <label class="text-danger font-bold">Mandatory Rejection Explanation *</label>
                    <textarea
                      [(ngModel)]="appRejectionReason"
                      rows="2"
                      class="form-control border-danger"
                      placeholder="Explain why this partner application was rejected..."
                    ></textarea>
                  </div>
                }

                <div class="decision-footer">
                  <button type="button" class="btn btn-secondary" (click)="reviewingApplication.set(null)">Close</button>
                  <button type="button" class="btn btn-primary" (click)="submitApplicationDecision()">
                    Save & Dispatch Decision
                  </button>
                </div>
              </div>
            </div>
          </div>
        </div>
      }

      <!-- MODAL: COMPLIANCE CASE REVIEW -->
      @if (reviewingCase()) {
        <div class="modal-backdrop">
          <div class="modal-card">
            <div class="modal-header">
              <h3>Review Verification Case</h3>
              <button class="btn-close" (click)="reviewingCase.set(null)">&times;</button>
            </div>
            <div class="modal-body">
              <div class="case-meta-box">
                <p><strong>Target:</strong> {{ reviewingCase()!.targetEntityName }} ({{ reviewingCase()!.targetEntityType }})</p>
                <p><strong>Type:</strong> {{ reviewingCase()!.verificationType }}</p>
                <p><strong>Business:</strong> {{ reviewingCase()!.businessTradeName }}</p>
              </div>

              <div class="form-field">
                <label>Decision</label>
                <select [(ngModel)]="reviewDecision">
                  <option value="APPROVED">APPROVED</option>
                  <option value="REJECTED">REJECTED</option>
                </select>
              </div>

              <div class="form-field">
                <label>Verification Provider Reference</label>
                <input type="text" [(ngModel)]="verificationProviderRef" placeholder="e.g. VAHAN_TN01AB1234 or AADHAAR_OK" />
              </div>

              <div class="form-field">
                <label>Reviewer Notes / Reason</label>
                <textarea [(ngModel)]="reviewerNotes" rows="3" placeholder="Compliance observations..."></textarea>
              </div>

              <div class="modal-footer">
                <button class="btn-cancel" (click)="reviewingCase.set(null)">Cancel</button>
                <button class="btn-primary" (click)="submitReview()">Confirm Decision</button>
              </div>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .verification-page { padding: 1.5rem; max-width: 1400px; margin: 0 auto; }
    .page-header {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      margin-bottom: 1.5rem;
      gap: 1rem;
      flex-wrap: wrap;
    }
    .page-header h2 { font-size: 1.75rem; font-weight: 800; color: #0f172a; margin: 0 0 0.25rem 0; }
    .subtitle { color: #64748b; font-size: 0.925rem; margin: 0; max-width: 750px; }
    .section-switch {
      display: flex;
      background: #f1f5f9;
      padding: 0.35rem;
      border-radius: 9999px;
      gap: 0.35rem;
    }
    .switch-btn {
      border: none;
      background: transparent;
      padding: 0.5rem 1.15rem;
      border-radius: 9999px;
      font-size: 0.85rem;
      font-weight: 700;
      color: #475569;
      cursor: pointer;
      transition: all 0.2s;
    }
    .switch-btn.active {
      background: #0d9488;
      color: #ffffff;
      box-shadow: 0 1px 3px rgba(0,0,0,0.1);
    }
    .filter-bar {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 1.25rem;
      gap: 1rem;
      flex-wrap: wrap;
    }
    .filter-group { display: flex; align-items: center; gap: 0.5rem; }
    .filter-label { font-size: 0.85rem; font-weight: 700; color: #475569; }
    .filter-select {
      padding: 0.4rem 0.75rem;
      border-radius: 6px;
      border: 1px solid #cbd5e1;
      font-size: 0.85rem;
      background: #ffffff;
    }
    .filter-tabs { display: flex; gap: 0.35rem; flex-wrap: wrap; }
    .filter-btn {
      padding: 0.4rem 0.85rem;
      border-radius: 6px;
      border: 1px solid #e2e8f0;
      background: #ffffff;
      font-size: 0.825rem;
      font-weight: 600;
      color: #475569;
      cursor: pointer;
    }
    .filter-btn.active {
      background: #0f172a;
      color: #ffffff;
      border-color: #0f172a;
    }
    .alert-box {
      padding: 0.75rem 1.25rem;
      border-radius: 8px;
      margin-bottom: 1rem;
      background: #f0fdf4;
      color: #166534;
      border: 1px solid #bbf7d0;
      display: flex;
      justify-content: space-between;
      align-items: center;
    }
    .alert-box.error {
      background: #fef2f2;
      color: #991b1b;
      border-color: #fecaca;
    }
    .btn-close-alert { background: none; border: none; font-size: 1.25rem; cursor: pointer; color: inherit; }
    .table-card {
      background: #ffffff;
      border: 1px solid #e2e8f0;
      border-radius: 12px;
      overflow-x: auto;
      box-shadow: 0 1px 3px rgba(0,0,0,0.05);
    }
    .data-table { width: 100%; border-collapse: collapse; font-size: 0.875rem; }
    .data-table th {
      text-align: left;
      padding: 0.85rem 1rem;
      background: #f8fafc;
      color: #475569;
      font-weight: 700;
      border-bottom: 1px solid #e2e8f0;
    }
    .data-table td {
      padding: 0.85rem 1rem;
      border-bottom: 1px solid #f1f5f9;
      color: #1e293b;
      vertical-align: middle;
    }
    .font-mono { font-family: monospace; }
    .text-muted { color: #64748b; }
    .text-danger { color: #dc2626; }
    .d-block { display: block; }
    .status-badge {
      display: inline-block;
      padding: 0.2rem 0.55rem;
      border-radius: 9999px;
      font-size: 0.75rem;
      font-weight: 700;
    }
    .status-badge.submitted { background: #e0f2fe; color: #0369a1; }
    .status-badge.under_review { background: #fef3c7; color: #b45309; }
    .status-badge.additional_info_required { background: #ffedd5; color: #c2410c; }
    .status-badge.approved { background: #dcfce7; color: #15803d; }
    .status-badge.rejected { background: #fee2e2; color: #b91c1c; }
    .status-badge.pending { background: #f1f5f9; color: #475569; }
    .status-badge.replacement_requested { background: #ffedd5; color: #c2410c; }
    .track-badge {
      display: inline-block;
      padding: 0.2rem 0.5rem;
      border-radius: 4px;
      font-size: 0.75rem;
      font-weight: 700;
    }
    .track-badge.rental { background: #e0f2fe; color: #0284c7; }
    .track-badge.cab { background: #fef3c7; color: #d97706; }
    .track-badge.guide { background: #f0fdf4; color: #16a34a; }
    .track-badge.event_venue { background: #faf5ff; color: #9333ea; }
    .doc-counter { font-weight: 700; color: #334155; }
    .doc-counter.all-done { color: #16a34a; }
    .btn-action {
      background: #0d9488;
      color: #ffffff;
      border: none;
      padding: 0.4rem 0.85rem;
      border-radius: 6px;
      font-weight: 600;
      font-size: 0.8rem;
      cursor: pointer;
    }
    .btn-revisit { background: #64748b; }
    /* Wide Modal */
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
      max-width: 600px;
      width: 100%;
      max-height: 90vh;
      overflow-y: auto;
      box-shadow: 0 20px 25px -5px rgba(0,0,0,0.1);
    }
    .wide-modal { max-width: 950px; }
    .modal-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 1.25rem 1.5rem;
      border-bottom: 1px solid #e2e8f0;
    }
    .modal-header h3 { margin: 0 0 0.25rem 0; font-size: 1.2rem; font-weight: 700; color: #0f172a; }
    .btn-close { background: none; border: none; font-size: 1.5rem; cursor: pointer; color: #64748b; }
    .modal-body { padding: 1.5rem; }
    .app-meta-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
      gap: 0.75rem;
      background: #f8fafc;
      padding: 1rem;
      border-radius: 8px;
      border: 1px solid #e2e8f0;
      margin-bottom: 1.25rem;
      font-size: 0.85rem;
    }
    .section-box {
      border: 1px solid #e2e8f0;
      border-radius: 8px;
      padding: 1rem 1.25rem;
      margin-bottom: 1.25rem;
    }
    .section-box h4 {
      margin: 0 0 0.85rem 0;
      font-size: 0.95rem;
      font-weight: 700;
      color: #0f172a;
      border-bottom: 1px solid #f1f5f9;
      padding-bottom: 0.5rem;
    }
    .fields-view-grid {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(250px, 1fr));
      gap: 0.85rem;
    }
    .field-view-item {
      background: #f8fafc;
      padding: 0.65rem 0.85rem;
      border-radius: 6px;
      border: 1px solid #e2e8f0;
    }
    .field-key { display: block; font-size: 0.75rem; font-weight: 700; color: #475569; text-transform: uppercase; }
    .field-val { font-size: 0.9rem; font-weight: 600; color: #0f172a; word-break: break-all; }
    .doc-review-table { width: 100%; border-collapse: collapse; font-size: 0.85rem; }
    .doc-review-table th { background: #f8fafc; padding: 0.65rem; text-align: left; font-weight: 700; border-bottom: 1px solid #e2e8f0; }
    .doc-review-table td { padding: 0.75rem 0.65rem; border-bottom: 1px solid #f1f5f9; vertical-align: middle; }
    .doc-file-link { color: #0284c7; font-weight: 600; text-decoration: none; }
    .doc-file-link:hover { text-decoration: underline; }
    .doc-actions { display: flex; gap: 0.35rem; flex-wrap: wrap; }
    .btn-doc {
      padding: 0.3rem 0.55rem;
      border-radius: 4px;
      font-size: 0.75rem;
      font-weight: 700;
      border: none;
      cursor: pointer;
    }
    .btn-doc.approve { background: #dcfce7; color: #15803d; }
    .btn-doc.reject { background: #fee2e2; color: #b91c1c; }
    .btn-doc.replacement { background: #fef3c7; color: #b45309; }
    .feedback-text { font-size: 0.75rem; margin-top: 0.25rem; font-weight: 600; }
    .feedback-text.danger { color: #dc2626; }
    .feedback-text.warning { color: #b45309; }
    .decision-box { background: #f8fafc; border-color: #cbd5e1; }
    .form-row { display: flex; gap: 1rem; margin-bottom: 0.85rem; }
    .col-4 { flex: 4; }
    .col-8 { flex: 8; }
    .form-group label { display: block; font-size: 0.8rem; font-weight: 700; margin-bottom: 0.35rem; color: #334155; }
    .form-control {
      width: 100%;
      padding: 0.5rem 0.75rem;
      border: 1px solid #cbd5e1;
      border-radius: 6px;
      font-size: 0.875rem;
      box-sizing: border-box;
    }
    .border-danger { border-color: #dc2626; }
    .decision-footer {
      display: flex;
      justify-content: flex-end;
      gap: 0.75rem;
      margin-top: 1rem;
      border-top: 1px solid #e2e8f0;
      padding-top: 1rem;
    }
    .btn { padding: 0.5rem 1.15rem; border-radius: 6px; font-weight: 600; cursor: pointer; border: none; font-size: 0.875rem; }
    .btn-primary { background: #0d9488; color: #ffffff; }
    .btn-secondary { background: #64748b; color: #ffffff; }
    .case-meta-box { background: #f8fafc; padding: 0.75rem; border-radius: 6px; font-size: 0.85rem; margin-bottom: 1rem; }
    .modal-footer { display: flex; justify-content: flex-end; gap: 0.5rem; margin-top: 1.25rem; }
    .btn-cancel { background: #f1f5f9; border: 1px solid #cbd5e1; padding: 0.5rem 1rem; border-radius: 6px; cursor: pointer; }
  `]
})
export class AdminVerificationComponent implements OnInit {
  private readonly adminService = inject(AdminManagementService);
  private readonly onboardingService = inject(OnboardingService);

  activeSection = signal<'applications' | 'compliance_cases'>('applications');

  // Applications signal state
  applications = signal<PartnerOnboardingApplicationSummaryDto[]>([]);
  isLoadingApps = signal<boolean>(false);
  selectedAppStatus = signal<string>('ALL');
  selectedAppService = signal<string>('ALL');

  reviewingApplication = signal<PartnerOnboardingApplicationDetailDto | null>(null);
  appDecision: OnboardingApplicationStatus = 'APPROVED';
  appReviewerNotes = '';
  appRejectionReason = '';

  // Compliance cases signal state
  cases = signal<VerificationCaseDto[]>([]);
  isLoading = signal<boolean>(false);
  selectedStatus = signal<string>('ALL');
  alertMessage = signal<string | null>(null);
  isAlertError = signal<boolean>(false);

  reviewingCase = signal<VerificationCaseDto | null>(null);
  reviewDecision = 'APPROVED';
  verificationProviderRef = '';
  reviewerNotes = '';

  ngOnInit(): void {
    this.loadApplications();
    this.loadCases();
  }

  switchSection(section: 'applications' | 'compliance_cases'): void {
    this.activeSection.set(section);
  }

  // ---------------------------------------------------------------------------
  // Dynamic Onboarding Applications Queue
  // ---------------------------------------------------------------------------

  loadApplications(): void {
    this.isLoadingApps.set(true);
    this.onboardingService
      .listOnboardingApplications(this.selectedAppStatus(), this.selectedAppService())
      .subscribe({
        next: (res) => {
          this.applications.set(res.content || []);
          this.isLoadingApps.set(false);
        },
        error: (err) => {
          this.showAlert(err.error?.message || 'Failed to load onboarding applications.', true);
          this.isLoadingApps.set(false);
        }
      });
  }

  filterAppStatus(status: string): void {
    this.selectedAppStatus.set(status);
    this.loadApplications();
  }

  onServiceFilterChange(svc: string): void {
    this.selectedAppService.set(svc);
    this.loadApplications();
  }

  openApplicationModal(publicId: string): void {
    this.onboardingService.getOnboardingApplicationAdminDetail(publicId).subscribe({
      next: (detail) => {
        this.reviewingApplication.set(detail);
        this.appDecision = detail.status === 'REJECTED' ? 'REJECTED' : 'APPROVED';
        this.appReviewerNotes = detail.reviewerNotes || '';
        this.appRejectionReason = detail.rejectionReason || '';
      },
      error: (err) => this.showAlert(err.error?.message || 'Failed to load application details.', true)
    });
  }

  approveDocument(docPublicId: string): void {
    this.onboardingService.reviewDocument(docPublicId, { status: 'APPROVED' }).subscribe({
      next: (updated) => {
        this.showAlert(`Document '${updated.documentTitle}' approved.`, false);
        this.refreshCurrentAppModal();
        this.loadApplications();
      },
      error: (err) => this.showAlert(err.error?.message || 'Failed to approve document.', true)
    });
  }

  promptRejectDoc(docPublicId: string): void {
    const reason = prompt('Please enter the mandatory rejection reason for this document:');
    if (!reason || !reason.trim()) {
      alert('Rejection reason cannot be blank.');
      return;
    }
    this.onboardingService.reviewDocument(docPublicId, {
      status: 'REJECTED',
      rejectionReason: reason.trim()
    }).subscribe({
      next: (updated) => {
        this.showAlert(`Document '${updated.documentTitle}' rejected.`, false);
        this.refreshCurrentAppModal();
        this.loadApplications();
      },
      error: (err) => this.showAlert(err.error?.message || 'Failed to reject document.', true)
    });
  }

  promptReplaceDoc(docPublicId: string): void {
    const instructions = prompt('Please provide replacement instructions for the partner:');
    if (!instructions || !instructions.trim()) {
      alert('Replacement instructions cannot be blank.');
      return;
    }
    this.onboardingService.reviewDocument(docPublicId, {
      status: 'REPLACEMENT_REQUESTED',
      replacementInstructions: instructions.trim()
    }).subscribe({
      next: (updated) => {
        this.showAlert(`Replacement requested for '${updated.documentTitle}'. Application moved to Info Required.`, false);
        this.refreshCurrentAppModal();
        this.loadApplications();
      },
      error: (err) => this.showAlert(err.error?.message || 'Failed to request document replacement.', true)
    });
  }

  submitApplicationDecision(): void {
    const app = this.reviewingApplication();
    if (!app) return;

    if (this.appDecision === 'REJECTED' && (!this.appRejectionReason || !this.appRejectionReason.trim())) {
      alert('A clear rejection explanation is required when rejecting an application.');
      return;
    }

    const payload: ReviewApplicationRequest = {
      status: this.appDecision,
      reviewerNotes: this.appReviewerNotes.trim() || undefined,
      rejectionReason: this.appDecision === 'REJECTED' ? this.appRejectionReason.trim() : undefined
    };

    this.onboardingService.reviewApplication(app.publicId, payload).subscribe({
      next: (res) => {
        this.showAlert(`Application ${res.applicationReference} updated to ${res.status}. Notification dispatched.`, false);
        this.reviewingApplication.set(null);
        this.loadApplications();
      },
      error: (err) => this.showAlert(err.error?.message || 'Failed to update application decision.', true)
    });
  }

  private refreshCurrentAppModal(): void {
    const app = this.reviewingApplication();
    if (app) {
      this.openApplicationModal(app.publicId);
    }
  }

  objectKeys(obj: any): string[] {
    return obj ? Object.keys(obj) : [];
  }

  formatFieldLabel(key: string): string {
    return key.replace(/_/g, ' ');
  }

  formatBytes(bytes?: number): string {
    if (!bytes) return '';
    return `${(bytes / 1024).toFixed(0)} KB`;
  }

  isExpired(dateStr?: string): boolean {
    if (!dateStr) return false;
    return new Date(dateStr) < new Date();
  }

  // ---------------------------------------------------------------------------
  // Existing Compliance & Inspection Cases
  // ---------------------------------------------------------------------------

  loadCases(): void {
    this.isLoading.set(true);
    this.adminService.listVerificationCases(this.selectedStatus()).subscribe({
      next: (res) => {
        this.cases.set(res.content || []);
        this.isLoading.set(false);
      },
      error: (err) => {
        this.showAlert(err?.error?.message || 'Failed to load cases.', true);
        this.isLoading.set(false);
      },
    });
  }

  filterStatus(status: string): void {
    this.selectedStatus.set(status);
    this.loadCases();
  }

  openReviewModal(c: VerificationCaseDto): void {
    this.reviewingCase.set(c);
    this.reviewDecision = c.status === 'APPROVED' ? 'APPROVED' : c.status === 'REJECTED' ? 'REJECTED' : 'APPROVED';
    this.verificationProviderRef = c.verificationProviderRef || '';
    this.reviewerNotes = c.reviewerNotes || '';
  }

  submitReview(): void {
    const c = this.reviewingCase();
    if (!c) return;

    this.adminService.reviewVerificationCase(c.publicId, {
      decision: this.reviewDecision,
      reviewerNotes: this.reviewerNotes.trim() || undefined,
      verificationProviderRef: this.verificationProviderRef.trim() || undefined,
    }).subscribe({
      next: () => {
        this.reviewingCase.set(null);
        this.showAlert(`Case ${c.publicId} evaluated as ${this.reviewDecision}. Target status updated.`, false);
        this.loadCases();
      },
      error: (err) => {
        this.showAlert(err?.error?.message || 'Failed to record review decision.', true);
      },
    });
  }

  private showAlert(msg: string, isError: boolean): void {
    this.alertMessage.set(msg);
    this.isAlertError.set(isError);
  }
}
