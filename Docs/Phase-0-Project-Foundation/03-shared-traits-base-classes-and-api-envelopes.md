# Task 03 — Shared Traits, Base Classes, Middleware & API Envelopes

> **Phase:** 0 — Project Foundation & Scaffolding  
> **Dependencies:** Task 02 (Modular Monolith Structure)  
> **Estimated Effort:** 1.0 day

---

## 1. Objective

Implement all reusable Eloquent traits, base classes (`BaseApiController`, `BaseFormRequest`, `BaseResource`, `BasePolicy`), standard JSON response/error envelopes, `StateMachine` contract, `DECIMAL`-safe value objects, request lifecycle middleware, and the centralized API exception handler.

---

## 2. Database Migration Details

Task 03 establishes the migration conventions enforced across Phases 1–6 (no standalone tables created here; consumed by Task 04 and all modules):
- Any model using `HasPublicId` MUST have a column `$table->char('public_id', 26)->unique()` (ULID, Crockford Base32, 26 chars, lexicographically sortable).
- Any model using `ScopedToInstitution` MUST have `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` indexed as the leading column in composite indexes.
- Any model using `HasActiveScope` MUST have a `status` `VARCHAR(32)` column (or `is_active` boolean where specified) indexed for filtering.
- All monetary and grade columns MUST use `DECIMAL(12, 2)` (money) or `DECIMAL(6, 2)` / `DECIMAL(5, 3)` (scores/GPA) — **never** `FLOAT` or `DOUBLE`.

---

## 3. Model Details (Shared Eloquent Traits & Scopes)

### 3.1 `App\Shared\Traits\HasPublicId`
- **Hook:** `bootHasPublicId()` registers a `creating` model observer:
  - If `$model->public_id` is empty, assigns `(string) Str::ulid()` (uppercase 26-char ULID).
- **Route Model Binding:** Overrides `getRouteKeyName(): string` to return `'public_id'`.
- **Lookup Helper:** `scopeWherePublicId(Builder $query, string $publicId): Builder`.
- **Security Rule:** Prevents integer auto-increment enumeration (IDOR) in URLs and JSON payloads.

### 3.2 `App\Shared\Traits\ScopedToInstitution`
- **Global Scope:** Registers `InstitutionScope` (`Illuminate\Database\Eloquent\Scope`) in `bootScopedToInstitution()`:
  - Reads current `InstitutionContextInterface` from the service container.
  - If an authenticated institution context is active (`$context->institutionId() !== null`), applies `$builder->where($model->qualifyColumn('institution_id'), $context->institutionId())`.
  - **Fail-Closed Rule:** If `$context->isEnforced()` is `true` (all HTTP `/api/v1` authenticated requests) and `institutionId()` is `null`, applies `$builder->whereRaw('1 = 0')` (or throws `TenantContextMissingException` on write) so cross-tenant data can **never** leak.
- **Creating Observer:** On `creating`, automatically populates `$model->institution_id ??= $context->institutionId()`. Throws `TenantContextMissingException` if still `null`.
- **Explicit Scopes:**
  - `scopeForInstitution(Builder $query, int $institutionId): Builder` — removes global scope and filters explicitly by `$institutionId` (used by `super_admin` or queued background jobs operating across institutions).
  - `scopeWithoutInstitutionScope(Builder $query): Builder` — explicitly bypasses global scope (allowed only in verified system jobs/CLI seeders; flagged in code review).

### 3.3 `App\Shared\Traits\HasActiveScope`
- **Scope:** `scopeActive(Builder $query): Builder`
  - Filters `where($this->qualifyColumn('status'), 'active')` (or custom `$model->activeStatusValue()` returning `'active'` by default, or `'published'` / `'enrolled'` when overridden).
- **Helper:** `isActive(): bool`.

