# Task 01: Faculties & Departments

**Module:** `App\Modules\Organization`  
**Tables:** `faculties`, `departments`  
**Endpoints:** `GET/POST /api/v1/faculties`, `GET/PATCH/DELETE /api/v1/faculties/{facultyId}`, `GET/POST /api/v1/departments`, `GET/PATCH/DELETE /api/v1/departments/{departmentId}`

---

## 1. Database Migrations

### 1.1 `faculties` Migration

File: `database/migrations/2026_01_02_000001_create_faculties_table.php`

| Column | Type | Nullable | Default | Constraints / Notes |
|--------|------|----------|---------|---------------------|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`, ULID generated via `HasPublicId` |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`, `ON UPDATE CASCADE`) |
| `campus_id` | `BIGINT UNSIGNED` | YES | `NULL` | FK → `campuses.id` (`ON DELETE RESTRICT`, `ON UPDATE CASCADE`); nullable for multi-campus/institution-wide faculties |
| `code` | `VARCHAR(32)` | NO | — | Uppercase alphanumeric/hyphen code (e.g., `ENG`, `SCI`, `CS-IT`) |
| `name` | `VARCHAR(180)` | NO | — | Official faculty name |
| `short_name` | `VARCHAR(64)` | YES | `NULL` | Display abbreviation |
| `description` | `TEXT` | YES | `NULL` | Optional overview |
| `status` | `VARCHAR(24)` | NO | `'active'` | Backed by `OrganizationUnitStatus` (`active`, `inactive`, `archived`) |
| `created_at` | `TIMESTAMP(6)` | NO | — | UTC |
| `updated_at` | `TIMESTAMP(6)` | NO | — | UTC |

**Indexes & Unique Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_faculties_public_id (public_id)`
- `UNIQUE uq_faculties_institution_code (institution_id, code)` — prevents duplicate faculty codes per institution.
- `INDEX idx_faculties_inst_status_name (institution_id, status, name)` — covers default filtered catalog listings sorted by name.
- `INDEX idx_faculties_campus_status (campus_id, status)` — covers campus-scoped lookups.

```php
Schema::create('faculties', function (Blueprint $table) {
    $table->id();
    $table->char('public_id', 26)->unique('uq_faculties_public_id');
    $table->foreignId('institution_id')
        ->constrained('institutions')
        ->restrictOnDelete()
        ->cascadeOnUpdate();
    $table->foreignId('campus_id')
        ->nullable()
        ->constrained('campuses')
        ->restrictOnDelete()
        ->cascadeOnUpdate();
    $table->string('code', 32);
    $table->string('name', 180);
    $table->string('short_name', 64)->nullable();
    $table->text('description')->nullable();
    $table->string('status', 24)->default('active');
    $table->timestamps(6);

    $table->unique(['institution_id', 'code'], 'uq_faculties_institution_code');
    $table->index(['institution_id', 'status', 'name'], 'idx_faculties_inst_status_name');
    $table->index(['campus_id', 'status'], 'idx_faculties_campus_status');
});
```

---

### 1.2 `departments` Migration

File: `database/migrations/2026_01_02_000002_create_departments_table.php`

| Column | Type | Nullable | Default | Constraints / Notes |
|--------|------|----------|---------|---------------------|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`, ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`); enables direct `ScopedToInstitution` isolation |
| `faculty_id` | `BIGINT UNSIGNED` | NO | — | FK → `faculties.id` (`ON DELETE RESTRICT`, `ON UPDATE CASCADE`) |
| `code` | `VARCHAR(32)` | NO | — | e.g., `CS`, `ECE`, `MATH` |
| `name` | `VARCHAR(180)` | NO | — | Official department name |
| `short_name` | `VARCHAR(64)` | YES | `NULL` | Display abbreviation |
| `description` | `TEXT` | YES | `NULL` | Optional overview |
| `status` | `VARCHAR(24)` | NO | `'active'` | Backed by `OrganizationUnitStatus` |
| `created_at` | `TIMESTAMP(6)` | NO | — | UTC |
| `updated_at` | `TIMESTAMP(6)` | NO | — | UTC |

**Indexes & Unique Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_departments_public_id (public_id)`
- `UNIQUE uq_departments_faculty_code (faculty_id, code)` — matches §9.2 (`Unique: faculty_id + code`).
- `UNIQUE uq_departments_institution_code (institution_id, code)` — prevents ambiguous department codes across the same university (e.g., course prefixes like `CS-101`).
- `INDEX idx_departments_inst_faculty_status (institution_id, faculty_id, status)` — covers faculty-filtered listings.
- `INDEX idx_departments_inst_status_name (institution_id, status, name)` — covers alphabetical directory queries.

