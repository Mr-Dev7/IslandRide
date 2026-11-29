import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';

@Component({
  selector: 'app-admin-login',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  template: `
    <div class="admin-login-page">
      <div class="admin-card-wrap">
        <div class="admin-header">
          <div class="shield-icon">🛡️</div>
          <h2>IslandRide Admin Console</h2>
          <p class="muted small">Restricted Entry Point — Platform Governance & Operations</p>
        </div>

        <div class="ir-card pad admin-card">
          @if (errorMessage()) {
            <div class="ir-alert ir-alert-error mb-md">
              {{ errorMessage() }}
            </div>
          }

          <div class="notice-badge">
            Authorized Personnel Only (admin.islandride.in)
          </div>

          <form [formGroup]="loginForm" (ngSubmit)="onSubmit()">
            <div class="field">
              <label for="admin-email">Admin Email</label>
              <input
                id="admin-email"
                type="email"
                formControlName="email"
                autocomplete="email"
                required
                class="ir-input"
                placeholder="admin@islandride.in"
              />
            </div>

            <div class="field">
              <label for="admin-password">Password</label>
              <input
                id="admin-password"
                type="password"
                formControlName="password"
                autocomplete="current-password"
                required
                class="ir-input"
              />
            </div>

            <div class="submit-wrap">
              <button
                type="submit"
                [disabled]="loginForm.invalid || isLoading()"
                class="ir-btn ir-btn-primary full-width"
              >
                @if (isLoading()) {
                  <span>Authenticating...</span>
                } @else {
                  <span>Sign In to Admin Console</span>
                }
              </button>
            </div>
          </form>

          <div class="security-footer muted small">
            All administrative access attempts, IP addresses, and sessions are logged in the immutable platform audit trail.
          </div>
        </div>
      </div>
    </div>
  `,
  styles: [`
    .admin-login-page {
      min-height: 100vh;
      display: flex;
      align-items: center;
      justify-content: center;
      background: #0f172a;
      padding: 2rem 1rem;
      color: #f8fafc;
    }
    .admin-card-wrap {
      width: 100%;
      max-width: 440px;
    }
    .admin-header {
      text-align: center;
      margin-bottom: 1.5rem;
    }
    .shield-icon {
      font-size: 2.5rem;
      margin-bottom: 0.5rem;
    }
    .admin-header h2 {
      font-size: 1.6rem;
      color: #ffffff;
      margin-bottom: 0.25rem;
    }
    .admin-card {
      background: #1e293b;
      border: 1px solid #334155;
      color: #f8fafc;
      padding: 2rem;
      border-radius: 8px;
    }
    .notice-badge {
      background: #334155;
      color: #94a3b8;
      font-size: 0.78rem;
      text-align: center;
      padding: 0.35rem 0.5rem;
      border-radius: 4px;
      margin-bottom: 1.25rem;
    }
    .field label {
      color: #cbd5e1;
      font-size: 0.85rem;
      margin-bottom: 0.25rem;
      display: block;
    }
    .ir-input {
      background: #0f172a;
      border: 1px solid #475569;
      color: #ffffff;
    }
    .submit-wrap {
      margin-top: 1.25rem;
    }
    .security-footer {
      margin-top: 1.5rem;
      padding-top: 1rem;
      border-top: 1px solid #334155;
      text-align: center;
      color: #64748b;
      font-size: 0.75rem;
      line-height: 1.4;
    }
    .mb-md { margin-bottom: 1rem; }
  `]
})
export class AdminLoginComponent {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  private readonly router = inject(Router);

  readonly isLoading = signal(false);
  readonly errorMessage = signal<string | null>(null);

  readonly loginForm = this.fb.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required]],
  });

  onSubmit(): void {
    if (this.loginForm.invalid) {
      return;
    }

    this.isLoading.set(true);
    this.errorMessage.set(null);

    const { email, password } = this.loginForm.value;
    this.authService.adminLogin({ email: email!, password: password! }).subscribe({
      next: (res) => {
        this.isLoading.set(false);
        const roles = res.user.roles || [];
        const isAdmin = roles.some((r) => r.includes('ADMIN') || r === 'ROLE_SUPPORT_AGENT');
        if (!isAdmin) {
          this.errorMessage.set('Access denied. Account does not have administrative privileges.');
          this.authService.logout().subscribe();
          return;
        }
        this.router.navigate(['/admin']);
      },
      error: (err) => {
        this.isLoading.set(false);
        this.errorMessage.set(err.error?.detail || err.error?.message || 'Administrative authentication failed.');
      }
    });
  }
}