### 3.4 `App\Shared\Traits\HasRoleScope`
- **Scope:** `scopeWithRole(Builder $query, string $roleCode, ?string $scopeType = null, ?int $scopeId = null): Builder`
  - Filters users/actors holding an active (`starts_at <= now` and `(ends_at is null or ends_at > now)`) `user_role_assignments` record matching `$roleCode` (and optional organizational `scope_type` + `scope_id`).
  - Used across Identity, Enrollment, Notifications, and Approvals.

---

## 4. Service Methods & Core Helpers

### 4.1 `App\Shared\Support\StateMachine`
Abstract base class for all lifecycle entities (Enrollments, Grades, Announcements, Service Requests, Support Tickets, Events):

```php
abstract class StateMachine
{
    /** @return array<string, list<string>> */
    abstract protected function transitions(): array;

    public function canTransition(string $from, string $to): bool
    {
        return in_array($to, $this->transitions()[$from] ?? [], true);
    }

    /** @throws InvalidStateTransitionException */
    public function assertTransition(string $from, string $to, ?string $entity = null): void
    {
        if (! $this->canTransition($from, $to)) {
            throw new InvalidStateTransitionException(
                entity: $entity ?? static::class,
                from: $from,
                to: $to,
            );
        }
    }
}
```

#### Step-by-Step Transition Execution Pattern (used by all Services)
1. Open `DB::transaction(function () { ... })`.
2. Lock target record with `lockForUpdate()`.
3. Call `$stateMachine->assertTransition($record->status->value, $targetStatus->value)`.
4. Verify actor Policy / role authorization for that specific transition.
5. Update status + domain fields, insert immutable `*_status_history` row, insert `outbox_events` row, and write `audit_logs` entry.
6. Commit transaction.

### 4.2 `App\Shared\Support\Money` & `GradeScore` (Value Objects)
- Backed by string representation + `bcmath` (`bcadd`, `bcsub`, `bcmul`, `bcdiv`, `bccomp`) with scale `2` (money) or `2`/`3` (grades/GPA).
- Rejects floats in constructors (`InvalidArgumentException` if non-numeric or exceeds precision) to eliminate IEEE-754 rounding drift.
- Serializes to string (`"95.50"`) or fixed decimal JSON representation consistently per DTO contract.

### 4.3 `App\Shared\Auth\InstitutionContext` (`implements InstitutionContextInterface`)
- Request-scoped singleton holding:
  - `institutionId(): ?int`
  - `institutionPublicId(): ?string`
  - `actorUserId(): ?int`
  - `isEnforced(): bool`
  - `setSystemBypass(bool $bypass): void` (for console commands and queue workers that explicitly call `forInstitution()`).

---

## 5. Form Request Validation Rules (`BaseFormRequest`)

### `App\Shared\Http\Requests\BaseFormRequest`
Extends `Illuminate\Foundation\Http\FormRequest`:
1. **`authorize(): bool`**: Defaults to `false` (fail-closed) — every concrete Request MUST override `authorize()`.
2. **`failedValidation(Validator $validator): void`**: Throws `HttpResponseException` returning the standard `422` error envelope:
   ```json
   {
     "error": {
       "code": "VALIDATION_ERROR",
       "message": "The submitted data is invalid.",
       "details": {
         "email": ["The email field is required."]
       },
       "request_id": "01J..."
     }
   }
   ```
3. **`failedAuthorization(): void`**: Throws `AuthorizationException` handled by `ApiExceptionHandler` as `403 FORBIDDEN`.
4. **Pagination & Sort Helpers (`paginationRules()`, `sortRules(array $allowedColumns)`):**
   - `per_page`: `['sometimes', 'integer', 'min:1', 'max:100']` (default `20`).
   - `page`: `['sometimes', 'integer', 'min:1']`.
   - `sort`: `['sometimes', 'string', Rule::in($allowedColumnsWithDescPrefix)]` — **allowlist-only sorting**, preventing SQL injection via `ORDER BY`.

---

## 6. API Resource Response Shapes (`BaseResource` & `ApiResponse`)

