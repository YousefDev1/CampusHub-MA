# Task 01: OWASP Security Audit & Stateless JWT Hardening

**Module(s):** `Identity`, `Reporting`, `Files`, `Shared/Security`  
**Objective:** Audit the entire Campus Hub Backend against OWASP API Security Top 10 (2023), harden stateless JWT authentication (access + refresh rotation, reuse detection, MySQL `jwt_revoked_tokens` blacklist, `kid` key rotation), enforce organizational-scoped RBAC policies (`institution → campus → faculty → department`), eliminate IDOR/mass-assignment risks, enforce private signed media access, and wire automated security incident recording.

---

## 1. OWASP API Security Top 10 (2023) Audit Checklist

| ID | Risk | Verification & Hardening Control |
|---|---|---|
| **API1:2023** | Broken Object Level Authorization (BOLA / IDOR) | Every route resolves ULID `public_id` via `HasPublicId`, enforces `ScopedToInstitution` global scope, and authorizes via a dedicated Laravel `Policy` checking ownership + `institution → campus → faculty → department` hierarchy. |
| **API2:2023** | Broken Authentication | Stateless JWT (`RS256` asymmetric signing with `kid` header). 15-min access TTL, 14-day single-use refresh token rotation with `family_id` reuse detection, `jwt_revoked_tokens` + `users.tokens_invalid_before` revocation on logout/password-change/suspension, strict rate limiting on `/auth/login`, `/auth/refresh`, `/auth/forgot-password`. |
| **API3:2023** | Broken Object Property Level Authorization | Strict `$fillable` allowlists on all models (never `$guarded = []`). Explicit `FormRequest` validation rules (never `$request->all()`). Output serialized solely through `ApiResource` classes (never raw Eloquent models, hiding `password`, `token_hash`, `secret`, `object_key`). |
| **API4:2023** | Unrestricted Resource Consumption | Shared database-backed named `RateLimiter` profiles (`CACHE_STORE=database`) per route group, mandatory pagination (`max_per_page = 100`), cursor pagination for chat/feeds, upload MIME/size enforcement (`max_file_size`), and bounded RabbitMQ retry limits with `DLX`/`DLQ`. |
| **API5:2023** | Broken Function Level Authorization | Route middleware `auth:jwt` + `permission:<perm>` + Policy `Gate::authorize()`. Admin endpoints require explicit `university_admin` / `super_admin` scoped roles. No generic `PATCH status` endpoints on workflow entities. |
| **API6:2023** | Unrestricted Access to Sensitive Business Flows | `Idempotency-Key` middleware on enrollment, event registration, service request submission, and payment callbacks. `SELECT ... FOR UPDATE` on seat/capacity reservations. Signed, short-lived QR/check-in payloads. |
| **API7:2023** | Server Side Request Forgery (SSRF) | No user-supplied URLs fetched server-side. Webhook callbacks only send to admin-configured allowlisted HTTPS URLs with private-IP CIDR blocking (`10.0.0.0/8`, `127.0.0.0/8`, `169.254.169.254/32`, `172.16.0.0/12`, `192.168.0.0/16`). |
| **API8:2023** | Security Misconfiguration | `APP_DEBUG=false` in prod, stack traces suppressed in `ExceptionRenderer`, strict CORS origin allowlist (no wildcard `*` with credentials), HSTS + `X-Content-Type-Options: nosniff` + `X-Frame-Options: DENY` + `Referrer-Policy: no-referrer`, least-privilege MySQL user. |
| **API9:2023** | Improper Inventory Management | All routes versioned under `/api/v1`, documented in `docs/OPENAPI.yaml` and `docs/API_ENDPOINT_MATRIX.md`; debug/Telescope routes disabled in production; deprecated routes return `Sunset` headers. |
| **API10:2023** | Unsafe Consumption of APIs | Payment webhooks verify HMAC-SHA256 signatures with `hash_equals()` and timestamp replay tolerance (±300s) plus unique `provider_event_id` deduplication. Push/S3 clients use bounded timeouts and circuit-breaking retries. |

