# ANSH Auth Backend (Google OAuth 2.0 + Vercel + PostgreSQL)

Serverless authentication backend for **ANSH** (`com.ansh.ai`). Supports **Google OAuth 2.0 only** — zero Firebase, zero WhatsApp/SMS OTP, zero persistent Express daemon.

## Architecture
- **Runtime:** Node.js 20+ TypeScript on **Vercel Serverless Functions** (`api/v1/**`).
- **Database:** Hosted **PostgreSQL** (Neon, Supabase, Vercel Postgres) with migrations in [migrations/001_init.sql](./migrations/001_init.sql).
- **Token Security:**
  - Short-lived HS256 access tokens (`15 min` default), verified with `crypto.timingSafeEqual` + server-side session revocation check.
  - Opaque 256-bit CSPRNG refresh tokens (`30 days` default), stored **only** as keyed HMAC-SHA256 hashes in `sessions.refresh_token_hash`.
  - **Automatic refresh-token rotation + reuse detection:** presenting a revoked refresh token immediately revokes **every** session for that user and logs a `refresh_token_reuse_detected` audit warning.
- **Google Identity Verification:** Official `google-auth-library` `OAuth2Client.verifyIdToken()` verifying cryptographic signature, issuer (`accounts.google.com`), audience (`GOOGLE_WEB_CLIENT_ID`), expiration, stable `sub`, and `email_verified`.

## API Endpoints

| Method | Path | Auth | Purpose |
|---|---|---|---|
| `GET` | `/api/v1/health` | Public | Returns `{ status, service, timestamp }` (pings DB, zero secrets leaked) |
| `POST` | `/api/v1/auth/google/verify` | Public (rate-limited) | Verifies `{ idToken, deviceLabel? }`, creates/loads user by Google `sub`, issues session |
| `GET` | `/api/v1/auth/me` | `Bearer <accessToken>` | Returns authenticated user profile (`id`, `displayName`, `email`, `emailVerified`, `provider`) |
| `POST` | `/api/v1/auth/refresh` | Public (rate-limited) | Rotates `{ refreshToken, deviceLabel? }`, detects reuse, returns fresh tokens |
| `POST` | `/api/v1/auth/logout` | `Bearer <accessToken>` | Revokes current session |
| `POST` | `/api/v1/auth/logout-all` | `Bearer <accessToken>` | Revokes all active sessions for the user |

## Required Environment Variables (Vercel -> Project Settings -> Environment Variables)

Set these for **Production** and **Preview**:
- `GOOGLE_WEB_CLIENT_ID` — Web application OAuth Client ID (used as `audience` to verify Android ID tokens)
- `GOOGLE_ANDROID_CLIENT_ID` — Android OAuth Client ID registered for `com.ansh.ai` + release keystore SHA-1
- `DATABASE_URL` — PostgreSQL connection URI (`postgresql://...?sslmode=require`)
- `ACCESS_TOKEN_SECRET` — min 32 random chars (separate from refresh secret)
- `REFRESH_TOKEN_SECRET` — min 32 random chars (distinct CSPRNG secret)
- `NODE_ENV` — `production`

Generate secrets:
```bash
node -e "console.log(require('crypto').randomBytes(48).toString('base64url'))"
```

## Google Cloud Console Setup
1. Open Google Cloud Console → **APIs & Services → OAuth consent screen** → configure External/Internal app name `ANSH`.
2. **Credentials → Create Credentials → OAuth client ID**:
   - **Web application:** copy Client ID → `GOOGLE_WEB_CLIENT_ID` (and Gradle `ANSH_GOOGLE_WEB_CLIENT_ID`). **Do NOT put any Web Client Secret in the Android APK.**
   - **Android:** package name `com.ansh.ai`, SHA-1 from your release signing keystore (`keytool -list -v -keystore ansh-release.keystore -alias ansh`).

## Database Migration & Deployment
```bash
cd ansh-auth-backend
npm install
export DATABASE_URL="postgresql://..."
npm run migrate
npm run typecheck
npm test
```
Then deploy `ansh-auth-backend/` as a Vercel project (Root Directory: `ansh-auth-backend`). Once deployed, pass the HTTPS URL and Web Client ID into your Android build via Gradle properties / env vars:
- `ANSH_AUTH_BASE_URL=https://<your-vercel-project>.vercel.app`
- `ANSH_GOOGLE_WEB_CLIENT_ID=<your-web-client-id>.apps.googleusercontent.com`

## Production Security Checklist
- [ ] All 6 required env vars configured in Vercel (no placeholders, distinct ≥32-char secrets).
- [ ] PostgreSQL SSL enabled (`sslmode=require`), automated backups enabled.
- [ ] `migrations/001_init.sql` applied before first login.
- [ ] Release keystore SHA-1 registered in Google Cloud Android OAuth client.
- [ ] HTTPS enforced (Android blocks non-HTTPS auth URLs in release builds).
- [ ] Never commit `.env.local` or keystore files.