### 6.1 `App\Shared\Http\Resources\BaseResource`
- **`formatIso8601(?CarbonInterface $dt): ?string`**: Converts to UTC and formats as `Y-m-d\TH:i:s\Z` (`"2026-11-27T01:45:00Z"`).
- **`formatDecimal(string|int|null $val, int $scale = 2): ?string`**: Formats exact decimal strings without float conversion.
- **Rule:** Concrete Resources MUST map `$this->public_id` to `"id"` and MUST NEVER return `$this->id` (internal auto-increment bigint), `password`, `remember_token`, or raw storage `object_key`.

### 6.2 `App\Shared\Http\Resources\ApiResponse`
Provides static factory methods returning `Illuminate\Http\JsonResponse`:

1. **`success(mixed $data, int $status = 200, array $extraMeta = []): JsonResponse`**
```json
{
  "data": {},
  "meta": {
    "request_id": "01JXXXXXXXXXXXXXXXXXXXXXXX",
    "timestamp": "2026-11-27T01:45:00Z"
  }
}
```
2. **`created(mixed $data, array $extraMeta = []): JsonResponse`** (`201 Created`)
3. **`accepted(mixed $data = null, array $extraMeta = []): JsonResponse`** (`202 Accepted`)
4. **`noContent(): JsonResponse`** (`204 No Content`, empty body, `X-Request-Id` header still attached)
5. **`paginated(LengthAwarePaginator $paginator, string $resourceClass): JsonResponse`** (`200 OK`):
```json
{
  "data": [],
  "meta": {
    "current_page": 1,
    "per_page": 20,
    "total": 125,
    "last_page": 7,
    "request_id": "01JXXXXXXXXXXXXXXXXXXXXXXX",
    "timestamp": "2026-11-27T01:45:00Z"
  },
  "links": {
    "first": "https://api.example.com/api/v1/courses?page=1",
    "last": "https://api.example.com/api/v1/courses?page=7",
    "prev": null,
    "next": "https://api.example.com/api/v1/courses?page=2"
  }
}
```
6. **`cursorPaginated(CursorPaginator $paginator, string $resourceClass): JsonResponse`** (`200 OK` — for Chat messages & high-volume feeds):
```json
{
  "data": [],
  "meta": {
    "per_page": 30,
    "next_cursor": "eyJpZCI6MTAwLCJfcG9pbnRzVG9OZXh0SXRlbXMiOnRydWV9",
    "prev_cursor": null,
    "has_more": true,
    "request_id": "01JXXXXXXXXXXXXXXXXXXXXXXX",
    "timestamp": "2026-11-27T01:45:00Z"
  }
}
```

### 6.3 `App\Shared\Http\Controllers\BaseApiController`
- Uses `AuthorizesRequests` trait (`$this->authorize(...)`).
- Provides thin wrappers `$this->ok(...)`, `$this->created(...)`, `$this->accepted(...)`, `$this->noContent()`, `$this->paginated(...)`, `$this->cursorPaginated(...)`.

---

## 7. Policy Authorization Rules (`BasePolicy`)

### `App\Shared\Policies\BasePolicy`
Provides reusable hierarchical organizational scope evaluation consumed by all 19 modules:

1. **Before Hook (`before(Authenticatable $actor, string $ability): ?bool`):**
   - Only returns `true` for `super_admin` when the actor's assignment is global/matching institution.
   - Returns `null` for all other roles so specific policy methods evaluate both permission AND organizational scope.
2. **Permission + Scope Helper (`hasScopedPermission(User $actor, string $permission, Model $target): bool`):**
   - Step 1: Verify `$actor->institution_id === $target->institution_id` (always fail closed on cross-institution access).
   - Step 2: Query `PermissionEvaluatorInterface::evaluate($actor, $permission)` returning active role assignments granting `$permission`.
   - Step 3: Evaluate organizational hierarchy match:
     - `institution` scope: matches if `scope_id === $target->institution_id`.
     - `campus` scope: matches if `scope_id === $target->campus_id`.
     - `faculty` scope: matches if `scope_id === $target->faculty_id` (resolved via department/program relation if indirect).
     - `department` scope: matches if `scope_id === $target->department_id`.
   - Step 4: Return `true` only if at least one active assignment satisfies both the permission AND the organizational scope containment.