> **Why `ON DELETE RESTRICT` and no `deleted_at`?**  
> Faculties and departments are referenced by `students`, `employees`, `user_role_assignments`, `programs`, and `courses`. Hard deletion is only permitted when zero dependent records exist; otherwise, units transition to `OrganizationUnitStatus::ARCHIVED`.

---

## 2. Enums & Models

### 2.1 `OrganizationUnitStatus` Enum

File: `app/Modules/Organization/Domain/Enums/OrganizationUnitStatus.php`

```php
enum OrganizationUnitStatus: string
{
    case ACTIVE = 'active';
    case INACTIVE = 'inactive';
    case ARCHIVED = 'archived';

    public function canTransitionTo(self $target): bool
    {
        return match ($this) {
            self::ACTIVE => in_array($target, [self::INACTIVE, self::ARCHIVED], true),
            self::INACTIVE => in_array($target, [self::ACTIVE, self::ARCHIVED], true),
            self::ARCHIVED => $target === self::INACTIVE, // explicit un-archive requires reactivation step
        };
    }
}
```

### 2.2 `Faculty` Model

File: `app/Modules/Organization/Domain/Models/Faculty.php`

- **Traits:** `HasFactory`, `HasPublicId`, `ScopedToInstitution`
- **`$fillable`:** `['institution_id', 'campus_id', 'code', 'name', 'short_name', 'description', 'status']`
- **`$hidden`:** `['id']` (never serialized directly; API Resources always control output)
- **`casts()`:**
  - `'status' => OrganizationUnitStatus::class`
  - `'created_at' => 'immutable_datetime'`
  - `'updated_at' => 'immutable_datetime'`
- **Relationships:**
  - `institution(): BelongsTo` → `Institution::class`
  - `campus(): BelongsTo` → `Campus::class`
  - `departments(): HasMany` → `Department::class`
  - `programs(): HasManyThrough` → `Program::class` through `Department::class`
- **Required Scopes:**
  - `scopeActive(Builder $query): Builder` → `$query->where('faculties.status', OrganizationUnitStatus::ACTIVE)`
  - `scopeForInstitution(Builder $query, int $institutionId): Builder` → `$query->where('faculties.institution_id', $institutionId)`
  - `scopeForCampus(Builder $query, int $campusId): Builder` → `$query->where('faculties.campus_id', $campusId)`
  - `scopeWithRole(Builder $query, User $user, ?string $roleCode = null): Builder`:
    - Resolves active `user_role_assignments` for `$user` (optionally filtered by `$roleCode`).
    - If user holds `super_admin`, `university_admin`, `academic_affairs_officer`, or institution-wide read role (`student`, `instructor`, etc. for active catalog): returns institution-scoped records (non-admins restricted to `active()`).
    - If user is scoped as `faculty_admin`: filters `whereIn('faculties.id', $assignedFacultyIds)`.
    - If user is scoped as `department_head`: filters `whereIn('faculties.id', $parentFacultyIdsOfAssignedDepartments)` for read visibility.
    - If user has no matching assignment: `whereRaw('1 = 0')`.

### 2.3 `Department` Model

File: `app/Modules/Organization/Domain/Models/Department.php`

