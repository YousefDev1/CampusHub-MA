# Task 03: Grade Amendments, Versioned GPA Policies, Academic Standing & Transcripts

**Module:** `App\Modules\Grades`  
**Tables:** `grade_amendments`, `gpa_policy_versions`, `academic_standing`  
**Endpoints (9):**  
- `POST /api/v1/student-course-grades/{gradeId}/amendments`  
- `GET /api/v1/student-course-grades/{gradeId}/amendments`  
- `POST /api/v1/grade-amendments/{amendmentId}/approve`  
- `POST /api/v1/grade-amendments/{amendmentId}/reject`  
- `GET /api/v1/me/transcript`  
- `GET /api/v1/me/academic-progress`  
- `GET /api/v1/gpa-policies`  
- `POST /api/v1/gpa-policies`  
- `POST /api/v1/terms/{termId}/academic-standing/calculate`

**Dependencies:** Task 02 (`student_course_grades`, `student_component_grades`), Phase 2 (`programs`, `terms`)

---

## 1. Purpose

1. Enforce an auditable **Grade Amendment** workflow (`pending` → `approved` | `rejected`) for correcting published grades without silent overwrites.
2. Version **GPA Policies** by institution/program and effective date so changing a university's GPA scale tomorrow never alters historical terms' GPAs.
3. Calculate **Academic Standing** (`good_standing`, `deans_list`, `probation`, `academic_warning`, `dismissed`) per term via BCMath and expose authoritative read-only **Transcripts** derived strictly from `published` records.

---

## 2. Database Migrations

### 2.1 `grade_amendments`
| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE` (`uq_grade_amendments_public_id`); ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `student_course_grade_id` | `BIGINT UNSIGNED` | NO | — | FK → `student_course_grades.id` (`ON DELETE RESTRICT`) |
| `requested_by` | `BIGINT UNSIGNED` | NO | — | FK → `users.id` (`ON DELETE RESTRICT`) |
| `old_values_json` | `JSON` | NO | — | Immutable snapshot `{total_score, letter_grade, grade_points, components: [...]}` |
| `proposed_values_json` | `JSON` | NO | — | Proposed component scores + recalculated totals |
| `reason` | `VARCHAR(1000)` | NO | — | Mandatory justification |
| `status` | `VARCHAR(24)` | NO | `'pending'` | Enum: `pending`, `approved`, `rejected`, `cancelled` |
| `reviewed_by` | `BIGINT UNSIGNED` | YES | `NULL` | FK → `users.id` (`ON DELETE RESTRICT`) |
| `reviewed_at` | `DATETIME` | YES | `NULL` | UTC |
| `decision_note` | `VARCHAR(500)` | YES | `NULL` | Mandatory on rejection |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC (**No `deleted_at`**) |

**Indexes:**
- `INDEX idx_ga_grade_status (student_course_grade_id, status)`
- `INDEX idx_ga_inst_status_time (institution_id, status, created_at)`

### 2.2 `gpa_policy_versions`
| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`; ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `program_id` | `BIGINT UNSIGNED` | YES | `NULL` | Optional program-specific GPA override (`NULL` = institution default) |
| `version` | `SMALLINT UNSIGNED` | NO | — | Monotonic version per `(institution_id, program_id)` |
| `name` | `VARCHAR(150)` | NO | — | e.g., `"4.0 Scale (2026 Policy)"` |
| `effective_from` | `DATE` | NO | — | Start date |
| `effective_to` | `DATE` | YES | `NULL` | Optional end date |
| `calculation_method` | `VARCHAR(40)` | NO | — | Enum: `credit_weighted_4_0`, `percentage_weighted`, `credit_weighted_5_0` |
| `repeat_course_policy` | `VARCHAR(32)` | NO | `'highest_grade'` | Enum: `highest_grade`, `latest_grade`, `average_all` |
| `scale_json` | `JSON` | NO | — | Ordered bands `[{"min": "90.00", "max": "100.00", "letter": "A", "points": "4.000", "passed": true}, ...]` |
| `standing_thresholds_json` | `JSON` | NO | — | e.g., `{"deans_list_min": "3.700", "good_min": "2.000", "probation_min": "1.500"}` |
| `status` | `VARCHAR(24)` | NO | `'active'` | `draft`, `active`, `archived` |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC |

**Indexes:**
- `INDEX idx_gpa_pol_inst_prog_eff (institution_id, program_id, status, effective_from)`

