# Security & Authentication

## RS256 JWT Authentication

Protected API routes use the `jwt.auth` middleware (`App\Shared\Http\Middleware\JwtAuthenticate`):
1. Extracts the Bearer token from the `Authorization` header and parses it with `Lcobucci\JWT\Token\Parser`.
2. Reads the `kid` header and looks up `config("jwt.keys.{$kid}.public")`.
3. Validates the RS256 signature (`Sha256`) and time window (`LooseValidAt` with `jwt.leeway_seconds`, default `5`s).
4. Enforces `typ === 'access'` and presence of `jti`, `sub`, `iat`, and `exp` claims.
5. Checks `DatabaseTokenBlacklist::isBlacklisted($jti)` and `isBeforeUserWatermark($sub, $iat)`.
6. Loads the `User` by `public_id` (`sub`), verifies `$user->tokens_invalid_before` watermark and `$user->status === 'active'`, and binds `InstitutionContext`.

## Refresh Tokens & Sessions

- Public auth endpoints (`/auth/login`, `/auth/2fa/login`, `/auth/register`, `/auth/refresh`) are protected by `throttle:auth`.
- Authenticated session management includes `/auth/logout`, `/auth/logout-all`, `/auth/sessions`, and `DELETE /auth/sessions/{sessionId}`.
- Expired blacklist entries and refresh tokens are pruned by `tokens:prune-blacklist` (hourly) and `tokens:prune-refresh` (daily) in `routes/console.php`.

## Two-Factor Authentication (2FA) & OTP

- 2FA lifecycle endpoints: `GET /auth/2fa`, `POST /auth/2fa` (or `/auth/2fa/setup`), `POST /auth/2fa/verify`, `POST /auth/2fa/disable`, and `POST /auth/2fa/login`.
- Password reset / OTP endpoints (`/auth/forgot-password`, `/auth/verify-otp`, `/auth/reset-password`) are protected by `throttle:otp`.

## RBAC & Scoped Permissions

- **Role-Based (`RequireRole` / `role:...`)**: Checks `$user->hasRole(...$roles)` and returns `403 FORBIDDEN` if missing.
- **Permission-Based (`RequirePermission` / `permission:...`)**: Delegates to `OrganizationScopeEvaluator::hasPermission($user, $permission, $scopeType, $scopeId)` with optional route parameter binding.

## Tenant Isolation

- `InstitutionContext` holds the active tenant for the request and is cleared on `app()->terminating()` in `AppServiceProvider` to prevent leaks in long-lived workers.
- `RequireRole` blocks tenant escape: non-`super_admin` users cannot submit an `institution_id` (numeric or `public_id`) different from their own `institution_id`.

## Sensitive & Encrypted Fields

- `RecordsDomainEvents` strips `password`, `remember_token`, `two_factor_secret`, and `two_factor_recovery_codes` from domain event payloads.
- `DomainEventAuditMiddleware` redacts credential/token/OTP keys (`[REDACTED]`) before writing HTTP audit events.

## `SecurityHeadersMiddleware`

Appended to the `api` middleware group in `bootstrap/app.php`, setting:
- `X-Content-Type-Options: nosniff`
- `X-Frame-Options: DENY`
- `Referrer-Policy: strict-origin-when-cross-origin`
- `Permissions-Policy: geolocation=(), microphone=(), camera=()`
- `Strict-Transport-Security: max-age=31536000; includeSubDomains` (when `$request->isSecure()` or `app()->isProduction()`)

## Rate Limiting (`AppServiceProvider`)

- `api`: 300 requests/minute per authenticated user ID or IP.
- `auth`: 10 requests/minute per IP + lowercase email, plus 60 requests/minute per IP.
- `otp`: 5 requests/minute per IP + lowercase email, plus 30 requests/hour per IP.
- `uploads`: 30 requests/minute per authenticated user ID or IP.

## CORS (`config/cors.php`)

- **Paths**: `api/*`, `v1/*`, `sanctum/csrf-cookie`
- **Allowed Methods**: `GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS`
- **Allowed Origins**: Configured via `CORS_ALLOWED_ORIGINS` (defaults to `*`)
- **Exposed Headers**: `X-Request-Id`, `Idempotency-Key`
- **Max Age / Credentials**: `max_age` is `3600`s; `supports_credentials` is controlled by `CORS_SUPPORTS_CREDENTIALS` (defaults to `false`).
