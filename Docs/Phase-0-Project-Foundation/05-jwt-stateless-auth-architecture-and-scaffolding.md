# Task 05 — Stateless JWT Architecture & Security Scaffolding

> **Phase:** 0 — Project Foundation & Scaffolding  
> **Dependencies:** Task 01 (`lcobucci/jwt` & MySQL 8), Task 03 (`BaseFormRequest`, Middleware, `ApiExceptionHandler`), Task 04 (`audit_logs`)  
> **Modules Involved:** `App\Shared\Auth`, `App\Shared\Http\Middleware`  
> **Estimated Effort:** 1.0 day

---

## 1. Objective

Design and scaffold the **stateless JWT authentication engine** in `App\Shared\Auth` ready for Phase 1 Identity & Access endpoints (`/auth/login`, `/auth/refresh`, `/auth/logout`, `/auth/logout-all`, `/auth/me`). Following the Master Specification (§11.3 & §30):
- Because the backend explicitly requires **stateless JWT**, we do **not** mix Sanctum sessions with JWT or build an ad-hoc unsigned refresh token. Instead, we implement a cryptographically sound, maintained `lcobucci/jwt` (`RS256` asymmetric signing with `kid` key rotation) architecture featuring:
  1. Short-lived stateless **Access JWTs** (15 min TTL, verified purely via public key + MySQL-backed JTI blacklist + user revocation watermark).
  2. Single-use opaque **Refresh Tokens** (stored as SHA-256 hashes in Phase 1 `refresh_tokens`, grouped by `family_id`, rotated on every refresh with strict **reuse detection**).
  3. **MySQL-Backed JTI Blacklist (`jwt_revoked_tokens`)** + **User Revocation Watermark** (`jwt:user_invalid_before:{userPublicId}` in shared `cache` + `users.tokens_invalid_before` durability) for instant logout, password reset, and emergency revocation across horizontally scaled stateless API nodes without Redis.

---

## 2. Database Migration Details (`jwt_revoked_tokens`)

Phase 0 defines the JWT configuration, contracts, and the lightweight `jwt_revoked_tokens` table (`2026_01_01_000010_create_jwt_revoked_tokens_table.php`) for ACID, zero-eviction JTI revocation across all stateless nodes:
- `jti` (`CHAR(26)` `PRIMARY KEY`) — ULID of revoked access token
- `expires_at` (`DATETIME` `NOT NULL`, `INDEX idx_jwt_revoked_expires (expires_at)`) — matching access token `exp` so expired entries are safely pruned daily (`campus:prune-revoked-jwt`)
- `revoked_at` (`DATETIME` `NOT NULL`)

*(The authoritative `refresh_tokens` and `login_audits` database migrations are owned and executed in **Phase 1 Task 03 & Task 05** alongside the `users` table.)*

---

## 3. Configuration & Key Management (`config/jwt.php`)

Create `config/jwt.php`:

```php
<?php

return [
    'algorithm' => env('JWT_ALGO', 'RS256'), // RS256 or EdDSA; NEVER allow HS256 fallback or 'none'
    'issuer' => env('JWT_ISSUER', env('APP_URL')),
    'audience' => env('JWT_AUDIENCE', 'campus-hub-mobile'),
    'access_ttl_seconds' => (int) env('JWT_ACCESS_TTL_SECONDS', 900),       // 15 minutes
    'refresh_ttl_seconds' => (int) env('JWT_REFRESH_TTL_SECONDS', 1209600), // 14 days
    'leeway_seconds' => (int) env('JWT_LEEWAY_SECONDS', 5),
    'active_kid' => env('JWT_KEY_ID', 'key-2026-01'),

    // Supports graceful zero-downtime key rotation via 'kid' header lookup
    'keys' => [
        env('JWT_KEY_ID', 'key-2026-01') => [
            'private_path' => storage_path('keys/jwt-private.pem'),
            'public_path' => storage_path('keys/jwt-public.pem'),
        ],
        // Optional previous key during rotation window:
        // 'key-2025-12' => ['public_path' => storage_path('keys/jwt-public-prev.pem')],
    ],

    'blacklist_prefix' => 'jwt:blacklist:',
    'user_watermark_prefix' => 'jwt:user_invalid_before:',
    'family_latest_jti_prefix' => 'jwt:family_latest:',
];
```