---

## 8. Middleware Pipeline

| Middleware | Order | Behavior |
| :--- | :--- | :--- |
| `AssignRequestId` | 1 (Global API) | Reads `X-Request-Id` if valid ULID/UUID/alphanumeric (`<=64` chars), else generates `Str::ulid()`. Stores in request attributes + `Log::withContext(['request_id' => $id])`. Echoes `X-Request-Id` on every response (including errors). |
| `ForceJsonResponse` | 2 (Global API) | Sets `Accept: application/json` header on incoming `/api/*` requests so Laravel never returns HTML redirects or Blade error views. |
| `SecurityHeaders` | 3 (Global API) | Attaches `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`, `Referrer-Policy: no-referrer`, `Cache-Control: no-store` (for non-cacheable auth/private responses), and `Strict-Transport-Security` when HTTPS. |
| `JwtAuthenticate` | Route group | Validates Bearer JWT signature, `exp`/`nbf`, `DatabaseTokenBlacklist` (`jwt_revoked_tokens`), and `user_invalid_before` watermark; binds authenticated user & claims. |
| `SetInstitutionContext` | After `JwtAuthenticate` | Populates `InstitutionContext` from JWT `inst` claim & authenticated user's `institution_id` (enforcing strict match). |
| `IdempotencyMiddleware` | Mutation routes | Checks `Idempotency-Key` header via `IdempotencyStoreInterface` (detailed in Task 04). |

---

## 9. Error Codes & Edge Cases (`ApiExceptionHandler`)

### Standard Error Mapping
| Exception Class | HTTP Status | Error Code | Message Policy |
| :--- | :--- | :--- | :--- |
| `ValidationException` | `422` | `VALIDATION_ERROR` | Field-level details map |
| `AuthenticationException` | `401` | `UNAUTHENTICATED` | Generic message (never leak why token signature failed in prod) |
| `AuthorizationException` | `403` | `FORBIDDEN` | `"You are not authorized to perform this action."` |
| `ModelNotFoundException` / `NotFoundHttpException` | `404` | `RESOURCE_NOT_FOUND` | Conceals whether resource exists in another institution |
| `InvalidStateTransitionException` | `409` | `INVALID_STATE_TRANSITION` | Includes allowed/current state metadata safely |
| `ConcurrencyConflictException` | `409` | `CONCURRENCY_CONFLICT` | Lock timeout / serialization conflict; client safe to retry |
| `DomainException` (custom) | Defined by exception (`409`/`422`) | `$e->errorCode()` | Safe domain message & optional structured `details` |
| `ThrottleRequestsException` | `429` | `RATE_LIMIT_EXCEEDED` | Includes `Retry-After` header |
| `QueryException` (`23000` duplicate / `1213` deadlock) | `409` | `CONFLICT` / `DEADLOCK_RETRY` | Never leak SQL query or constraint/table internals in prod |
| `Throwable` (unhandled) | `500` | `INTERNAL_SERVER_ERROR` | Generic message; full trace logged internally with `request_id` |

### Edge Cases
1. **Cross-institution 404 concealment:** Because `ScopedToInstitution` filters queries by `institution_id`, route model binding for another institution's `public_id` automatically throws `ModelNotFoundException` -> `404 RESOURCE_NOT_FOUND` instead of `403`, preventing cross-tenant existence enumeration.
2. **Malformed `X-Request-Id` header (Log injection):** `AssignRequestId` validates incoming `X-Request-Id` against `/^[A-Za-z0-9\-_]{8,64}$/`. Invalid values are discarded and replaced with a freshly generated ULID.
3. **Missing institution context on HTTP write:** Attempting to persist a `ScopedToInstitution` model without an active `InstitutionContext` throws `TenantContextMissingException` (`500` or `403`), never silently inserting `institution_id = 0` or `null`.
