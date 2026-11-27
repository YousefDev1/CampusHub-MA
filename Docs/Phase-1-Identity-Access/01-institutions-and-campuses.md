# Task 01 — Institutions, Campuses & Shared Tenant Scoping

**Module:** `App\Modules\Identity` (shared foundational boundary with `App\Modules\Organization`)  
**Tables:** `institutions`, `campuses`  
**Dependencies:** Phase 0 shared traits (`HasPublicId`, `ScopedToInstitution`), `TenantContext`, `AuditLogger`

---

## 1. Purpose

Establish the top-level tenant boundary (`institutions`) and physical/logical campus subdivision (`campuses`) so every subsequent record (`users`, `students`, `employees`, `roles`, academic structure) is strictly tenant-scoped from day one without hard-coding single-university assumptions.

---

## 2. Database Migrations

### 2.1 Migration: `2026_01_01_100001_create_institutions_table.php`

**Engine / Charset:** `InnoDB` / `utf8mb4` / `utf8mb4_unicode_ci`

| Column | Type | Nullable | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | No | Auto-increment | Primary Key |
| `public_id` | `CHAR(26)` | No | — | `UNIQUE` (`uk_institutions_public_id`); ULID |
| `name` | `VARCHAR(180)` | No | — | Official institution display name |
| `code` | `VARCHAR(32)` | No | — | `UNIQUE` (`uk_institutions_code`); uppercase slug/code e.g. `CAIRO_TECH` |
| `domain` | `VARCHAR(180)` | Yes | `NULL` | `UNIQUE` (`uk_institutions_domain`); primary email/tenant domain e.g. `university.edu` |
| `status` | `VARCHAR(32)` | No | `'active'` | Enum: `active`, `suspended`, `archived` |
| `timezone` | `VARCHAR(64)` | No | `'UTC'` | Valid IANA timezone identifier (e.g., `Africa/Cairo`) |
| `default_locale` | `VARCHAR(16)` | No | `'en'` | BCP-47 / ISO locale tag (`en`, `ar`) |
| `settings_json` | `JSON` | Yes | `NULL` | Institution-level policy defaults (auth, registration, password policy, grading defaults) |
| `created_at` | `TIMESTAMP` | Yes | `NULL` | UTC |
| `updated_at` | `TIMESTAMP` | Yes | `NULL` | UTC |

**Indexes:**
- `PRIMARY KEY (id)`
- `UNIQUE uk_institutions_public_id (public_id)`
- `UNIQUE uk_institutions_code (code)`
- `UNIQUE uk_institutions_domain (domain)`
- `INDEX idx_institutions_status (status)`

**`settings_json` Baseline Schema:**
```json
{
  "auth": {
    "self_registration_enabled": false,
    "require_email_verification": true,
    "allow_multi_device_sessions": true,
    "max_active_sessions_per_user": 10,
    "max_failed_login_attempts": 5,
    "lockout_minutes": 15,
    "password_min_length": 10,
    "access_token_ttl_seconds": 900,
    "refresh_token_ttl_days": 30
  },
  "student": {
    "student_number_pattern": "^[0-9]{4}-[0-9]{6}$"
  }
}
```

**Down Migration:** `Schema::dropIfExists('institutions');` (executed only after dependent tables drop).

---

### 2.2 Migration: `2026_01_01_100002_create_campuses_table.php`

**Engine / Charset:** `InnoDB` / `utf8mb4` / `utf8mb4_unicode_ci`

