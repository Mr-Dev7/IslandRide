# IslandRide — Phase 8 Production Readiness Architecture & Implementation

## 1. Overview & Scope

Phase 8 unifies all platform hardening, production configuration, operational security, and deployment procedures into a release-grade foundation for the IslandRide Tourism Vehicle Rental Marketplace in Andaman & Nicobar.

All changes adhere to the modular monolith architecture, preserving existing functionality while adding authoritative security enforcement across:
1. Authentication and Application Security.
2. Email and SMTP Integration.
3. API & Management Endpoint Security.
4. Persistent Media and Document Storage.
5. Database Backup and Disaster Recovery.
6. Production Configuration and Secrets Management.
7. Payment Live-Mode Safety Guarantees.
8. Container Deployment and Operational Readiness.

---

## 2. Authentication & Application Security

### Rate Limiting Architecture (SEC-02 Integrated)
- **Engine**: Redis-backed sliding window with nanosecond monotonic time resolution, SHA-256 canonical keys, and bounded in-memory degradation fallback.
- **Login Protection**:
  - IP-based: **30 attempts per 15 minutes** evaluated prior to database lookup.
  - Account-based: **5 failed attempts per 15 minutes** per normalized account hash (`auth:login:account:<sha256>`).
  - Pre-check prevents credential brute forcing; concurrent attempts in excess of 5 receive HTTP 429 Too Many Requests with `Retry-After`.
- **Registration Protection**:
  - Tourist Registration: **30 attempts per 15 minutes per IP** (`auth:register:ip:<ip>`).
  - Partner Business Registration: **10 attempts per 15 minutes per IP** (`auth:partner-register:ip:<ip>`).
- **Password Recovery Protection**:
  - Forgot Password: **10 attempts per 15m per IP** and **5 attempts per 15m per account**.
  - Reset Password: **10 attempts per 15m per IP** and **5 attempts per 15m per token hash**.
- **Email Verification Protection**:
  - Verify Email: **15 attempts per 15m per IP**.
  - Resend Verification: **10 attempts per 15m per IP** and **3 attempts per 15m per account**.

### Account Enumeration Resistance
- **Login**: Both existing and non-existent accounts execute identical BCrypt verification passes (using pre-computed dummy salt hash) and return identical error structures (`HTTP 401 Unauthorized: "Invalid email or password"`).
- **Password Recovery**: `POST /api/v1/auth/forgot-password` returns `HTTP 200 OK: "If an account exists with this email, a password reset link has been dispatched"` regardless of whether the account exists, with balanced SHA-256 execution timing on the missing account path.
- **Verification Resend**: `POST /api/v1/auth/resend-verification` returns `HTTP 200 OK: "If an unverified account exists with this email, a verification link has been sent."`

### Email Verification Workflow
- **Tokens**: 256-bit entropy UUID tokens hashed via SHA-256 before storage (`email_verification_tokens` table, migration `V15`).
- **Expiry**: 24-hour expiration window; single-use strictly enforced with replay rejection (`HTTP 400 Bad Request`).
- **Profile Synchronisation**: Successful email verification transitions `TouristProfile.verificationStatus` from `"UNVERIFIED"` to `"VERIFIED"`.

### Password Complexity & Length Validation
- All password payloads (`RegisterRequest`, `ResetPasswordRequest`, `ChangePasswordRequest`, `PartnerRegisterRequest`) enforce:
  - Minimum length: **8 characters**.
  - Maximum length: **128 characters** (DoS protection against BCrypt computation exhaustion).
  - Character diversity: RegEx `^(?=.*[a-zA-Z])(?=.*[0-9]).+$` requiring both letters and numbers.

### Cookie Security & CSRF
- **Refresh Token Cookie**: Configured with `HttpOnly=true`, `SameSite=Strict` in production (`Lax` in local dev), `Secure=true` in production, path `/`.
- **CSRF Token Repository**: `CookieCsrfTokenRepository.withHttpOnlyFalse()` with `CsrfTokenRequestAttributeHandler`. Public API and webhook endpoints are explicitly excluded from CSRF validation while state-changing authenticated endpoints require `X-XSRF-TOKEN`.