- **Traits:** `HasFactory`, `HasPublicId`, `ScopedToInstitution`
- **`$fillable`:** `['institution_id', 'faculty_id', 'code', 'name', 'short_name', 'description', 'status']`
- **`casts()`:**
  - `'status' => OrganizationUnitStatus::class`
  - `'created_at' => 'immutable_datetime'`
  - `'updated_at' => 'immutable_datetime'`
- **Relationships:**
  - `institution(): BelongsTo` → `Institution::class`
  - `faculty(): BelongsTo` → `Faculty::class`
  - `programs(): HasMany` → `Program::class`
- **Required Scopes:**
  - `scopeActive(Builder $query): Builder` → `$query->where('departments.status', OrganizationUnitStatus::ACTIVE)`
  - `scopeForInstitution(Builder $query, int $institutionId): Builder` → `$query->where('departments.institution_id', $institutionId)`
  - `scopeForFaculty(Builder $query, int $facultyId): Builder` → `$query->where('departments.faculty_id', $facultyId)`
  - `scopeWithRole(Builder $query, User $user, ?string $roleCode = null): Builder`:
    - `super_admin`, `university_admin`, `academic_affairs_officer`: all departments in institution.
    - `faculty_admin`: departments whose `faculty_id` is in the user's assigned faculty IDs.
    - `department_head`: departments whose `id` is in the user's assigned department IDs.
    - Operational/academic users (`student`, `instructor`, `teaching_assistant`, etc.): `active()` departments within institution (directory visibility).

---

## 3. Application Services

### 3.1 `FacultyService`

File: `app/Modules/Organization/Application/Services/FacultyService.php`

1. **`list(User $actor, array $filters, int $perPage): LengthAwarePaginator`**
   - Start with `Faculty::query()->withRole($actor)->with(['campus:id,public_id,code,name'])->withCount(['departments'])`.
   - Apply allowlisted filters: `status` (non-admin roles forced to `active`), `campus_id` (resolved from `public_id`), `search` (`code` prefix or `name` LIKE).
   - Apply allowlisted sort (`name`, `code`, `created_at`, `status`) + deterministic tie-breaker `id asc`.
   - Return paginated result (`per_page` capped at 100).

2. **`create(User $actor, array $validated): Faculty`**
   - Wrap in `DB::transaction()`.
   - Resolve `institution_id` from server-side actor/tenant context.
   - If `campus_id` (`public_id`) is supplied, fetch `Campus` and verify `$campus->institution_id === $institutionId`; throw `ORG_CROSS_INSTITUTION_REFERENCE` (422) otherwise.
   - Normalize `code` (`strtoupper(trim($validated['code']))`).
   - Check uniqueness `(institution_id, code)` (also enforced by DB unique constraint).
   - Persist `Faculty`, record `AuditLogger::log('faculty.created', ...)`, dispatch `OutboxEvent` (`organization.faculty.created`), and invalidate organization cache keys for `$institutionId`.

3. **`update(User $actor, Faculty $faculty, array $validated): Faculty`**
   - Wrap in `DB::transaction()`.
   - Capture `$before = $faculty->only([...])`.
   - If `campus_id` changes, verify same `institution_id`.
   - If `status` is provided, validate `$faculty->status->canTransitionTo($newStatus)`; if transitioning to `archived` or `inactive`, verify no active child `departments` exist unless `force_cascade_check` policy allows `inactive` (never allow `archived` while active departments exist: throw `ORG_INVALID_STATE_TRANSITION` / `ORG_RESOURCE_IN_USE`).
   - Update fields, save, write `AuditLogger::log('faculty.updated', ..., $before, $after)`, invalidate cache.