| Column | Type | Nullable | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | No | Auto-increment | Primary Key |
| `public_id` | `CHAR(26)` | No | — | `UNIQUE` (`uk_campuses_public_id`); ULID |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions(id)` `ON DELETE RESTRICT` |
| `name` | `VARCHAR(180)` | No | — | Campus display name |
| `code` | `VARCHAR(32)` | No | — | Uppercase campus code e.g. `MAIN`, `WEST` |
| `address_line_1` | `VARCHAR(255)` | Yes | `NULL` | Street address |
| `address_line_2` | `VARCHAR(255)` | Yes | `NULL` | Building / suite |
| `city` | `VARCHAR(100)` | Yes | `NULL` | City |
| `state_province` | `VARCHAR(100)` | Yes | `NULL` | Governorate / state |
| `postal_code` | `VARCHAR(32)` | Yes | `NULL` | Postal code |
| `country_code` | `CHAR(2)` | Yes | `NULL` | ISO 3166-1 alpha-2 |
| `timezone` | `VARCHAR(64)` | No | `'UTC'` | IANA timezone; defaults to institution timezone if omitted on creation |
| `status` | `VARCHAR(32)` | No | `'active'` | Enum: `active`, `inactive`, `archived` |
| `created_at` | `TIMESTAMP` | Yes | `NULL` | UTC |
| `updated_at` | `TIMESTAMP` | Yes | `NULL` | UTC |

**Indexes & Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uk_campuses_public_id (public_id)`
- `UNIQUE uk_campuses_institution_code (institution_id, code)`
- `INDEX idx_campuses_institution_status (institution_id, status)`
- `CONSTRAINT fk_campuses_institution FOREIGN KEY (institution_id) REFERENCES institutions(id) ON DELETE RESTRICT ON UPDATE CASCADE`

**Down Migration:** `Schema::dropIfExists('campuses');`

---

## 3. Shared Traits & Scoping Infrastructure Verification

Phase 1 models rely on and enforce the following Phase 0 shared primitives:

### 3.1 `HasPublicId` (`App\Shared\Traits\HasPublicId`)
- Hooks `static::creating(...)`: assigns `(string) Str::ulid()` to `$model->public_id` if empty.
- Overrides `getRouteKeyName(): string` → returns `'public_id'`.
- Provides `scopeByPublicId(Builder $query, string $publicId): Builder`.
- `public_id` is **not** mass-assignable (never included in `$fillable`).

### 3.2 `ScopedToInstitution` (`App\Shared\Traits\ScopedToInstitution`)
- Hooks `static::addGlobalScope(new InstitutionScope())`.
- `InstitutionScope::apply(Builder $builder, Model $model)`:
  - Resolves `TenantContext` from Laravel's service container.
  - If `TenantContext::hasInstitutionId()` is `true` and `!TenantContext::isBypassed()`, applies `$builder->where($model->qualifyColumn('institution_id'), $tenantContext->institutionId())`.
  - If running in Artisan console / queue worker with no tenant bound, **never silently leaks data**: jobs/commands must explicitly bind `TenantContext` or explicitly call `withoutGlobalScope(InstitutionScope::class)` when performing system-wide operations.
- Hooks `static::creating(...)`: auto-populates `$model->institution_id` from `TenantContext` if not already set.
- Provides `scopeForInstitution(Builder $query, int $institutionId): Builder` (clears global `InstitutionScope` and applies explicit `WHERE institution_id = ?` so `super_admin` or cross-tenant services can target a specific institution cleanly).