### Security Headers
`SecurityConfig.java` injects industry-standard HTTP response headers on all requests:
- **Content Security Policy (CSP)**: `default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data: https:; font-src 'self'; connect-src 'self'; frame-ancestors 'none'`
- **Permissions Policy**: `camera=(), microphone=(), geolocation=(), payment=(self)`
- **HSTS**: `max-age=31536000; includeSubDomains`
- **X-Frame-Options**: `DENY`
- **X-Content-Type-Options**: `nosniff`
- **Referrer-Policy**: `strict-origin-when-cross-origin`

---

## 3. Email & SMTP Integration

### Architecture
- **Interface**: `EmailService` supporting:
  - `sendPasswordResetEmail(to, token)`
  - `sendWelcomeEmail(to, name)`
  - `sendEmailVerification(to, token)`
  - `sendBookingConfirmationEmail(to, ref, vehicle, pickup, return)`
  - `sendBookingCancellationEmail(to, ref, reason)`
- **Local/Test Provider**: `LoggingEmailService` active when `islandride.mail.enabled=false` (or missing). Logs masked recipient addresses (`an***@example.com`) without sending real network traffic or exposing tokens.
- **Production Provider**: `SmtpEmailService` active when `islandride.mail.enabled=true`.
  - Speaks standard RFC 5321 SMTP with `STARTTLS` / `SSL` socket upgrade.
  - Authenticates using `AUTH LOGIN` (Base64).
  - Dot-stuffing and RFC 1123 date formatting.
  - Safe fault tolerance: SMTP delivery exceptions are logged at `WARN` level and suppressed so transient mail server outages do not abort client transactions.

---

## 4. API & Management Endpoint Security

- **Actuator Telemetry**:
  - Public probes: `GET /actuator/health` and `GET /actuator/info` (configured with `show-details: never` in production to prevent leaking JVM/infrastructure internals).
  - Restricted probes: `GET /actuator/metrics`, `GET /actuator/prometheus`, and other management endpoints strictly require `ROLE_SUPER_ADMIN`.
- **OpenAPI / Swagger**:
  - Enabled in local development for developer ergonomics.
  - Disabled by default in production (`springdoc.api-docs.enabled: false`, `springdoc.swagger-ui.enabled: false`, toggleable via `SWAGGER_ENABLED=true`).
- **CORS Configuration**:
  - Strictly parameterized via `${CORS_ALLOWED_ORIGINS}`.
  - Disallows unrestricted wildcard `*` with credentials.
  - Exposes `X-Correlation-ID`, `Retry-After`, and `Set-Cookie`.

---

## 5. Persistent Media & Document Storage

- **Implementation**: `LocalMediaStorageService` implementing `MediaStorageService`.
- **Directory Isolation**:
  - Public media: `${STORAGE_LOCAL_ROOT}/public` (vehicle catalog photographs).
  - Private documents: `${STORAGE_LOCAL_ROOT}/private` (partner Aadhaar, PAN, vehicle registration, permits).
- **Access Control**:
  - Public vehicle images served via `PublicMediaController` (`/api/v1/media/vehicle-images/{publicId}`).
  - Private documents served exclusively via authenticated, role-verified controllers (`PartnerVehicleController` and `AdminVehicleModerationController`).
- **Security Guards**:
  - Path traversal defense: `resolveSafePath` validates normalized paths start with base roots, rejecting `..`.
  - MIME-type & magic-bytes validation via `MediaValidationUtil` (JPEG, PNG, WebP for images; PDF and images for documents).
  - File size bounds: 5MB maximum per image/document.
  - File name sanitization: UUID-based random storage keys prevent filename collisions and directory enumeration.
- **Docker Persistence**: Volume `storage-prod-data` mounts to `/var/lib/islandride/storage`.

---

## 6. Database Backup & Disaster Recovery

- **Scripts**:
  - `scripts/backup-db.ps1` & `scripts/backup-db.sh`
  - `scripts/restore-db.ps1` & `scripts/restore-db.sh`
