# Task 04 — Shared Infrastructure Tables & Core Services

> **Phase:** 0 — Project Foundation & Scaffolding  
> **Dependencies:** Task 01 (Environment & Config), Task 02 (Modular Boundaries), Task 03 (Traits, Envelopes & Middleware)  
> **Modules Involved:** `App\Modules\Reporting`, `App\Modules\Files`, `App\Shared`  
> **Tables Owned:** `idempotency_keys`, `outbox_events`, `audit_logs`, `platform_settings`, `media_files`  
> **Endpoint:** `GET /api/v1/platform/settings`  
> **Estimated Effort:** 1.5 days

---

## 1. Objective

Implement the five cross-cutting infrastructure database tables and their corresponding domain models, services, middleware, Form Requests, API Resources, and Policies. Every domain module built in Phases 1–6 relies on these primitives for retry-safe mutations (`idempotency_keys`), reliable asynchronous event publication (`outbox_events`), immutable compliance auditing (`audit_logs`), institution-scoped runtime configuration (`platform_settings`), and private object storage governance (`media_files`).

> **Migration Ordering Note:** `audit_logs`, `platform_settings`, `idempotency_keys`, and `media_files` reference `institutions.id` and/or `users.id`. In the master migration timeline, Phase 0 defines the exact table schemas and interfaces, while foreign key constraints pointing to `institutions` and `users` are attached either right after Phase 1's `0001_create_institutions_table` / `create_users_table` migrations or via a Phase 1 FK-link migration (`add_foreign_keys_to_shared_infrastructure_tables`) so `php artisan migrate:fresh` never fails on ordering.

---

## 2. Database Migrations

### 2.1 `idempotency_keys`
Stores atomic request deduplication records keyed by `(user_id, key)` (or `(anonymous_scope, key)` for pre-auth routes when enabled).

| Column | Type | Nullable | Default | Constraints & Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary key |
| `institution_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Nullable for global/pre-auth scope; indexed |
| `user_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Actor ID (`0` sentinel or nullable + generated scope key; see unique note) |
| `actor_scope` | `VARCHAR(64)` | No | — | Deterministic key e.g. `user:{id}` or `ip:{hash}` so `UNIQUE` never treats `NULL` as distinct |
| `idempotency_key` | `VARCHAR(128)` | No | — | Client `Idempotency-Key` header value (ULID/UUID) |
| `http_method` | `VARCHAR(10)` | No | — | e.g., `POST`, `PUT` |
| `request_path` | `VARCHAR(255)` | No | — | Normalized URI path |
| `request_fingerprint` | `CHAR(64)` | No | — | SHA-256 hash of canonicalized method + path + sorted JSON payload |
| `status` | `VARCHAR(24)` | No | `'processing'` | Enum: `processing`, `completed`, `failed` |
| `response_status` | `SMALLINT UNSIGNED` | Yes | `NULL` | Cached HTTP status code (`200`, `201`, `202`, `409`, `422`) |
| `response_body_json` | `JSON` | Yes | `NULL` | Cached JSON response payload |
| `locked_until` | `DATETIME` | No | — | Short lock expiry (e.g., `+60s`) to prevent hung `processing` locks |
| `expires_at` | `DATETIME` | No | — | Retention TTL (default `+24h`), UTC |
| `created_at` | `DATETIME` | No | — | UTC |
| `updated_at` | `DATETIME` | No | — | UTC |

**Indexes & Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_idempotency_actor_key (actor_scope, idempotency_key)`
- `INDEX idx_idempotency_expires (expires_at)` (used by scheduled purge job)
- `INDEX idx_idempotency_user_created (user_id, created_at)`

---

### 2.2 `outbox_events`
Transactional outbox guaranteeing zero lost asynchronous side effects after database transaction commits.

| Column | Type | Nullable | Default | Constraints & Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary key |
| `event_id` | `CHAR(26)` | No | — | ULID (`UNIQUE`), guarantees consumer idempotency |
| `institution_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Tenant context passed to queued consumers |
| `event_type` | `VARCHAR(120)` | No | — | Canonical name e.g. `enrollment.confirmed`, `grades.published` |
| `aggregate_type` | `VARCHAR(80)` | No | — | e.g. `enrollment`, `course_offering`, `announcement` |
| `aggregate_id` | `CHAR(26)` | No | — | Aggregate `public_id` (ULID) |
| `payload_json` | `JSON` | No | — | Self-contained event payload + `request_id` correlation |
| `occurred_at` | `DATETIME` | No | — | UTC timestamp inside originating transaction |
| `available_at` | `DATETIME` | No | — | Scheduled availability / retry backoff timestamp |
| `published_at` | `DATETIME` | Yes | `NULL` | Set when successfully dispatched to queue/bus |
| `attempts` | `SMALLINT UNSIGNED` | No | `0` | Delivery attempt counter |
| `last_error` | `TEXT` | Yes | `NULL` | Truncated sanitized error message on failure |
| `failed_at` | `DATETIME` | Yes | `NULL` | Set when `attempts >= max_attempts` (dead letter) |
| `created_at` | `DATETIME` | No | — | UTC |

