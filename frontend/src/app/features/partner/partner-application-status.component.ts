import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-partner-application-status',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="status-page">
      <div class="status-card ir-card pad">
        <div class="status-icon-wrap">
          <span class="status-badge-icon">⏳</span>
        </div>

        <h2>Partner Application Under Review</h2>
        <p class="subtitle muted">
          Thank you for applying to partner with IslandRide. Your vehicle rental business application has been submitted and is currently undergoing administrative compliance verification.
        </p>

        <div class="timeline">
          <div class="step completed">
            <div class="step-num">✓</div>
            <div class="step-content">
              <strong>Account & Business Profile Created</strong>
              <p class="small muted">Owner credentials and trade profile recorded in IslandRide registry.</p>
            </div>
          </div>

          <div class="step in-progress">
            <div class="step-num">2</div>
            <div class="step-content">
              <strong>Compliance & Document Review</strong>
              <p class="small muted">IslandRide Operations Admin is validating your business PAN, GSTIN, and identity documentation.</p>
            </div>
          </div>

          <div class="step pending">
            <div class="step-num">3</div>
            <div class="step-content">
              <strong>Fleet Activation & Vehicle Management</strong>
              <p class="small muted">Upon approval, your partner console, fleet inventory management, and payout settlements will be activated.</p>
            </div>
          </div>
        </div>

        <div class="notice-box ir-alert ir-alert-info">
          <strong>Review SLA Notice:</strong>
          Partner KYC and commercial permits in Andaman & Nicobar (Port Blair, Havelock, Neil) are typically reviewed within 24 to 48 business hours.
        </div>

        <div class="actions">
          <button (click)="refreshStatus()" class="ir-btn ir-btn-primary">
            Check Approval Status
          </button>
          <a routerLink="/" class="ir-btn ir-btn-outline">
            Return to Public Portal
          </a>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .status-page {
      min-height: calc(100vh - 160px);
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 2rem 1rem;
    }
    .status-card {
      max-width: 600px;
      width: 100%;
      text-align: center;
      background: #ffffff;
      border-radius: 8px;
    }
    .status-icon-wrap {
      margin-bottom: 1rem;
    }
    .status-badge-icon {
      font-size: 3rem;
    }
    .subtitle {
      margin-top: 0.5rem;
      margin-bottom: 1.5rem;
      line-height: 1.5;
    }
    .timeline {
      text-align: left;
      margin: 1.5rem 0;
      border-left: 2px solid var(--ir-border, #e5e7eb);
      padding-left: 1.25rem;
    }
    .step {
      position: relative;
      margin-bottom: 1.25rem;
    }
    .step-num {
      position: absolute;
      left: -2.1rem;
      top: 0;
      width: 1.6rem;
      height: 1.6rem;
      border-radius: 50%;
      background: #e5e7eb;
      color: #4b5563;
      display: flex;
      align-items: center;
      justify-content: center;
      font-size: 0.8rem;
      font-weight: bold;
    }
    .step.completed .step-num {
      background: #10b981;
      color: #ffffff;
    }
    .step.in-progress .step-num {
      background: #3b82f6;
      color: #ffffff;
      animation: pulse 2s infinite;
    }
    @keyframes pulse {
      0% { box-shadow: 0 0 0 0 rgba(59, 130, 246, 0.4); }
      70% { box-shadow: 0 0 0 10px rgba(59, 130, 246, 0); }
      100% { box-shadow: 0 0 0 0 rgba(59, 130, 246, 0); }
    }
    .notice-box {
      margin: 1.5rem 0;
      text-align: left;
    }
    .actions {
      display: flex;
      gap: 1rem;
      justify-content: center;
      margin-top: 1.5rem;
    }
  `]
})
export class PartnerApplicationStatusComponent {
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  refreshStatus(): void {
    this.authService.initAuth().subscribe({
      next: () => {
        const user = this.authService.currentUser();
        if (user?.partnerVerificationStatus === 'APPROVED') {
          this.router.navigate(['/partner']);
        } else {
          alert('Your application is still under review by platform administrators.');
        }
      }
    });
  }
}