---

## 2. Database Migration Details

### 2.1 `refresh_tokens` (Phase 1 Table Hardening Verification)
Ensures the `refresh_tokens` table created in Phase 1 Task 03 (`2026_01_01_100011_create_refresh_tokens_table.php`) supports full token-family rotation (`family_id`, `parent_id`, `replaced_by_id`) and reuse detection (`last_used_at`, `revoked_at`, `revoked_reason`) with strict constraints and indexes:

```php
// database/migrations/2026_07_01_000001_harden_refresh_tokens_table.php
// Verifies/adds any missing composite lookup indexes on Phase 1's refresh_tokens table safely
Schema::table('refresh_tokens', function (Blueprint $table) {
    if (! Schema::hasIndex('refresh_tokens', 'idx_refresh_user_active')) {
        $table->index(['user_id', 'revoked_at', 'expires_at'], 'idx_refresh_user_active');
    }
    if (! Schema::hasIndex('refresh_tokens', 'idx_refresh_family_active')) {
        $table->index(['family_id', 'revoked_at'], 'idx_refresh_family_active');
    }
});
```

- **FK Behavior:** `user_id` uses `ON DELETE CASCADE` (session tokens are dependent records); `institution_id` uses `ON DELETE RESTRICT`; `parent_id` and `replaced_by_id` use `ON DELETE SET NULL`.
- **Constraints:** `token_hash` (SHA-256) and `public_id` are unique; tokens are **never** stored in plaintext.

### 2.2 `security_incidents` (New Table in Phase 7)
Captures high-severity security events (refresh-token reuse attacks, cross-tenant IDOR attempts, brute-force lockouts, invalid webhook signatures).

```php
// database/migrations/2026_07_01_000002_create_security_incidents_table.php
Schema::create('security_incidents', function (Blueprint $table) {
    $table->id();
    $table->char('public_id', 26)->unique(); // ULID
    $table->foreignId('institution_id')->nullable()->constrained('institutions')->restrictOnDelete();
    $table->foreignId('user_id')->nullable()->constrained('users')->nullOnDelete();
    $table->string('incident_type', 64); // jwt_reuse_detected|brute_force_lockout|cross_tenant_probe|webhook_sig_invalid|malware_upload_blocked
    $table->string('severity', 16); // low|medium|high|critical
    $table->string('ip_address', 45)->nullable();
    $table->string('user_agent', 512)->nullable();
    $table->char('request_id', 26)->nullable();
    $table->string('endpoint', 255)->nullable();
    $table->json('metadata_json')->nullable(); // Redacted context (family_id, jti, target_type; NEVER passwords/tokens)
    $table->string('resolution_status', 32)->default('open'); // open|acknowledged|resolved|false_positive
    $table->foreignId('resolved_by')->nullable()->constrained('users')->nullOnDelete();
    $table->timestamp('resolved_at')->nullable();
    $table->timestamp('occurred_at')->useCurrent();

    $table->index(['institution_id', 'severity', 'occurred_at'], 'idx_sec_inc_inst_sev_time');
    $table->index(['incident_type', 'occurred_at'], 'idx_sec_inc_type_time');
    $table->index(['user_id', 'occurred_at'], 'idx_sec_inc_user_time');
    $table->index(['resolution_status', 'occurred_at'], 'idx_sec_inc_status_time');
});
```