4. **`delete(User $actor, Faculty $faculty): void`**
   - Wrap in `DB::transaction()`.
   - Lock faculty row (`lockForUpdate()`).
   - Verify zero dependent records exist in `departments`, `students`, `employees`, and `user_role_assignments` (`scope_type = 'faculty'`).
   - If any exist, throw `ResourceInUseException` (`ORG_RESOURCE_IN_USE`, HTTP `409`).
   - Delete row, write `AuditLogger::log('faculty.deleted', ...)`, emit `FacultyArchived` / outbox event, invalidate cache.

### 3.2 `DepartmentService`

File: `app/Modules/Organization/Application/Services/DepartmentService.php`

1. **`list(User $actor, array $filters, int $perPage): LengthAwarePaginator`**
   - Query `Department::query()->withRole($actor)->with(['faculty:id,public_id,code,name'])->withCount(['programs'])`.
   - Apply allowlisted filters: `faculty_id` (resolved from `public_id`), `status`, `search`.
   - Apply allowlisted sort (`name`, `code`, `created_at`) + `id asc`.

2. **`create(User $actor, array $validated): Department`**
   - Wrap in `DB::transaction()`.
   - Resolve `Faculty` by `public_id` inside `ScopedToInstitution`. If not found → `404`; if faculty belongs to another institution → `422 ORG_CROSS_INSTITUTION_REFERENCE`; if faculty is `archived` → `422 ORG_PARENT_INACTIVE`.
   - Verify `$actor` has authority over `$faculty` (e.g., `faculty_admin` can only create departments under their own faculty).
   - Normalize `code` to uppercase.
   - Persist `Department` with `institution_id = $faculty->institution_id`.
   - Write audit log + outbox event + invalidate cache.

3. **`update(User $actor, Department $department, array $validated): Department`**
   - Wrap in `DB::transaction()`.
   - If `faculty_id` is changed (moving department across faculties), verify target `Faculty` is active and in the same `institution_id`, AND `$actor` has institution-wide authority (`university_admin` / `academic_affairs_officer` / `super_admin` — `faculty_admin` cannot move a department out of or into another faculty).
   - Validate status transition via `OrganizationUnitStatus::canTransitionTo()`. Reject `archived` if active `programs` or active `courses` reference the department (`409 ORG_RESOURCE_IN_USE`).
   - Persist, audit log, invalidate cache.

4. **`delete(User $actor, Department $department): void`**
   - Wrap in `DB::transaction()`.
   - Lock row (`lockForUpdate()`).
   - Check `programs`, `courses` (if Phase 3 table exists via contract), `students`, `employees`, and `user_role_assignments` (`scope_type = 'department'`).
   - If any exist → `409 ORG_RESOURCE_IN_USE`.
   - Delete, audit log, emit `DepartmentArchived`, invalidate cache.

---

## 4. Form Request Validation

All validation lives strictly in Form Requests under `app/Modules/Organization/Http/Requests/`.

### 4.1 `StoreFacultyRequest`
- `campus_id`: `['nullable', 'string', 'size:26', Rule::exists('campuses', 'public_id')->where('institution_id', $institutionId)]`
- `code`: `['required', 'string', 'min:2', 'max:32', 'regex:/^[A-Za-z0-9_-]+$/', Rule::unique('faculties', 'code')->where('institution_id', $institutionId)]` (normalized uppercase in `prepareForValidation()`)
- `name`: `['required', 'string', 'min:2', 'max:180']`
- `short_name`: `['nullable', 'string', 'max:64']`
- `description`: `['nullable', 'string', 'max:2000']`
- `status`: `['sometimes', Rule::enum(OrganizationUnitStatus::class)->only([OrganizationUnitStatus::ACTIVE, OrganizationUnitStatus::INACTIVE])]`

### 4.2 `UpdateFacultyRequest`
- Same rules with `sometimes`, and `Rule::unique('faculties', 'code')->where('institution_id', $institutionId)->ignore($this->route('faculty')->id)`.
- `status`: `['sometimes', Rule::enum(OrganizationUnitStatus::class)]`.

