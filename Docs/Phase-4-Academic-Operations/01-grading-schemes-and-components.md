# Task 01: Grading Schemes & Components

**Module:** `App\Modules\Grades`  
**Tables:** `grading_schemes`, `grading_components`  
**Endpoints:** `GET /api/v1/grading-schemes`, `POST /api/v1/grading-schemes`, `GET /api/v1/grading-schemes/{schemeId}`, `PATCH /api/v1/grading-schemes/{schemeId}`, `PUT /api/v1/grading-schemes/{schemeId}/components`

---

## 1. Purpose & Domain Rules

A `GradingScheme` defines how a course offering's assessment scores aggregate into a final numeric score (`total_score`) and whether a student meets the passing threshold (`pass_threshold`). Grading schemes are institution-scoped, versioned, and composed of ordered `GradingComponent` rows whose weights **must sum to `100.00`** before a scheme can be activated or attached to a published gradebook.

### Key Business Rules
1. **No Universal Hardcoded Scale:** Every institution defines one or more grading schemes (e.g., `"Standard Lecture 40/60"`, `"Lab-Heavy 30/30/40"`, `"Pass/Fail Seminar"`).
2. **Weight Sum Invariant:** Before a scheme transitions to `active` (or when syncing components on an `active` scheme), the sum of `grading_components.weight` across all components in the scheme MUST equal `100.00` (using BCMath string arithmetic, tolerance `0.00`).
3. **Immutability Once Referenced by Grades:** If any `student_course_grades` row references `grading_scheme_id` (especially once `submitted`/`approved`/`published`), mutating weights, `max_score`, or `rounding_rule` in-place is forbidden (`409 GRADING_SCHEME_IN_USE`). Instead, administrators must clone/create a new version (`version + 1`).
4. **Precision:** All `weight`, `max_score`, and `pass_threshold` values use `DECIMAL(6,2)` — never `FLOAT` or `DOUBLE`.
5. **Lifecycle States (`GradingSchemeStatus`):** `draft` → `active` → `archived`.

---

## 2. Database Migrations

### 2.1 `grading_schemes`
**Migration:** `2026_04_01_000001_create_grading_schemes_table.php`

| Column | Type | Null | Default | Constraints / Notes |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary key |
| `public_id` | `CHAR(26)` | NO | — | ULID (`HasPublicId`), `UNIQUE` |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `name` | `VARCHAR(150)` | NO | — | Human-readable scheme name |
| `code` | `VARCHAR(50)` | NO | — | Scheme code (e.g. `STD_UG_100`) |
| `version` | `SMALLINT UNSIGNED` | NO | `1` | Monotonic version per `(institution_id, code)` |
| `status` | `VARCHAR(30)` | NO | `'draft'` | Backed by `GradingSchemeStatus` (`draft`, `active`, `archived`) |
| `rounding_rule` | `VARCHAR(30)` | NO | `'half_up_2'` | Backed by `RoundingRule` (`half_up_2`, `half_up_integer`, `ceiling_integer`, `truncate_2`) |
| `pass_threshold` | `DECIMAL(6,2)` | YES | `50.00` | Minimum `total_score` (0.00–100.00) to pass; `NULL` if pass/fail handled by letter band |
| `requires_approval` | `BOOLEAN` | NO | `true` | Whether `submitted` gradebooks require `approved` step before `published` |
| `created_by` | `BIGINT UNSIGNED` | NO | — | FK → `users.id` (`ON DELETE RESTRICT`) |
| `created_at` | `TIMESTAMP` | YES | `NULL` | UTC |
| `updated_at` | `TIMESTAMP` | YES | `NULL` | UTC |

