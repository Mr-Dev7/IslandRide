# IslandRide — Google OAuth 2.0 & OpenID Connect Configuration Guide

This document describes how Google Authentication is implemented in IslandRide and provides exact instructions for configuring Google Cloud Console credentials for production or live testing.

---

## 1. Architectural Overview

IslandRide uses **Google OpenID Connect (OIDC)** with **backend ID-token verification**:

1. **Client**: Frontend loads Google Identity Services (GSI) via `https://accounts.google.com/gsi/client` and requests user consent.
2. **Credential Handshake**: Google issues a cryptographically signed JWT ID-token (`credential`).
3. **Backend Verification**: Frontend transmits the ID-token over HTTPS to `POST /api/v1/auth/google`.
4. **Validation**: `GoogleTokenVerifierService` verifies the token against Google's TokenInfo endpoint (`https://oauth2.googleapis.com/tokeninfo`), ensuring:
   - Valid signature and issuer (`accounts.google.com` or `https://accounts.google.com`).
   - Non-expired token.
   - Matching Audience (`aud`) against `islandride.auth.google-client-id`.
   - `email_verified == true`.
5. **Account Linking & Provisioning**:
   - If user exists by email: verifies account is not locked/suspended; links `ROLE_TOURIST` if absent.
   - If user is new: creates a new `User` record with `ROLE_TOURIST` and `TouristProfile`.
   - **No Privilege Escalation**: Google login **never** grants `ROLE_SUPER_ADMIN` or `ROLE_OPERATIONS_ADMIN`. Administrative access requires independent password-based authentication via the dedicated Admin Console (`admin.islandride.in`).
6. **Session**: Backend generates a stateless JWT access token (15-minute TTL) and sets an `HttpOnly`, `SameSite=Lax` refresh token cookie.

---

## 2. Google Cloud Platform (GCP) Configuration Steps

To enable live Google Sign-In with real Google accounts, follow these steps in your Google Cloud account:

### Step 1: Open Google Cloud Console
1. Navigate to [Google Cloud Console](https://console.cloud.google.com/).
2. Select or create a project (e.g. `IslandRide-Production` or `IslandRide-Development`).

### Step 2: Configure OAuth Consent Screen
1. In the left navigation, go to **APIs & Services** > **OAuth consent screen**.
2. Select **External** user type and click **Create**.
3. Fill in required App Information:
   - **App name**: `IslandRide`
   - **User support email**: Your support email (e.g. `support@islandride.in`)
   - **App logo**: Upload IslandRide logo (optional)
   - **Application home page**: `https://www.islandride.in` (or `http://localhost:4200` for dev)
   - **Privacy policy link**: `https://www.islandride.in/privacy`
   - **Terms of service link**: `https://www.islandride.in/terms`
   - **Developer contact email**: Your engineering email
4. Click **Save and Continue**.
5. Under **Scopes**, click **Add or Remove Scopes** and select:
   - `.../auth/userinfo.email`
   - `.../auth/userinfo.profile`
   - `openid`
6. Click **Save and Continue**.

### Step 3: Create OAuth 2.0 Web Client ID
1. Navigate to **APIs & Services** > **Credentials**.
2. Click **+ CREATE CREDENTIALS** > **OAuth client ID**.
3. Select **Application type**: `Web application`.
4. **Name**: `IslandRide Web Client`.
5. Under **Authorized JavaScript origins**, add:
   - `http://localhost:4200` (Local frontend dev)
   - `http://127.0.0.1:4200`
   - `https://www.islandride.in` (Production public portal)
   - `https://admin.islandride.in` (Production admin portal)
6. Under **Authorized redirect URIs**, add:
   - `http://localhost:4200/auth/login`
   - `https://www.islandride.in/auth/login`
7. Click **Create**.
8. Copy the generated **Client ID** (format: `xxxxxxxxxxxx-xxxxxxxxxxxxxxxxxxxxxxxx.apps.googleusercontent.com`).

---

## 3. Environment Configuration

Once you obtain your Google Client ID, configure it in IslandRide:

### 1. In Local `.env` (or System Environment):
```dotenv
GOOGLE_CLIENT_ID=xxxxxxxxxxxx-xxxxxxxxxxxxxxxxxxxxxxxx.apps.googleusercontent.com
```

### 2. In Frontend Environment (`frontend/src/environments/environment.ts`):
```typescript
export const environment = {
  production: false,
  apiBaseUrl: 'http://localhost:8080/api/v1',
  appName: 'IslandRide (Local Development)',
  googleClientId: 'xxxxxxxxxxxx-xxxxxxxxxxxxxxxxxxxxxxxx.apps.googleusercontent.com'
};
```

### 3. In Backend Configuration (`backend/src/main/resources/application.yml`):
```yaml
islandride:
  auth:
    google-client-id: ${GOOGLE_CLIENT_ID:}
```

---

## 4. Local Development & Automated Evaluation Testing

In local development or headless CI environments where no Google Cloud Client ID is configured:

1. **Automated Integration Tests**:
   - `MultiPortalAuthIntegrationTest` and `GoogleAuthenticationIntegrationTest` use deterministic test tokens with format `mock-google-token:email:firstName:lastName`.
   - `GoogleTokenVerifierService` parses these test tokens safely without making outbound HTTP calls to Google servers.

2. **Interactive UI Testing**:
   - Clicking "Continue with Google" on `/auth/login` or `/auth/register` when `googleClientId` is unconfigured opens an informational developer modal.
   - Developers can click "Test Google Sign-in" to trigger the complete backend pipeline, simulating token verification, account auto-provisioning, unified role linking, and JWT issuance.

---

## 5. Security & Boundary Rules

1. **CSRF & Token Integrity**: Google login is subject to backend IP rate limiting (`auth:google:ip:<ip>`).
2. **Account Linking**: If an email is already registered via password, Google login links `ROLE_TOURIST` without overwriting the password hash or duplicating accounts.
3. **No Automatic Elevation**: Google login **cannot** be used to access `/api/v1/admin/**` or bypass subadmin permissions.
4. **Partner Segregation**: If a user selects "Continue as Partner" with Google, they must have an approved business. If not, they are directed to the partner registration/onboarding flow (`/become-a-partner`).