### 4.3 `IndexFacultyRequest`
- `campus_id`: `['sometimes', 'string', 'size:26']`
- `status`: `['sometimes', Rule::enum(OrganizationUnitStatus::class)]`
- `search`: `['sometimes', 'string', 'max:100']`
- `sort`: `['sometimes', 'string', Rule::in(['name', '-name', 'code', '-code', 'created_at', '-created_at'])]`
- `per_page`: `['sometimes', 'integer', 'min:1', 'max:100']`

### 4.4 `StoreDepartmentRequest`
- `faculty_id`: `['required', 'string', 'size:26', Rule::exists('faculties', 'public_id')->where('institution_id', $institutionId)]`
- `code`: `['required', 'string', 'min:2', 'max:32', 'regex:/^[A-Za-z0-9_-]+$/', Rule::unique('departments', 'code')->where('institution_id', $institutionId)]`
- `name`: `['required', 'string', 'min:2', 'max:180']`
- `short_name`: `['nullable', 'string', 'max:64']`
- `description`: `['nullable', 'string', 'max:2000']`
- `status`: `['sometimes', Rule::enum(OrganizationUnitStatus::class)->only([OrganizationUnitStatus::ACTIVE, OrganizationUnitStatus::INACTIVE])]`

### 4.5 `UpdateDepartmentRequest` & `IndexDepartmentRequest`
- `UpdateDepartmentRequest`: `sometimes` variants with unique ignore on `$this->route('department')->id`; rejects `institution_id` in input (`prohibited`).
- `IndexDepartmentRequest`: `faculty_id` (`size:26`), `status`, `search` (`max:100`), `sort` (`in:name,-name,code,-code,created_at,-created_at`), `per_page` (`1..100`).

---

## 5. API Resources & Response Shapes

### 5.1 `FacultyResource`
File: `app/Modules/Organization/Http/Resources/FacultyResource.php`

```json
{
  "data": {
    "id": "01JDM8Z9K2X4A7B3C5D6E7F8G9",
    "code": "ENG",
    "name": "Faculty of Engineering",
    "short_name": "Engineering",
    "description": "Undergraduate and graduate engineering programs.",
    "status": "active",
    "campus": {
      "id": "01JDM8X0000000000000000001",
      "code": "MAIN",
      "name": "Main Campus"
    },
    "departments_count": 6,
    "created_at": "2026-01-10T09:00:00Z",
    "updated_at": "2026-01-10T09:00:00Z"
  },
  "meta": {
    "request_id": "01JDM91234567890ABCDEFGHJK",
    "timestamp": "2026-11-27T01:45:00Z"
  }
}
```

### 5.2 `DepartmentResource`
File: `app/Modules/Organization/Http/Resources/DepartmentResource.php`

```json
{
  "data": {
    "id": "01JDM8Z9M9P1Q2R3S4T5U6V7W8",
    "code": "CS",
    "name": "Department of Computer Science",
    "short_name": "Computer Science",
    "description": "Computer Science, AI, and Software Engineering.",
    "status": "active",
    "faculty": {
      "id": "01JDM8Z9K2X4A7B3C5D6E7F8G9",
      "code": "ENG",
      "name": "Faculty of Engineering"
    },
    "programs_count": 3,
    "created_at": "2026-01-10T09:05:00Z",
    "updated_at": "2026-01-10T09:05:00Z"
  },
  "meta": {
    "request_id": "01JDM91234567890ABCDEFGHJL",
    "timestamp": "2026-11-27T01:45:01Z"
  }
}
```

---

## 6. Policy Authorization Rules

Policies evaluate `institution → campus → faculty → department` scope via Phase 1's `OrgScopeResolver`.

