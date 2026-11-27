# Task 03 — Stateless JWT Authentication, Refresh Rotation & Sessions

**Module:** `App\Modules\Identity`  
**Tables:** `refresh_tokens`, `password_reset_tokens`  
**Endpoints (12 + verification completion):**  
- `POST /api/v1/auth/register`  
- `POST /api/v1/auth/login`  
- `POST /api/v1/auth/logout`  
- `POST /api/v1/auth/logout-all`  
- `POST /api/v1/auth/refresh`  
- `POST /api/v1/auth/forgot-password`  
- `POST /api/v1/auth/reset-password`  
- `POST /api/v1/auth/email/verification-notification`  
- `POST /api/v1/auth/email/verify` *(paired completion endpoint)*  
- `GET /api/v1/auth/me`  
- `GET /api/v1/auth/sessions`  
- `DELETE /api/v1/auth/sessions/{sessionId}`  
- `PATCH /api/v1/me/password`

**Dependencies:** Task 01 (`institutions`, `TenantContext`), Task 02 (`users`, `profiles`, `students`, `employees`), Phase 0 Task 05 (`JwtTokenService`, `DatabaseTokenBlacklist`)

---

## 1. Purpose

Implement stateless JWT (`RS256`) mobile-first authentication with single-use rotating refresh tokens, cryptographic family reuse detection, MySQL-backed JTI blacklisting (`jwt_revoked_tokens`), brute-force account lockout, active session inspection/revocation, and password lifecycle management.

---

## 2. Database Migrations

### 2.1 `2026_01_01_100011_create_refresh_tokens_table.php`
Replaces Sanctum's `personal_access_tokens` with an auditable refresh-token rotation ledger supporting token families (`family_id`) and reuse detection.

| Column | Type | Nullable | Default | Constraints / Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | No | — | `UNIQUE` (`uk_refresh_tokens_public_id`); ULID exposed as `{sessionId}` |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions(id)` `ON DELETE RESTRICT` |
| `user_id` | `BIGINT UNSIGNED` | No | — | FK → `users(id)` `ON DELETE CASCADE` |
| `family_id` | `CHAR(26)` | No | — | ULID grouping a single login session's rotation chain |
| `jti` | `CHAR(26)` | No | — | ULID correlation ID linked to latest issued access JWT |
| `token_hash` | `CHAR(64)` | No | — | `UNIQUE` (`uk_refresh_tokens_hash`); SHA-256 hex digest of secret |
| `parent_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Self-FK → `refresh_tokens(id)` `ON DELETE SET NULL` |
| `replaced_by_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Self-FK → `refresh_tokens(id)` `ON DELETE SET NULL` |
| `device_id` | `VARCHAR(128)` | Yes | `NULL` | Client device identifier |
| `device_name` | `VARCHAR(120)` | Yes | `NULL` | Human-readable label (`"Pixel 8 · Android 15"`) |
| `ip_address` | `VARCHAR(45)` | Yes | `NULL` | IPv4/IPv6 at issuance |
| `user_agent` | `VARCHAR(512)` | Yes | `NULL` | Truncated User-Agent |
| `expires_at` | `DATETIME` | No | — | UTC (`+14d` or institution config `refresh_token_ttl_days`) |
| `last_used_at` | `DATETIME` | Yes | `NULL` | UTC timestamp when rotated/used |
| `revoked_at` | `DATETIME` | Yes | `NULL` | UTC timestamp when explicitly or security-revoked |
| `revoked_reason` | `VARCHAR(48)` | Yes | `NULL` | Enum: `logout`, `logout_all`, `password_reset`, `reuse_detected`, `session_revoked`, `admin_revoked`, `expired` |
| `created_at` | `DATETIME` | No | — | UTC |
| `updated_at` | `DATETIME` | No | — | UTC |

**Indexes:**
- `PRIMARY KEY (id)`
- `UNIQUE uk_refresh_tokens_public_id (public_id)`
- `UNIQUE uk_refresh_tokens_hash (token_hash)`
- `INDEX idx_refresh_user_active (user_id, revoked_at, expires_at)`
- `INDEX idx_refresh_family_active (family_id, revoked_at)`
- `INDEX idx_refresh_expires (expires_at)`

### 2.2 `2026_01_01_100012_create_password_reset_tokens_table.php`
Upgrades Laravel's default `password_reset_tokens` table for strict multi-institution isolation:

| Column | Type | Nullable | Default | Constraints / Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary Key |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions(id)` `ON DELETE CASCADE` |
| `normalized_email` | `VARCHAR(255)` | No | — | Lowercased, trimmed email |
| `token_hash` | `CHAR(64)` | No | — | SHA-256 hex digest of reset token |
| `expires_at` | `DATETIME` | No | — | UTC (`+60` minutes) |
| `used_at` | `DATETIME` | Yes | `NULL` | UTC |
| `created_at` | `DATETIME` | No | — | UTC |

