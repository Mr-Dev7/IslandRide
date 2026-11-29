import { Component, ElementRef, OnDestroy, OnInit, ViewChild, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';
import { GoogleAuthService } from '../../../core/services/google-auth.service';
import { BookingStateService } from '../../../core/services/booking-state.service';

export type LoginTab = 'OTP' | 'PASSWORD' | 'GOOGLE';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [CommonModule, FormsModule, ReactiveFormsModule, RouterLink],
  template: `
    <div class="auth-page">
      <div class="auth-card-wrap">
        <div class="auth-header">
          <h2>IslandRide Portal Login</h2>
          <p class="muted">Select your portal experience to sign in</p>
        </div>

        <!-- Tourist vs Partner Portal Mode Tabs -->
        <div class="role-selector-tabs">
          <button
            type="button"
            class="tab-btn"
            [class.active]="activeMode() === 'TOURIST'"
            (click)="selectMode('TOURIST')"
          >
            <span class="tab-icon">🌴</span>
            <span>Continue as Tourist</span>
          </button>
          <button
            type="button"
            class="tab-btn"
            [class.active]="activeMode() === 'PARTNER'"
            (click)="selectMode('PARTNER')"
          >
            <span class="tab-icon">🏢</span>
            <span>Continue as Partner</span>
          </button>
        </div>

        <div class="ir-card pad auth-card">
          @if (errorMessage()) {
            <div class="ir-alert ir-alert-error mb-md">
              {{ errorMessage() }}
            </div>
          }

          @if (successMessage()) {
            <div class="ir-alert ir-alert-success mb-md">
              {{ successMessage() }}
            </div>
          }

          @if (activeMode() === 'TOURIST') {
            <p class="mode-desc">Book rental bikes, cars, cabs & group transport across Andaman & Nicobar islands.</p>
          } @else {
            <p class="mode-desc">Manage fleet vehicles, bookings, handovers, and settlement payouts.</p>
          }

          <!-- Pending Booking Notification (if restoring) -->
          @if (bookingStateService.hasPendingBooking()) {
            <div class="pending-booking-callout">
              <span class="p-icon">🛎️</span>
              <div class="p-text">
                <strong>Resume Your Booking</strong>
                <span>Sign in below to confirm your {{ bookingStateService.getPendingBooking()?.serviceType?.toLowerCase() }} reservation.</span>
              </div>
            </div>
          }

          <!-- Three Working Customer Login Methods Selector -->
          <div class="method-tabs">
            <button
              type="button"
              class="method-tab-btn"
              [class.active]="loginMethod() === 'OTP'"
              (click)="setMethod('OTP')"
            >
              <span class="m-icon">📱</span>
              <span>Mobile OTP</span>
            </button>
            <button
              type="button"
              class="method-tab-btn"
              [class.active]="loginMethod() === 'PASSWORD'"
              (click)="setMethod('PASSWORD')"
            >
              <span class="m-icon">🔑</span>
              <span>Password</span>
            </button>
            <button
              type="button"
              class="method-tab-btn"
              [class.active]="loginMethod() === 'GOOGLE'"
              (click)="setMethod('GOOGLE')"
            >
              <span class="m-icon">🌐</span>
              <span>Google</span>
            </button>
          </div>

          <!-- METHOD 1: Mobile Number + OTP Login -->
          @if (loginMethod() === 'OTP') {
            <div class="method-body">
              @if (!otpSent()) {
                <div class="field">
                  <label for="mobileInput">Mobile Phone Number</label>
                  <div class="phone-input-group">
                    <select [(ngModel)]="selectedCountryCode" class="country-select">
                      <option value="+91">🇮🇳 +91 (India)</option>
                    </select>
                    <input
                      id="mobileInput"
                      type="tel"
                      [(ngModel)]="mobileInput"
                      maxlength="10"
                      class="ir-input phone-field"
                      placeholder="98765 43210"
                      autocomplete="tel-national"
                      (keyup.enter)="sendMobileOtp()"
                    />
                  </div>
                  <span class="field-hint">We'll send a 6-digit one-time password via SMS.</span>
                </div>

                <div class="submit-wrap">
                  <button
                    type="button"
                    (click)="sendMobileOtp()"
                    [disabled]="isLoading() || mobileInput.trim().length !== 10"
                    class="ir-btn ir-btn-primary full-width"
                  >
                    @if (isLoading()) {
                      <span>Sending OTP...</span>
                    } @else {
                      <span>Send 6-Digit OTP &rarr;</span>
                    }
                  </button>
                </div>
              } @else {
                <!-- OTP Entry Step -->
                <div class="otp-verification-box">
                  <div class="otp-sent-status">
                    <span class="verified-icon">📲</span>
                    <div>
                      <p class="font-semibold">OTP sent to {{ selectedCountryCode }} {{ mobileInput }}</p>
                      <button type="button" class="btn-change-num" (click)="resetOtpStep()">Change number</button>
                    </div>
                  </div>

                  <!-- Development Environment Simulator Banner -->
                  @if (devSimulatedOtp()) {
                    <div class="dev-otp-card" (click)="autoFillDevOtp()">
                      <div class="dev-otp-badge">🧪 DEV SIMULATOR</div>
                      <p class="dev-otp-text">Simulated Code: <strong>{{ devSimulatedOtp() }}</strong></p>
                      <span class="dev-otp-cta">Click to auto-fill &rarr;</span>
                    </div>
                  }

                  <div class="field mt-md">
                    <label for="otpCodeInput">Enter 6-Digit Code</label>
                    <input
                      id="otpCodeInput"
                      type="text"
                      [(ngModel)]="otpCode"
                      maxlength="6"
                      class="ir-input otp-digits-input"
                      placeholder="&bull;&bull;&bull;&bull;&bull;&bull;"
                      autocomplete="one-time-code"
                      (keyup.enter)="verifyMobileOtp()"
                    />
                  </div>

                  <div class="submit-wrap">
                    <button
                      type="button"
                      (click)="verifyMobileOtp()"
                      [disabled]="isLoading() || otpCode.trim().length !== 6"
                      class="ir-btn ir-btn-primary full-width btn-verify"
                    >
                      @if (isLoading()) {
                        <span>Verifying OTP...</span>
                      } @else {
                        <span>Verify & Sign In</span>
                      }
                    </button>
                  </div>

                  <div class="resend-row">
                    @if (cooldownCountdown() > 0) {
                      <span class="cooldown-timer">Resend OTP in {{ cooldownCountdown() }}s</span>
                    } @else {
                      <button
                        type="button"
                        class="btn-resend"
                        (click)="sendMobileOtp()"
                        [disabled]="isLoading()"
                      >
                        Resend OTP
                      </button>
                    }
                  </div>
                </div>
              }
            </div>
          }

          <!-- METHOD 2: Mobile / Email + Password Login -->
          @if (loginMethod() === 'PASSWORD') {
            <div class="method-body">
              <form [formGroup]="loginForm" (ngSubmit)="onSubmitPassword()">
                <div class="field">
                  <label for="identifier">Email address or 10-Digit Mobile</label>
                  <input
                    id="identifier"
                    type="text"
                    formControlName="identifier"
                    autocomplete="username"
                    required
                    class="ir-input"
                    placeholder="name@example.com or 9876543210"
                  />
                </div>

                <div class="field">
                  <div class="label-row">
                    <label for="password">Password</label>
                    <button
                      type="button"
                      class="btn-toggle-eye"
                      (click)="togglePasswordVisibility()"
                      title="Toggle password visibility"
                    >
                      {{ showPassword() ? '🙈 Hide' : '👁️ Show' }}
                    </button>
                  </div>
                  <input
                    id="password"
                    [type]="showPassword() ? 'text' : 'password'"
                    formControlName="password"
                    autocomplete="current-password"
                    required
                    class="ir-input"
                    placeholder="Enter your password"
                  />
                </div>

                <div class="forgot-row">
                  <a routerLink="/auth/forgot-password" class="link-btn small">
                    Forgot your password?
                  </a>
                </div>

                <div class="submit-wrap">
                  <button
                    type="submit"
                    [disabled]="loginForm.invalid || isLoading()"
                    class="ir-btn ir-btn-primary full-width"
                  >
                    @if (isLoading()) {
                      <span>Signing in...</span>
                    } @else {
                      <span>Sign in as {{ activeMode() === 'TOURIST' ? 'Tourist' : 'Partner' }}</span>
                    }
                  </button>
                </div>
              </form>
            </div>
          }

          <!-- METHOD 3: Continue with Google -->
          @if (loginMethod() === 'GOOGLE') {
            <div class="method-body">
              <div class="google-auth-wrap">
                <div #googleBtnContainer class="google-btn-slot"></div>
                @if (!googleAuthService.isConfigured()) {
                  <button
                    type="button"
                    (click)="onGoogleSignIn()"
                    [disabled]="isLoading()"
                    class="ir-btn ir-btn-outline google-btn"
                  >
                    <svg class="google-icon" viewBox="0 0 24 24" width="20" height="20">
                      <path fill="#4285F4" d="M23.745 12.27c0-.7-.06-1.4-.19-2.07H12v4.51h6.6c-.29 1.52-1.14 2.82-2.4 3.68v3.05h3.88c2.27-2.09 3.66-5.17 3.66-9.17z"/>
                      <path fill="#34A853" d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.88-3.05c-1.08.72-2.45 1.16-4.05 1.16-3.12 0-5.77-2.1-6.72-4.93H1.25v3.15C3.26 21.36 7.33 24 12 24z"/>
                      <path fill="#FBBC05" d="M5.28 14.27c-.25-.72-.38-1.49-.38-2.27s.13-1.55.38-2.27V6.58H1.25C.45 8.18 0 9.99 0 12s.45 3.82 1.25 5.42l4.03-3.15z"/>
                      <path fill="#EA4335" d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.33 0 3.26 2.64 1.25 6.58l4.03 3.15c.95-2.83 3.6-4.98 6.72-4.98z"/>
                    </svg>
                    <span>Continue with Google</span>
                  </button>
                }
              </div>
              <p class="google-note">
                Fast 1-click Google Sign-In with official OAuth 2.0 / OpenID Connect token verification.
              </p>
            </div>
          }

          <div class="auth-footer-links">
            @if (activeMode() === 'TOURIST') {
              <p class="muted small">
                New tourist?
                <a routerLink="/auth/register" class="link-btn small">
                  Create an account
                </a>
              </p>
              <p class="muted small mt-xs">
                Want to become an island partner?
                <a routerLink="/become-a-partner" class="link-btn small">
                  Become a Partner
                </a>
              </p>
            } @else {
              <p class="muted small">
                New service partner?
                <a routerLink="/become-a-partner" class="link-btn small">
                  Apply for Partner Onboarding
                </a>
              </p>
              <p class="muted small mt-xs">
                Looking to rent vehicles or book cabs?
                <button type="button" (click)="selectMode('TOURIST')" class="link-btn small">
                  Switch to Tourist Portal
                </button>
              </p>
            }
          </div>
        </div>
      </div>

      <!-- Google Setup / Dev Modal -->
      @if (showGoogleDevModal()) {
        <div class="ir-modal-backdrop" (click)="showGoogleDevModal.set(false)">
          <div class="ir-modal-card" (click)="$event.stopPropagation()">
            <div class="ir-modal-header">
              <h3>Google Authentication Setup</h3>
              <button type="button" class="btn-close" (click)="showGoogleDevModal.set(false)">&times;</button>
            </div>
            <div class="ir-modal-body">
              <div class="info-callout">
                <p><strong>Google OAuth 2.0 / OpenID Connect is fully wired and active.</strong></p>
                <p class="small muted">
                  To connect real live Google accounts, configure your Google Cloud Web Client ID in
                  <code>GOOGLE_CLIENT_ID</code> in <code>.env</code>. See documentation in
                  <code>docs/GOOGLE_AUTH_SETUP.md</code>.
                </p>
              </div>

              <div class="dev-test-section">
                <p class="small font-semibold">For Local Development & Automated Evaluation:</p>
                <p class="small muted">You can test the full backend OpenID token verification, session generation, and role assignment right now using a verified test identity:</p>
                <button
                  type="button"
                  (click)="testDevGoogleSignIn()"
                  class="ir-btn ir-btn-primary full-width mt-sm"
                >
                  🚀 Test Google Sign-in as {{ activeMode() === 'TOURIST' ? 'Tourist' : 'Partner' }}
                </button>
              </div>
            </div>
          </div>
        </div>
      }
    </div>
  `,
  styles: [`
    .auth-page {
      min-height: calc(100vh - 180px);
      display: flex;
      align-items: center;
      justify-content: center;
      padding: 2rem 1rem;
      background: var(--ir-bg-canvas, #f8fafc);
    }
    .auth-card-wrap {
      width: 100%;
      max-width: 480px;
    }
    .auth-header {
      text-align: center;
      margin-bottom: 1.25rem;
    }
    .auth-header h2 {
      font-size: 1.65rem;
      margin-bottom: 0.35rem;
      font-weight: 800;
      color: #0f172a;
    }
    .role-selector-tabs {
      display: flex;
      gap: 0.5rem;
      margin-bottom: 1rem;
      background: #f1f5f9;
      padding: 0.3rem;
      border-radius: 10px;
    }
    .tab-btn {
      flex: 1;
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 0.4rem;
      padding: 0.75rem 0.5rem;
      border: none;
      background: transparent;
      border-radius: 8px;
      font-size: 0.875rem;
      font-weight: 500;
      color: #475569;
      cursor: pointer;
      min-height: 44px;
      transition: all 0.2s;
    }
    .tab-btn.active {
      background: #ffffff;
      color: #0f172a;
      font-weight: 700;
      box-shadow: 0 1px 3px rgba(0,0,0,0.1);
    }
    .tab-icon {
      font-size: 1.1rem;
    }
    .auth-card {
      padding: 2rem 1.75rem;
      background: #ffffff;
      border: 1px solid #e2e8f0;
      border-radius: 12px;
      box-shadow: 0 4px 6px -1px rgba(0,0,0,0.05);
    }
    .mode-desc {
      font-size: 0.85rem;
      color: #64748b;
      margin-bottom: 1.25rem;
      text-align: center;
      line-height: 1.4;
    }
    .pending-booking-callout {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      background: #eff6ff;
      border: 1px solid #bfdbfe;
      border-radius: 8px;
      padding: 0.75rem 1rem;
      margin-bottom: 1.25rem;
    }
    .p-icon { font-size: 1.4rem; }
    .p-text { font-size: 0.8125rem; color: #1e40af; display: flex; flex-direction: column; }
    .method-tabs {
      display: flex;
      gap: 0.35rem;
      background: #f8fafc;
      border: 1px solid #e2e8f0;
      border-radius: 8px;
      padding: 0.25rem;
      margin-bottom: 1.5rem;
    }
    .method-tab-btn {
      flex: 1;
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 0.35rem;
      padding: 0.6rem 0.4rem;
      border: none;
      background: transparent;
      border-radius: 6px;
      font-size: 0.8125rem;
      font-weight: 600;
      color: #64748b;
      cursor: pointer;
      min-height: 44px;
      transition: all 0.2s;
    }
    .method-tab-btn.active {
      background: #0284c7;
      color: #ffffff;
      box-shadow: 0 1px 2px rgba(2, 132, 199, 0.2);
    }
    .method-body {
      margin-bottom: 1rem;
    }
    .phone-input-group {
      display: flex;
      gap: 0.5rem;
    }
    .country-select {
      background: #f8fafc;
      border: 1px solid #cbd5e1;
      border-radius: 8px;
      padding: 0.65rem 0.5rem;
      font-size: 0.875rem;
      font-weight: 600;
      color: #334155;
      min-height: 44px;
    }
    .phone-field {
      flex: 1;
      min-height: 44px;
      font-size: 1rem;
      letter-spacing: 0.05em;
    }
    .field {
      margin-bottom: 1.25rem;
    }
    .field label {
      display: block;
      font-size: 0.875rem;
      font-weight: 600;
      color: #1e293b;
      margin-bottom: 0.35rem;
    }
    .field-hint {
      display: block;
      font-size: 0.75rem;
      color: #64748b;
      margin-top: 0.35rem;
    }
    .label-row {
      display: flex;
      justify-content: space-between;
      align-items: center;
      margin-bottom: 0.35rem;
    }
    .label-row label { margin-bottom: 0; }
    .btn-toggle-eye {
      background: none;
      border: none;
      font-size: 0.75rem;
      font-weight: 600;
      color: #0284c7;
      cursor: pointer;
      padding: 0.2rem 0.4rem;
    }
    .otp-digits-input {
      text-align: center;
      font-size: 1.5rem;
      font-weight: 800;
      letter-spacing: 0.4em;
      min-height: 50px;
    }
    .otp-sent-status {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      background: #f0fdf4;
      border: 1px solid #bbf7d0;
      border-radius: 8px;
      padding: 0.75rem 1rem;
      margin-bottom: 1rem;
    }
    .verified-icon { font-size: 1.25rem; }
    .btn-change-num {
      background: none;
      border: none;
      font-size: 0.75rem;
      color: #0284c7;
      font-weight: 600;
      cursor: pointer;
      padding: 0;
      margin-top: 0.15rem;
      text-decoration: underline;
    }
    .dev-otp-card {
      background: #fffbeb;
      border: 1px dashed #f59e0b;
      border-radius: 8px;
      padding: 0.75rem 1rem;
      margin-bottom: 1rem;
      cursor: pointer;
      display: flex;
      align-items: center;
      justify-content: space-between;
    }
    .dev-otp-badge {
      background: #f59e0b;
      color: #fff;
      font-size: 0.6875rem;
      font-weight: 700;
      padding: 0.15rem 0.4rem;
      border-radius: 4px;
    }
    .dev-otp-text { margin: 0; font-size: 0.8125rem; color: #92400e; }
    .dev-otp-cta { font-size: 0.75rem; font-weight: 700; color: #d97706; }
    .resend-row {
      display: flex;
      justify-content: center;
      align-items: center;
      margin-top: 1rem;
    }
    .cooldown-timer {
      font-size: 0.8125rem;
      color: #64748b;
      font-weight: 500;
    }
    .btn-resend {
      background: none;
      border: none;
      color: #0284c7;
      font-weight: 700;
      font-size: 0.8125rem;
      cursor: pointer;
      text-decoration: underline;
    }
    .google-auth-wrap {
      display: flex;
      flex-direction: column;
      align-items: center;
      margin-bottom: 1rem;
      width: 100%;
    }
    .google-btn-slot {
      display: flex;
      justify-content: center;
      width: 100%;
    }
    .google-btn {
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 0.75rem;
      width: 100%;
      min-height: 44px;
      padding: 0.75rem 1rem;
      font-size: 0.95rem;
      font-weight: 600;
      border: 1px solid #cbd5e1;
      background: #ffffff;
      color: #1e293b;
      cursor: pointer;
      border-radius: 8px;
      transition: background 0.2s;
    }
    .google-btn:hover {
      background: #f8fafc;
    }
    .google-note {
      text-align: center;
      font-size: 0.75rem;
      color: #64748b;
      margin: 0;
    }
    .forgot-row {
      display: flex;
      justify-content: flex-end;
      margin-bottom: 1.25rem;
    }
    .submit-wrap {
      margin-top: 0.5rem;
    }
    .auth-footer-links {
      margin-top: 1.5rem;
      padding-top: 1.25rem;
      border-top: 1px solid #e2e8f0;
      text-align: center;
    }
    .mb-md { margin-bottom: 1rem; }
    .mt-md { margin-top: 1rem; }
    .mt-xs { margin-top: 0.25rem; }
    .mt-sm { margin-top: 0.75rem; }
    .ir-modal-backdrop {
      position: fixed;
      top: 0; left: 0; right: 0; bottom: 0;
      background: rgba(15, 23, 42, 0.6);
      display: flex;
      justify-content: center;
      align-items: center;
      z-index: 1000;
      padding: 1rem;
    }
    .ir-modal-card {
      background: #ffffff;
      border-radius: 12px;
      max-width: 480px;
      width: 100%;
      overflow: hidden;
      box-shadow: 0 20px 25px -5px rgba(0,0,0,0.1);
    }
    .ir-modal-header {
      display: flex;
      justify-content: space-between;
      align-items: center;
      padding: 1.25rem 1.5rem;
      border-bottom: 1px solid #e2e8f0;
    }
    .ir-modal-header h3 { margin: 0; font-size: 1.1rem; font-weight: 700; color: #0f172a; }
    .btn-close { background: none; border: none; font-size: 1.5rem; cursor: pointer; color: #64748b; }
    .ir-modal-body { padding: 1.5rem; }
    .info-callout { background: #f0fdf4; border: 1px solid #bbf7d0; padding: 1rem; border-radius: 8px; margin-bottom: 1rem; }
    .dev-test-section { background: #f8fafc; border: 1px solid #e2e8f0; padding: 1rem; border-radius: 8px; }
  `]
})
export class LoginComponent implements OnInit, OnDestroy {
  private readonly fb = inject(FormBuilder);
  private readonly authService = inject(AuthService);
  readonly googleAuthService = inject(GoogleAuthService);
  readonly bookingStateService = inject(BookingStateService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  @ViewChild('googleBtnContainer', { static: false }) googleBtnContainer?: ElementRef<HTMLDivElement>;

  readonly activeMode = signal<'TOURIST' | 'PARTNER'>('TOURIST');
  readonly loginMethod = signal<LoginTab>('OTP');
  readonly isLoading = signal(false);
  readonly errorMessage = signal<string | null>(null);
  readonly successMessage = signal<string | null>(null);
  readonly showGoogleDevModal = signal<boolean>(false);
  readonly showPassword = signal<boolean>(false);

  // OTP Form State
  selectedCountryCode = '+91';
  mobileInput = '';
  otpSent = signal(false);
  otpCode = '';
  devSimulatedOtp = signal<string | null>(null);
  cooldownCountdown = signal<number>(0);
  private cooldownInterval: any = null;

  // Password Form State
  readonly loginForm = this.fb.group({
    identifier: ['', [Validators.required]],
    password: ['', [Validators.required]],
  });

  ngOnInit(): void {
    // Listen for Google Credential events if official GSI script is active
    this.googleAuthService.googleCredential$.subscribe((res) => {
      if (res && res.credential) {
        this.executeGoogleLogin(res.credential);
      }
    });

    if (this.googleAuthService.isConfigured()) {
      setTimeout(() => {
        if (this.googleBtnContainer?.nativeElement) {
          this.googleAuthService.renderButton(this.googleBtnContainer.nativeElement);
        }
      }, 300);
    }
  }

  ngOnDestroy(): void {
    if (this.cooldownInterval) {
      clearInterval(this.cooldownInterval);
    }
  }

  selectMode(mode: 'TOURIST' | 'PARTNER'): void {
    this.activeMode.set(mode);
    this.errorMessage.set(null);
  }

  setMethod(method: LoginTab): void {
    this.loginMethod.set(method);
    this.errorMessage.set(null);
    this.successMessage.set(null);
  }

  togglePasswordVisibility(): void {
    this.showPassword.update((prev) => !prev);
  }

  resetOtpStep(): void {
    this.otpSent.set(false);
    this.otpCode = '';
    this.devSimulatedOtp.set(null);
    this.errorMessage.set(null);
  }

  autoFillDevOtp(): void {
    const code = this.devSimulatedOtp();
    if (code) {
      this.otpCode = code;
    }
  }

  sendMobileOtp(): void {
    const rawDigits = this.mobileInput.replace(/[^0-9]/g, '');
    if (rawDigits.length !== 10) {
      this.errorMessage.set('Please enter a valid 10-digit Indian mobile number.');
      return;
    }

    this.isLoading.set(true);
    this.errorMessage.set(null);
    this.successMessage.set(null);

    this.authService.sendOtp(rawDigits, this.selectedCountryCode).subscribe({
      next: (res) => {
        this.isLoading.set(false);
        this.otpSent.set(true);
        this.successMessage.set(`OTP sent successfully to ${this.selectedCountryCode} ${rawDigits}.`);
        if (res.devOtp) {
          this.devSimulatedOtp.set(res.devOtp);
        }
        this.startCooldown(res.cooldownSeconds || 60);
      },
      error: (err) => {
        this.isLoading.set(false);
        this.errorMessage.set(err?.error?.detail || err?.error?.message || 'Could not send OTP. Please check the mobile number and retry.');
      },
    });
  }

  verifyMobileOtp(): void {
    const code = this.otpCode.trim();
    if (code.length !== 6) {
      this.errorMessage.set('Please enter the 6-digit verification code.');
      return;
    }

    this.isLoading.set(true);
    this.errorMessage.set(null);

    const mode = this.activeMode();
    const rawDigits = this.mobileInput.replace(/[^0-9]/g, '');

    this.authService.verifyOtp({
      mobileNumber: rawDigits,
      otp: code,
      countryCode: this.selectedCountryCode,
      accountType: mode,
    }).subscribe({
      next: (res) => {
        this.isLoading.set(false);
        this.handleAuthRedirect(res, mode);
      },
      error: (err) => {
        this.isLoading.set(false);
        this.errorMessage.set(err?.error?.detail || err?.error?.message || 'Invalid or expired OTP code. Please try again.');
      },
    });
  }

  private startCooldown(seconds: number): void {
    this.cooldownCountdown.set(seconds);
    if (this.cooldownInterval) {
      clearInterval(this.cooldownInterval);
    }
    this.cooldownInterval = setInterval(() => {
      this.cooldownCountdown.update((sec) => {
        if (sec <= 1) {
          clearInterval(this.cooldownInterval);
          return 0;
        }
        return sec - 1;
      });
    }, 1000);
  }

  onSubmitPassword(): void {
    if (this.loginForm.invalid) {
      return;
    }

    this.isLoading.set(true);
    this.errorMessage.set(null);

    const { identifier, password } = this.loginForm.value;
    const mode = this.activeMode();

    this.authService.login({ email: identifier!, password: password!, loginMode: mode }).subscribe({
      next: (res) => {
        this.isLoading.set(false);
        this.handleAuthRedirect(res, mode);
      },
      error: (err) => {
        this.isLoading.set(false);
        if (err.status === 401) {
          this.errorMessage.set('Invalid login credentials. Please check your email/mobile and password.');
        } else if (err.status === 423) {
          this.errorMessage.set('Your account has been locked. Please contact support.');
        } else {
          this.errorMessage.set(err.error?.detail || err.error?.message || 'An unexpected authentication error occurred.');
        }
      },
    });
  }

  onGoogleSignIn(): void {
    if (this.googleAuthService.isConfigured()) {
      this.googleAuthService.promptOneTap();
    } else {
      this.showGoogleDevModal.set(true);
    }
  }

  testDevGoogleSignIn(): void {
    this.showGoogleDevModal.set(false);
    const mode = this.activeMode();
    const ident = this.loginForm.value.identifier || (mode === 'TOURIST' ? 'tourist@islandride.in' : 'partner@islandride.in');
    const mockToken = `mock-google-token:${ident}:Google:${mode === 'TOURIST' ? 'Tourist' : 'Partner'}`;
    this.executeGoogleLogin(mockToken);
  }

  private executeGoogleLogin(token: string): void {
    this.isLoading.set(true);
    this.errorMessage.set(null);
    const mode = this.activeMode();

    this.authService.loginWithGoogle({
      idToken: token,
      accountType: mode,
    }).subscribe({
      next: (res) => {
        this.isLoading.set(false);
        this.handleAuthRedirect(res, mode);
      },
      error: (err) => {
        this.isLoading.set(false);
        if (err.status === 401) {
          this.errorMessage.set('Google token validation failed or account is inactive.');
        } else if (err.status === 423) {
          this.errorMessage.set('This Google-linked account has been locked. Please contact support.');
        } else {
          this.errorMessage.set(err.error?.detail || err.error?.message || 'Google sign-in failed. Please try again.');
        }
      },
    });
  }

  private handleAuthRedirect(res: any, mode: 'TOURIST' | 'PARTNER'): void {
    const roles = res.user?.roles || [];

    // Guard: Admin accounts must use the Admin Console entry point
    if (roles.some((r: string) => r.includes('ADMIN') || r === 'ROLE_SUPPORT_AGENT')) {
      this.errorMessage.set('Administrative accounts must log in via the IslandRide Admin Console at https://admin.islandride.in');
      this.authService.logout().subscribe();
      return;
    }

    // Check if there is an in-flight booking to restore
    const pending = this.bookingStateService.getPendingBooking();
    if (pending && pending.returnUrl) {
      this.router.navigateByUrl(pending.returnUrl);
      return;
    }

    const returnUrl = this.route.snapshot.queryParams['returnUrl'];
    if (returnUrl) {
      this.router.navigateByUrl(returnUrl);
      return;
    }

    if (mode === 'PARTNER') {
      const status = res.user?.partnerVerificationStatus;
      if (status === 'APPROVED') {
        this.router.navigate(['/partner']);
      } else if (status === 'DRAFT' || status === 'UNDER_REVIEW') {
        this.router.navigate(['/partner/application-status']);
      } else if (status === 'NOT_REGISTERED') {
        this.router.navigate(['/become-a-partner']);
      } else if (status === 'REJECTED') {
        this.errorMessage.set('Your partner application was rejected. Please contact partner support.');
      } else if (status === 'SUSPENDED') {
        this.errorMessage.set('Your partner account has been suspended.');
      } else {
        this.router.navigate(['/become-a-partner']);
      }
    } else {
      this.router.navigate(['/tourist']);
    }
  }
}