**Indexes & Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_outbox_event_id (event_id)`
- `INDEX idx_outbox_pending (published_at, failed_at, available_at, id)` (optimized for `SKIP LOCKED` relay polling)
- `INDEX idx_outbox_aggregate (aggregate_type, aggregate_id)`
- `INDEX idx_outbox_institution_type (institution_id, event_type, occurred_at)`

---

### 2.3 `audit_logs`
Immutable, append-only compliance and security audit trail. **Never soft-deleted, never updated.**

| Column | Type | Nullable | Default | Constraints & Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary key |
| `public_id` | `CHAR(26)` | No | — | ULID (`UNIQUE`) |
| `institution_id` | `BIGINT UNSIGNED` | No | — | Tenant scope (`ON DELETE RESTRICT`) |
| `actor_id` | `BIGINT UNSIGNED` | Yes | `NULL` | `users.id` (`NULL` for CLI/system/anonymous triggers) |
| `actor_role` | `VARCHAR(64)` | Yes | `NULL` | Active role context at time of action |
| `action` | `VARCHAR(120)` | No | — | Dot-notation e.g. `enrollment.overridden`, `grade.amended` |
| `subject_type` | `VARCHAR(80)` | No | — | Canonical domain type e.g. `enrollment`, `user`, `service_request` |
| `subject_id` | `CHAR(26)` | No | — | Target entity `public_id` (ULID) or numeric ID string |
| `before_json` | `JSON` | Yes | `NULL` | Redacted pre-change state snapshot |
| `after_json` | `JSON` | Yes | `NULL` | Redacted post-change state snapshot |
| `reason` | `VARCHAR(500)` | Yes | `NULL` | Mandatory for overrides, amendments, rejections, lock overrides |
| `request_id` | `CHAR(26)` | Yes | `NULL` | `X-Request-Id` correlation ID |
| `ip_address` | `VARCHAR(45)` | Yes | `NULL` | IPv4/IPv6 |
| `user_agent` | `VARCHAR(512)` | Yes | `NULL` | Truncated User-Agent |
| `created_at` | `DATETIME` | No | — | UTC (`UPDATED_AT = null`) |

**Indexes & Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_audit_public_id (public_id)`
- `INDEX idx_audit_inst_created (institution_id, created_at, id)`
- `INDEX idx_audit_inst_action (institution_id, action, created_at)`
- `INDEX idx_audit_subject (institution_id, subject_type, subject_id, created_at)`
- `INDEX idx_audit_actor (institution_id, actor_id, created_at)`
- `INDEX idx_audit_request_id (request_id)`

---

### 2.4 `platform_settings`
Institution-scoped allowlisted configuration registry (`timezone`, `max_credits_per_term`, `attendance_lock_hours`, `self_registration_enabled`, etc.).

| Column | Type | Nullable | Default | Constraints & Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary key |
| `public_id` | `CHAR(26)` | No | — | ULID (`UNIQUE`) |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `setting_key` | `VARCHAR(120)` | No | — | Allowlisted key from `PlatformSettingKey` enum |
| `setting_value_json` | `JSON` | No | — | Typed value wrapper `{"value": ...}` |
| `is_public_to_authenticated` | `BOOLEAN` | No | `false` | Whether non-admin authenticated mobile clients can read this key |
| `updated_by` | `BIGINT UNSIGNED` | Yes | `NULL` | `users.id` (`ON DELETE SET NULL`) |
| `created_at` | `DATETIME` | No | — | UTC |
| `updated_at` | `DATETIME` | No | — | UTC |