### 2.3 `audit_logs` & `media_files` Security Hardening
```php
// database/migrations/2026_07_01_000003_harden_audit_and_media_security.php
Schema::table('audit_logs', function (Blueprint $table) {
    // Guarded index additions avoiding duplicate names from Phase 0 Task 04
    if (! Schema::hasIndex('audit_logs', 'idx_audit_inst_created')) {
        $table->index(['institution_id', 'created_at', 'id'], 'idx_audit_inst_created');
    }
    if (! Schema::hasIndex('audit_logs', 'idx_audit_inst_action')) {
        $table->index(['institution_id', 'action', 'created_at'], 'idx_audit_inst_action');
    }
});

Schema::table('media_files', function (Blueprint $table) {
    if (! Schema::hasColumn('media_files', 'scan_engine')) {
        $table->string('scan_engine', 64)->nullable()->after('scanned_at');
    }
    if (! Schema::hasIndex('media_files', 'idx_media_scan_status')) {
        $table->index(['institution_id', 'scan_status', 'created_at'], 'idx_media_scan_status');
    }
});
```

- **FK Behavior Check:** `audit_logs.institution_id` uses `ON DELETE RESTRICT` (immutable compliance history). `audit_logs.actor_id` is nullable with `ON DELETE SET NULL` or `RESTRICT` depending on retention policy; users are deactivated rather than hard-deleted.

---

## 3. Model Details

### 3.1 `App\Modules\Identity\Domain\Models\RefreshToken`
- **Traits:** `HasPublicId`, `ScopedToInstitution`
- **Fillable:** `['institution_id', 'user_id', 'family_id', 'jti', 'token_hash', 'parent_id', 'replaced_by_id', 'device_id', 'device_name', 'ip_address', 'user_agent', 'expires_at', 'last_used_at', 'revoked_at', 'revoked_reason']`
- **Hidden:** `['id', 'token_hash']`
- **Casts:**
  - `expires_at` => `'immutable_datetime'`
  - `last_used_at` => `'immutable_datetime'`
  - `revoked_at` => `'immutable_datetime'`
  - `created_at` => `'immutable_datetime'`
- **Relationships:**
  - `user(): BelongsTo` (`User::class`)
  - `institution(): BelongsTo` (`Institution::class`)
  - `parent(): BelongsTo` (`self::class, 'parent_id'`)
  - `replacedBy(): BelongsTo` (`self::class, 'replaced_by_id'`)
- **Scopes:**
  - `scopeActive(Builder $q): Builder` — `whereNull('revoked_at')->whereNull('last_used_at')->where('expires_at', '>', now())`
  - `scopeForInstitution(Builder $q, int $institutionId): Builder`

### 3.2 `App\Modules\Reporting\Domain\Models\SecurityIncident`
- **Traits:** `HasPublicId`, `ScopedToInstitution`
- **Enums (PHP 8.3 Backed Enums):**
  - `SecurityIncidentType`: `JwtReuseDetected = 'jwt_reuse_detected'`, `BruteForceLockout = 'brute_force_lockout'`, `CrossTenantProbe = 'cross_tenant_probe'`, `WebhookSignatureInvalid = 'webhook_sig_invalid'`, `MalwareUploadBlocked = 'malware_upload_blocked'`
  - `IncidentSeverity`: `Low = 'low'`, `Medium = 'medium'`, `High = 'high'`, `Critical = 'critical'`
  - `IncidentResolutionStatus`: `Open = 'open'`, `Acknowledged = 'acknowledged'`, `Resolved = 'resolved'`, `FalsePositive = 'false_positive'`
- **Fillable:** `['institution_id', 'user_id', 'incident_type', 'severity', 'ip_address', 'user_agent', 'request_id', 'endpoint', 'metadata_json', 'resolution_status', 'resolved_by', 'resolved_at', 'occurred_at']`
- **Casts:**
  - `incident_type` => `SecurityIncidentType::class`
  - `severity` => `IncidentSeverity::class`
  - `resolution_status` => `IncidentResolutionStatus::class`
  - `metadata_json` => `'array'`
  - `occurred_at` => `'immutable_datetime'`
  - `resolved_at` => `'immutable_datetime'`
- **Scopes:** `scopeActive()` (open/acknowledged), `scopeForInstitution()`, `scopeCritical()`