**Indexes & Constraints:**
- `UNIQUE uk_pwd_reset_inst_email (institution_id, normalized_email)`
- `INDEX idx_pwd_reset_expires (expires_at)`

---

## 3. Enums & Models

### 3.1 Enums (`App\Modules\Identity\Domain\Enums`)
- **`TokenRevocationReason: string`**: `Logout = 'logout'`, `LogoutAll = 'logout_all'`, `PasswordReset = 'password_reset'`, `ReuseDetected = 'reuse_detected'`, `SessionRevoked = 'session_revoked'`, `AdminRevoked = 'admin_revoked'`, `Expired = 'expired'`

### 3.2 `RefreshToken` (`App\Modules\Identity\Domain\Models\RefreshToken`)
- **Traits:** `HasFactory`, `HasPublicId`, `ScopedToInstitution`
- **`$fillable`:** `['institution_id', 'user_id', 'family_id', 'jti', 'token_hash', 'parent_id', 'replaced_by_id', 'device_id', 'device_name', 'ip_address', 'user_agent', 'expires_at', 'last_used_at', 'revoked_at', 'revoked_reason']`
- **`$hidden`:** `['id', 'token_hash']`
- **`$casts`:** `'revoked_reason' => TokenRevocationReason::class`, `'expires_at' => 'immutable_datetime'`, `'last_used_at' => 'immutable_datetime'`, `'revoked_at' => 'immutable_datetime'`
- **Relationships:** `user(): BelongsTo`, `institution(): BelongsTo`, `parent(): BelongsTo`, `replacedBy(): BelongsTo`
- **Scopes:**
  - `scopeActive(Builder $q): Builder` → `whereNull('last_used_at')->whereNull('revoked_at')->where('expires_at', '>', now('UTC'))`
  - `scopeActiveSessions(Builder $q): Builder` → latest unrevoked, unexpired token per `family_id`
  - `scopeForInstitution(Builder $q, int $institutionId): Builder`

---

## 4. Application Service (`AuthService`)

**Path:** `App\Modules\Identity\Application\Services\AuthService`

### 4.1 `register(RegisterDTO $dto, Institution $institution): AuthTokenDTO`
1. Verify `$institution->settings_json['auth']['self_registration_enabled'] === true`; otherwise throw `AuthorizationException('SELF_REGISTRATION_DISABLED', 403)`.
2. Normalize email (`strtolower(trim($dto->email))`).
3. Inside `DB::transaction()`:
   - Create `User` (`status = pending_verification` if verification required, else `active`; password hashed via `Argon2id`).
   - Create `Profile` row.
   - Assign default `student` role scoped to `$institution->id` (only if self-registration explicitly permits; never allow client to choose role).
   - Insert `outbox_events` (`user.registered`) to send verification email async.
4. If verification is optional on registration, issue initial token pair; otherwise return pending verification payload (`201 Created`).

### 4.2 `login(LoginDTO $dto, Institution $institution): AuthTokenDTO`
1. Normalize email (`strtolower(trim($dto->email))`).
2. Lookup `User::forInstitution($institution->id)->where('normalized_email', $normalizedEmail)->first()`.
3. **Constant-time check:** Even if user is null, execute dummy `Hash::check(...)` to prevent timing-based account enumeration.
4. If user exists and `locked_until` is in the future: write `LoginAudit(AccountLocked)` and throw `429 ACCOUNT_LOCKED` (or generic `401` depending on institution anti-enumeration setting).
5. Verify password (`Hash::check($dto->password, $user->password)`):
   - On failure: increment `failed_login_attempts` atomically; if `>= max_failed_login_attempts`, set `locked_until = now()->addMinutes($lockoutMinutes)`; write `LoginAudit(LoginFailed)`; throw generic `401 INVALID_CREDENTIALS`.
6. Check `$user->status`:
   - If `suspended` or `deactivated`: write `LoginAudit(LoginFailed, ['reason' => $user->status->value])`, throw `403 ACCOUNT_INACTIVE`.
   - If `pending_verification` and institution forbids unverified login: throw `403 EMAIL_NOT_VERIFIED`.