**Indexes & Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_platform_settings_public_id (public_id)`
- `UNIQUE uq_platform_settings_inst_key (institution_id, setting_key)`
- `INDEX idx_platform_settings_public_read (institution_id, is_public_to_authenticated)`

---

### 2.5 `media_files`
Governs all uploaded documents, avatars, course materials, assignment submissions, excuse proofs, and chat attachments. **Files are never stored as MySQL BLOBs.**

| Column | Type | Nullable | Default | Constraints & Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary key |
| `public_id` | `CHAR(26)` | No | — | ULID (`UNIQUE`) |
| `institution_id` | `BIGINT UNSIGNED` | No | — | Tenant scope (`ON DELETE RESTRICT`) |
| `owner_id` | `BIGINT UNSIGNED` | No | — | Uploader `users.id` (`ON DELETE RESTRICT`) |
| `disk` | `VARCHAR(32)` | No | `'private'` | `private` (dev) or `s3_private` (prod) |
| `object_key` | `VARCHAR(512)` | No | — | Internal UUID/ULID storage path; **never exposed in API JSON** |
| `original_name` | `VARCHAR(255)` | No | — | Sanitized filename for `Content-Disposition` |
| `mime_type` | `VARCHAR(128)` | No | — | Server-verified MIME type via `finfo` content sniffing |
| `size_bytes` | `BIGINT UNSIGNED` | No | — | Exact byte length (`CHECK (size_bytes > 0)`) |
| `checksum` | `CHAR(64)` | No | — | SHA-256 hex digest |
| `visibility` | `VARCHAR(24)` | No | `'private'` | Enum: `private`, `institution_authenticated` |
| `context_type` | `VARCHAR(64)` | No | — | e.g. `avatar`, `course_material`, `submission`, `excuse`, `service_request`, `chat` |
| `scan_status` | `VARCHAR(24)` | No | `'pending'` | Enum: `pending`, `clean`, `infected`, `scan_failed` |
| `scanned_at` | `DATETIME` | Yes | `NULL` | UTC |
| `created_at` | `DATETIME` | No | — | UTC |
| `updated_at` | `DATETIME` | No | — | UTC |
| `deleted_at` | `DATETIME` | Yes | `NULL` | Soft delete only when orphaned/unreferenced; never hard-delete referenced evidence |

**Indexes & Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_media_public_id (public_id)`
- `UNIQUE uq_media_disk_key (disk, object_key(255))`
- `INDEX idx_media_inst_owner (institution_id, owner_id, created_at)`
- `INDEX idx_media_scan_queue (scan_status, created_at)`
- `INDEX idx_media_checksum (institution_id, checksum)`

---

## 3. Enums & Eloquent Models

### 3.1 Backed PHP 8.3 Enums
- `App\Shared\Enums\IdempotencyStatus`: `Processing = 'processing'`, `Completed = 'completed'`, `Failed = 'failed'`
- `App\Modules\Files\Domain\Enums\MediaVisibility`: `Private = 'private'`, `InstitutionAuthenticated = 'institution_authenticated'`
- `App\Modules\Files\Domain\Enums\MediaScanStatus`: `Pending = 'pending'`, `Clean = 'clean'`, `Infected = 'infected'`, `ScanFailed = 'scan_failed'`
- `App\Modules\Reporting\Domain\Enums\PlatformSettingKey`: allowlist enum containing valid setting keys (`institution.timezone`, `academic.max_credits_per_term`, `attendance.lock_hours`, `auth.self_registration_enabled`, `grades.approval_required`, `chat.message_edit_window_minutes`).

### 3.2 Models & Required Scopes
1. **`IdempotencyKey` (`App\Shared\Models\IdempotencyKey`)**:
   - `$fillable`: `['institution_id', 'user_id', 'actor_scope', 'idempotency_key', 'http_method', 'request_path', 'request_fingerprint', 'status', 'response_status', 'response_body_json', 'locked_until', 'expires_at']`
   - `$casts`: `'status' => IdempotencyStatus::class`, `'response_body_json' => 'array'`, `'locked_until' => 'immutable_datetime'`, `'expires_at' => 'immutable_datetime'`
   - `scopeExpired(Builder $q): Builder`
2. **`OutboxEvent` (`App\Shared\Models\OutboxEvent`)**:
   - `$fillable`: `['event_id', 'institution_id', 'event_type', 'aggregate_type', 'aggregate_id', 'payload_json', 'occurred_at', 'available_at', 'published_at', 'attempts', 'last_error', 'failed_at']`
   - `$casts`: `'payload_json' => 'array'`, `'occurred_at' => 'immutable_datetime'`, `'available_at' => 'immutable_datetime'`, `'published_at' => 'immutable_datetime'`, `'failed_at' => 'immutable_datetime'`
   - `scopePending(Builder $q): Builder` → `whereNull('published_at')->whereNull('failed_at')->where('available_at', '<=', now('UTC'))`
   - `scopeDeadLettered(Builder $q): Builder` → `whereNotNull('failed_at')`