**Indexes & Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_grading_schemes_public_id (public_id)`
- `UNIQUE uq_grading_schemes_inst_code_ver (institution_id, code, version)`
- `INDEX idx_grading_schemes_inst_status (institution_id, status)`
- `CHECK (pass_threshold IS NULL OR (pass_threshold >= 0.00 AND pass_threshold <= 100.00))` (MySQL 8.0.16+)

### 2.2 `grading_components`
**Migration:** `2026_04_01_000002_create_grading_components_table.php`

| Column | Type | Null | Default | Constraints / Notes |
| --- | --- | --- | --- | --- |
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary key |
| `public_id` | `CHAR(26)` | NO | — | ULID (`HasPublicId`), `UNIQUE` |
| `grading_scheme_id` | `BIGINT UNSIGNED` | NO | — | FK → `grading_schemes.id` (`ON DELETE CASCADE`) |
| `code` | `VARCHAR(40)` | NO | — | Short identifier (e.g., `MIDTERM`, `FINAL`, `LABS`) |
| `name` | `VARCHAR(120)` | NO | — | Display label |
| `weight` | `DECIMAL(6,2)` | NO | — | Percentage weight (`0.01` to `100.00`) |
| `max_score` | `DECIMAL(6,2)` | NO | `100.00` | Maximum raw score allowed during grade entry (`> 0.00`) |
| `sequence` | `SMALLINT UNSIGNED` | NO | `1` | Display/order sequence |
| `is_mandatory` | `BOOLEAN` | NO | `true` | Whether component score is required before gradebook submission |
| `created_at` | `TIMESTAMP` | YES | `NULL` | UTC |
| `updated_at` | `TIMESTAMP` | YES | `NULL` | UTC |

**Indexes & Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_grading_components_public_id (public_id)`
- `UNIQUE uq_grading_components_scheme_code (grading_scheme_id, code)`
- `UNIQUE uq_grading_components_scheme_seq (grading_scheme_id, sequence)`
- `INDEX idx_grading_components_scheme (grading_scheme_id)`
- `CHECK (weight > 0.00 AND weight <= 100.00)`
- `CHECK (max_score > 0.00)`

> **Note on `ON DELETE`:** `grading_components` uses `ON DELETE CASCADE` from `grading_schemes` because components have no independent existence outside an unused draft scheme. Once referenced by `student_component_grades`, `ON DELETE RESTRICT` on `grading_component_id` prevents deletion at the database level as well.

---

## 3. Domain Enums & Eloquent Models

### 3.1 PHP 8.3 Backed Enums
**Namespace:** `App\Modules\Grades\Domain\Enums`

- `GradingSchemeStatus: string`:
  - `DRAFT = 'draft'`
  - `ACTIVE = 'active'`
  - `ARCHIVED = 'archived'`
  - Helper `canTransitionTo(self $next): bool`: `draft -> [active, archived]`, `active -> [archived]`, `archived -> []`.
- `RoundingRule: string`:
  - `HALF_UP_2 = 'half_up_2'` (2 decimal places, standard half-up)
  - `HALF_UP_INTEGER = 'half_up_integer'` (nearest integer, `.5` rounds up)
  - `CEILING_INTEGER = 'ceiling_integer'` (round up to next integer)
  - `TRUNCATE_2 = 'truncate_2'` (truncate at 2 decimal places)

### 3.2 `GradingScheme` Model
**Path:** `app/Modules/Grades/Domain/Models/GradingScheme.php`
- **Traits:** `HasFactory`, `HasPublicId`, `ScopedToInstitution`
- **Fillable:** `institution_id`, `name`, `code`, `version`, `status`, `rounding_rule`, `pass_threshold`, `requires_approval`, `created_by`
- **Casts:**
  - `status` => `GradingSchemeStatus::class`
  - `rounding_rule` => `RoundingRule::class`
  - `pass_threshold` => `'decimal:2'`
  - `requires_approval` => `'boolean'`
  - `version` => `'integer'`
- **Relationships:**
  - `institution(): BelongsTo` (`Institution`)
  - `creator(): BelongsTo` (`User`, `created_by`)
  - `components(): HasMany` (`GradingComponent`, ordered by `sequence`)
  - `courseOfferings(): HasMany` (`CourseOffering`, `grading_scheme_id`)
  - `studentCourseGrades(): HasMany` (`StudentCourseGrade`)
- **Scopes:**
  - `scopeActive(Builder $q): Builder` → `where('status', GradingSchemeStatus::ACTIVE)`
  - `scopeForInstitution(Builder $q, int $institutionId): Builder` → `where('institution_id', $institutionId)`
  - `scopeWithCode(Builder $q, string $code): Builder` → `where('code', $code)`

### 3.3 `GradingComponent` Model
**Path:** `app/Modules/Grades/Domain/Models/GradingComponent.php`
- **Traits:** `HasFactory`, `HasPublicId`
- **Fillable:** `grading_scheme_id`, `code`, `name`, `weight`, `max_score`, `sequence`, `is_mandatory`
- **Casts:**
  - `weight` => `'decimal:2'`
  - `max_score` => `'decimal:2'`
  - `sequence` => `'integer'`
  - `is_mandatory` => `'boolean'`
- **Relationships:**
  - `gradingScheme(): BelongsTo` (`GradingScheme`)
  - `studentComponentGrades(): HasMany` (`StudentComponentGrade`)

---

## 4. Application Service (`GradingSchemeService`)

**Path:** `app/Modules/Grades/Application/Services/GradingSchemeService.php`