### 3.3 `App\Modules\Reporting\Domain\Models\AuditLog`
- **Traits:** `ScopedToInstitution` (append-only; NO `SoftDeletes`, `updated_at = null`)
- **Immutability Guard:** Override `booted()` static `updating` and `deleting` hooks to throw `ImmutableRecordException`.
- **Scopes:** `scopeForInstitution()`, `scopeForSubject(string $type, int $id)`, `scopeWithAction(string $action)`.

---

## 4. Service Methods & Step-by-Step Logic

### 4.1 `JwtTokenService` (`App\Modules\Identity\Application\Services\JwtTokenService`)

#### `issueTokenPair(User $user, ?string $deviceId, string $ip, ?string $userAgent): array`
1. Load user's active institution ID and active role assignments (`$user->roleAssignments()->active()->with('role')->get()`).
2. Generate ULID `familyId`, ULID `accessJti`, ULID `refreshJti`, and cryptographically random 64-byte refresh secret (`bin2hex(random_bytes(32))`).
3. Compute `tokenHash = hash('sha256', $rawRefreshToken)`.
4. Sign access JWT with active signing key (`kid` from `config('jwt.active_kid')`, algorithm `RS256`):
   - Claims: `iss`, `aud`, `sub` (`$user->public_id`), `inst` (`$user->institution->public_id`), `jti` (`$accessJti`), `fam` (`$familyId`), `typ: 'access'`, `iat`, `nbf`, `exp` (`now + 15m`). *(Roles & org scopes are resolved server-side from cached active `user_role_assignments` rather than trusting client/stale JWT arrays.)*
5. Persist `RefreshToken` row with `family_id`, `jti = $refreshJti`, `token_hash`, `expires_at = now()->addDays(14)`.
6. Record `jwt:family_latest:{$familyId}` in shared cache (`Cache::put("jwt:family_latest:{$familyId}", $accessJti, 900)`, backed by MySQL `cache` table) so family revocation can also blacklist the latest access token immediately.
7. Return `['access_token' => $jwt, 'refresh_token' => "{$refreshJti}.{$rawRefreshToken}", 'token_type' => 'Bearer', 'expires_in' => 900]`.

#### `rotateRefreshToken(string $presentedToken, string $ip, ?string $userAgent): array`
1. Parse `"{$refreshJti}.{$rawSecret}"`. If malformed, throw `InvalidRefreshTokenException` (`401 AUTH_TOKEN_INVALID`).
2. Compute `$tokenHash = hash('sha256', $rawSecret)`.
3. Start DB transaction (`DB::transaction()`):
   - Lock row: `RefreshToken::where('token_hash', $tokenHash)->lockForUpdate()->first()`.
   - If not found -> throw `401 AUTH_TOKEN_INVALID`.
   - **Reuse Detection Check:** If `$token->last_used_at !== null || $token->revoked_at !== null`:
     - Revoke entire family: `RefreshToken::where('family_id', $token->family_id)->whereNull('revoked_at')->update(['revoked_at' => now(), 'revoked_reason' => 'reuse_detected'])`.
     - Fetch `latestAccessJti` via `Cache::pull("jwt:family_latest:{$token->family_id}")` and record it in `jwt_revoked_tokens` via `DatabaseTokenBlacklist::blacklistJti($latestAccessJti, 900, 'reuse_detected')`.
     - Insert `SecurityIncident` (`incident_type = jwt_reuse_detected`, `severity = critical`, `user_id = $token->user_id`, `metadata_json = ['family_id' => $token->family_id, 'reused_jti' => $token->jti]`).
     - Record `LoginAudit` (`event_type = 'token_reuse_detected'`).
     - Commit incident & revocation, then throw `TokenReuseDetectedException` (`401 AUTH_TOKEN_REUSED`).
   - **Expiry & Account Status Check:** If `$token->expires_at->isPast()` -> mark `revoked_at = now(), revoked_reason = 'expired'`, throw `401 AUTH_TOKEN_EXPIRED`.
   - Load `$user = User::withoutGlobalScopes()->findOrFail($token->user_id)`. If `$user->status !== UserStatus::Active` -> revoke family (`account_inactive`), throw `403 ACCOUNT_SUSPENDED`.
   - Issue new `RefreshToken` in the **same `family_id`** (`parent_id = $token->id`), mark old row `last_used_at = now()`, `replaced_by_id = $newRow->id`.
   - Generate new signed access JWT, update `Cache::put("jwt:family_latest:{$familyId}", $newAccessJti, 900)`.
