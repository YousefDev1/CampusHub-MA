# Task 06: Class Session Attendance & Excuse Request Workflows

**Module:** `App\Modules\Attendance`  
**Tables:** `attendance_records`, `attendance_excuse_requests`  
**Endpoints (8):**  
- `GET /api/v1/class-sessions/{sessionId}/attendance`  
- `POST /api/v1/class-sessions/{sessionId}/attendance/bulk`  
- `PATCH /api/v1/attendance-records/{recordId}`  
- `GET /api/v1/me/attendance`  
- `POST /api/v1/attendance-records/{recordId}/excuse-requests`  
- `GET /api/v1/me/attendance-excuse-requests`  
- `POST /api/v1/attendance-excuse-requests/{requestId}/approve`  
- `POST /api/v1/attendance-excuse-requests/{requestId}/reject`

**Dependencies:** Phase 3 (`class_sessions`, `course_instructors`, `enrollments`), Phase 0 (`media_files`, `platform_settings`)

---

## 1. Purpose

Record per-session student attendance (`present`, `late`, `absent`, `excused`), enforce edit lock windows (`attendance_lock_hours`), support optional short-lived HMAC-signed anti-replay QR check-in tokens (never treated as standalone proof of presence), and separate student excuse submission/approval into a dedicated auditable workflow.

---

## 2. Database Migrations

### 2.1 `attendance_records`
| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`; ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `class_session_id` | `BIGINT UNSIGNED` | NO | — | FK → `class_sessions.id` (`ON DELETE RESTRICT`) |
| `student_id` | `BIGINT UNSIGNED` | NO | — | FK → `students.id` (`ON DELETE RESTRICT`) |
| `status` | `VARCHAR(24)` | NO | — | Enum: `present`, `late`, `absent`, `excused` |
| `source` | `VARCHAR(24)` | NO | `'instructor_manual'` | Enum: `instructor_manual`, `qr_checkin`, `excuse_approval`, `import` |
| `marked_by` | `BIGINT UNSIGNED` | NO | — | FK → `users.id` (`ON DELETE RESTRICT`) |
| `marked_at` | `DATETIME` | NO | — | UTC |
| `note` | `VARCHAR(500)` | YES | `NULL` | Optional comment / override justification |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC (**No `deleted_at`**) |

**Indexes:**
- `UNIQUE uq_attendance_session_student (class_session_id, student_id)`
- `INDEX idx_attendance_student_marked (student_id, marked_at)`
- `INDEX idx_attendance_inst_session (institution_id, class_session_id, status)`

### 2.2 `attendance_excuse_requests`
| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`; ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `attendance_record_id` | `BIGINT UNSIGNED` | NO | — | FK → `attendance_records.id` (`ON DELETE RESTRICT`) |
| `student_id` | `BIGINT UNSIGNED` | NO | — | FK → `students.id` (`ON DELETE RESTRICT`) |
| `reason` | `VARCHAR(1000)` | NO | — | Excuse justification |
| `attachment_media_id` | `BIGINT UNSIGNED` | YES | `NULL` | Optional medical/official proof; FK → `media_files.id` (`ON DELETE RESTRICT`) |
| `status` | `VARCHAR(24)` | NO | `'pending'` | Enum: `pending`, `approved`, `rejected` |
| `pending_lock_flag` | `TINYINT` | YES | `GENERATED` | `IF(status = 'pending', 1, NULL)` `STORED` — enforces at most one active `pending` excuse per attendance record |
| `reviewed_by` | `BIGINT UNSIGNED` | YES | `NULL` | FK → `users.id` (`ON DELETE RESTRICT`) |
| `reviewed_at` | `DATETIME` | YES | `NULL` | UTC |
| `decision_note` | `VARCHAR(500)` | YES | `NULL` | Mandatory on rejection |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC |

**Indexes:**
- `UNIQUE uq_excuse_one_pending (attendance_record_id, pending_lock_flag)`
- `INDEX idx_excuse_student_status (student_id, status, created_at)`
- `INDEX idx_excuse_inst_status (institution_id, status, created_at)`

---

## 3. Application Services