### 4.1 `listForInstitution(User $actor, array $filters): LengthAwarePaginator`
1. Resolve institution scope from `$actor` (and allowlisted filter `status`, `code`, `search`, `sort`).
2. Eager load `components` ordered by `sequence` and `withCount('courseOfferings')` to prevent N+1.
3. Paginate (`per_page` bounded 1–100, default 20).

### 4.2 `createScheme(User $actor, array $data): GradingScheme`
1. Wrap in `DB::transaction`.
2. Determine next `version`: query `MAX(version)` for `(institution_id, code)` with `lockForUpdate()`, default `1`.
3. Create `GradingScheme` in `draft` status (even if caller asks to activate later, components must be attached first unless inline `components` array is provided in creation payload).
4. If `$data['components']` is present, delegate to `syncComponentsInternal($scheme, $data['components'])`.
5. If `$data['activate'] === true`: validate weight sum equals `'100.00'` via `bccomp($sum, '100.00', 2) === 0`, transition to `active`.
6. Record `AuditLog` (`grading_scheme.created`).
7. Return `$scheme->load('components')`.

### 4.3 `updateScheme(User $actor, GradingScheme $scheme, array $data): GradingScheme`
1. Wrap in `DB::transaction` and lock `$scheme` row (`lockForUpdate()`).
2. Check if scheme is in use by any `student_course_grades` (or `course_offerings` in active/closed terms).
   - If in use and `$data` modifies `rounding_rule` or `pass_threshold`: throw `DomainConflictException('GRADING_SCHEME_IN_USE', 409)`.
3. If `$data['status']` is provided:
   - Validate via `GradingSchemeStatus::canTransitionTo()`.
   - If transitioning `draft -> active`, verify `components()->count() >= 1` and BCMath weight sum `=== '100.00'`; otherwise throw `BusinessRuleException('COMPONENT_WEIGHTS_INVALID', 422)`.
4. Persist changes, write `AuditLog` (`before_json`, `after_json`), return refreshed `$scheme->load('components')`.

### 4.4 `syncComponents(User $actor, GradingScheme $scheme, array $components): GradingScheme`
1. Wrap in `DB::transaction` and lock `$scheme` row (`lockForUpdate()`).
2. Reject if `$scheme->studentCourseGrades()->exists()` with `409 GRADING_SCHEME_IN_USE`.
3. Reject if `$scheme->status === GradingSchemeStatus::ARCHIVED` with `409 GRADING_SCHEME_ARCHIVED`.
4. Compute total weight with BCMath:
   ```php
   $totalWeight = '0.00';
   foreach ($components as $item) {
       $totalWeight = bcadd($totalWeight, number_format((float) $item['weight'], 2, '.', ''), 2);
   }
   ```
   - If `$scheme->status === GradingSchemeStatus::ACTIVE` and `bccomp($totalWeight, '100.00', 2) !== 0`, throw `BusinessRuleException('COMPONENT_WEIGHTS_INVALID', 422)`.
   - Even in `draft`, warn/require sum `<= 100.00` (and recommend exact `100.00` on `PUT .../components` so mobile/admin UI cannot leave broken active schemes; enforce `=== '100.00'` on `PUT .../components` directly).
5. Delete existing `grading_components` for `$scheme` and insert normalized rows with sequential `sequence` if omitted.
6. Write `AuditLog` (`grading_scheme.components_synced`).
7. Return `$scheme->load('components')`.

---

## 5. Form Request Validation Rules

### 5.1 `StoreGradingSchemeRequest`
- `name`: `['required', 'string', 'max:150']`
- `code`: `['required', 'string', 'max:50', 'regex:/^[A-Z0-9_]+$/']`
- `rounding_rule`: `['required', Rule::enum(RoundingRule::class)]`
- `pass_threshold`: `['nullable', 'numeric', 'min:0', 'max:100', 'decimal:0,2']`
- `requires_approval`: `['sometimes', 'boolean']`
- `activate`: `['sometimes', 'boolean']`
- `components`: `['required_if:activate,true', 'array', 'min:1', 'max:20']`
- `components.*.code`: `['required', 'string', 'max:40', 'distinct', 'regex:/^[A-Z0-9_]+$/']`
- `components.*.name`: `['required', 'string', 'max:120']`
- `components.*.weight`: `['required', 'numeric', 'gt:0', 'lte:100', 'decimal:0,2']`
- `components.*.max_score`: `['required', 'numeric', 'gt:0', 'lte:1000', 'decimal:0,2']`
- `components.*.sequence`: `['required', 'integer', 'min:1', 'distinct']`
- `components.*.is_mandatory`: `['sometimes', 'boolean']`