4. Return new token pair.

#### `revokeAccessToken(string $jti, int $remainingTtlSeconds): void`
1. Call `DatabaseTokenBlacklist::blacklistJti($jti, max(1, $remainingTtlSeconds), 'logout')` (persists `jti` + `expires_at` into MySQL `jwt_revoked_tokens` and caches `jwt:blacklist:{$jti}` via `CACHE_STORE=database`).

#### `revokeAllUserTokens(User $user, string $reason, ?User $actor = null): int`
1. In transaction: update all active `RefreshToken` rows for `$user->id` setting `revoked_at = now()`, `revoked_reason = $reason`.
2. For each distinct `family_id`, resolve `Cache::pull("jwt:family_latest:{$familyId}")` and pass to `DatabaseTokenBlacklist::blacklistJti($jti, 900, $reason)`.
3. Advance user-level cutoff timestamp via `DatabaseTokenBlacklist::invalidateAllForUser($user, now())` (atomically updates `users.tokens_invalid_before` and `Cache::put("jwt:user_invalid_before:{$user->public_id}", now()->timestamp, 900)`). `JwtAuthenticate` middleware rejects any access JWT with `iat <= user_invalid_before`.
4. Write `AuditLog` (`action = 'user.tokens_revoked'`).
5. Return revoked token count.

### 4.2 `JwtAuthenticate` Middleware Verification Pipeline
1. Extract `Authorization: Bearer <token>`.
2. Decode header `kid`, resolve public key from `config("jwt.keys.{$kid}")`. Reject unknown `kid` or `alg !== config('jwt.algorithm')` (prevents `alg=none` and key-confusion attacks).
3. Verify signature, `exp`, `nbf`, `iss`, `aud`, and `typ === 'access'`.
4. Check JTI blacklist via `DatabaseTokenBlacklist::isBlacklisted($jti)` (`CACHE_STORE=database` fast check + primary-key lookup on `jwt_revoked_tokens`) -> `401 AUTH_TOKEN_REVOKED`.
5. Check user cutoff via `DatabaseTokenBlacklist::isBeforeUserWatermark($sub, $iat)` (`jwt:user_invalid_before:{$sub}` watermark & `users.tokens_invalid_before`) -> `401 AUTH_TOKEN_REVOKED`.
6. Resolve authenticated `User` via `public_id = $sub` (cached 60s via `CACHE_STORE=database` or loaded with active role assignments); verify `$user->status === Active`.
7. Bind `InstitutionContext` singleton from `$user->institution_id` so `ScopedToInstitution` global scope filters all queries automatically.

### 4.3 `SignedMediaUrlService` (`App\Modules\Files\Application\Services\SignedMediaUrlService`)
1. Authorize via `MediaFilePolicy::download($user, $mediaFile)`.
2. Check `$mediaFile->scan_status === ScanStatus::Clean`. If `pending` -> throw `409 MEDIA_SCAN_PENDING`; if `infected` -> log `SecurityIncident` (`malware_upload_blocked`) and throw `403 MEDIA_QUARANTINED`.
3. Generate S3/private disk temporary signed URL with strict 120-second TTL (`Storage::disk($mediaFile->disk)->temporaryUrl(...)`), `ResponseContentDisposition: attachment; filename="..."` (sanitized), and `X-Content-Type-Options: nosniff`.
4. Never expose raw `object_key` in API Resources; return only `download_url` and `expires_at`.

