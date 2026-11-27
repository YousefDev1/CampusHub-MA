# Task 03: Academic Years & Terms

**Module:** `App\Modules\Organization`  
**Tables:** `academic_years`, `terms`  
**Endpoints:**  
- `GET/POST /api/v1/academic-years`, `GET/PATCH /api/v1/academic-years/{academicYearId}`, `POST /api/v1/academic-years/{academicYearId}/transition`  
- `GET/POST /api/v1/terms`, `GET/PATCH /api/v1/terms/{termId}`, `POST /api/v1/terms/{termId}/transition`

---

## 1. Database Migrations

### 1.1 `academic_years` Migration

File: `database/migrations/2026_01_02_000006_create_academic_years_table.php`

| Column | Type | Nullable | Default | Constraints / Notes |
|--------|------|----------|---------|---------------------|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`, ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`, `ON UPDATE CASCADE`) |
| `code` | `VARCHAR(32)` | NO | — | Stable identifier (e.g., `AY2026-2027`) |
| `name` | `VARCHAR(120)` | NO | — | Display label (e.g., `2026–2027 Academic Year`) — never a PK (§6.2) |
| `starts_on` | `DATE` | NO | — | Calendar start date in institution timezone |
| `ends_on` | `DATE` | NO | — | Calendar end date (`ends_on > starts_on`) |
| `status` | `VARCHAR(24)` | NO | `'draft'` | `AcademicYearStatus` (`draft`, `active`, `closed`, `archived`) |
| `created_at` | `TIMESTAMP(6)` | NO | — | UTC |
| `updated_at` | `TIMESTAMP(6)` | NO | — | UTC |

**Indexes & Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_academic_years_public_id (public_id)`
- `UNIQUE uq_academic_years_inst_code (institution_id, code)`
- `INDEX idx_academic_years_inst_status_dates (institution_id, status, starts_on, ends_on)`
- MySQL `CHECK (ends_on > starts_on)` (via raw `DB::statement` on MySQL 8.0.16+ in migration).

---

### 1.2 `terms` Migration

File: `database/migrations/2026_01_02_000007_create_terms_table.php`

| Column | Type | Nullable | Default | Constraints / Notes |
|--------|------|----------|---------|---------------------|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`, ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`, `ON UPDATE CASCADE`) |
| `academic_year_id` | `BIGINT UNSIGNED` | NO | — | FK → `academic_years.id` (`ON DELETE RESTRICT`, `ON UPDATE CASCADE`) |
| `code` | `VARCHAR(32)` | NO | — | e.g., `2026-FALL`, `2027-SPRING`, `2027-SUMMER` |
| `name` | `VARCHAR(120)` | NO | — | Display label (e.g., `Fall 2026`) |
| `sequence` | `SMALLINT UNSIGNED` | NO | — | Order within the academic year (`1..N`, no fixed 2-semester assumption §6.2) |
| `starts_on` | `DATE` | NO | — | Term start date |
| `ends_on` | `DATE` | NO | — | Term end date |
| `registration_starts_at` | `DATETIME(6)` | YES | `NULL` | UTC timestamp |
| `registration_ends_at` | `DATETIME(6)` | YES | `NULL` | UTC timestamp |
| `add_drop_starts_at` | `DATETIME(6)` | YES | `NULL` | UTC timestamp |
| `add_drop_ends_at` | `DATETIME(6)` | YES | `NULL` | UTC timestamp |
| `grade_publication_enabled` | `BOOLEAN` | NO | `false` | Controls whether instructors/approvers may publish grades for this term |
| `status` | `VARCHAR(24)` | NO | `'draft'` | `TermStatus` (`draft`, `registration_open`, `active`, `grading`, `closed`, `archived`) |
| `created_at` | `TIMESTAMP(6)` | NO | — | UTC |
| `updated_at` | `TIMESTAMP(6)` | NO | — | UTC |

**Indexes & Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_terms_public_id (public_id)`
- `UNIQUE uq_terms_inst_code (institution_id, code)`
- `UNIQUE uq_terms_year_sequence (academic_year_id, sequence)`
- `INDEX idx_terms_inst_status_dates (institution_id, status, starts_on, ends_on)`
- `INDEX idx_terms_year_status (academic_year_id, status)`
- `INDEX idx_terms_inst_reg_window (institution_id, registration_starts_at, registration_ends_at)` — supports Phase 3 active registration window queries.
- MySQL `CHECK (ends_on > starts_on)`.

---

## 2. State Machines & Models

### 2.1 `AcademicYearStatus` State Machine

```mermaid
stateDiagram-v2
    [*] --> draft
    draft --> active : activate
    active --> closed : close
    closed --> archived : archive
    draft --> archived : archive
```