3. **`AuditLog` (`App\Modules\Reporting\Domain\Models\AuditLog`)**:
   - Traits: `HasPublicId`, `ScopedToInstitution`
   - `const UPDATED_AT = null;`
   - Immutability guard in `booted()`: throws `DomainException('AUDIT_LOG_IMMUTABLE')` on `updating` or `deleting`.
   - Scopes: `scopeForInstitution()`, `scopeForSubject()`, `scopeWithAction()`.
4. **`PlatformSetting` (`App\Modules\Reporting\Domain\Models\PlatformSetting`)**:
   - Traits: `HasPublicId`, `ScopedToInstitution`
   - `$casts`: `'setting_key' => PlatformSettingKey::class`, `'setting_value_json' => 'array'`, `'is_public_to_authenticated' => 'boolean'`
   - Scopes: `scopeForInstitution()`, `scopePublicToAuthenticated()`.
5. **`MediaFile` (`App\Modules\Files\Domain\Models\MediaFile`)**:
   - Traits: `HasPublicId`, `ScopedToInstitution`, `SoftDeletes`
   - `$hidden`: `['id', 'object_key', 'disk']`
   - `$casts`: `'visibility' => MediaVisibility::class`, `'scan_status' => MediaScanStatus::class`, `'size_bytes' => 'integer'`, `'scanned_at' => 'immutable_datetime'`
   - Scopes: `scopeActive()` (clean & non-deleted), `scopeForInstitution()`, `scopeClean()`.

---

## 4. Application Services (Step-by-Step Logic)

### 4.1 `IdempotencyService` & `IdempotencyMiddleware`
1. Extract `Idempotency-Key` header. If endpoint marks `idempotent:required` and key is missing, return `400 IDEMPOTENCY_KEY_MISSING`.
2. Validate key format (`/^[A-Za-z0-9\-_]{8,128}$/`). Invalid format returns `400 INVALID_IDEMPOTENCY_KEY`.
3. Compute `actorScope = $user ? "user:{$user->id}" : "ip:" . hash('sha256', $request->ip())`.
4. Compute canonical SHA-256 `requestFingerprint` over `METHOD + PATH + recursivelySortedBody`.
5. Run inside short `DB::transaction()`:
   - Attempt atomic `INSERT` (or `lockForUpdate()` lookup on `(actor_scope, idempotency_key)`).
   - **If no existing row (or expired):** insert `status = 'processing'`, `locked_until = now()->addSeconds(60)`, `expires_at = now()->addHours(24)` and proceed to controller.
   - **If existing row found:**
     - If `$existing->request_fingerprint !== $requestFingerprint`: abort `409 IDEMPOTENCY_CONFLICT` (same key reused with different payload!).
     - If `$existing->status === 'processing'` and `$existing->locked_until->isFuture()`: abort `409 REQUEST_IN_PROGRESS` (`Retry-After: 2`).
     - If `$existing->status === 'completed'`: replay stored HTTP `$existing->response_status` and `$existing->response_body_json` immediately with header `X-Idempotency-Replay: true`.
6. After controller execution:
   - If response status is `2xx` or deterministic `4xx` domain error (`409`/`422`), update row to `status = 'completed'`, store `response_status` and `response_body_json`.
   - If unhandled `500` server error occurs, mark `status = 'failed'` or delete lock row so client can safely retry.

### 4.2 `OutboxService` & `PublishOutboxEventsJob`
1. **`record(DomainEventInterface $event): OutboxEvent`** (called **inside** business `DB::transaction()`):
   - Creates `OutboxEvent` with ULID `event_id`, `event_type`, `aggregate_type`, `aggregate_id`, `payload_json`, `occurred_at = now('UTC')`, `available_at = now('UTC')`.
   - Registers `DB::afterCommit(fn () => PublishOutboxEventsJob::dispatch())` so relay fires immediately after commit without blocking the transaction.