### 4.4 `AuditRedactor` (`App\Shared\Support\AuditRedactor`)
- Recursively strips or masks keys matching `/(password|token|secret|authorization|cookie|cvv|card|otp|pin|private_key|push_token)/i` replacing values with `'[REDACTED]'` before writing `audit_logs` or Monolog JSON logs.

---

## 5. Form Request Validation Rules

### 5.1 `AuditLogFilterRequest`
```php
public function authorize(): bool
{
    return $this->user()->can('viewAny', AuditLog::class);
}

public function rules(): array
{
    return [
        'action'       => ['sometimes', 'string', 'max:100', 'regex:/^[a-z0-9._-]+$/'],
        'actor_id'     => ['sometimes', 'string', 'size:26'], // ULID public_id
        'subject_type' => ['sometimes', 'string', Rule::in(config('audit.allowed_subject_types'))],
        'subject_id'   => ['sometimes', 'string', 'size:26'],
        'from'         => ['sometimes', 'date', 'before_or_equal:to'],
        'to'           => ['sometimes', 'date', 'after_or_equal:from'],
        'per_page'     => ['sometimes', 'integer', 'min:1', 'max:100'],
        'cursor'       => ['sometimes', 'string', 'max:255'],
    ];
}
```

### 5.2 `SecurityIncidentResolveRequest`
```php
public function authorize(): bool
{
    return $this->user()->can('resolve', $this->route('securityIncident'));
}

public function rules(): array
{
    return [
        'resolution_status' => ['required', Rule::in(['acknowledged', 'resolved', 'false_positive'])],
        'resolution_note'   => ['required', 'string', 'min:10', 'max:1000'],
    ];
}
```

### 5.3 `RevokeUserTokensRequest`
```php
public function authorize(): bool
{
    return $this->user()->can('revokeTokens', $this->route('targetUser'));
}

public function rules(): array
{
    return [
        'reason' => ['required', 'string', 'min:5', 'max:255'],
    ];
}
```

---

## 6. API Resource Response Shapes

### 6.1 `AuditLogResource` (Wrapped in Standard Envelope)
```json
{
  "data": {
    "id": "01JDF7M9Q2K8X4N3W6V1Y0P5RZ",
    "action": "grade.published",
    "actor": {
      "id": "01JDF1A0B2C3D4E5F6G7H8J9K0",
      "name": "Dr. Amina Hassan"
    },
    "subject_type": "course_offering",
    "subject_id": "01JDF4Z9X8C7V6B5N4M3L2K1J0",
    "reason": "Final term grades approved by department head",
    "before": { "status": "approved" },
    "after": { "status": "published" },
    "request_id": "01JDF7M9P00000000000000001",
    "ip_address": "197.45.12.88",
    "created_at": "2026-11-27T01:30:00Z"
  },
  "meta": {
    "request_id": "01JDF7M9P99999999999999999",
    "timestamp": "2026-11-27T01:45:00Z"
  }
}
```

### 6.2 `SecurityIncidentResource`
```json
{
  "data": {
    "id": "01JDF8A1B2C3D4E5F6G7H8J9K0",
    "incident_type": "jwt_reuse_detected",
    "severity": "critical",
    "user_id": "01JDF1A0B2C3D4E5F6G7H8J9K0",
    "ip_address": "41.22.10.5",
    "endpoint": "/api/v1/auth/refresh",
    "request_id": "01JDF8A1000000000000000002",
    "metadata": {
      "family_id": "01JDF0Z0000000000000000001",
      "action_taken": "family_revoked"
    },
    "resolution_status": "open",
    "occurred_at": "2026-11-27T01:40:12Z"
  },
  "meta": {
    "request_id": "01JDF8A2000000000000000003",
    "timestamp": "2026-11-27T01:45:00Z"
  }
}
```

---

## 7. Policy Authorization & Organizational Scoping Rules

