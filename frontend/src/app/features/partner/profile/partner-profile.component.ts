import { CommonModule } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { PartnerPortalService } from '../../../core/services/partner-portal.service';
import { BusinessDocumentDto, PartnerProfileDto } from '../../../core/models/partner.models';

@Component({
  selector: 'app-partner-profile',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="profile-page">
      <div class="page-header">
        <div>
          <h2>Business Profile & Verification Documents</h2>
          <p class="muted">
            Manage your verified Andaman vendor entity, tax registrations, and compliance documents for IslandRide onboarding.
          </p>
        </div>
        <div>
          <a routerLink="/partner" class="ir-btn ir-btn-outline">← Back to Dashboard</a>
        </div>
      </div>

      <!-- Loading State -->
      @if (loading()) {
        <div class="state-card">
          <div class="spinner"></div>
          <p>Loading business profile...</p>
        </div>
      }

      <!-- Error State -->
      @if (error()) {
        <div class="alert-banner alert-critical">
          <span>{{ error() }}</span>
          <button class="ir-btn ir-btn-sm ir-btn-outline" (click)="loadProfile()">Retry</button>
        </div>
      }

      @if (!loading() && profile(); as p) {
        <!-- Verification Banner -->
        <div class="card verification-hero" [ngClass]="'banner-' + p.verificationStatus.toLowerCase()">
          <div class="hero-left">
            <span class="hero-tag">Onboarding Verification Status</span>
            <div class="status-heading-row">
              <h3>{{ p.verificationStatus }}</h3>
              <span class="status-desc">
                @if (p.verificationStatus === 'DRAFT') {
                  Complete document uploads and click "Submit Application for Review" below.
                } @else if (p.verificationStatus === 'UNDER_REVIEW') {
                  Your application is currently being reviewed by the IslandRide admin team.
                } @else if (p.verificationStatus === 'APPROVED') {
                  Your vendor business is verified and authorized to publish live fleet vehicles and accept tourist bookings.
                } @else if (p.verificationStatus === 'REJECTED') {
                  Your application needs attention. Please review rejected document feedback below, upload replacements, and resubmit.
                }
              </span>
            </div>
          </div>
          <div class="hero-right">
            @if (p.verificationStatus === 'DRAFT' || p.verificationStatus === 'REJECTED') {
              <button
                class="ir-btn ir-btn-primary"
                [disabled]="submitting() || documents().length === 0"
                (click)="submitApplication()"
              >
                @if (submitting()) {
                  Submitting...
                } @else {
                  Submit Application for Review →
                }
              </button>
            }
          </div>
        </div>

        @if (actionSuccess()) {
          <div class="alert-banner alert-success">
            {{ actionSuccess() }}
          </div>
        }

        <!-- Business Entity Details -->
        <div class="card">
          <div class="card-head">
            <h3>Registered Business Entity</h3>
          </div>
          <div class="details-grid">
            <div class="detail-item">
              <span class="label">Trade / Display Name</span>
              <span class="val bold">{{ p.businessName }}</span>
            </div>
            <div class="detail-item">
              <span class="label">Legal Entity Name</span>
              <span class="val">{{ p.legalName || 'Not specified' }}</span>
            </div>
            <div class="detail-item">
              <span class="label">Registration / License No.</span>
              <span class="val">{{ p.registrationNumber || 'Not specified' }}</span>
            </div>
            <div class="detail-item">
              <span class="label">GSTIN</span>
              <span class="val">{{ p.gstin || 'Not specified' }}</span>
            </div>
            <div class="detail-item">
              <span class="label">PAN</span>
              <span class="val">{{ p.pan || 'Not specified' }}</span>
            </div>
            <div class="detail-item">
              <span class="label">Platform Commission Rate</span>
              <span class="val bold">{{ p.commissionRatePercentage }}%</span>
            </div>
            <div class="detail-item">
              <span class="label">Booking Approval Mode</span>
              <span class="val">
                @if (p.autoApprovalEnabled) {
                  Instant Booking (Auto-approved)
                } @else {
                  Partner Review (Manual confirmation required)
                }
              </span>
            </div>
          </div>
        </div>

        <!-- Compliance & Business Documents -->
        <div class="card">
          <div class="card-head">
            <div>
              <h3>KYC & Regulatory Documents</h3>
              <p class="muted">
                Mandatory: PAN Card, Andaman Trade License / Registration Certificate, and Bank Account Proof.
              </p>
            </div>
          </div>

          <!-- Documents List -->
          @if (documents().length === 0) {
            <div class="empty-docs">
              <p>No compliance documents uploaded yet. Upload your business verification documents below.</p>
            </div>
          } @else {
            <div class="docs-table-wrapper">
              <table class="ir-table">
                <thead>
                  <tr>
                    <th>Document Type</th>
                    <th>Identifier / No.</th>
                    <th>File Details</th>
                    <th>Status</th>
                    <th>Feedback / Rejection Reason</th>
                    <th style="text-align: right;">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  @for (doc of documents(); track doc.publicId) {
                    <tr [class.row-rejected]="doc.verificationStatus === 'REJECTED'">
                      <td>
                        <strong>{{ formatDocType(doc.documentType) }}</strong>
                      </td>
                      <td>{{ doc.documentNumber || '—' }}</td>
                      <td>
                        <div class="file-cell">
                          <span class="file-name">{{ doc.fileName || 'document.pdf' }}</span>
                          @if (doc.fileSizeBytes) {
                            <span class="file-size">{{ (doc.fileSizeBytes / 1024).toFixed(0) }} KB</span>
                          }
                        </div>
                      </td>
                      <td>
                        <div class="status-stack">
                          <span class="badge-status" [ngClass]="'status-' + doc.verificationStatus.toLowerCase()">
                            {{ doc.verificationStatus }}
                          </span>
                          @if (doc.scanStatus && doc.scanStatus !== 'CLEAN') {
                            <span class="badge-scan" [ngClass]="'scan-' + doc.scanStatus.toLowerCase()">
                              🛡️ {{ doc.scanStatus }}
                            </span>
                          }
                        </div>
                      </td>
                      <td>
                        @if (doc.verificationStatus === 'REJECTED' && doc.rejectionReason) {
                          <div class="rejection-box">
                            ⚠️ <strong>Admin note:</strong> {{ doc.rejectionReason }}
                          </div>
                        } @else if (doc.verificationStatus === 'VERIFIED') {
                          <span class="text-success">✓ Verified by admin</span>
                        } @else {
                          <span class="muted">Pending review</span>
                        }
                      </td>
                      <td style="text-align: right;">
                        <div class="actions-cell">
                          <button
                            type="button"
                            class="ir-btn ir-btn-sm ir-btn-outline"
                            [disabled]="doc.scanStatus && doc.scanStatus !== 'CLEAN'"
                            [title]="doc.scanStatus && doc.scanStatus !== 'CLEAN' ? 'File scanning or unavailable' : 'Download document'"
                            (click)="downloadDoc(doc)"
                          >
                            Download
                          </button>
                          @if (doc.verificationStatus !== 'VERIFIED') {
                            <button
                              type="button"
                              class="ir-btn ir-btn-sm ir-btn-danger"
                              (click)="deleteDoc(doc.publicId)"
                            >
                              Delete
                            </button>
                          }
                        </div>
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          }

          <!-- Upload New Document Form -->
          <div class="upload-section">
            <h4>Upload Compliance Document</h4>
            <div class="upload-grid">
              <div class="form-group">
                <label>Document Type *</label>
                <select [(ngModel)]="uploadDocType" class="ir-select">
                  <option value="PAN_CARD">Business / Proprietor PAN Card</option>
                  <option value="TRADE_LICENSE">Andaman Trade License / Municipal Permit</option>
                  <option value="GST_CERTIFICATE">GST Registration Certificate</option>
                  <option value="OWNER_ID_PROOF">Authorized Signatory Aadhaar / Passport</option>
                  <option value="BANK_CHEQUE">Cancelled Cheque / Bank Passbook</option>
                  <option value="OTHER">Other Compliance Document</option>
                </select>
              </div>

              <div class="form-group">
                <label>Document Identifier / Number (Optional)</label>
                <input
                  type="text"
                  [(ngModel)]="uploadDocNumber"
                  placeholder="e.g. TL/2026/998 or AABCH1234F"
                  class="ir-input"
                />
              </div>

              <div class="form-group">
                <label>Select File (PDF, PNG, JPG - max 10MB) *</label>
                <input
                  type="file"
                  (change)="onFileSelected($event)"
                  accept="application/pdf,image/png,image/jpeg"
                  class="ir-input file-input"
                />
              </div>
            </div>

            @if (uploadError()) {
              <div class="upload-error">
                {{ uploadError() }}
              </div>
            }

            <div class="upload-btn-row">
              <button
                type="button"
                class="ir-btn ir-btn-teal"
                [disabled]="uploading() || !selectedFile"
                (click)="doUpload()"
              >
                @if (uploading()) {
                  Uploading...
                } @else {
                  + Upload Document
                }
              </button>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .profile-page {
      max-width: 1100px;
      margin: 0 auto;
      display: flex;
      flex-direction: column;
      gap: 1.5rem;
    }
    .page-header {
      display: flex;
      justify-content: space-between;
      align-items: flex-start;
      gap: 1rem;
      flex-wrap: wrap;
    }
    .page-header h2 {
      font-size: 1.625rem;
      font-weight: 700;
      color: var(--ir-navy);
      margin: 0 0 0.25rem 0;
    }
    .card {
      background: var(--ir-surface);
      border: 1px solid var(--ir-border);
      border-radius: var(--ir-radius-md);
      padding: 1.5rem;
      box-shadow: var(--ir-shadow-sm);
    }
    .card-head {
      margin-bottom: 1.25rem;
    }
    .card-head h3 {
      font-size: 1.2rem;
      font-weight: 700;
      color: var(--ir-navy);
      margin: 0 0 0.25rem 0;
    }
    .verification-hero {
      display: flex;
      justify-content: space-between;
      align-items: center;
      gap: 1.5rem;
      flex-wrap: wrap;
    }
    .banner-draft { background: #f8fafc; border-left: 5px solid #64748b; }
    .banner-under_review { background: #fefce8; border-left: 5px solid #eab308; }
    .banner-approved { background: #f0fdf4; border-left: 5px solid #22c55e; }
    .banner-rejected { background: #fef2f2; border-left: 5px solid #ef4444; }
    .hero-tag {
      font-size: 0.75rem;
      font-weight: 700;
      text-transform: uppercase;
      letter-spacing: 0.05em;
      color: var(--ir-muted);
    }
    .status-heading-row h3 {
      font-size: 1.5rem;
      font-weight: 800;
      margin: 0.25rem 0;
      color: var(--ir-navy);
    }
    .status-desc {
      font-size: 0.875rem;
      color: #334155;
    }
    .details-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
      gap: 1.25rem;
    }
    .detail-item {
      display: flex;
      flex-direction: column;
      gap: 0.2rem;
    }
    .detail-item .label {
      font-size: 0.75rem;
      font-weight: 600;
      text-transform: uppercase;
      color: var(--ir-muted);
    }
    .detail-item .val {
      font-size: 1rem;
      color: var(--ir-navy);
    }
    .bold { font-weight: 700; }
    .docs-table-wrapper {
      overflow-x: auto;
      margin-bottom: 2rem;
    }
    .ir-table {
      width: 100%;
      border-collapse: collapse;
      font-size: 0.875rem;
    }
    .ir-table th {
      background: #f8fafc;
      text-align: left;
      padding: 0.75rem 1rem;
      font-weight: 600;
      color: #475569;
      border-bottom: 2px solid var(--ir-border);
    }
    .ir-table td {
      padding: 0.75rem 1rem;
      border-bottom: 1px solid var(--ir-border);
      vertical-align: middle;
    }
    .row-rejected { background: #fff5f5; }
    .badge-status {
      display: inline-block;
      padding: 0.2rem 0.55rem;
      border-radius: 9999px;
      font-size: 0.75rem;
      font-weight: 700;
    }
    .status-pending { background: #fef9c3; color: #854d0e; }
    .status-verified { background: #dcfce7; color: #15803d; }
    .status-rejected { background: #fee2e2; color: #b91c1c; }
    .status-stack {
      display: flex;
      flex-direction: column;
      gap: 0.25rem;
      align-items: flex-start;
    }
    .badge-scan {
      display: inline-block;
      font-size: 0.68rem;
      font-weight: 700;
      padding: 0.15rem 0.45rem;
      border-radius: 9999px;
      text-transform: uppercase;
      letter-spacing: 0.03em;
    }
    .scan-pending, .scan-scanning {
      background: #fef3c7;
      color: #92400e;
      border: 1px solid #fde68a;
    }
    .scan-infected {
      background: #fee2e2;
      color: #991b1b;
      border: 1px solid #fecaca;
    }
    .scan-failed {
      background: #f1f5f9;
      color: #475569;
      border: 1px solid #cbd5e1;
    }
    .rejection-box {
      font-size: 0.8rem;
      color: #b91c1c;
      background: #fef2f2;
      padding: 0.35rem 0.65rem;
      border-radius: 4px;
      border: 1px solid #fecaca;
    }
    .text-success { color: #15803d; font-weight: 600; font-size: 0.8rem; }
    .actions-cell {
      display: flex;
      gap: 0.4rem;
      justify-content: flex-end;
    }
    .file-cell {
      display: flex;
      flex-direction: column;
      gap: 0.15rem;
    }
    .file-name { font-weight: 500; color: var(--ir-navy); }
    .file-size { font-size: 0.75rem; color: var(--ir-muted); }
    .empty-docs {
      padding: 2rem;
      text-align: center;
      background: #f8fafc;
      border-radius: var(--ir-radius-sm);
      color: var(--ir-muted);
      margin-bottom: 2rem;
    }
    .upload-section {
      background: #f8fafc;
      border: 1px dashed #cbd5e1;
      border-radius: var(--ir-radius-sm);
      padding: 1.25rem;
    }
    .upload-section h4 {
      font-size: 1rem;
      font-weight: 700;
      color: var(--ir-navy);
      margin: 0 0 1rem 0;
    }
    .upload-grid {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
      gap: 1rem;
      margin-bottom: 1rem;
    }
    .form-group {
      display: flex;
      flex-direction: column;
      gap: 0.35rem;
    }
    .form-group label {
      font-size: 0.8rem;
      font-weight: 600;
      color: #334155;
    }
    .ir-select, .ir-input {
      padding: 0.55rem 0.75rem;
      border: 1px solid #cbd5e1;
      border-radius: 6px;
      font-size: 0.875rem;
      background: #ffffff;
    }
    .file-input { padding: 0.4rem; }
    .upload-btn-row {
      display: flex;
      justify-content: flex-end;
    }
    .ir-btn-teal {
      background: var(--ir-teal);
      color: #ffffff;
      border: none;
      padding: 0.55rem 1.25rem;
      border-radius: 6px;
      font-weight: 600;
      cursor: pointer;
    }
    .ir-btn-teal:hover:not(:disabled) { background: #0f766e; }
    .ir-btn-teal:disabled { opacity: 0.6; cursor: not-allowed; }
    .upload-error {
      color: #b91c1c;
      font-size: 0.85rem;
      margin-bottom: 0.75rem;
      font-weight: 500;
    }
    .alert-banner {
      padding: 0.75rem 1rem;
      border-radius: 6px;
      display: flex;
      justify-content: space-between;
      align-items: center;
      font-size: 0.875rem;
    }
    .alert-critical { background: #fee2e2; color: #991b1b; }
    .alert-success { background: #dcfce7; color: #166534; }
    .state-card {
      background: #ffffff;
      padding: 3rem;
      text-align: center;
      border-radius: 8px;
      border: 1px solid var(--ir-border);
    }
    .spinner {
      width: 32px;
      height: 32px;
      border: 3px solid #cbd5e1;
      border-top-color: var(--ir-teal);
      border-radius: 50%;
      animation: spin 0.8s linear infinite;
      margin: 0 auto 1rem;
    }
    @keyframes spin { to { transform: rotate(360deg); } }
  `],
})
export class PartnerProfileComponent implements OnInit {
  private readonly portalService = inject(PartnerPortalService);

  profile = signal<PartnerProfileDto | null>(null);
  documents = signal<BusinessDocumentDto[]>([]);
  loading = signal<boolean>(true);
  error = signal<string | null>(null);
  submitting = signal<boolean>(false);
  actionSuccess = signal<string | null>(null);

  uploadDocType = 'PAN_CARD';
  uploadDocNumber = '';
  selectedFile: File | null = null;
  uploading = signal<boolean>(false);
  uploadError = signal<string | null>(null);

  ngOnInit(): void {
    this.loadProfile();
  }

  loadProfile(): void {
    this.loading.set(true);
    this.error.set(null);
    this.portalService.getProfile().subscribe({
      next: (data) => {
        this.profile.set(data);
        this.documents.set(data.documents || []);
        this.loading.set(false);
      },
      error: (err) => {
        this.error.set(err.error?.detail || 'Failed to load business profile.');
        this.loading.set(false);
      },
    });
  }

  onFileSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (input.files && input.files.length > 0) {
      this.selectedFile = input.files[0];
      this.uploadError.set(null);
    }
  }

  doUpload(): void {
    if (!this.selectedFile) {
      this.uploadError.set('Please choose a file to upload.');
      return;
    }
    this.uploading.set(true);
    this.uploadError.set(null);

    this.portalService
      .uploadDocument(this.selectedFile, this.uploadDocType, this.uploadDocNumber)
      .subscribe({
        next: (newDoc) => {
          this.documents.update((list) => {
            const idx = list.findIndex((d) => d.documentType === newDoc.documentType);
            if (idx >= 0) {
              const updated = [...list];
              updated[idx] = newDoc;
              return updated;
            }
            return [...list, newDoc];
          });
          this.uploading.set(false);
          this.selectedFile = null;
          this.uploadDocNumber = '';
          this.actionSuccess.set(`Document ${newDoc.documentType} uploaded successfully.`);
        },
        error: (err) => {
          this.uploadError.set(err.error?.detail || 'Failed to upload document.');
          this.uploading.set(false);
        },
      });
  }

  deleteDoc(publicId: string): void {
    if (!confirm('Are you sure you want to delete this document?')) return;
    this.portalService.deleteDocument(publicId).subscribe({
      next: () => {
        this.documents.update((list) => list.filter((d) => d.publicId !== publicId));
        this.actionSuccess.set('Document deleted.');
      },
      error: (err) => {
        this.actionSuccess.set(null);
        alert(err.error?.detail || 'Failed to delete document.');
      },
    });
  }

  downloadDoc(doc: BusinessDocumentDto): void {
    if (doc.scanStatus && doc.scanStatus !== 'CLEAN') {
      alert(`Cannot download document: security scan status is ${doc.scanStatus}`);
      return;
    }
    this.portalService.downloadDocument(doc.publicId).subscribe({
      next: (blob) => {
        const url = window.URL.createObjectURL(blob);
        const a = document.createElement('a');
        a.href = url;
        a.download = doc.fileName || `${doc.documentType.toLowerCase()}.pdf`;
        a.click();
        window.URL.revokeObjectURL(url);
      },
      error: () => alert('Unable to download document file.'),
    });
  }

  submitApplication(): void {
    if (!confirm('Submit your business documents for admin review?')) return;
    this.submitting.set(true);
    this.portalService.submitForReview().subscribe({
      next: (res) => {
        this.submitting.set(false);
        this.actionSuccess.set(
          'Application submitted successfully! Your account status is now UNDER_REVIEW.'
        );
        this.loadProfile();
      },
      error: (err) => {
        this.submitting.set(false);
        alert(err.error?.detail || 'Failed to submit application.');
      },
    });
  }

  formatDocType(type: string): string {
    switch (type) {
      case 'PAN_CARD': return 'PAN Card';
      case 'TRADE_LICENSE': return 'Andaman Trade License';
      case 'GST_CERTIFICATE': return 'GST Registration Certificate';
      case 'OWNER_ID_PROOF': return 'Owner / Signatory ID';
      case 'BANK_CHEQUE': return 'Cancelled Cheque / Bank Proof';
      default: return type.replace(/_/g, ' ');
    }
  }
}