### Artisan Keypair Generator Command (`php artisan campus:jwt-keys`)
- Generates a 2048-bit (or 4096-bit) RSA keypair into `storage/keys/jwt-private.pem` (`chmod 0600`) and `storage/keys/jwt-public.pem` (`chmod 0644`).
- Ensures `storage/keys/*.pem` is listed in `.gitignore` so private keys are **never** committed to source control.

---

## 4. JWT Token Specification & Claims (`App\Shared\Auth\JwtClaims`)

### 4.1 Header
```json
{
  "alg": "RS256",
  "typ": "JWT",
  "kid": "key-2026-01"
}
```

### 4.2 Claims Payload
| Claim | Type | Example | Purpose |
| :--- | :--- | :--- | :--- |
| `iss` | `string` | `"https://api.campushub.edu"` | Issuer verification (`IssuedBy`) |
| `aud` | `string` | `"campus-hub-mobile"` | Audience verification (`PermittedFor`) |
| `sub` | `string` | `"01J9XUSER00000000000000001"` | User `public_id` (ULID — never internal integer ID) |
| `inst` | `string` | `"01J9XINST00000000000000001"` | Institution `public_id` (ULID) |
| `jti` | `string` | `"01J9XJTI000000000000000001"` | Unique token ID (ULID) for JTI revocation check |
| `fam` | `string` | `"01J9XFAM000000000000000001"` | Refresh token `family_id` linking session lifecycle |
| `typ` | `string` | `"access"` | Prevents refresh/other tokens from authenticating API routes |
| `iat` | `int` | `1795741740` | Issued-at epoch (compared against `jwt:user_invalid_before`) |
| `nbf` | `int` | `1795741740` | Not-before epoch |
| `exp` | `int` | `1795742640` | Expiration epoch (`iat + 900`) |

> **Security Rule:** Never embed mutable permissions arrays inside a long-lived JWT or trust role lists solely from JWT claims without DB/cached role assignment validation (`user_role_assignments.ends_at`, `revoked_at`, `user.status`).

---

## 5. Core Auth Contracts & Services (`App\Shared\Auth`)

### 5.1 `JwtTokenServiceInterface` & `JwtTokenService`
1. **`issueAccessToken(string $userPublicId, string $institutionPublicId, string $familyId): AccessTokenResult`**
   - Generates ULID `$jti`.
   - Builds `lcobucci/jwt` token with `withHeader('kid', $activeKid)`, signs using active RSA private key (`Sha256`).
   - Records `Cache::put("jwt:family_latest:{$familyId}", $jti, $accessTtl)` in shared database cache so family-wide revocation can also blacklist the latest issued access JWT immediately.
   - Returns signed token string, `$jti`, `$expiresAt`.
2. **`parseAndVerifyAccessToken(string $bearerToken): JwtClaims`**
   - Parses token using `lcobucci/jwt` parser.
   - Extracts `kid` from header and looks up corresponding public key in `config('jwt.keys')`. Rejects unknown `kid` or mismatched `alg` (blocks `alg=none` and RS256/HS256 key-confusion attacks).
   - Validates signature (`SignedWith`), `StrictValidAt` (with 5s leeway), `IssuedBy`, `PermittedFor`, and custom constraint `typ === 'access'`.
   - Checks `DatabaseTokenBlacklist::isBlacklisted($jti)` → throws `AuthenticationException('AUTH_TOKEN_REVOKED')`.
   - Checks `DatabaseTokenBlacklist::isBeforeUserWatermark($sub, $iat)` → throws `AuthenticationException('AUTH_TOKEN_REVOKED')`.
   - Returns immutable `JwtClaims` DTO.

### 5.2 `DatabaseTokenBlacklist` (`implements TokenBlacklistInterface`)
1. **`blacklistJti(string $jti, int $remainingSeconds): void`**
   - Inserts into `jwt_revoked_tokens` (`INSERT IGNORE INTO jwt_revoked_tokens (jti, expires_at, revoked_at)`) AND caches negative entry in shared `database` cache (`jwt:blacklist:{$jti}`) for `$remainingSeconds`.
2. **`isBlacklisted(string $jti): bool`**
   - Fast primary-key lookup against `jwt_revoked_tokens` (`exists()`) with short `database` cache lookup.
3. **`invalidateAllForUser(string $userPublicId, int $accessTtlSeconds): void`**
   - Writes `Cache::put("jwt:user_invalid_before:{$userPublicId}", now('UTC')->timestamp, $accessTtlSeconds)` AND updates `users.tokens_invalid_before` for ACID durability so any access token with `iat <= watermark` is immediately rejected across all stateless nodes.
