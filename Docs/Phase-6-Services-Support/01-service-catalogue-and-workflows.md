# Task 01: Service Catalogue & Versioned Workflows

**Module:** `App\Modules\StudentAffairs`  
**Tables:** `service_catalogue`, `service_workflows`  
**Endpoints:** 5 endpoints (`GET /service-catalogue`, `GET /service-catalogue/{serviceId}`, `POST /admin/service-catalogue`, `PATCH /admin/service-catalogue/{serviceId}`, `POST /admin/service-catalogue/{serviceId}/workflows`)

---

## 1. Purpose & Domain Design

The **Service Catalogue** defines all administrative and student-affairs services offered by an institution (e.g., Official Transcript Request, Enrollment Certificate, ID Card Replacement, Tuition Deferral, Leave of Absence). Each catalogue item defines:
- Eligibility rules (`eligibility_rules_json`) evaluated against the requester's roles, student status, program, academic level, or campus.
- Dynamic form schema (`required_fields_json`) used both by the Android client to render dynamic inputs and by the backend to validate `service_requests.form_data_json`.
- Required supporting document types (`required_documents_json`).
- Optional fee (`fee_amount` as `DECIMAL(10, 2)` + ISO 4217 `currency`) and SLA target (`sla_hours`).
- Target organizational scope (`scope_type`: `institution`, `campus`, `faculty`, `department`) determining which officers can review requests of that service.

Each service owns one or more **Service Workflows** (`service_workflows`) with monotonic version numbers. When an administrator changes approval steps or SLA rules, a **new workflow version** is published; existing in-flight `service_requests` stay pinned to the `service_workflow_id` active when they were submitted.

---

## 2. Database Migrations

### 2.1 `service_catalogue`

> **Note:** Matches Master Specification §9.9 (`service_catalogue_items` logical entity) with physical table name `service_catalogue`.

```php
// database/migrations/2026_06_01_000001_create_service_catalogue_table.php
Schema::create('service_catalogue', function (Blueprint $table) {
    $table->id();
    $table->char('public_id', 26)->unique();
    $table->foreignId('institution_id')
        ->constrained('institutions')
        ->restrictOnDelete();
    $table->string('code', 64);
    $table->string('title', 180);
    $table->text('description')->nullable();
    $table->string('category', 50); // academic_records, enrollment_status, financial_aid, housing, id_cards, disciplinary, general
    $table->string('handler_scope_type', 32)->default('institution'); // institution, campus, faculty, department
    $table->json('eligibility_rules_json')->nullable();
    $table->json('required_fields_json');
    $table->json('required_documents_json')->nullable();
    $table->decimal('fee_amount', 10, 2)->nullable();
    $table->char('currency', 3)->nullable();
    $table->boolean('requires_payment_before_completion')->default(false);
    $table->unsignedInteger('sla_hours')->nullable();
    $table->boolean('allows_delegation')->default(false);
    $table->string('status', 32)->default('draft'); // draft, active, inactive, archived
    $table->unsignedSmallInteger('sort_order')->default(0);
    $table->foreignId('created_by')->constrained('users')->restrictOnDelete();
    $table->foreignId('updated_by')->nullable()->constrained('users')->restrictOnDelete();
    $table->timestamps();
    $table->softDeletes();

    // Constraints & Indexes
    $table->unique(['institution_id', 'code'], 'uq_service_catalogue_inst_code');
    $table->index(['institution_id', 'status', 'category', 'sort_order'], 'idx_service_catalogue_lookup');
    $table->index(['institution_id', 'handler_scope_type'], 'idx_service_catalogue_scope');
});
```

**Column & Constraint Notes:**
- `fee_amount`: `DECIMAL(10, 2)` nullable (`null` or `0.00` means free service). If `fee_amount > 0`, `currency` MUST be a 3-char ISO 4217 code (validated at application & Form Request level).
- `code`: Uppercase snake/kebab identifier unique per institution (e.g., `OFFICIAL_TRANSCRIPT`).
- `deleted_at`: Soft delete supported for `draft`/`inactive` cleanup; active services with existing requests cannot be hard-deleted (`ON DELETE RESTRICT` from `service_requests`).

