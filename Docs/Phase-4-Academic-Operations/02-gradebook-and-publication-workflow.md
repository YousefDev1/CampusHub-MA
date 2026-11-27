# Task 02: Gradebook Entry & Publication Workflow

**Module:** `App\Modules\Grades`  
**Tables:** `student_course_grades`, `student_component_grades`, `grade_status_history`  
**Endpoints (7):**  
- `GET /api/v1/me/grades`  
- `GET /api/v1/course-offerings/{offeringId}/gradebook`  
- `PUT /api/v1/course-offerings/{offeringId}/gradebook/drafts`  
- `POST /api/v1/course-offerings/{offeringId}/gradebook/submit`  
- `POST /api/v1/course-offerings/{offeringId}/gradebook/approve`  
- `POST /api/v1/course-offerings/{offeringId}/gradebook/return`  
- `POST /api/v1/course-offerings/{offeringId}/gradebook/publish`

**Dependencies:** Task 01 (`grading_schemes`, `grading_components`), Phase 3 (`course_offerings`, `enrollments`, `course_instructors`)

---

## 1. Purpose & Lifecycle State Machine

Provides the authoritative per-enrollment gradebook and enforces the university grade lifecycle:
```
[draft] ──submit──► [submitted] ──approve──► [approved] ──publish──► [published] (IMMUTABLE)
   ▲                     │                       │
   └───────return────────┴────────return─────────┘ (requires reason)
```
*(If `grading_schemes.requires_approval === false`, `submitted` may transition directly to `published` by authorized publisher/instructor per institution setting.)*

**Strict Rules:**
1. **Unpublished Grade Isolation:** Students querying `/me/grades`, `/me/transcript`, or `/me/academic-progress` see **ONLY** rows where `status = 'published'`.
2. **Post-Publish Immutability:** Once `status === 'published'`, `GradebookService` and Eloquent model hooks forbid modifying `student_course_grades` or `student_component_grades` directly (`409 GRADE_ALREADY_PUBLISHED`); corrections must use Task 03's `grade_amendments` workflow.
3. **BCMath Arithmetic:** Weighted totals `(score / max_score) * weight` are summed using `bcadd`/`bcmul`/`bcdiv` (scale 6 intermediate, then rounded using `RoundingRule`), never PHP floats.

---

## 2. Database Migrations

### 2.1 `student_course_grades`
Migration: `2026_04_01_000003_create_student_course_grades_table.php` (also adds deferred FK `course_offerings.grading_scheme_id -> grading_schemes.id ON DELETE RESTRICT`).

| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE` (`uq_scg_public_id`); ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `enrollment_id` | `BIGINT UNSIGNED` | NO | — | `UNIQUE` (`uq_scg_enrollment`), FK → `enrollments.id` (`ON DELETE RESTRICT`) |
| `student_id` | `BIGINT UNSIGNED` | NO | — | Denormalized for fast student transcript index; FK → `students.id` (`ON DELETE RESTRICT`) |
| `course_offering_id` | `BIGINT UNSIGNED` | NO | — | FK → `course_offerings.id` (`ON DELETE RESTRICT`) |
| `grading_scheme_id` | `BIGINT UNSIGNED` | NO | — | FK → `grading_schemes.id` (`ON DELETE RESTRICT`) |
| `total_score` | `DECIMAL(6,2)` | YES | `NULL` | Computed weighted total (`0.00`–`100.00`) |
| `letter_grade` | `VARCHAR(8)` | YES | `NULL` | Resolved on publish/compute (e.g., `A`, `B+`, `W`) |
| `grade_points` | `DECIMAL(4,3)` | YES | `NULL` | Resolved per GPA scale (e.g., `4.000`, `3.700`) |
| `is_passed` | `BOOLEAN` | YES | `NULL` | Computed against `pass_threshold` |
| `status` | `VARCHAR(24)` | NO | `'draft'` | `GradeStatus`: `draft`, `submitted`, `approved`, `published` |
| `submitted_by` | `BIGINT UNSIGNED` | YES | `NULL` | FK → `users.id` (`ON DELETE RESTRICT`) |
| `submitted_at` | `DATETIME` | YES | `NULL` | UTC |
| `approved_by` | `BIGINT UNSIGNED` | YES | `NULL` | FK → `users.id` (`ON DELETE RESTRICT`) |
| `approved_at` | `DATETIME` | YES | `NULL` | UTC |
| `published_by` | `BIGINT UNSIGNED` | YES | `NULL` | FK → `users.id` (`ON DELETE RESTRICT`) |
| `published_at` | `DATETIME` | YES | `NULL` | UTC |
| `calculation_version` | `INT UNSIGNED` | NO | `1` | Incremented on recalculate / amendment |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC (**No `deleted_at`**) |

**Indexes:**
- `UNIQUE uq_scg_public_id (public_id)`
- `UNIQUE uq_scg_enrollment (enrollment_id)`
- `INDEX idx_scg_student_status_pub (student_id, status, published_at)` (critical for `/me/grades` & `/me/transcript`)
- `INDEX idx_scg_offering_status (course_offering_id, status)` (critical for instructor gradebook & workflow transitions)

### 2.2 `student_component_grades`
| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `student_course_grade_id` | `BIGINT UNSIGNED` | NO | — | FK → `student_course_grades.id` (`ON DELETE CASCADE`) |
| `grading_component_id` | `BIGINT UNSIGNED` | NO | — | FK → `grading_components.id` (`ON DELETE RESTRICT`) |
| `score` | `DECIMAL(6,2)` | YES | `NULL` | Raw score (`0.00` to `component.max_score`; `NULL` if missing/excused) |
| `feedback` | `TEXT` | YES | `NULL` | Optional component feedback |
| `entered_by` | `BIGINT UNSIGNED` | NO | — | FK → `users.id` (`ON DELETE RESTRICT`) |
| `updated_by` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `users.id` (`ON DELETE RESTRICT`) |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC |

**Indexes:** `UNIQUE uq_scpg_grade_component (student_course_grade_id, grading_component_id)`

### 2.3 `grade_status_history`
Append-only audit trail (`UPDATED_AT = null`):
- `id`, `institution_id` (`RESTRICT`), `student_course_grade_id` (`RESTRICT`), `from_status` (nullable), `to_status`, `actor_id` (`RESTRICT`), `reason` (`VARCHAR(500)` nullable), `created_at`.
- `INDEX idx_gsh_grade_time (student_course_grade_id, created_at)`

---

## 3. Enums & Models

- **`GradeStatus: string`**: `Draft = 'draft'`, `Submitted = 'submitted'`, `Approved = 'approved'`, `Published = 'published'`
- **`StudentCourseGrade`**: Traits `HasFactory`, `HasPublicId`, `ScopedToInstitution`. **Immutability guard** in `updating` event blocks non-amendment saves once original `status === Published`.
  - Scopes: `scopePublished(Builder $q)`, `scopeActive()`, `scopeForInstitution()`, `scopeForStudent(int $studentId)`.
- **`StudentComponentGrade`**: Traits `HasFactory`, `ScopedToInstitution`.

---

## 4. Application Service (`GradebookService`)

1. **`getGradebook(User $actor, CourseOffering $offering): array`**:
   - Authorizes instructor assigned to offering OR scoped academic staff.
   - Eager loads `gradingScheme.components`, `enrollments` (`enrolled` and `withdrawn` for historical clarity) with `student.user`, and `studentCourseGrade.componentGrades`.
2. **`saveDrafts(User $actor, CourseOffering $offering, array $entries): Collection`**:
   - Inside `DB::transaction()`:
     - Lock `CourseOffering` row and verify `grading_scheme_id` is set and `active` with component weights totaling `'100.00'`.
     - Verify every `enrollment_id` belongs to `$offering->id` and is `enrolled` or `completed` (`withdrawn` students cannot receive ordinary numeric passing grades unless explicitly configured).
     - Lock each `StudentCourseGrade` (`lockForUpdate()`); if any target grade has `status !== Draft`, throw `409 GRADEBOOK_LOCKED` (cannot edit after submission without returning to draft; cannot edit `published` ever).
     - Validate every `score` satisfies `'0.00' <= score <= component.max_score` via `bccomp()`.
     - Upsert `StudentComponentGrade`, recompute `total_score` using BCMath + `RoundingRule`, save `draft`.
     - Record `AuditLog` (`gradebook.drafts_saved`).
3. **`submit(User $actor, CourseOffering $offering): int`**:
   - Inside `DB::transaction()`:
     - Lock all `enrollments` (`enrolled`) and `student_course_grades` for `$offering->id`.
     - Verify every `enrolled` student has scores for all `is_mandatory = true` components (`422 MISSING_MANDATORY_COMPONENT_SCORES`).
     - Transition all `draft` rows → `submitted`, set `submitted_by`/`submitted_at`, write `GradeStatusHistory`, emit `OutboxEvent` (`gradebook.submitted`).
4. **`approve(User $actor, CourseOffering $offering, ?string $note)`** & **`returnToDraft(User $actor, CourseOffering $offering, string $reason)`**:
   - Enforces `GradebookPolicy::approve` (approver != submitter when separation-of-duties setting enabled) and transitions `submitted -> approved` or `submitted|approved -> draft`.
5. **`publish(User $actor, CourseOffering $offering): int`**:
   - Inside `DB::transaction()`:
     - Lock offering and grade rows. Verify all grade rows are in `approved` (or `submitted` if `!$scheme->requires_approval`). Idempotent if already `published`? Returns `409 GRADEBOOK_ALREADY_PUBLISHED`.
     - Resolve active `GpaPolicyVersion` for institution/program, compute `letter_grade`, `grade_points`, `is_passed` using BCMath.
     - Set `status = published`, `published_by`, `published_at = now('UTC')`.
     - Transition `enrollments.status` from `enrolled` → `completed` where appropriate and append `enrollment_status_history`.
     - Write `GradeStatusHistory`, `AuditLog` (`gradebook.published`), and **one** `OutboxEvent` (`grades.published`) containing `offering_public_id` (post-commit queued job fans out notifications in chunks of 500 and queues GPA standing calculation).

---

## 5. Form Requests, API Resources & Policies

- **`SaveGradebookDraftsRequest`**: `grades` (`required|array|min:1|max:500`), `grades.*.enrollment_id` (`required|string|size:26`), `grades.*.components` (`required|array`), `grades.*.components.*.component_id` (`required|string|size:26`), `grades.*.components.*.score` (`nullable|numeric|decimal:0,2|min:0`), `grades.*.components.*.feedback` (`nullable|string|max:1000`).
- **`ReturnGradebookRequest`**: `reason` (`required|string|min:5|max:500`).
- **`MyGradesRequest`**: `term_id` (`sometimes|string|size:26`), `per_page` (`sometimes|integer|min:1|max:100`).
- **`StudentGradeResource`** (for `/me/grades`): returns `id`, `course` (`code`, `title`, `credit_hours`), `term`, `total_score` (decimal string), `letter_grade`, `grade_points`, `is_passed`, `published_at` (ISO 8601), `components` (only if scheme exposes breakdown). **Never** serialized unless `status === Published`.
- **`GradebookPolicy`**: `manageDrafts` / `submit` → assigned instructor for offering; `approve` / `return` / `publish` → `grades.approve` / `grades.publish` scoped to offering's department/faculty; `viewOwn` → student sees only own `published` grades.

---

## 6. Error Codes & Edge Cases

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `409` | `GRADE_ALREADY_PUBLISHED` | Attempt to modify published grade directly |
| `409` | `GRADEBOOK_LOCKED` | Editing drafts while status is `submitted`/`approved` |
| `422` | `SCORE_EXCEEDS_COMPONENT_MAX` | Submitted component score > `component.max_score` |
| `422` | `MISSING_MANDATORY_COMPONENT_SCORES` | Submitting gradebook while enrolled students lack mandatory component scores |
| `422` | `SEPARATION_OF_DUTIES_VIOLATION` | Submitter attempts to self-approve when institution policy requires distinct approver |