2. **`PublishOutboxEventsJob` (Scheduled fallback every minute + immediate `afterCommit` trigger):**
   - Queries pending events (`scopePending()`) in batches of `100` using `SELECT ... FOR UPDATE SKIP LOCKED` inside a transaction.
   - Dispatches each event onto its target Laravel event/queue listener with `event_id` for downstream deduplication.
   - Marks `published_at = now('UTC')` on success.
   - On exception: increments `attempts`; if `attempts < max_attempts`, sets exponential `available_at`; else sets `failed_at = now('UTC')` and logs alert.

### 4.3 `AuditLogService` (`implements AuditLoggerInterface`)
1. **`log(string $action, string $subjectType, string $subjectId, ?array $before = null, ?array $after = null, ?string $reason = null): AuditLog`**:
   - Passes `$before` and `$after` through `AuditRedactor::redact()` stripping `password`, `token`, `secret`, `authorization`, `cvv`, `otp`, `private_key`, etc.
   - Reads `InstitutionContext` (`institution_id`, `actor_id`, `actor_role`) and request (`request_id`, `ip_address`, `user_agent`).
   - Inserts immutable `AuditLog` record.

### 4.4 `PlatformSettingService`
1. **`listVisibleSettings(User $actor): Collection`**:
   - Cached in shared MySQL cache (`CACHE_STORE=database`) under versioned key `inst:{$institutionId}:platform_settings` (TTL 3600s).
   - If actor holds `platform.settings.view_all` (`university_admin`/`super_admin`), returns all settings; otherwise returns only settings where `is_public_to_authenticated = true` (merged with safe system defaults).
2. **`updateSetting(User $actor, PlatformSettingKey $key, mixed $value): PlatformSetting`**:
   - Validates value against per-key schema validator, executes inside `DB::transaction()`, records `AuditLog` (`platform_setting.updated`), and invalidates the `database` cache key via `DB::afterCommit()`.

---

## 5. Form Request Validation Rules

### `ListPlatformSettingsRequest` (`App\Modules\Reporting\Http\Requests\ListPlatformSettingsRequest`)
- `authorize(): bool` → `$this->user() !== null` (filtered by permission in service/resource).
- `rules(): array`:
  - `keys` => `['sometimes', 'array', 'max:30']`
  - `keys.*` => `['string', Rule::enum(PlatformSettingKey::class)]`

---

## 6. API Resource Response Shapes

### `GET /api/v1/platform/settings` (`PlatformSettingResource`)
```json
{
  "data": [
    {
      "id": "01J9Z1SET00000000000000001",
      "key": "institution.timezone",
      "value": "Africa/Cairo",
      "is_public": true,
      "updated_at": "2026-11-27T01:45:00Z"
    }
  ],
  "meta": {
    "request_id": "01J9Z1REQ00000000000000001",
    "timestamp": "2026-11-27T01:45:00Z"
  }
}
```

---

## 7. Policy Authorization Rules (`PlatformSettingPolicy`)
- `viewAny(User $actor): bool` → authenticated user in active institution (`$actor->institution_id !== null`).
- `viewAdmin(User $actor): bool` → `$actor->hasPermission('platform.settings.view')`.
- `update(User $actor, PlatformSetting $setting): bool` → `$actor->hasPermission('platform.settings.manage') && $actor->institution_id === $setting->institution_id`.

---

## 8. Error Codes & Edge Cases

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `400` | `IDEMPOTENCY_KEY_MISSING` | Mutation endpoint requiring idempotency called without `Idempotency-Key` |
| `400` | `INVALID_IDEMPOTENCY_KEY` | Header fails length/charset validation |
| `409` | `IDEMPOTENCY_CONFLICT` | Same `Idempotency-Key` reused with a different payload/path |
| `409` | `REQUEST_IN_PROGRESS` | Identical request is still executing concurrently |
| `422` | `AUDIT_LOG_IMMUTABLE` | Attempt to mutate or delete an `audit_logs` record |

### Edge Cases
1. **Concurrent identical requests arriving 5ms apart:** Atomic `UNIQUE (actor_scope, idempotency_key)` constraint forces the second request to receive `409 REQUEST_IN_PROGRESS` instead of executing duplicate business writes.
2. **Database transaction rollback after `OutboxService::record()`:** Because `OutboxEvent` is inserted inside the same MySQL transaction and `PublishOutboxEventsJob` is scheduled via `DB::afterCommit()`, rolled-back transactions emit zero phantom events.
3. **Never exposing private media `object_key`:** `MediaFileResource` exposes only `id` (`public_id`), `original_name`, `mime_type`, `size_bytes`, `scan_status`, and a short-lived signed `download_url` when requested by an authorized user.