### 2.3 `academic_standing`
| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`; ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `student_id` | `BIGINT UNSIGNED` | NO | — | FK → `students.id` (`ON DELETE RESTRICT`) |
| `term_id` | `BIGINT UNSIGNED` | NO | — | FK → `terms.id` (`ON DELETE RESTRICT`) |
| `policy_version_id` | `BIGINT UNSIGNED` | NO | — | FK → `gpa_policy_versions.id` (`ON DELETE RESTRICT`) |
| `term_gpa` | `DECIMAL(4,3)` | NO | `'0.000'` | Term GPA (`DECIMAL`, never `FLOAT`) |
| `cumulative_gpa` | `DECIMAL(4,3)` | NO | `'0.000'` | Cumulative GPA (`DECIMAL`) |
| `term_earned_credits` | `DECIMAL(6,2)` | NO | `'0.00'` | Credits earned in term |
| `term_attempted_credits` | `DECIMAL(6,2)` | NO | `'0.00'` | Credits attempted in term |
| `cumulative_earned_credits` | `DECIMAL(7,2)` | NO | `'0.00'` | Cumulative earned credits |
| `cumulative_attempted_credits` | `DECIMAL(7,2)` | NO | `'0.00'` | Cumulative attempted credits |
| `standing` | `VARCHAR(32)` | NO | — | Enum: `deans_list`, `good_standing`, `academic_warning`, `probation`, `dismissed` |
| `calculated_at` | `DATETIME` | No | — | UTC |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC |

**Indexes:**
- `UNIQUE uq_acad_standing_student_term (student_id, term_id)`
- `INDEX idx_acad_standing_inst_term (institution_id, term_id, standing)`

---

## 3. Application Services

### 3.1 `GradeAmendmentService`
1. **`requestAmendment(User $actor, StudentCourseGrade $grade, array $data)`**:
   - Verify `$grade->status === GradeStatus::Published` (`422 ONLY_PUBLISHED_GRADES_AMENDED`).
   - Verify no other `pending` amendment already exists for `$grade->id` (`409 AMENDMENT_ALREADY_PENDING`).
   - Validate proposed component scores against `grading_components.max_score` and recompute proposed `total_score`, `letter_grade`, `grade_points`.
   - Snapshot current values into `old_values_json`, store `proposed_values_json` + `reason`, emit `OutboxEvent` (`grade_amendment.requested`).
2. **`approve(User $actor, GradeAmendment $amendment, ?string $note)`**:
   - Inside `DB::transaction()`:
     - Lock `$amendment` and `$grade` (`lockForUpdate()`).
     - **Strict Separation of Duties:** Verify `$actor->id !== $amendment->requested_by` (`403 SELF_APPROVAL_FORBIDDEN`).
     - Update `student_component_grades` & `student_course_grades` (setting explicit amendment bypass flag on model for this locked system write), increment `calculation_version`.
     - Update `$amendment->status = approved`, `reviewed_by`, `reviewed_at = now('UTC')`.
     - Write `AuditLog` (`grade.amended`, full before/after JSON), `OutboxEvent` (`grade_amendment.approved`), and dispatch GPA recalculation job for that student + affected term(s).

### 3.2 `GpaCalculationService` & `TranscriptService`
- **`calculateForStudentAndTerm(Student $student, Term $term)`**:
  - Resolves `GpaPolicyVersion` active for `$term->ends_on` (preserving historical policies!).
  - Aggregates `published` `student_course_grades`, applies `repeat_course_policy` (`highest_grade` / `latest_grade` / `average_all`), computes `SUM(grade_points * credit_hours) / SUM(attempted_credits)` via `bcdiv(..., 3)`.
  - Upserts `AcademicStanding` row inside transaction.
- **`buildTranscript(Student $student)`**:
  - Queries **strictly** `status = 'published'` `student_course_grades` grouped by `academic_year` and `term`, paired with `academic_standing` snapshots. Zero draft/submitted grades can ever appear.

---

## 4. Form Requests, Resources & Policies

- **`StoreGradeAmendmentRequest`**: `reason` (`required|string|min:10|max:1000`), `components` (`required|array|min:1`), `components.*.component_id` (`required|string|size:26`), `components.*.score` (`required|numeric|decimal:0,2|min:0`).
- **`RejectGradeAmendmentRequest`**: `decision_note` (`required|string|min:10|max:500`).
- **`StoreGpaPolicyRequest`**: `program_id` (`nullable|string|size:26`), `name`, `effective_from`, `calculation_method`, `repeat_course_policy`, `scale` (validates contiguous non-overlapping percentage bands `[0.00..100.00]`), `standing_thresholds`.
- **`TranscriptResource` / `AcademicProgressResource` / `GradeAmendmentResource`**: all decimals formatted as fixed strings (`"3.850"`, `"92.50"`), UTC ISO 8601 timestamps, ULID `id`.
- **`GradeAmendmentPolicy`**: `request` → assigned instructor or `department_head`; `approve`/`reject` → `grades.amendments.approve` scoped to offering department + `$actor->id !== $amendment->requested_by`.

---

## 5. Error Codes & Edge Cases

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `403` | `SELF_APPROVAL_FORBIDDEN` | Requester attempts to approve their own grade amendment |
| `409` | `AMENDMENT_ALREADY_PENDING` | Concurrent amendment request on the same course grade |
| `422` | `ONLY_PUBLISHED_GRADES_AMENDED` | Amendment attempted on `draft`/`submitted` grade (use gradebook return instead) |
| `422` | `INVALID_GPA_SCALE_BANDS` | Overlapping or gap bands in `scale_json` |
