# Task 05: Assignments & Student Submissions

**Module:** `App\Modules\Learning`  
**Tables:** `assignments`, `assignment_attachments`, `submissions`, `submission_attachments`  
**Endpoints (9):**  
- `GET /api/v1/course-offerings/{offeringId}/assignments`  
- `POST /api/v1/course-offerings/{offeringId}/assignments`  
- `GET /api/v1/assignments/{assignmentId}`  
- `PATCH /api/v1/assignments/{assignmentId}`  
- `POST /api/v1/assignments/{assignmentId}/submissions` *(Supports `Idempotency-Key`)*  
- `GET /api/v1/assignments/{assignmentId}/submissions`  
- `GET /api/v1/submissions/{submissionId}`  
- `POST /api/v1/submissions/{submissionId}/attachments`  
- `POST /api/v1/submissions/{submissionId}/grade`

**Dependencies:** Phase 0 (`media_files`, `IdempotencyService`), Phase 3 (`course_offerings`, `enrollments`, `course_instructors`)

---

## 1. Database Migrations

### 1.1 `assignments`
| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`; ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `course_offering_id` | `BIGINT UNSIGNED` | NO | — | FK → `course_offerings.id` (`ON DELETE RESTRICT`) |
| `title` | `VARCHAR(200)` | NO | — | Assignment title |
| `description` | `TEXT` | YES | `NULL` | Summary |
| `instructions` | `TEXT` | YES | `NULL` | Detailed instructions |
| `opens_at` | `DATETIME` | NO | — | UTC availability start |
| `due_at` | `DATETIME` | NO | — | UTC submission deadline (`CHECK (due_at > opens_at)`) |
| `cutoff_at` | `DATETIME` | YES | `NULL` | Hard close for late submissions (`NULL` = matches `due_at` unless late allowed) |
| `max_score` | `DECIMAL(6,2)` | NO | `'100.00'` | Maximum score (`CHECK (max_score > 0.00)`) |
| `late_submission_policy` | `VARCHAR(32)` | NO | `'reject'` | Enum: `reject`, `allow_with_penalty`, `allow_without_penalty` |
| `late_penalty_percent_per_day` | `DECIMAL(5,2)` | YES | `NULL` | e.g. `10.00` per late day |
| `max_attempts` | `TINYINT UNSIGNED` | NO | `1` | `CHECK (max_attempts >= 1)` |
| `allowed_file_types_json` | `JSON` | YES | `NULL` | Allowlist MIME/extensions e.g. `["application/pdf","application/zip"]` |
| `max_file_size_bytes` | `BIGINT UNSIGNED` | NO | `10485760` | Default 10 MiB |
| `status` | `VARCHAR(24)` | NO | `'draft'` | Enum: `draft`, `published`, `closed`, `archived` |
| `created_by` | `BIGINT UNSIGNED` | NO | — | FK → `users.id` (`ON DELETE RESTRICT`) |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC |

**Indexes:** `INDEX idx_assign_offering_status_due (course_offering_id, status, due_at)`

### 1.2 `assignment_attachments`
- `id`, `assignment_id` (FK `CASCADE`), `media_id` (FK `RESTRICT`), `sort_order` (`SMALLINT UNSIGNED`), `created_at`.
- `UNIQUE uq_assign_att (assignment_id, media_id)`

### 1.3 `submissions`
*(Implements `assignment_submissions` from Master Spec §9.5 under `submissions` table per Phase 4 plan.)*

| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`; ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `assignment_id` | `BIGINT UNSIGNED` | NO | — | FK → `assignments.id` (`ON DELETE RESTRICT`) |
| `student_id` | `BIGINT UNSIGNED` | NO | — | FK → `students.id` (`ON DELETE RESTRICT`) |
| `attempt_number` | `TINYINT UNSIGNED` | NO | `1` | Sequential attempt per student (`1..max_attempts`) |
| `status` | `VARCHAR(24)` | NO | `'submitted'` | Enum: `submitted`, `graded`, `returned` |
| `text_response` | `TEXT` | YES | `NULL` | Optional inline text response |
| `is_late` | `BOOLEAN` | NO | `false` | Computed server-side (`submitted_at > assignment.due_at`) |
| `submitted_at` | `DATETIME` | NO | — | Authoritative server UTC timestamp |
| `grade` | `DECIMAL(6,2)` | YES | `NULL` | Instructor grade (`0.00` to `assignment.max_score`) |
| `feedback` | `TEXT` | YES | `NULL` | Instructor feedback |
| `graded_by` | `BIGINT UNSIGNED` | YES | `NULL` | FK → `users.id` (`ON DELETE RESTRICT`) |
| `graded_at` | `DATETIME` | YES | `NULL` | UTC |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC |

**Indexes:**
- `UNIQUE uq_submissions_attempt (assignment_id, student_id, attempt_number)`
- `INDEX idx_submissions_assign_status (assignment_id, status, submitted_at)`
- `INDEX idx_submissions_student_assign (student_id, assignment_id)`

### 1.4 `submission_attachments`
- `id`, `submission_id` (FK `CASCADE`), `media_id` (FK `RESTRICT`), `created_at`.
- `UNIQUE uq_sub_att (submission_id, media_id)`

---

## 2. Application Service (`AssignmentService` & `SubmissionService`)

### 2.1 `submit(User $actor, Assignment $assignment, SubmitAssignmentDTO $dto): Submission`
1. Verify student has active `enrolled` enrollment in `$assignment->course_offering_id` (`403 NOT_ENROLLED_IN_OFFERING`).
2. Verify `$assignment->status === AssignmentStatus::Published` and `now('UTC') >= $assignment->opens_at` (`422 ASSIGNMENT_NOT_OPEN`).
3. **Deadline & Late Policy Check:**
   - `$now = now('UTC')`. If `$now->gt($assignment->due_at)`:
     - If `late_submission_policy === Reject`, throw `422 ASSIGNMENT_DEADLINE_PASSED`.
     - If `cutoff_at !== null && $now->gt($assignment->cutoff_at)`, throw `422 ASSIGNMENT_CUTOFF_PASSED`.
     - Else `$isLate = true`.
4. Inside `DB::transaction()`:
   - Lock existing student attempts (`Submission::where('assignment_id', $assignment->id)->where('student_id', $student->id)->lockForUpdate()->get()`).
   - Compute `$nextAttempt = $existing->max('attempt_number') + 1`.
   - If `$nextAttempt > $assignment->max_attempts`: throw `422 MAX_ATTEMPTS_EXCEEDED`.
   - Verify at least `text_response` OR one attachment `media_id` is supplied (`422 EMPTY_SUBMISSION`).
   - For each attachment `media_id`: verify uploader ownership (`media.owner_id === $actor->id`), `scan_status !== infected`, MIME type matches `allowed_file_types_json`, and `size_bytes <= max_file_size_bytes`.
   - Create `Submission` and `submission_attachments`, emit `OutboxEvent` (`assignment.submitted`).

### 2.2 `grade(User $actor, Submission $submission, GradeSubmissionDTO $dto): Submission`
1. Authorize via `SubmissionPolicy::grade($actor, $submission)` (assigned instructor/TA for `$submission->assignment->course_offering_id`).
2. Validate `'0.00' <= $dto->grade <= $submission->assignment->max_score` via BCMath (`422 SCORE_EXCEEDS_MAX`).
3. Update `grade`, `feedback`, `graded_by`, `graded_at = now('UTC')`, `status = graded`, write `AuditLog` + `OutboxEvent` (`submission.graded`).

---

## 3. Form Requests, Resources & Policies

- **`StoreAssignmentRequest`**: validates `title`, `opens_at`, `due_at` (`after:opens_at`), `cutoff_at` (`nullable|after_or_equal:due_at`), `max_score` (`numeric|decimal:0,2|gt:0`), `late_submission_policy`, `max_attempts`, `allowed_file_types`, `max_file_size_bytes`, `attachment_media_ids`.
- **`SubmitAssignmentRequest`**: `text_response` (`nullable|string|max:20000`), `media_ids` (`sometimes|array|max:10`), `media_ids.*` (`string|size:26`).
- **`GradeSubmissionRequest`**: `grade` (`required|numeric|decimal:0,2|min:0`), `feedback` (`nullable|string|max:5000`).
- **`AssignmentResource` & `SubmissionResource`**: ULID `id`, UTC ISO 8601 dates, decimal strings, nested file metadata (no `object_key`).
- **`SubmissionPolicy`**: Student sees/attaches to **own** submissions only; instructor assigned to offering sees/grades all submissions in offering.

---

## 4. Error Codes

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `422` | `ASSIGNMENT_NOT_OPEN` | Draft assignment or `now() < opens_at` |
| `422` | `ASSIGNMENT_DEADLINE_PASSED` | Past `due_at` when late policy is `reject` |
| `422` | `MAX_ATTEMPTS_EXCEEDED` | Student exhausted `max_attempts` |
| `422` | `INVALID_SUBMISSION_FILE_TYPE` / `FILE_TOO_LARGE` | Attachment violates assignment constraints |
| `422` | `SCORE_EXCEEDS_MAX` | Grade > `assignment.max_score` |