### 6.1 `FacultyPolicy`
- **`viewAny(User $user)`**: Allowed for all authenticated users within the institution (`faculties.view` or active member role). Non-admin roles only see `status = active`.
- **`view(User $user, Faculty $faculty)`**: Must match `$user->institution_id === $faculty->institution_id`. If `$faculty->status !== ACTIVE`, requires `faculties.view_inactive` within scope (`university_admin`, `academic_affairs_officer`, or `faculty_admin` assigned to `$faculty->id`).
- **`create(User $user)`**: Requires `faculties.create` (`super_admin`, `university_admin`, `academic_affairs_officer` at institution or matching campus scope). `faculty_admin` and `department_head` CANNOT create faculties.
- **`update(User $user, Faculty $faculty)`**: Requires `faculties.update` AND scope covers `$faculty` (`institution`, matching `campus`, or `faculty_admin` assigned to that exact `$faculty->id`—note `faculty_admin` cannot change `campus_id` or `status = archived`).
- **`delete(User $user, Faculty $faculty)`**: Requires `faculties.delete` at `institution` scope (`super_admin`, `university_admin`).

### 6.2 `DepartmentPolicy`
- **`viewAny(User $user)`**: Allowed for all authenticated users in the institution; non-admins restricted to `active`.
- **`view(User $user, Department $department)`**: Same `institution_id`; inactive/archived visible only to `university_admin`, `academic_affairs_officer`, `faculty_admin` of `$department->faculty_id`, or `department_head` of `$department->id`.
- **`create(User $user, ?Faculty $faculty = null)`**: Requires `departments.create` at `institution`, matching `campus`, or `faculty` scope matching `$faculty->id` (`faculty_admin` can create departments inside their own faculty only).
- **`update(User $user, Department $department)`**: Requires `departments.update` AND scope covers `$department` (`institution`, parent `faculty_id`, or `department_head` for own `$department->id`; `department_head` cannot move `faculty_id` or archive their own department).
- **`delete(User $user, Department $department)`**: Requires `departments.delete` at `institution` or parent `faculty` scope.

---

## 7. Controllers, Routes & Error Codes

### 7.1 Routes (`app/Modules/Organization/routes.php`)

```php
Route::middleware(['auth:api', 'institution.context'])->group(function () {
    Route::get('faculties', [FacultyController::class, 'index']);
    Route::post('faculties', [FacultyController::class, 'store']);
    Route::get('faculties/{faculty:public_id}', [FacultyController::class, 'show']);
    Route::patch('faculties/{faculty:public_id}', [FacultyController::class, 'update']);
    Route::delete('faculties/{faculty:public_id}', [FacultyController::class, 'destroy']);

    Route::get('departments', [DepartmentController::class, 'index']);
    Route::post('departments', [DepartmentController::class, 'store']);
    Route::get('departments/{department:public_id}', [DepartmentController::class, 'show']);
    Route::patch('departments/{department:public_id}', [DepartmentController::class, 'update']);
    Route::delete('departments/{department:public_id}', [DepartmentController::class, 'destroy']);
});
```

### 7.2 Error Codes & Edge Cases

| HTTP | Error Code | Trigger / Edge Case |
|------|------------|---------------------|
| `401` | `UNAUTHENTICATED` | Missing, expired, or revoked/blacklisted JWT |
| `403` | `FORBIDDEN_ORG_SCOPE` | `faculty_admin` attempting to update another faculty or create a department under another faculty; `department_head` attempting to edit sibling department |
| `404` | `RESOURCE_NOT_FOUND` | Unknown ULID `public_id` OR record belongs to a different institution (concealed via `ScopedToInstitution`) |
| `409` | `ORG_DUPLICATE_CODE` | Concurrent create/update hitting unique `(institution_id, code)` or `(faculty_id, code)` |
| `409` | `ORG_RESOURCE_IN_USE` | Attempting `DELETE` or `status=archived` on a faculty with active departments or a department with active programs/students/employees/courses |
| `422` | `ORG_CROSS_INSTITUTION_REFERENCE` | `campus_id` or `faculty_id` belongs to a different institution |
| `422` | `ORG_PARENT_INACTIVE` | Creating a department under an `archived` faculty |
| `422` | `ORG_INVALID_STATE_TRANSITION` | Invalid `OrganizationUnitStatus` transition |