- **`draft` → `active`:** Only one `active` academic year per institution by default (enforced transactionally via `SELECT ... FOR UPDATE` on `academic_years` rows for the institution, unless `platform_settings` key `calendar.allow_multiple_active_years` is explicitly `true`).
- **`active` → `closed`:** Requires no terms in `draft`, `registration_open`, `active`, or `grading` state.
- **`closed` / `draft` → `archived`:** Terminal read-only state.

### 2.2 `TermStatus` State Machine

```mermaid
stateDiagram-v2
    [*] --> draft
    draft --> registration_open : open_registration
    draft --> active : activate
    registration_open --> active : activate
    active --> grading : start_grading
    grading --> closed : close
    closed --> archived : archive
    draft --> archived : archive
```

> Direct `PATCH /terms/{termId}` **NEVER** modifies `status`. All lifecycle changes must go through `POST /terms/{termId}/transition` (and `POST /academic-years/{academicYearId}/transition`).

### 2.3 `AcademicYear` & `Term` Models

- Both models use `HasFactory`, `HasPublicId`, `ScopedToInstitution`.
- **`AcademicYear` casts:** `'starts_on' => 'date'`, `'ends_on' => 'date'`, `'status' => AcademicYearStatus::class`.
- **`Term` casts:**
  - `'sequence' => 'integer'`
  - `'starts_on' => 'date'`, `'ends_on' => 'date'`
  - `'registration_starts_at' => 'immutable_datetime'`, `'registration_ends_at' => 'immutable_datetime'`
  - `'add_drop_starts_at' => 'immutable_datetime'`, `'add_drop_ends_at' => 'immutable_datetime'`
  - `'grade_publication_enabled' => 'boolean'`
  - `'status' => TermStatus::class`
- **Model Scopes (both models):**
  - `scopeActive(Builder $q)` → `AcademicYear`: `status = active`; `Term`: `whereIn('status', [TermStatus::REGISTRATION_OPEN, TermStatus::ACTIVE, TermStatus::GRADING])`
  - `scopeForInstitution(Builder $q, int $institutionId)`
  - `scopeWithRole(Builder $q, User $user, ?string $roleCode = null)` → Admin/academic-affairs roles see all statuses including `draft` and `archived`; all other roles see non-draft, non-archived terms/years (`registration_open`, `active`, `grading`, `closed`).
- **Pure Domain Predicates on `Term`:**
  - `isRegistrationOpenAt(CarbonImmutable $now): bool`: checks `in_array($this->status, [TermStatus::REGISTRATION_OPEN, TermStatus::ACTIVE], true)` and `$now->betweenIncluded($this->registration_starts_at, $this->registration_ends_at)` when window is configured.
  - `isAddDropOpenAt(CarbonImmutable $now): bool`: checks `status === TermStatus::ACTIVE` (or `REGISTRATION_OPEN`) and `$now->betweenIncluded($this->add_drop_starts_at, $this->add_drop_ends_at)`.

---

## 3. Application Services (Step-by-Step Logic)

### 3.1 `AcademicYearService`

1. **`create(User $actor, array $validated): AcademicYear`**
   - Wrap in `DB::transaction()`.
   - Lock existing `academic_years` for `$institutionId` (`lockForUpdate()`).
   - Check date overlap against existing non-archived academic years: `existing.starts_on <= new.ends_on AND existing.ends_on >= new.starts_on`. If overlap exists → `409 ORG_DATE_RANGE_OVERLAP`.
   - Create with `status = AcademicYearStatus::DRAFT`.
   - Record `AuditLogger::log('academic_year.created', ...)`, invalidate calendar cache.

2. **`update(User $actor, AcademicYear $year, array $validated): AcademicYear`**
   - Reject edits if `$year->status === AcademicYearStatus::ARCHIVED` (`422 ORG_IMMUTABLE_ARCHIVED_RECORD`).
   - If `starts_on` or `ends_on` changes:
     - Verify non-overlap with sibling non-archived academic years.
     - Verify all child `terms` still fall inside `[starts_on, ends_on]`; otherwise throw `422 ORG_TERM_OUTSIDE_ACADEMIC_YEAR`.
   - Persist, audit log, invalidate cache.

3. **`transition(User $actor, AcademicYear $year, AcademicYearStatus $targetStatus, ?string $reason = null): AcademicYear`**
   - Wrap in `DB::transaction()`.
   - Lock `$year` row (`lockForUpdate()`).
   - Check `$year->status->canTransitionTo($targetStatus)` → else `422 ORG_INVALID_STATE_TRANSITION`.
   - If `$targetStatus === AcademicYearStatus::ACTIVE`:
     - Lock all institution academic years and verify no other `active` academic year exists (unless `calendar.allow_multiple_active_years` setting is enabled); if conflict → `409 ORG_ACTIVE_YEAR_EXISTS`.
   - If `$targetStatus === AcademicYearStatus::CLOSED`:
     - Check `$year->terms()->whereNotIn('status', [TermStatus::CLOSED, TermStatus::ARCHIVED])->exists()`; if true → `409 ORG_OPEN_TERMS_EXIST`.
   - Update status, record `AuditLogger::log('academic_year.transitioned', ...)`, write `OutboxEvent` (`organization.academic_year.transitioned`), invalidate cache.