### 3.3 `TenantContext` (`App\Modules\Identity\Infrastructure\Persistence\TenantContext`)
- Scoped singleton per HTTP request / queued job.
- Properties: `?int $institutionId`, `?string $institutionPublicId`, `bool $bypassed = false`.
- Populated by `AuthenticateJwt` (from authenticated user's verified `institution_id`) or `ResolveTenantContext` (for public routes such as `/auth/login`, `/auth/register`, `/auth/forgot-password` using `X-Institution-Code` / `institution_code` input or default active institution when single-tenant mode is configured).

---

## 4. Enums & Models

### 4.1 Enums

**`App\Modules\Identity\Domain\Enums\InstitutionStatus` (string-backed)**
- `Active = 'active'`
- `Suspended = 'suspended'`
- `Archived = 'archived'`

**`App\Modules\Identity\Domain\Enums\CampusStatus` (string-backed)**
- `Active = 'active'`
- `Inactive = 'inactive'`
- `Archived = 'archived'`

### 4.2 Model: `Institution` (`App\Modules\Identity\Domain\Models\Institution`)
- **Traits:** `HasFactory`, `HasPublicId` (not `ScopedToInstitution` since `Institution` *is* the tenant root).
- **Table:** `'institutions'`
- **`$fillable`:** `['name', 'code', 'domain', 'status', 'timezone', 'default_locale', 'settings_json']`
- **`$hidden`:** `['id']` (internal PK omitted when serialized; API Resources control output explicitly)
- **`$casts`:**
  - `status` => `InstitutionStatus::class`
  - `settings_json` => `'array'`
  - `created_at` => `'immutable_datetime'`
  - `updated_at` => `'immutable_datetime'`
- **Relationships:**
  - `campuses(): HasMany` → `Campus::class`
  - `users(): HasMany` → `User::class`
  - `roles(): HasMany` → `Role::class`
  - `students(): HasMany` → `Student::class`
  - `employees(): HasMany` → `Employee::class`
- **Scopes:**
  - `scopeActive(Builder $query): Builder` → `where('status', InstitutionStatus::Active)`
- **Helper Methods:**
  - `getSetting(string $dotKey, mixed $default = null): mixed` via `Arr::get($this->settings_json ?? [], $dotKey, $default)`
  - `isSelfRegistrationEnabled(): bool` → `(bool) $this->getSetting('auth.self_registration_enabled', false)`

### 4.3 Model: `Campus` (`App\Modules\Identity\Domain\Models\Campus`)
- **Traits:** `HasFactory`, `HasPublicId`, `ScopedToInstitution`
- **Table:** `'campuses'`
- **`$fillable`:** `['institution_id', 'name', 'code', 'address_line_1', 'address_line_2', 'city', 'state_province', 'postal_code', 'country_code', 'timezone', 'status']`
- **`$casts`:**
  - `status` => `CampusStatus::class`
  - `created_at` => `'immutable_datetime'`
  - `updated_at` => `'immutable_datetime'`
- **Relationships:**
  - `institution(): BelongsTo` → `Institution::class`
  - `students(): HasMany` → `Student::class`
  - `employees(): HasMany` → `Employee::class`
- **Scopes:**
  - `scopeActive(Builder $query): Builder` → `where('status', CampusStatus::Active)`
  - `scopeForInstitution(Builder $query, int $institutionId): Builder` (via `ScopedToInstitution`)

---

## 5. Application Services

### 5.1 `InstitutionService`
- **`findActiveByCodeOrDefault(?string $code): Institution`**
  1. If `$code` is provided: normalize uppercase & trim; query `Institution::active()->where('code', $code)->first()`. Throw `DomainNotFoundException('INSTITUTION_NOT_FOUND')` if missing or not `active`.
  2. If `$code` is null: check `config('campus_hub.multi_institution_enabled')`. If `false`, load the single active institution (cached in shared database cache `institution:default` for 10 min; throw `INSTITUTION_NOT_FOUND` if zero or >1 exist). If `true`, throw `VALIDATION_ERROR` requiring `institution_code`.
- **`updateSettings(Institution $institution, array $settings, User $actor): Institution`**
  1. Validate allowed setting keys (no arbitrary unvalidated keys).
  2. Merge safely inside `DB::transaction`, write `AuditLogger` diff (`before_json`, `after_json`), invalidate database cache `institution:{id}:settings`.

### 5.2 `CampusService`
- **`listForInstitution(int $institutionId, array $filters, int $perPage = 20): LengthAwarePaginator`**
  1. Allowlisted filters: `status`, `search` (`name` or `code` prefix/like).
  2. Allowlisted sort: `name`, `code`, `created_at`.
  3. Paginated result (`per_page` capped at `100`).
- **`create(Institution $institution, array $data, User $actor): Campus`**
  1. Normalize `code` uppercase.
  2. Default `timezone` to `$institution->timezone` if omitted.
  3. Wrap in `DB::transaction`: check `(institution_id, code)` uniqueness, create `Campus`, write `AuditLogger` entry (`campus.created`).
- **`update(Campus $campus, array $data, User $actor): Campus`**
  1. Capture `$before`, apply validated updates inside `DB::transaction`, write `AuditLogger` entry (`campus.updated`).

---

## 6. Supporting Foundation Contracts (Form Requests, Resources, Policies)

*(Note: Public/admin `/campuses` HTTP routes are formally enumerated in Phase 2's 12 organizational endpoints per Master Spec §11.5. Phase 1 implements the underlying Requests, Resources, and Policies so Phase 2 routes wire directly to them, plus optional `GET /api/v1/institutions/current` or internal lookups if needed.)*

### 6.1 Form Requests
- **`StoreCampusRequest`:**
  - `name`: `['required', 'string', 'min:2', 'max:180']`
  - `code`: `['required', 'string', 'alpha_dash', 'max:32']` (unique scoped to `institution_id`)
  - `timezone`: `['sometimes', 'string', 'timezone:all']`
  - `country_code`: `['nullable', 'string', 'size:2', 'alpha']`
  - `status`: `['sometimes', Rule::enum(CampusStatus::class)]`
- **`UpdateCampusRequest`:** Same fields with `sometimes` rules and unique ignoring current `$campus->id`.

### 6.2 API Resources
- **`InstitutionResource`:**
  ```json
  {
    "id": "01J...",
    "name": "Cairo Tech University",
    "code": "CAIRO_TECH",
    "domain": "cairotech.edu",
    "status": "active",
    "timezone": "Africa/Cairo",
    "default_locale": "en",
    "created_at": "2026-01-01T00:00:00Z",
    "updated_at": "2026-01-01T00:00:00Z"
  }
  ```
  *(Note: Full `settings_json` is excluded from public/student responses; only safe auth capabilities such as `self_registration_enabled` are exposed when needed.)*
- **`CampusResource`:**
  ```json
  {
    "id": "01J...",
    "institution_id": "01J...",
    "name": "Main Campus",
    "code": "MAIN",
    "address": {
      "line_1": "1 University St",
      "line_2": null,
      "city": "Cairo",
      "state_province": "Cairo",
      "postal_code": "11511",
      "country_code": "EG"
    },
    "timezone": "Africa/Cairo",
    "status": "active",
    "created_at": "2026-01-01T00:00:00Z",
    "updated_at": "2026-01-01T00:00:00Z"
  }
  ```

### 6.3 Policies
- **`InstitutionPolicy`:**
  - `view(User $actor, Institution $institution)`: allowed if `super_admin` OR `$actor->institution_id === $institution->id`.
  - `update(User $actor, Institution $institution)`: allowed if `super_admin` OR (`university_admin` with `institution` scope matching `$institution->id` and permission `organization.institution.manage`).
- **`CampusPolicy`:**
  - `viewAny(User $actor)`: any authenticated user within their own `institution_id`.
  - `view(User $actor, Campus $campus)`: `$actor->institution_id === $campus->institution_id` (or `super_admin`).
  - `create(User $actor)`: `organization.campuses.manage` at `institution` or `global` scope.
  - `update(User $actor, Campus $campus)`: `organization.campuses.manage` scoped to `$campus->institution_id` (or that specific `$campus->id`).

---

## 7. Seeders & Factories

- **`InstitutionFactory` & `CampusFactory`:** Deterministic factories generating valid ULIDs, unique uppercase codes, valid IANA timezones, and default `settings_json`.
- **`DefaultInstitutionSeeder`:** Idempotently (`firstOrCreate` by `code`) seeds the default university institution and primary `MAIN` campus for local development and testing. Never hard-codes numeric `id = 1` in application logic.

---

## 8. Error Codes & Edge Cases

| Error Code | HTTP | Trigger Condition |
|---|---:|---|
| `INSTITUTION_NOT_FOUND` | `404` | Provided `institution_code` does not exist or is `suspended`/`archived` |
| `INSTITUTION_CODE_REQUIRED` | `422` | `multi_institution_enabled = true` and client omitted `institution_code` on public auth endpoint |
| `CAMPUS_CODE_EXISTS` | `409` | Duplicate `(institution_id, code)` on campus creation/update |
| `INVALID_TIMEZONE` | `422` | Non-IANA timezone string submitted |
| `CROSS_TENANT_FORBIDDEN` | `403` | Actor attempts to access/mutate another institution's campus |

**Edge Cases:**
1. **Suspended Institution:** If an `Institution` transitions to `suspended`, all non-`super_admin` logins and JWT requests for that institution must be rejected (`403 INSTITUTION_SUSPENDED`).
2. **Campus Deletion Attempt:** Attempting to delete a campus referenced by `students` or `employees` fails gracefully at DB FK (`ON DELETE RESTRICT`) and via service pre-check returning `409 RESOURCE_IN_USE` — campuses should be marked `inactive` or `archived` instead.