### 2.2 `service_workflows`

```php
// database/migrations/2026_06_01_000002_create_service_workflows_table.php
Schema::create('service_workflows', function (Blueprint $table) {
    $table->id();
    $table->char('public_id', 26)->unique();
    $table->foreignId('service_catalogue_id')
        ->constrained('service_catalogue')
        ->restrictOnDelete();
    $table->unsignedInteger('version');
    $table->json('definition_json');
    $table->timestamp('active_from')->nullable();
    $table->string('status', 32)->default('draft'); // draft, active, superseded, archived
    $table->foreignId('created_by')->constrained('users')->restrictOnDelete();
    $table->timestamps();

    // Constraints & Indexes
    $table->unique(['service_catalogue_id', 'version'], 'uq_service_workflows_item_version');
    $table->index(['service_catalogue_id', 'status', 'active_from'], 'idx_service_workflows_active');
});
```

**`definition_json` Canonical Structure:**
```json
{
  "initial_status": "draft",
  "requires_approval": true,
  "auto_assign_strategy": "round_robin_or_unassigned",
  "default_assignee_role": "student_affairs_officer",
  "waiting_for_user_due_hours": 72,
  "reminder_before_due_hours": 24,
  "allow_requester_cancel_statuses": ["draft", "submitted", "waiting_for_user"],
  "transitions": {
    "draft": ["submitted", "cancelled"],
    "submitted": ["under_review", "cancelled"],
    "under_review": ["waiting_for_user", "approved", "rejected", "cancelled"],
    "waiting_for_user": ["submitted", "under_review", "rejected", "cancelled"],
    "approved": ["completed", "cancelled"],
    "rejected": [],
    "completed": [],
    "cancelled": []
  },
  "transition_roles": {
    "submitted->under_review": ["student_affairs_officer", "academic_affairs_officer", "faculty_admin", "department_head", "university_admin"],
    "under_review->waiting_for_user": ["student_affairs_officer", "academic_affairs_officer", "faculty_admin", "department_head"],
    "under_review->approved": ["student_affairs_officer", "academic_affairs_officer", "department_head", "university_admin"],
    "under_review->rejected": ["student_affairs_officer", "academic_affairs_officer", "department_head", "university_admin"],
    "approved->completed": ["student_affairs_officer", "academic_affairs_officer", "university_admin"]
  }
}
```

---

## 3. Models & Enums

### 3.1 Enums (`App\Modules\StudentAffairs\Domain\Enums`)

- **`ServiceCategory`** (`string` backed): `academic_records`, `enrollment_status`, `financial_aid`, `housing`, `id_cards`, `disciplinary`, `general`
- **`ServiceCatalogueStatus`** (`string` backed): `draft`, `active`, `inactive`, `archived`
- **`WorkflowStatus`** (`string` backed): `draft`, `active`, `superseded`, `archived`
- **`HandlerScopeType`** (`string` backed): `institution`, `campus`, `faculty`, `department`

### 3.2 `ServiceCatalogueItem` (`App\Modules\StudentAffairs\Domain\Models\ServiceCatalogueItem`)

- **Table:** `protected $table = 'service_catalogue';`
- **Traits:** `HasFactory`, `SoftDeletes`, `HasPublicId`, `ScopedToInstitution`
- **Fillable:**
  `institution_id`, `code`, `title`, `description`, `category`, `handler_scope_type`, `eligibility_rules_json`, `required_fields_json`, `required_documents_json`, `fee_amount`, `currency`, `requires_payment_before_completion`, `sla_hours`, `allows_delegation`, `status`, `sort_order`, `created_by`, `updated_by`
- **Casts:**
  - `category` => `ServiceCategory::class`
  - `handler_scope_type` => `HandlerScopeType::class`
  - `status` => `ServiceCatalogueStatus::class`
  - `eligibility_rules_json` => `'array'`
  - `required_fields_json` => `'array'`
  - `required_documents_json` => `'array'`
  - `fee_amount` => `'decimal:2'`
  - `requires_payment_before_completion` => `'boolean'`
  - `allows_delegation` => `'boolean'`
  - `sla_hours` => `'integer'`
  - `sort_order` => `'integer'`