- **Guarantees**:
  - Non-blocking online backups using `--single-transaction --quick --routines --triggers --set-gtid-purged=OFF`.
  - Retention pruning: Automatically deletes backups older than 7 days.
  - Verified recovery: Real restore tested, confirming **60 tables** restored in `islandride_db`.
- Detailed operational runbooks documented in `docs/database-backup-and-recovery.md`.

---

## 7. Payment Live-Mode Safety

- **Default State**: `ISLANDRIDE_PAYMENT_PROVIDER=mock`, `ISLANDRIDE_PAYMENT_LIVE_ENABLED=false`.
- **Fail-Fast Startup Validation**: `PaymentGatewayProperties.validate()` requires non-blank `keyId` and `keySecret` whenever `liveEnabled=true` and `provider=razorpay`. Startup aborts with `IllegalStateException` if credentials are missing.
- **Zero Fallback Rule**: The system never silently falls back from live mode to mock mode.
- **HMAC Signatures**: Checkout signatures and inbound webhooks verified using constant-time `MessageDigest.isEqual` with `Locale.ROOT`.
- **Idempotency**: Webhook duplicates and concurrent order submissions are safely deduplicated using `Idempotency-Key` tracking and duplicate payment auto-refund logic.

---

## 8. Deployment & Operational Readiness

- **Orchestration**: `docker-compose.prod.yml` defines the production container stack.
- **Network Isolation**: MySQL and Redis containers communicate exclusively over the internal bridge network (`islandride-internal`), with no ports exposed to the public internet.
- **Graceful Shutdown**: Backend configured with `server.shutdown=graceful` and `stop_grace_period: 30s`.
- Detailed deployment procedures documented in `docs/deployment-and-recovery-guide.md`.

---

## 9. Required Environment Variables Reference

| Variable | Description | Production Requirement |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | Active Spring profile (`local` or `prod`) | `prod` |
| `DB_HOST` | MySQL hostname | `mysql` |
| `DB_PORT` | MySQL port | `3306` |
| `DB_NAME` | Database schema name | `islandride_db` |
| `DB_USERNAME` | Database application username | Mandatory |
| `DB_PASSWORD` | Database application password | Mandatory (Cryptographically strong) |
| `REDIS_HOST` | Redis hostname | `redis` |
| `REDIS_PASSWORD` | Redis authentication password | Mandatory (Cryptographically strong) |
| `JWT_SECRET` | 256-bit HMAC secret for access JWTs | Mandatory (`openssl rand -hex 32`) |
| `CORS_ALLOWED_ORIGINS` | Comma-separated trusted origins | e.g. `https://islandride.in` |
| `RATELIMIT_TRUSTED_PROXIES` | Trusted reverse proxy IPs | e.g. `127.0.0.1,::1,10.0.0.1` |
| `REQUIRE_EMAIL_VERIFICATION` | Enforce email verification before login | `true` |
| `MAIL_ENABLED` | Toggle real SMTP delivery | `true` |
| `MAIL_HOST` | SMTP server hostname | e.g. `smtp.sendgrid.net` |
| `MAIL_PORT` | SMTP server port | `587` |
| `MAIL_USERNAME` | SMTP authentication username | Mandatory if auth required |
| `MAIL_PASSWORD` | SMTP authentication password | Mandatory if auth required |
| `MAIL_FROM` | Sender email address | e.g. `noreply@islandride.in` |
| `ISLANDRIDE_PAYMENT_PROVIDER` | Active gateway provider | `razorpay` |
| `ISLANDRIDE_PAYMENT_LIVE_ENABLED`| Enable live payment transactions | `true` |
| `RAZORPAY_KEY_ID` | Razorpay API Key ID | Mandatory for live mode |
| `RAZORPAY_KEY_SECRET` | Razorpay API Secret | Mandatory for live mode |
| `RAZORPAY_WEBHOOK_SECRET` | Razorpay Webhook Secret | Mandatory for live mode |
| `SWAGGER_ENABLED` | Expose OpenAPI/Swagger endpoints | `false` |
| `BACKUP_DIR` | Backup archive storage directory | `/backups` |
| `RETENTION_DAYS` | Days to retain backup archives | `7` |