### 7.1 `OrganizationScopeEvaluator` (`App\Modules\Identity\Application\Services\OrganizationScopeEvaluator`)
Evaluates whether `$user` holds `$permission` covering target scope `(institutionId, ?campusId, ?facultyId, ?departmentId)`:
1. **`super_admin`:** Allowed across all institutions unless institution-locked by deployment flag (`SINGLE_TENANT_MODE=true`).
2. **`university_admin`:** Allowed if user holds active role assignment with `scope_type = institution` and `scope_id = $targetInstitutionId`.
3. **`faculty_admin`:** Allowed if user holds active role assignment with `scope_type = faculty` and `scope_id = $targetFacultyId` (within same `institution_id`). Denied for sibling faculties.
4. **`department_head`:** Allowed if `scope_type = department` and `scope_id = $targetDepartmentId`. Denied for sibling departments even in the same faculty.
5. **`instructor` / `teaching_assistant`:** Allowed only for `course_offerings` / `course_sections` where an active `course_instructors` row links their `employee_id`.
6. **`student`:** Allowed only for own `student_id` records; unpublished `student_course_grades` are **always** denied regardless of ownership.

### 7.2 `AuditLogPolicy` & `SecurityIncidentPolicy`
- `viewAny(User $user)`: Requires permission `audit.view` (scoped to `$user->institution_id` unless `super_admin`).
- `view(User $user, AuditLog $log)`: `$user->hasPermission('audit.view') && $log->institution_id === $user->institution_id`.
- `export(User $user)`: Requires permission `audit.export` + `university_admin` or `super_admin`.
- `revokeTokens(User $actor, User $target)`: Requires `security.tokens.revoke` AND `$actor->institution_id === $target->institution_id` (unless `super_admin`) AND `$actor->id !== $target->id` (cannot self-revoke via admin endpoint; use `/auth/logout-all`).

---

## 8. Error Codes & Edge Cases

| HTTP | Error Code | Trigger / Edge Case |
|---|---|---|
| `401` | `AUTH_TOKEN_INVALID` | Malformed JWT, invalid signature, unknown `kid`, `alg=none`, or wrong `typ`. |
| `401` | `AUTH_TOKEN_EXPIRED` | `exp` claim in the past or refresh token expired. |
| `401` | `AUTH_TOKEN_REVOKED` | Access token `jti` found in `jwt_revoked_tokens` or `iat <= user_invalid_before`. |
| `401` | `AUTH_TOKEN_REUSED` | Previously rotated/revoked refresh token presented; entire `family_id` revoked + `SecurityIncident` created. |
| `403` | `FORBIDDEN_ORG_SCOPE` | User has valid role (e.g., `department_head`), but target resource belongs to a different department/faculty/campus/institution. |
| `403` | `MEDIA_QUARANTINED` | Download attempted on a `media_files` record with `scan_status = infected`. |
| `404` | `RESOURCE_NOT_FOUND` | Cross-institution IDOR probes return `404` (concealed via `ScopedToInstitution` global scope) so existence of foreign tenant records is never leaked. |
| `409` | `MEDIA_SCAN_PENDING` | Download requested before ClamAV/async malware scan completes. |
| `429` | `RATE_LIMIT_EXCEEDED` | Exceeded login (5/min per IP+email), refresh (20/min), or sensitive endpoint limits; includes `Retry-After` header. |

### Edge Cases Verified
- **Key Rotation (`kid`) Overlap:** During signing-key rotation, `config('jwt.keys')` keeps both `current` and `previous` public keys active for 15 minutes + 14 days (or separate refresh verification) so active sessions are not abruptly dropped.
- **Concurrent Refresh Calls from Mobile App:** If mobile client fires two parallel 401-refresh retries within 2 seconds, the second request triggers reuse detection unless serialized on-device via OkHttp `Authenticator` lock; document explicit OkHttp mutex requirement in `docs/FRONTEND_API_MAPPING.md` and return `401 AUTH_TOKEN_REUSED` authoritatively on server.
- **Role Expiration Mid-Session:** `user_role_assignments.ends_at` is checked live against DB/cached assignment TTL (60s) in Policies, not trusted solely from JWT `roles` claim.
