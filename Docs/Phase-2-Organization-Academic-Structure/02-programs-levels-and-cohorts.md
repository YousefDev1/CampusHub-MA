# Task 02: Programs, Academic Levels & Academic Cohorts

**Module:** `App\Modules\Organization`  
**Tables:** `programs`, `academic_levels`, `academic_cohorts`  
**Endpoints:**  
- `GET/POST /api/v1/programs`, `GET/PATCH /api/v1/programs/{programId}`  
- `GET/POST /api/v1/academic-levels`, `GET/PATCH /api/v1/academic-levels/{academicLevelId}`  
- `GET/POST /api/v1/academic-cohorts`, `GET/PATCH /api/v1/academic-cohorts/{cohortId}`

---

## 1. Database Migrations

### 1.1 `programs` Migration

File: `database/migrations/2026_01_02_000003_create_programs_table.php`

| Column | Type | Nullable | Default | Constraints / Notes |
|--------|------|----------|---------|---------------------|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`, ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`, `ON UPDATE CASCADE`) |
| `department_id` | `BIGINT UNSIGNED` | NO | — | FK → `departments.id` (`ON DELETE RESTRICT`, `ON UPDATE CASCADE`) |
| `code` | `VARCHAR(32)` | NO | — | e.g., `BSC-CS`, `MSC-AI`, `DIPL-SE` |
| `name` | `VARCHAR(200)` | NO | — | Official academic program title |
| `award_type` | `VARCHAR(32)` | NO | — | `AwardType` enum (`certificate`, `diploma`, `associate`, `bachelor`, `master`, `doctorate`, `non_degree`) |
| `duration_value` | `SMALLINT UNSIGNED` | NO | — | Numeric duration (e.g., `4`, `8`, `2`) |
| `duration_unit` | `VARCHAR(16)` | NO | `'years'` | `DurationUnit` enum (`years`, `terms`, `months`) |
| `total_required_credits` | `DECIMAL(6,2)` | YES | `NULL` | Minimum graduation credits (`DECIMAL`, never `FLOAT`) |
| `status` | `VARCHAR(24)` | NO | `'active'` | `ProgramStatus` enum (`draft`, `active`, `discontinued`, `archived`) |
| `created_at` | `TIMESTAMP(6)` | NO | — | UTC |
| `updated_at` | `TIMESTAMP(6)` | NO | — | UTC |

**Indexes & Unique Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_programs_public_id (public_id)`
- `UNIQUE uq_programs_institution_code (institution_id, code)`
- `INDEX idx_programs_inst_dept_status (institution_id, department_id, status)`
- `INDEX idx_programs_inst_award_status (institution_id, award_type, status)`

---

### 1.2 `academic_levels` Migration

File: `database/migrations/2026_01_02_000004_create_academic_levels_table.php`

| Column | Type | Nullable | Default | Constraints / Notes |
|--------|------|----------|---------|---------------------|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`, ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`, `ON UPDATE CASCADE`) |
| `code` | `VARCHAR(32)` | NO | — | e.g., `L1`, `L2`, `FRESHMAN`, `GRAD_1` |
| `name` | `VARCHAR(120)` | NO | — | Display label (e.g., `Level 100 / First Year`) |
| `sequence` | `SMALLINT UNSIGNED` | NO | — | Ordering integer (`1..N`); never assume fixed 4 levels (§6.2) |
| `status` | `VARCHAR(24)` | NO | `'active'` | `AcademicLevelStatus` (`active`, `inactive`) |
| `created_at` | `TIMESTAMP(6)` | NO | — | UTC |
| `updated_at` | `TIMESTAMP(6)` | NO | — | UTC |

**Indexes & Unique Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_academic_levels_public_id (public_id)`
- `UNIQUE uq_academic_levels_inst_code (institution_id, code)`
- `UNIQUE uq_academic_levels_inst_sequence (institution_id, sequence)` — guarantees deterministic progression order without ties.
- `INDEX idx_academic_levels_inst_status_seq (institution_id, status, sequence)`

---

### 1.3 `academic_cohorts` Migration

File: `database/migrations/2026_01_02_000005_create_academic_cohorts_table.php`

| Column | Type | Nullable | Default | Constraints / Notes |
|--------|------|----------|---------|---------------------|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`, ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`, `ON UPDATE CASCADE`) |
| `program_id` | `BIGINT UNSIGNED` | NO | — | FK → `programs.id` (`ON DELETE RESTRICT`, `ON UPDATE CASCADE`) |
| `admission_year` | `SMALLINT UNSIGNED` | NO | — | 4-digit year (e.g., `2026`) |
| `cohort_code` | `VARCHAR(48)` | NO | — | Unique code within program (e.g., `BSC-CS-2026`) |
| `name` | `VARCHAR(180)` | YES | `NULL` | Optional descriptive label (e.g., `CS Class of 2030`) |
| `status` | `VARCHAR(24)` | NO | `'active'` | `CohortStatus` (`planned`, `active`, `graduated`, `archived`) |
| `created_at` | `TIMESTAMP(6)` | NO | — | UTC |
| `updated_at` | `TIMESTAMP(6)` | NO | — | UTC |