### 3.2 `TermService`

1. **`create(User $actor, array $validated): Term`**
   - Wrap in `DB::transaction()`.
   - Resolve `AcademicYear` by `public_id`; lock year row (`lockForUpdate()`).
   - Reject if `$year->status` is `CLOSED` or `ARCHIVED` (`422 ORG_PARENT_INACTIVE`).
   - Validate term dates lie within academic year: `$startsOn >= $year->starts_on && $endsOn <= $year->ends_on` (`422 ORG_TERM_OUTSIDE_ACADEMIC_YEAR`).
   - Validate no date overlap with existing non-archived terms in the same `academic_year_id` (`409 ORG_DATE_RANGE_OVERLAP`).
   - Validate window chronology (when provided):
     - `registration_starts_at < registration_ends_at`
     - `add_drop_starts_at < add_drop_ends_at`
     - `add_drop_starts_at >= registration_starts_at` (add/drop cannot start before registration opens)
   - Create `Term` in `TermStatus::DRAFT`, audit log, invalidate cache.

2. **`update(User $actor, Term $term, array $validated): Term`**
   - Reject edits if `$term->status === ARCHIVED` (`422 ORG_IMMUTABLE_ARCHIVED_RECORD`).
   - If `$term->status === CLOSED`, allow only `grade_publication_enabled` flag updates by elevated authority or reject structural date edits (`422 ORG_TERM_CLOSED`).
   - Re-verify academic year containment, sibling overlap, and window chronology.
   - Audit log + invalidate cache.

3. **`transition(User $actor, Term $term, TermStatus $targetStatus, ?string $reason = null): Term`**
   - Wrap in `DB::transaction()`.
   - Lock `$term` row and parent `$term->academicYear` row (`lockForUpdate()`).
   - Validate `$term->status->canTransitionTo($targetStatus)`.
   - Preconditions per target:
     - `REGISTRATION_OPEN`: parent `AcademicYear` must be `ACTIVE`; `registration_starts_at` and `registration_ends_at` must be set.
     - `ACTIVE`: parent `AcademicYear` must be `ACTIVE`. If institution enforces single active term (`!allow_multiple_active_terms`), ensure no other term is `ACTIVE` (`409 ORG_ACTIVE_TERM_EXISTS`).
     - `GRADING`: `grade_publication_enabled` or grading phase check; emits outbox event for Phase 4 Grades module.
     - `CLOSED`: emits outbox event so Phase 3/4 can reconcile pending enrollments/grades per policy.
   - Persist, audit log, write `OutboxEvent` (`organization.term.transitioned`), invalidate cache.

---

## 4. Form Request Validation

- **`StoreAcademicYearRequest` / `UpdateAcademicYearRequest`:**
  - `code`: `['required', 'string', 'min:2', 'max:32', 'regex:/^[A-Za-z0-9_-]+$/', Rule::unique('academic_years', 'code')->where('institution_id', $institutionId)]`
  - `name`: `['required', 'string', 'min:2', 'max:120']`
  - `starts_on`: `['required', 'date_format:Y-m-d']`
  - `ends_on`: `['required', 'date_format:Y-m-d', 'after:starts_on']`
  - `status`: `prohibited` on store/update (controlled via `/transition` only).
- **`TransitionAcademicYearRequest`:**
  - `target_status`: `['required', Rule::enum(AcademicYearStatus::class)]`
  - `reason`: `['nullable', 'string', 'max:500']`
- **`StoreTermRequest` / `UpdateTermRequest`:**
  - `academic_year_id`: `['required', 'string', 'size:26', Rule::exists('academic_years', 'public_id')->where('institution_id', $institutionId)]`
  - `code`, `name`, `sequence` (`integer|min:1|max:20`)
  - `starts_on` (`Y-m-d`), `ends_on` (`Y-m-d|after:starts_on`)
  - `registration_starts_at`, `registration_ends_at`: `['nullable', 'date']` (ISO 8601 parsed to UTC via `CarbonImmutable`; `registration_ends_at` must be `after:registration_starts_at`)
  - `add_drop_starts_at`, `add_drop_ends_at`: `['nullable', 'date']` (`add_drop_ends_at` must be `after:add_drop_starts_at`)
  - `grade_publication_enabled`: `['sometimes', 'boolean']`
  - `status`: `prohibited` (controlled via `/transition` only).