4. **`isBeforeUserWatermark(string $userPublicId, int $issuedAtEpoch): bool`**
   - Fetches watermark from shared cache (falling back to `users.tokens_invalid_before`); returns `true` if `$watermark !== null && $issuedAtEpoch <= (int) $watermark`.

---

## 6. Middleware & Rate Limiting Pipeline

### 6.1 `JwtAuthenticate` (`App\Shared\Http\Middleware\JwtAuthenticate`)
1. Extract Bearer token from `Authorization` header (`$request->bearerToken()`). If absent, throw `AuthenticationException`.
2. Call `JwtTokenService::parseAndVerifyAccessToken($token)`.
3. Resolve authenticated user via `AuthContextInterface::resolveActiveUser($claims->userPublicId, $claims->institutionPublicId)` (implemented in Phase 1 `Identity` with short 60s database cache + live status check).
4. Verify user status is `active` (`401`/`403` if suspended or deactivated mid-session).
5. Set authenticated user on `auth()->setUser($user)` and store `JwtClaims` on request attributes.
6. Bind `InstitutionContext` (`institutionId`, `institutionPublicId`, `actorUserId`, `enforced = true`).
7. Inject `user_public_id` and `institution_public_id` into `Log::withContext(...)` for structured tracing.

### 6.2 Named Rate Limiters (`AppServiceProvider::configureRateLimiting()`)
| Limiter Name | Key Strategy | Limit | Applied To |
| :--- | :--- | :--- | :--- |
| `health` | Client IP | `60 / min` | `/health`, `/health/ready` |
| `login` | IP (`10/min`) + `(IP + normalized_email)` (`5/min`) | Brute-force lockout | `/auth/login`, `/auth/register` |
| `password-reset` | IP + email hash | `3 / min` | `/auth/forgot-password`, `/auth/reset-password` |
| `token-refresh` | IP + family/device | `20 / min` | `/auth/refresh` |
| `api` | Authenticated `user_public_id` (or IP) | `120 / min` | Standard `/api/v1/*` routes |
| `search` | Authenticated `user_public_id` | `30 / min` | `/search` & catalog search |
| `messaging` | Authenticated `user_public_id` | `60 / min` | `POST /conversations/*/messages` |

---

## 7. Form Request, Resource & Policy Integration Notes

- **Form Requests:** `BaseFormRequest` never trusts client-supplied `user_id`, `institution_id`, `role`, or `permissions`; controllers read actor identity strictly from `$request->user()` populated by `JwtAuthenticate`.
- **API Resources:** Auth headers/tokens are returned **only** by explicit `AuthTokenResource` on `/auth/login` and `/auth/refresh`; never embedded in `UserResource`.
- **Policies:** `JwtAuthenticate` guarantees every protected controller receives a verified active `User` with bound `InstitutionContext` before Laravel `Policy` evaluation runs.

---

## 8. Error Codes & Edge Cases

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `401` | `AUTH_TOKEN_MISSING` | Missing `Authorization: Bearer ...` header |
| `401` | `AUTH_TOKEN_INVALID` | Bad signature, unknown `kid`, `alg=none`, wrong `iss`/`aud`/`typ` |
| `401` | `AUTH_TOKEN_EXPIRED` | Token `exp` in the past (beyond 5s leeway) |
| `401` | `AUTH_TOKEN_REVOKED` | `jti` blacklisted or `iat <= user_invalid_before` watermark |
| `403` | `ACCOUNT_SUSPENDED` | Token valid, but user status transitioned to `suspended` or `deactivated` |
| `429` | `RATE_LIMIT_EXCEEDED` | Rate limit triggered; includes `Retry-After` header |

### Edge Cases
1. **Clock Skew Between Horizontally Scaled Nodes:** `JWT_LEEWAY_SECONDS=5` absorbs minor NTP drift while enforcing short 15-minute expiration.
2. **Simultaneous Password Reset & Active Session:** Password reset calls `invalidateAllForUser()`, ensuring existing JWTs on stolen devices fail immediately at the next request (`iat <= watermark`).
3. **Database Blacklist Lookup Availability:** Fail closed (`503 SERVICE_UNAVAILABLE` or `401`), **never** silently skip `jwt_revoked_tokens` / watermark verification if DB check fails.