- **Relationships:**
  - `institution()`: `belongsTo(Institution::class)`
  - `workflows()`: `hasMany(ServiceWorkflow::class, 'service_catalogue_id')`
  - `activeWorkflow()`: `hasOne(ServiceWorkflow::class, 'service_catalogue_id')->where('status', WorkflowStatus::Active)`
  - `requests()`: `hasMany(ServiceRequest::class, 'service_catalogue_id')`
  - `creator()`: `belongsTo(User::class, 'created_by')`
- **Scopes:**
  - `scopeActive(Builder $query): Builder` — `where('status', ServiceCatalogueStatus::Active)`
  - `scopeForInstitution(Builder $query, int $institutionId): Builder` — `where('institution_id', $institutionId)`
  - `scopeInCategory(Builder $query, ServiceCategory $category): Builder`

### 3.3 `ServiceWorkflow` (`App\Modules\StudentAffairs\Domain\Models\ServiceWorkflow`)

- **Traits:** `HasFactory`, `HasPublicId`
- **Fillable:**
  `service_catalogue_id`, `version`, `definition_json`, `active_from`, `status`, `created_by`
- **Casts:**
  - `version` => `'integer'`
  - `definition_json` => `'array'`
  - `active_from` => `'immutable_datetime'`
  - `status` => `WorkflowStatus::class`
- **Relationships:**
  - `serviceCatalogueItem()`: `belongsTo(ServiceCatalogueItem::class, 'service_catalogue_id')`
  - `requests()`: `hasMany(ServiceRequest::class, 'service_workflow_id')`
  - `creator()`: `belongsTo(User::class, 'created_by')`
- **Scopes:**
  - `scopeActive(Builder $query): Builder` — `where('status', WorkflowStatus::Active)->where(fn ($q) => $q->whereNull('active_from')->orWhere('active_from', '<=', now()))`

---

## 4. Application Services

### 4.1 `EligibilityEvaluator`
`App\Modules\StudentAffairs\Application\Services\EligibilityEvaluator`

Evaluates `eligibility_rules_json` for a given `User` (with loaded `student`, `employee`, `activeRoleAssignments`) and `ServiceCatalogueItem`:
1. Check `allowed_roles` (if present): user must hold at least one active role assignment matching the list.
2. Check `student_statuses` (if present and user is a student): e.g., `["active"]`; fail if user has no active student profile or status mismatches.
3. Check `program_ids` / `faculty_ids` / `campus_ids` / `academic_level_ids` (if present, stored as public IDs or resolved IDs): verify student's academic placement matches.
4. Check `min_gpa` / `min_earned_credits` (if present): query latest `academic_standing_records` from Phase 4.
5. Check `max_open_requests` (if present): count user's non-terminal `service_requests` for this `service_catalogue_id` (`status NOT IN ('completed', 'rejected', 'cancelled')`).
6. Return structured `EligibilityResult(bool $eligible, array $reasons)` so the catalogue endpoint can optionally display `is_eligible` + `ineligibility_reasons` while `POST /service-requests` strictly blocks ineligible submissions.

### 4.2 `WorkflowDefinitionValidator`
Validates workflow `definition_json` before saving/publishing:
1. Ensure all keys in `transitions` and target statuses belong to `ServiceRequestStatus` enum cases.
2. Ensure terminal states (`rejected`, `completed`, `cancelled`) have empty outgoing arrays `[]`.
3. Ensure `draft -> submitted` and `submitted -> under_review` exist.
4. Verify every role code in `transition_roles` exists in `roles` table (or platform enum).