### 3.1 `AttendanceService`
1. **`markBulk(User $actor, ClassSession $session, array $entries, ?string $overrideReason)`**:
   - Reject if `$session->status === ClassSessionStatus::Cancelled` (`422 SESSION_CANCELLED`).
   - **Edit Lock Check:** Compute lock deadline (`$session->ends_at->addHours($lockHours)`). If `now('UTC')->gt($lockDeadline)`, verify actor holds `attendance.override_locked` permission AND `$overrideReason` is provided (`403 ATTENDANCE_LOCKED`).
   - Inside `DB::transaction()`:
     - Fetch active enrolled `student_id`s for `$session->course_section_id` (`422 STUDENT_NOT_IN_SECTION_ROSTER` if any submitted student is not actively enrolled).
     - Reject duplicate student IDs in payload (`422 DUPLICATE_STUDENT_ATTENDANCE`).
     - Upsert `attendance_records` atomically (`marked_by = $actor->id`, `marked_at = now('UTC')`), write `AuditLog` (`attendance.bulk_marked`).
2. **`updateSingle(User $actor, AttendanceRecord $record, array $data)`**:
   - Enforces the same lock-window override check (`attendance.override_locked` + mandatory reason if locked) and records before/after `AuditLog`.
3. **`getMyAttendance(User $actor, ?string $termPublicId)`**:
   - Returns per-offering attendance rate (`(present + excused) / total_marked` using `bcdiv` percentage) + chronological records for the student.
4. **QR Check-In Security Contract (Optional Extension):**
   - Short-lived HMAC-SHA256 signed token `{sessionPublicId, nonce, exp}` (default 180s TTL); `nonce` atomically consumed via `Cache::add("qr_nonce:{$sessionId}:{$studentId}:{$nonce}", 1, $ttlSeconds)` (backed by `cache` table) so replay across devices fails (`409 QR_TOKEN_ALREADY_USED`).

### 3.2 `AttendanceExcuseService`
1. **`submit(User $actor, AttendanceRecord $record, SubmitExcuseDTO $dto)`**:
   - Verify `$actor->student?->id === $record->student_id`.
   - Verify `$record->status` is `absent` or `late` (`422 EXCUSE_NOT_APPLICABLE_TO_STATUS`).
   - Verify no `pending` excuse exists (DB unique generated key backs up app check).
   - Create `AttendanceExcuseRequest`, emit `OutboxEvent` (`attendance_excuse.submitted`).
2. **`approve(User $actor, AttendanceExcuseRequest $excuse, ?string $note)`**:
   - Inside `DB::transaction()`:
     - Lock `$excuse` and `$excuse->attendanceRecord` (`lockForUpdate()`).
     - Assert `$excuse->status === Pending` (`409 INVALID_STATE_TRANSITION`).
     - Update `$excuse->status = Approved`, `reviewed_by = $actor->id`, `reviewed_at = now('UTC')`, `decision_note = $note`.
     - Atomically update `attendance_records.status = Excused`, `source = ExcuseApproval`, `marked_by = $actor->id`, `marked_at = now('UTC')`.
     - Write `AuditLog` (`attendance_excuse.approved`) + `OutboxEvent` (`attendance_excuse.reviewed`).
3. **`reject(User $actor, AttendanceExcuseRequest $excuse, string $decisionNote)`**:
   - Transitions `pending` → `rejected` with mandatory `decision_note` and notifies student.

---

## 4. Form Requests, API Resources & Policies

- **`BulkMarkAttendanceRequest`**: `records` (`required|array|min:1|max:500`), `records.*.student_id` (`required|string|size:26|distinct`), `records.*.status` (`required|in:present,late,absent,excused`), `records.*.note` (`nullable|string|max:500`), `override_reason` (`nullable|string|max:500`).
- **`StoreExcuseRequest`**: `reason` (`required|string|min:10|max:1000`), `attachment_media_id` (`nullable|string|size:26`).
- **`ReviewExcuseRequest`**: `decision_note` (`required|string|min:5|max:500` on reject; nullable on approve).
- **`AttendancePolicy`**: `mark` → instructor/TA actively assigned to session's `course_section_id` OR scoped academic staff; `view` → own student record OR section instructor OR scoped staff; `reviewExcuse` → `attendance.excuses.review` scoped to section/department (student cannot approve own excuse).

---

## 5. Error Codes

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `403` | `ATTENDANCE_LOCKED` | Edit past `attendance_lock_hours` without `attendance.override_locked` + reason |
| `409` | `EXCUSE_ALREADY_PENDING` | Duplicate pending excuse on same record |
| `422` | `SESSION_CANCELLED` | Marking attendance on a cancelled class session |
| `422` | `STUDENT_NOT_IN_SECTION_ROSTER` | Bulk attendance contains student not actively enrolled in section |
| `422` | `EXCUSE_NOT_APPLICABLE_TO_STATUS` | Student submits excuse for `present` or already `excused` record |