7. Inside `DB::transaction()`:
   - Reset `failed_login_attempts = 0`, `locked_until = null`, update `last_login_at = now('UTC')`.
   - Generate ULID `$familyId`, `$refreshJti`, and 64-byte opaque refresh secret (`"{$refreshJti}.{$rawSecret}"`).
   - Insert `RefreshToken` (`token_hash = hash('sha256', $rawSecret)`).
   - Issue `AccessTokenResult` via `JwtTokenService::issueAccessToken(...)`.
   - Write `LoginAudit(LoginSuccess)`.
8. Return `AuthTokenDTO` (access JWT, refresh token, `expires_in = 900`, hydrated `User` + active roles + resolved permissions).

### 4.3 `refresh(string $rawPresentedToken, RequestContext $ctx): AuthTokenDTO`
1. Split `"{$refreshJti}.{$rawSecret}"`. Reject malformed format (`401 AUTH_TOKEN_INVALID`).
2. Compute `$hash = hash('sha256', $rawSecret)`.
3. Inside `DB::transaction()`:
   - Lock token row: `RefreshToken::withoutGlobalScopes()->where('token_hash', $hash)->lockForUpdate()->first()`.
   - If missing → throw `401 AUTH_TOKEN_INVALID`.
   - **Reuse Detection:** If `$token->last_used_at !== null || $token->revoked_at !== null`:
     - Revoke entire `family_id`: update all unrevoked tokens in `$token->family_id` with `revoked_at = now('UTC')`, `revoked_reason = ReuseDetected`.
     - Blacklist latest access `jti` for that family via `DatabaseTokenBlacklist::blacklistJti(...)`.
     - Insert `LoginAudit(TokenReuseDetected)` and `AuditLog` (`auth.token_reuse_detected`).
     - Commit and throw `401 AUTH_TOKEN_REUSED`.
   - Check expiry (`$token->expires_at->isPast()` → mark `Expired`, throw `401 AUTH_TOKEN_EXPIRED`).
   - Verify `$user` is still `active`.
   - Create child `RefreshToken` (`parent_id = $token->id`, same `family_id`, new `jti`, new `token_hash`).
   - Mark old token `last_used_at = now('UTC')`, `replaced_by_id = $child->id`.
   - Issue new RS256 access JWT via `JwtTokenService`.
   - Write `LoginAudit(TokenRefresh)`.
4. Return new `AuthTokenDTO`.

### 4.4 `logout(JwtClaims $claims): void` & `logoutAll(User $user): void`
- **`logout()`**: Blacklist `$claims->jti` via `DatabaseTokenBlacklist::blacklistJti($claims->jti, remainingSeconds)` (`jwt_revoked_tokens`); mark active `RefreshToken` rows matching `$claims->familyId` as `revoked_at = now('UTC')`, `revoked_reason = Logout`; record `LoginAudit(Logout)`.
- **`logoutAll()`**: Set `DatabaseTokenBlacklist::invalidateAllForUser($user->public_id, 900)`; revoke all active `RefreshToken` rows for `$user->id` (`LogoutAll`); record `LoginAudit(LogoutAll)`.

### 4.5 `forgotPassword`, `resetPassword`, `changePassword` & `verifyEmail`
- **`forgotPassword`**: Rate-limited (`3/min`). Generates 64-char token, stores SHA-256 hash in `password_reset_tokens` (`+60m` TTL), writes `outbox_events` (`auth.password_reset_requested`). Always returns `200` with generic message.
- **`resetPassword`**: Verifies hash & expiry inside `DB::transaction()`, hashes new password (`Argon2id`), updates `password_changed_at`, marks token used, calls `logoutAll($user)`, records `LoginAudit(PasswordReset)`.
- **`changePassword`**: Verifies `current_password`, prevents reuse of exact same password, updates password, revokes all **other** sessions (or all sessions per policy), records `LoginAudit(PasswordChanged)`.
- **`listSessions` / `revokeSession`**: Returns active families (`RefreshToken::where('user_id', $user->id)->activeSessions()`) and revokes selected `{sessionId}` (`RefreshTokenPolicy@delete` + blacklists `jwt:family_latest:{$familyId}`).

---

## 5. Form Request Validation Rules