**Indexes & Unique Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_academic_cohorts_public_id (public_id)`
- `UNIQUE uq_academic_cohorts_program_code (program_id, cohort_code)`
- `INDEX idx_academic_cohorts_inst_prog_year (institution_id, program_id, admission_year)`
- `INDEX idx_academic_cohorts_inst_status (institution_id, status)`

---

## 2. Enums & Models

### 2.1 Enums (`app/Modules/Organization/Domain/Enums/`)

- **`AwardType` (`string`):** `certificate`, `diploma`, `associate`, `bachelor`, `master`, `doctorate`, `non_degree`
- **`DurationUnit` (`string`):** `years`, `terms`, `months`
- **`ProgramStatus` (`string`):** `draft`, `active`, `discontinued` (accepts no new cohorts, existing students continue), `archived`
  - Valid transitions: `draft → active | archived`, `active → discontinued | archived`, `discontinued → active | archived`, `archived → discontinued`.
- **`AcademicLevelStatus` (`string`):** `active`, `inactive`
- **`CohortStatus` (`string`):** `planned`, `active`, `graduated`, `archived`
  - Valid transitions: `planned → active | archived`, `active → graduated | archived`, `graduated → archived`.

### 2.2 `Program` Model
- **Traits:** `HasFactory`, `HasPublicId`, `ScopedToInstitution`
- **`$fillable`:** `['institution_id', 'department_id', 'code', 'name', 'award_type', 'duration_value', 'duration_unit', 'total_required_credits', 'status']`
- **`casts()`:**
  - `'award_type' => AwardType::class`
  - `'duration_unit' => DurationUnit::class`
  - `'duration_value' => 'integer'`
  - `'total_required_credits' => 'decimal:2'`
  - `'status' => ProgramStatus::class`
- **Relationships:**
  - `institution(): BelongsTo` → `Institution::class`
  - `department(): BelongsTo` → `Department::class`
  - `cohorts(): HasMany` → `AcademicCohort::class`
- **Scopes:**
  - `scopeActive($q)` → `where('programs.status', ProgramStatus::ACTIVE)`
  - `scopeForInstitution($q, int $institutionId)`
  - `scopeForDepartment($q, int $departmentId)`
  - `scopeWithRole($q, User $user, ?string $roleCode = null)` → `university_admin`/`academic_affairs_officer` see all in institution; `faculty_admin` sees programs in departments under assigned faculties; `department_head` sees programs in assigned departments; `student`/`instructor` see `active()` programs in institution.

### 2.3 `AcademicLevel` Model
- **Traits:** `HasFactory`, `HasPublicId`, `ScopedToInstitution`
- **`$fillable`:** `['institution_id', 'code', 'name', 'sequence', 'status']`
- **`casts()`:** `'sequence' => 'integer'`, `'status' => AcademicLevelStatus::class`
- **Scopes:** `scopeActive($q)`, `scopeOrdered($q)` (`orderBy('sequence')`), `scopeForInstitution($q, int $institutionId)`, `scopeWithRole($q, User $user, ?string $roleCode = null)`.

### 2.4 `AcademicCohort` Model
- **Traits:** `HasFactory`, `HasPublicId`, `ScopedToInstitution`
- **`$fillable`:** `['institution_id', 'program_id', 'admission_year', 'cohort_code', 'name', 'status']`
- **`casts()`:** `'admission_year' => 'integer'`, `'status' => CohortStatus::class`
- **Relationships:** `institution(): BelongsTo`, `program(): BelongsTo`
- **Scopes:** `scopeActive($q)` (`whereIn('status', [CohortStatus::PLANNED, CohortStatus::ACTIVE])` or `CohortStatus::ACTIVE`), `scopeForInstitution($q, int $institutionId)`, `scopeWithRole($q, User $user, ?string $roleCode = null)` (mirrors `Program` faculty/department scoping via `program.department`).

---

## 3. Application Services

### 3.1 `ProgramService`
1. **`list(User $actor, array $filters, int $perPage)`**:
   - Eager-load `department:id,public_id,faculty_id,code,name` and `department.faculty:id,public_id,code,name`.
   - Allowlisted filters: `department_id`, `faculty_id`, `award_type`, `status`, `search`.
   - Allowlisted sorts: `name`, `code`, `award_type`, `created_at`.
2. **`create(User $actor, array $validated): Program`**:
   - Inside `DB::transaction()`: resolve `Department` by `public_id`, verify `institution_id` match and `department.status === ACTIVE` (reject `archived` department with `422 ORG_PARENT_INACTIVE`).
   - Verify policy scope on `$department` (`faculty_admin` or `department_head` within own org branch if granted `programs.create`).
   - Normalize `code` uppercase; create `Program`; log audit + invalidate cache.
3. **`update(User $actor, Program $program, array $validated): Program`**:
   - Inside `DB::transaction()`: if `department_id` changes, verify institution match, active target department, and institution-level authority.
   - Validate `ProgramStatus` transitions: cannot move to `archived` if `academic_cohorts` with status `active` exist (`409 ORG_RESOURCE_IN_USE`).
   - Record before/after audit log + invalidate cache.

### 3.2 `AcademicLevelService`
1. **`list(User $actor, array $filters, int $perPage)`**: default sort `sequence asc`.
2. **`create(User $actor, array $validated): AcademicLevel`**:
   - Inside `DB::transaction()`: lock institution level rows or catch unique `(institution_id, sequence)` / `(institution_id, code)` violations and map cleanly to `409 ORG_DUPLICATE_SEQUENCE` / `409 ORG_DUPLICATE_CODE`.
3. **`update(User $actor, AcademicLevel $level, array $validated): AcademicLevel`**:
   - If deactivating (`inactive`), verify no active students have `current_level_id = $level->id` (`409 ORG_RESOURCE_IN_USE`).
   - If `sequence` changes, validate uniqueness inside transaction.

### 3.3 `AcademicCohortService`
1. **`list(User $actor, array $filters, int $perPage)`**: filters `program_id`, `department_id`, `admission_year`, `status`, `search`; sort `admission_year`, `cohort_code`, `created_at`.
2. **`create(User $actor, array $validated): AcademicCohort`**:
   - Inside `DB::transaction()`: resolve `Program` by `public_id`.
   - Reject if `$program->status` is `DISCONTINUED` or `ARCHIVED` (`422 ORG_PROGRAM_NOT_ADMITTING`) — discontinued programs cannot admit new cohorts.
   - Default `cohort_code` if omitted: `"{$program->code}-{$admissionYear}"`.
   - Persist, audit log, invalidate cache.
3. **`update(User $actor, AcademicCohort $cohort, array $validated): AcademicCohort`**:
   - Validate `CohortStatus::canTransitionTo()`; record audit log.

---

## 4. Form Request Validation

### 4.1 Programs (`StoreProgramRequest`, `UpdateProgramRequest`, `IndexProgramRequest`)
- `department_id`: `['required', 'string', 'size:26', Rule::exists('departments', 'public_id')->where('institution_id', $institutionId)]`
- `code`: `['required', 'string', 'min:2', 'max:32', 'regex:/^[A-Za-z0-9_-]+$/', Rule::unique('programs', 'code')->where('institution_id', $institutionId)]`
- `name`: `['required', 'string', 'min:2', 'max:200']`
- `award_type`: `['required', Rule::enum(AwardType::class)]`
- `duration_value`: `['required', 'integer', 'min:1', 'max:120']`
- `duration_unit`: `['required', Rule::enum(DurationUnit::class)]`
- `total_required_credits`: `['nullable', 'numeric', 'min:0', 'max:999.99', 'decimal:0,2']`
- `status`: `['sometimes', Rule::enum(ProgramStatus::class)]`

### 4.2 Academic Levels (`StoreAcademicLevelRequest`, `UpdateAcademicLevelRequest`)
- `code`: `['required', 'string', 'min:1', 'max:32', 'regex:/^[A-Za-z0-9_-]+$/', Rule::unique('academic_levels', 'code')->where('institution_id', $institutionId)]`
- `name`: `['required', 'string', 'min:2', 'max:120']`
- `sequence`: `['required', 'integer', 'min:1', 'max:100', Rule::unique('academic_levels', 'sequence')->where('institution_id', $institutionId)]`
- `status`: `['sometimes', Rule::enum(AcademicLevelStatus::class)]`

### 4.3 Academic Cohorts (`StoreAcademicCohortRequest`, `UpdateAcademicCohortRequest`)
- `program_id`: `['required', 'string', 'size:26', Rule::exists('programs', 'public_id')->where('institution_id', $institutionId)]`
- `admission_year`: `['required', 'integer', 'min:1950', 'max:2100']`
- `cohort_code`: `['sometimes', 'string', 'min:2', 'max:48', 'regex:/^[A-Za-z0-9_-]+$/']` (uniqueness per `program_id` checked after resolving `program_id`)
- `name`: `['nullable', 'string', 'max:180']`
- `status`: `['sometimes', Rule::enum(CohortStatus::class)->only([CohortStatus::PLANNED, CohortStatus::ACTIVE])]` (on create)

---

## 5. API Resources & Response Shapes

### 5.1 `ProgramResource`
```json
{
  "data": {
    "id": "01JDM9A1111111111111111111",
    "code": "BSC-CS",
    "name": "Bachelor of Science in Computer Science",
    "award_type": "bachelor",
    "duration_value": 4,
    "duration_unit": "years",
    "total_required_credits": "132.00",
    "status": "active",
    "department": {
      "id": "01JDM8Z9M9P1Q2R3S4T5U6V7W8",
      "code": "CS",
      "name": "Department of Computer Science",
      "faculty": {
        "id": "01JDM8Z9K2X4A7B3C5D6E7F8G9",
        "code": "ENG",
        "name": "Faculty of Engineering"
      }
    },
    "created_at": "2026-01-10T09:10:00Z",
    "updated_at": "2026-01-10T09:10:00Z"
  },
  "meta": {
    "request_id": "01JDM91234567890ABCDEFGHJM",
    "timestamp": "2026-11-27T01:45:02Z"
  }
}
```
> Notice `total_required_credits` is serialized as string `"132.00"` (or exact decimal string) to preserve fixed-point precision across Kotlin/Retrofit DTOs without floating-point drift.

### 5.2 `AcademicLevelResource`
```json
{
  "data": {
    "id": "01JDM9B2222222222222222222",
    "code": "L1",
    "name": "Year 1 / Level 100",
    "sequence": 1,
    "status": "active",
    "created_at": "2026-01-10T09:12:00Z",
    "updated_at": "2026-01-10T09:12:00Z"
  }
}
```

### 5.3 `AcademicCohortResource`
```json
{
  "data": {
    "id": "01JDM9C3333333333333333333",
    "cohort_code": "BSC-CS-2026",
    "name": "CS Fall 2026 Intake",
    "admission_year": 2026,
    "status": "active",
    "program": {
      "id": "01JDM9A1111111111111111111",
      "code": "BSC-CS",
      "name": "Bachelor of Science in Computer Science"
    },
    "created_at": "2026-08-15T10:00:00Z",
    "updated_at": "2026-08-15T10:00:00Z"
  }
}
```

---

## 6. Policy Authorization Rules

- **`ProgramPolicy`:**
  - `viewAny`, `view`: All authenticated institution users can view `active` programs (`discontinued` visible to enrolled students/advisors + admins; `draft`/`archived` visible only to `university_admin`, `academic_affairs_officer`, scoped `faculty_admin`, scoped `department_head`).
  - `create`, `update`: `university_admin`, `academic_affairs_officer` (institution scope); `faculty_admin` (programs in departments inside assigned faculty); `department_head` (update metadata of programs in assigned department only; cannot change `department_id` or `status = archived`).
- **`AcademicLevelPolicy`:**
  - `viewAny`, `view`: All authenticated institution users (`active` only for non-admins).
  - `create`, `update`: Institution-scoped `university_admin`, `academic_affairs_officer`, `super_admin` only. `faculty_admin` and `department_head` are read-only on institution-wide levels.
- **`AcademicCohortPolicy`:**
  - `viewAny`, `view`: Staff (`university_admin`, `academic_affairs_officer`, `student_affairs_officer`, scoped `faculty_admin`, scoped `department_head`); students can view only their own assigned cohort or active catalog summaries where permitted.
  - `create`, `update`: `university_admin`, `academic_affairs_officer`, `student_affairs_officer`, scoped `faculty_admin`, scoped `department_head` (within their respective `faculty` / `department` subtree).

---

## 7. Error Codes & Edge Cases

| HTTP | Error Code | Trigger / Edge Case |
|------|------------|---------------------|
| `403` | `FORBIDDEN_ORG_SCOPE` | `department_head` creating/updating program or cohort for a different department; `faculty_admin` editing `academic_levels` |
| `404` | `RESOURCE_NOT_FOUND` | Unknown ULID or cross-institution record |
| `409` | `ORG_DUPLICATE_CODE` | Duplicate `program.code`, `academic_level.code`, or `cohort_code` |
| `409` | `ORG_DUPLICATE_SEQUENCE` | Duplicate `academic_levels.sequence` within institution |
| `409` | `ORG_RESOURCE_IN_USE` | Archiving program with active cohorts/students, or deactivating level assigned to active students |
| `422` | `ORG_PROGRAM_NOT_ADMITTING` | Creating an `AcademicCohort` under a `discontinued` or `archived` program |
| `422` | `ORG_PARENT_INACTIVE` | Creating a `Program` under an `archived` department |
| `422` | `ORG_INVALID_STATE_TRANSITION` | Invalid `ProgramStatus` or `CohortStatus` transition |