### 4.3 `ServiceCatalogueService`
1. **`listForUser(User $user, array $filters)`**:
   - Filters `ServiceCatalogueItem::query()->active()->with('activeWorkflow')`.
   - Applies allowlisted filters: `category`, `search` (LIKE on `title`, `code`, `description`), `only_eligible` (boolean).
   - Paginates (default `per_page = 20`, max `50`).
   - Evaluates `EligibilityEvaluator` per item (preloading user's student/standing once to prevent N+1).
2. **`getDetailForUser(User $user, ServiceCatalogueItem $item)`**:
   - Ensures `$item->status === Active` unless user has `service_catalogue.manage`.
   - Loads `activeWorkflow` and computes `EligibilityResult`.
3. **`createItem(User $actor, array $data)`**:
   - Inside `DB::transaction()`: creates `ServiceCatalogueItem` (with `institution_id` from `$actor` context).
   - If `initial_workflow` is provided, creates version `1` of `ServiceWorkflow` and activates it only if `status === 'active'`.
   - Writes `AuditLogService::record(...)`.
4. **`updateItem(User $actor, ServiceCatalogueItem $item, array $data)`**:
   - Inside `DB::transaction()`: locks row, prevents activating a service that has no `active` `ServiceWorkflow` (`422 SERVICE_NO_ACTIVE_WORKFLOW`).
   - Records `AuditLogService::record(...)` with `before_json` and `after_json`.
5. **`publishWorkflowVersion(User $actor, ServiceCatalogueItem $item, array $definition)`**:
   - Calls `WorkflowDefinitionValidator::validate($definition)`.
   - Inside `DB::transaction()`: locks `$item` (`lockForUpdate()`), fetches `max(version) + 1`, marks previous `active` workflow as `superseded`, inserts new `ServiceWorkflow` as `active` (`active_from = now()`), logs audit entry.

### 4.4 `DynamicFormValidator`
Used by `ServiceRequestService` (Task 02) when submitting `form_data_json` against `service_catalogue.required_fields_json`:
- Supports field types: `text`, `textarea`, `number`, `decimal`, `boolean`, `date`, `select`, `multi_select`, `email`, `phone`.
- Validates `required`, `min`, `max`, `min_length`, `max_length`, `options` allowlist, and `regex` (guarded against ReDoS).
- Rejects unexpected unknown keys when `strict_schema = true` (default `true`) to prevent arbitrary JSON payload bloating.

---

## 5. Form Requests & Validation Rules

### 5.1 `ListServiceCatalogueRequest`
- `category`: `nullable|string|in:academic_records,enrollment_status,financial_aid,housing,id_cards,disciplinary,general`
- `search`: `nullable|string|max:100`
- `only_eligible`: `nullable|boolean`
- `per_page`: `nullable|integer|min:1|max:50`
- `sort`: `nullable|string|in:sort_order,title,created_at`
- `direction`: `nullable|string|in:asc,desc`

### 5.2 `StoreServiceCatalogueRequest`
- `code`: `required|string|max:64|regex:/^[A-Z0-9_]+$/` (unique check within `institution_id` via `Rule::unique('service_catalogue')->where('institution_id', ...)`)
- `title`: `required|string|min:3|max:180`
- `description`: `nullable|string|max:2000`
- `category`: `required|string|in:...` (`ServiceCategory` values)
- `handler_scope_type`: `required|string|in:institution,campus,faculty,department`
- `eligibility_rules_json`: `nullable|array`
- `required_fields_json`: `required|array|min:0`
- `required_fields_json.*.key`: `required|string|max:64|regex:/^[a-z][a-z0-9_]*$/`
- `required_fields_json.*.label`: `required|string|max:120`
- `required_fields_json.*.type`: `required|string|in:text,textarea,number,decimal,boolean,date,select,multi_select,email,phone`
- `required_fields_json.*.required`: `required|boolean`
- `required_documents_json`: `nullable|array`
- `required_documents_json.*.type`: `required|string|max:64`
- `required_documents_json.*.required`: `required|boolean`
- `required_documents_json.*.allowed_mimes`: `nullable|array`
- `fee_amount`: `nullable|numeric|decimal:0,2|min:0|max:999999.99`
- `currency`: `required_with:fee_amount|nullable|string|size:3|uppercase`
- `requires_payment_before_completion`: `sometimes|boolean`
- `sla_hours`: `nullable|integer|min:1|max:8760`
- `status`: `sometimes|string|in:draft,active,inactive`

### 5.3 `PublishServiceWorkflowRequest`
- `definition_json`: `required|array`
- `definition_json.transitions`: `required|array`
- `definition_json.transition_roles`: `required|array`
- `definition_json.default_assignee_role`: `required|string|max:64`
- `definition_json.waiting_for_user_due_hours`: `nullable|integer|min:1|max:720`

---

## 6. API Resources

### `ServiceCatalogueItemResource`
```json
{
  "data": {
    "id": "01JDM9X8A2B3C4D5E6F7G8H9J0",
    "code": "OFFICIAL_TRANSCRIPT",
    "title": "Official Academic Transcript",
    "description": "Sealed official university transcript with registrar stamp.",
    "category": "academic_records",
    "handler_scope_type": "faculty",
    "fee_amount": "50.00",
    "currency": "USD",
    "requires_payment_before_completion": true,
    "sla_hours": 48,
    "status": "active",
    "is_eligible": true,
    "ineligibility_reasons": [],
    "required_fields": [
      {
        "key": "delivery_method",
        "label": "Delivery Method",
        "type": "select",
        "required": true,
        "options": ["pickup", "courier"]
      }
    ],
    "required_documents": [
      {
        "type": "national_id_copy",
        "label": "National ID / Passport Copy",
        "required": true,
        "allowed_mimes": ["application/pdf", "image/jpeg", "image/png"]
      }
    ],
    "active_workflow_version": 2,
    "updated_at": "2026-11-20T08:15:00Z"
  },
  "meta": {
    "request_id": "01JDM9X9...",
    "timestamp": "2026-11-27T01:44:25Z"
  }
}
```
> Note: `fee_amount` is serialized as a formatted decimal string (`"50.00"`) or `null` to prevent floating-point rounding drift in JSON consumers.

---

## 7. Policy Authorization (`ServiceCataloguePolicy`)

- **`viewAny(User $user)`**: Allowed for any authenticated active user within the institution.
- **`view(User $user, ServiceCatalogueItem $item)`**:
  - Must match `$user->institution_id === $item->institution_id`.
  - If `$item->status !== ServiceCatalogueStatus::Active`, requires permission `service_catalogue.manage`.
- **`create(User $user)`** / **`update(User $user, ServiceCatalogueItem $item)`** / **`publishWorkflow(User $user, ServiceCatalogueItem $item)`**:
  - Requires permission `service_catalogue.manage` scoped to `institution` (roles: `university_admin`, `student_affairs_officer` with admin config permission, `super_admin`).

---

## 8. Error Codes & Edge Cases

| HTTP | Code | Trigger Condition |
|---|---|---|
| `403` | `FORBIDDEN` | User attempts to view inactive catalogue item or manage catalogue without `service_catalogue.manage` |
| `404` | `SERVICE_NOT_FOUND` | Unknown `public_id` or belongs to another institution |
| `409` | `DUPLICATE_SERVICE_CODE` | `code` already exists in the same institution |
| `422` | `SERVICE_NO_ACTIVE_WORKFLOW` | Attempt to activate a service catalogue item before publishing an active workflow |
| `422` | `INVALID_WORKFLOW_DEFINITION` | `definition_json` contains unknown status, non-empty terminal transitions, or invalid role |

**Edge Cases:**
1. **In-flight requests during workflow update:** Creating a new `service_workflows` version marks the previous version `superseded` (never deletes or edits it). Existing `service_requests` continue transitioning using their pinned `service_workflow_id`.
2. **Fee changes after submission:** `service_requests` snapshots fee metadata (`fee_amount_snapshot`, `currency_snapshot`) at creation/submission so later catalogue price updates do not retroactively alter pending requests.
3. **Zero-fee vs paid services:** `fee_amount = null` or `0.00` skips payment checks; `fee_amount > 0` requires `currency` (`422` otherwise).