### 5.2 `UpdateGradingSchemeRequest`
- `name`: `['sometimes', 'string', 'max:150']`
- `rounding_rule`: `['sometimes', Rule::enum(RoundingRule::class)]`
- `pass_threshold`: `['sometimes', 'nullable', 'numeric', 'min:0', 'max:100', 'decimal:0,2']`
- `requires_approval`: `['sometimes', 'boolean']`
- `status`: `['sometimes', Rule::enum(GradingSchemeStatus::class)]`

### 5.3 `SyncGradingComponentsRequest`
- `components`: `['required', 'array', 'min:1', 'max:20']`
- Same `components.*` field rules as `StoreGradingSchemeRequest`, plus `withValidator` hook checking BCMath sum equals `'100.00'`.

---

## 6. API Resource Shapes

### `GradingSchemeResource`
```json
{
  "id": "01JDX9A2B3C4D5E6F7G8H9J0K1",
  "name": "Undergraduate Standard 40/60",
  "code": "UG_STD_100",
  "version": 1,
  "status": "active",
  "rounding_rule": "half_up_2",
  "pass_threshold": "50.00",
  "requires_approval": true,
  "is_locked": false,
  "components": [
    {
      "id": "01JDX9A2B3C4D5E6F7G8H9J0K2",
      "code": "COURSEWORK",
      "name": "Coursework & Quizzes",
      "weight": "20.00",
      "max_score": "20.00",
      "sequence": 1,
      "is_mandatory": true
    },
    {
      "id": "01JDX9A2B3C4D5E6F7G8H9J0K3",
      "code": "MIDTERM",
      "name": "Midterm Exam",
      "weight": "20.00",
      "max_score": "40.00",
      "sequence": 2,
      "is_mandatory": true
    },
    {
      "id": "01JDX9A2B3C4D5E6F7G8H9J0K4",
      "code": "FINAL",
      "name": "Final Exam",
      "weight": "60.00",
      "max_score": "100.00",
      "sequence": 3,
      "is_mandatory": true
    }
  ],
  "created_at": "2026-09-01T08:00:00Z",
  "updated_at": "2026-09-01T08:15:00Z"
}
```
> Note: Decimal values (`pass_threshold`, `weight`, `max_score`) are serialized as fixed-scale decimal strings (`"50.00"`) or verified numeric DTOs matching Android Kotlin serialization (`BigDecimal` / string-safe decimal) to prevent JSON IEEE-754 float drift.

---

## 7. Policy Authorization Rules (`GradingSchemePolicy`)

| Action | Allowed Roles & Organizational Scope |
| --- | --- |
| `viewAny` / `view` | `super_admin`, `university_admin`, `academic_affairs_officer` (institution scope); `faculty_admin`, `department_head`, `instructor`, `teaching_assistant` (same `institution_id`, active schemes or schemes used by their offerings). Students do **not** browse admin scheme catalogues directly (they receive scheme component breakdowns only through published grades). |
| `create` / `update` / `syncComponents` | `super_admin`, `university_admin`, `academic_affairs_officer` with `grading_schemes.manage` permission within matching `institution_id`. |
| `archive` | Same as `update`; cannot delete schemes referenced by `course_offerings` or `student_course_grades`. |

---

## 8. Error Codes & Edge Cases

| HTTP | Error Code | Trigger Condition |
| --- | --- | --- |
| `403` | `FORBIDDEN_SCOPE` | Actor lacks `grading_schemes.manage` or targets another institution's scheme |
| `404` | `RESOURCE_NOT_FOUND` | Unknown `public_id` or cross-tenant `ScopedToInstitution` concealment |
| `409` | `GRADING_SCHEME_IN_USE` | Attempting to modify weights/rules/components on a scheme already referenced by `student_course_grades` |
| `409` | `GRADING_SCHEME_ARCHIVED` | Attempting to sync components on an `archived` scheme |
| `409` | `INVALID_STATE_TRANSITION` | Illegal status transition (e.g., `archived -> active`) |
| `422` | `COMPONENT_WEIGHTS_INVALID` | Sum of component weights `!= 100.00` upon activation or component sync |
| `422` | `VALIDATION_ERROR` | Duplicate component codes/sequences, negative `max_score`, or invalid `rounding_rule` |

### Edge Cases
- **Scheme Cloning:** When an institution updates weights for a new semester while historical grades reference version 1, creating a scheme with the same `code` automatically increments `version` (`v2`) instead of mutating `v1`.
- **Component Max Score != Weight:** A Midterm can have `max_score = 40.00` and `weight = 20.00` (normalized contribution: `(score / max_score) * weight`). Task 02 documents the exact BCMath aggregation formula.