- **`TransitionTermRequest`:**
  - `target_status`: `['required', Rule::enum(TermStatus::class)]`
  - `reason`: `['nullable', 'string', 'max:500']`

---

## 5. API Resources & Response Shapes

### 5.1 `AcademicYearResource`
```json
{
  "data": {
    "id": "01JDM9D4444444444444444444",
    "code": "AY2026-2027",
    "name": "2026-2027 Academic Year",
    "starts_on": "2026-09-01",
    "ends_on": "2027-07-31",
    "status": "active",
    "institution_timezone": "Africa/Cairo",
    "terms_count": 3,
    "created_at": "2026-05-01T08:00:00Z",
    "updated_at": "2026-08-20T12:00:00Z"
  },
  "meta": {
    "request_id": "01JDM91234567890ABCDEFGHJN",
    "timestamp": "2026-11-27T01:45:03Z"
  }
}
```

### 5.2 `TermResource`
```json
{
  "data": {
    "id": "01JDM9E5555555555555555555",
    "code": "2026-FALL",
    "name": "Fall 2026",
    "sequence": 1,
    "starts_on": "2026-09-15",
    "ends_on": "2027-01-15",
    "registration_starts_at": "2026-08-25T06:00:00Z",
    "registration_ends_at": "2026-09-14T21:59:59Z",
    "add_drop_starts_at": "2026-09-15T06:00:00Z",
    "add_drop_ends_at": "2026-09-29T21:59:59Z",
    "is_registration_open": false,
    "is_add_drop_open": false,
    "grade_publication_enabled": true,
    "status": "active",
    "institution_timezone": "Africa/Cairo",
    "academic_year": {
      "id": "01JDM9D4444444444444444444",
      "code": "AY2026-2027",
      "name": "2026-2027 Academic Year"
    },
    "created_at": "2026-05-01T08:10:00Z",
    "updated_at": "2026-09-15T06:00:00Z"
  },
  "meta": {
    "request_id": "01JDM91234567890ABCDEFGHJO",
    "timestamp": "2026-11-27T01:45:04Z"
  }
}
```

---

## 6. Policy Authorization Rules

- **`AcademicYearPolicy` & `TermPolicy`:**
  - `viewAny`, `view`: All authenticated institution users can view non-draft/non-archived calendar records. Only `super_admin`, `university_admin`, and `academic_affairs_officer` can view `draft` or `archived` years/terms.
  - `create`, `update`, `transition`: Strictly institution-scoped `super_admin`, `university_admin`, and `academic_affairs_officer`. `faculty_admin`, `department_head`, `instructor`, and `student` receive `403`.

---

## 7. Error Codes & Edge Cases

| HTTP | Error Code | Trigger / Edge Case |
|------|------------|---------------------|
| `409` | `ORG_DATE_RANGE_OVERLAP` | New/updated Academic Year overlaps another non-archived year, or Term overlaps sibling term in the same year |
| `409` | `ORG_ACTIVE_YEAR_EXISTS` | Activating a second Academic Year when single active year policy applies |
| `409` | `ORG_ACTIVE_TERM_EXISTS` | Activating a second Term when single active term policy applies |
| `409` | `ORG_OPEN_TERMS_EXIST` | Attempting to close an Academic Year while child terms are still `draft`/`registration_open`/`active`/`grading` |
| `422` | `ORG_TERM_OUTSIDE_ACADEMIC_YEAR` | Term `starts_on`/`ends_on` falls outside parent Academic Year dates |
| `422` | `ORG_INVALID_WINDOW_RANGE` | `registration_ends_at <= registration_starts_at`, `add_drop_ends_at <= add_drop_starts_at`, or `add_drop_starts_at < registration_starts_at` |
| `422` | `ORG_INVALID_STATE_TRANSITION` | Illegal state transition on Academic Year or Term |
| `422` | `ORG_IMMUTABLE_ARCHIVED_RECORD` | Attempting to mutate an `archived` Academic Year or Term |
| `422` | `ORG_STATUS_FIELD_PROHIBITED` | Client sent `status` directly in `POST`/`PATCH` instead of using `/transition` |

**Edge Cases Handled:**
- **Concurrent Activation:** Two admins click "Activate Term" simultaneously → `SELECT ... FOR UPDATE` on parent year + institution terms prevents two active terms.
- **Timezone / DST Conversion:** Clients may submit ISO 8601 offsets (e.g., `+02:00`); `FormRequest` normalizes to UTC before DB storage and `TermResource` always outputs UTC `Z` plus `institution_timezone` (`Africa/Cairo`, etc.) so the Android app renders local campus times accurately.
- **Non-Standard Calendars:** `sequence` supports trimesters, quarters, or summer intensives without hard-coding 2 semesters.