- **`LoginRequest`**: `email` (`required|email|max:255`), `password` (`required|string|min:8|max:128`), `device_id` (`nullable|string|max:128`), `device_name` (`nullable|string|max:120`), `institution_code` (`sometimes|string|max:32`).
- **`RegisterRequest`**: `name` (`required|string|min:2|max:180`), `email` (`required|email|max:255`), `password` (`required|string|min:10|confirmed|Password::defaults()`), `phone` (`nullable|string|max:32`).
- **`RefreshTokenRequest`**: `refresh_token` (`required|string|min:40|max:256`), `device_id` (`nullable|string|max:128`).
- **`ForgotPasswordRequest`**: `email` (`required|email|max:255`), `institution_code` (`sometimes|string|max:32`).
- **`ResetPasswordRequest`**: `email` (`required|email|max:255`), `token` (`required|string|min:32|max:128`), `password` (`required|string|min:10|confirmed|Password::defaults()`).
- **`ChangePasswordRequest`**: `current_password` (`required|string|current_password:api`), `password` (`required|string|min:10|confirmed|different:current_password|Password::defaults()`).
- **`VerifyEmailRequest`**: `token` (`required|string|min:32|max:128`).

---

## 6. API Resource Response Shapes

### `AuthTokenResource` (`POST /auth/login`, `POST /auth/refresh`)
```json
{
  "data": {
    "access_token": "eyJ0eXAiOiJKV1QiLCJhbGciOiJSUzI1NiIsImtpZCI6ImtleS0yMDI2LTAxIn0...",
    "refresh_token": "01J9XREFJTI000000000000001.a8f3d9...",
    "token_type": "Bearer",
    "expires_in": 900,
    "user": {
      "id": "01J9XUSER00000000000000001",
      "name": "Sara Mahmoud",
      "email": "sara.mahmoud@university.edu",
      "status": "active",
      "roles": [
        {
          "assignment_id": "01J9XROLEASN00000000000001",
          "code": "student",
          "name": "Student",
          "scope_type": "institution",
          "scope_id": "01J9XINST00000000000000001"
        }
      ],
      "permissions": ["courses.view", "enrollments.create", "grades.view_own"]
    }
  },
  "meta": {
    "request_id": "01J9XREQ000000000000000001",
    "timestamp": "2026-11-27T01:45:00Z"
  }
}
```

### `SessionResource` (`GET /auth/sessions`)
```json
{
  "data": [
    {
      "id": "01J9XSESSION00000000000001",
      "device_id": "android-pixel8-991a",
      "device_name": "Pixel 8 · Android 15",
      "ip_address": "197.45.12.88",
      "is_current": true,
      "last_used_at": "2026-11-27T01:30:00Z",
      "expires_at": "2026-12-11T01:30:00Z",
      "created_at": "2026-11-27T01:30:00Z"
    }
  ],
  "meta": { "request_id": "01J9XREQ...", "timestamp": "2026-11-27T01:45:00Z" }
}
```

---

## 7. Policy Authorization Rules (`RefreshTokenPolicy`)

- `viewAny(User $actor): bool` → authenticated user views **only** own sessions (`where('user_id', $actor->id)`).
- `delete(User $actor, RefreshToken $session): bool` → `$actor->id === $session->user_id && $actor->institution_id === $session->institution_id`. Cross-user session revocation returns `404` / `403`.

---

## 8. Error Codes & Edge Cases

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `401` | `INVALID_CREDENTIALS` | Wrong email or password (constant-time generic message) |
| `401` | `AUTH_TOKEN_REUSED` | Rotated refresh token replayed; entire family revoked + `LoginAudit` logged |
| `401` | `AUTH_TOKEN_EXPIRED` | Refresh or access token expired |
| `403` | `SELF_REGISTRATION_DISABLED` | `POST /auth/register` called when institution disables self-registration |
| `403` | `ACCOUNT_INACTIVE` | User is `suspended` or `deactivated` |
| `403` | `EMAIL_NOT_VERIFIED` | Verification required before login |
| `429` | `ACCOUNT_LOCKED` / `RATE_LIMIT_EXCEEDED` | Brute-force lockout or throttle threshold hit |

### Edge Cases
1. **Concurrent Mobile Refresh Race:** Two simultaneous `POST /auth/refresh` requests hit MySQL; `SELECT ... FOR UPDATE` serializes them. The first succeeds and rotates; the second sees `last_used_at !== null` and triggers reuse protection.
2. **Password Reset Invalidates Stolen Sessions:** Resetting or changing password sets the user revocation watermark (`users.tokens_invalid_before` + shared cache) and revokes all `refresh_tokens` families atomically.
