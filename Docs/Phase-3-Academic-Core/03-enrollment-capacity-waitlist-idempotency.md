# Task 03 — Enrollment Lifecycle, Capacity Locking, Waitlist & Idempotency

**Module:** `App\Modules\Enrollment`  
**Tables:** `enrollments`, `enrollment_status_history`  
**Endpoints (8):**  
- `GET /api/v1/me/courses`  
- `GET /api/v1/me/enrollments`  
- `POST /api/v1/course-offerings/{offeringId}/enrollments` *(Requires `Idempotency-Key`)*  
- `GET /api/v1/enrollments/{enrollmentId}`  
- `DELETE /api/v1/enrollments/{enrollmentId}` *(Policy-compliant drop / withdrawal)*  
- `POST /api/v1/enrollments/{enrollmentId}/approve`  
- `POST /api/v1/enrollments/{enrollmentId}/override` *(Requires `Idempotency-Key`)*  
- `GET /api/v1/course-offerings/{offeringId}/roster`

**Dependencies:** Tasks 01–02 (`courses`, `course_prerequisites`, `course_offerings`, `course_sections`), Phase 2 (`terms`, `programs`), Task 04 (`Scheduling` conflict check contract)

---

## 1. Database Migrations

### 1.1 `enrollments`
Tracks a student's registration in a `course_offering` (and `course_section`). **Never soft-deleted or hard-deleted**; dropped, withdrawn, rejected, and completed records remain permanently for transcript/audit compliance.

| Column | Type | Nullable | Default | Constraints & Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | No | — | `UNIQUE` (`uq_enrollments_public_id`); ULID |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `student_id` | `BIGINT UNSIGNED` | No | — | FK → `students.id` (`ON DELETE RESTRICT`) |
| `term_id` | `BIGINT UNSIGNED` | No | — | Denormalized from offering for indexed term queries; FK → `terms.id` (`ON DELETE RESTRICT`) |
| `course_offering_id` | `BIGINT UNSIGNED` | No | — | FK → `course_offerings.id` (`ON DELETE RESTRICT`) |
| `course_section_id` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `course_sections.id` (`ON DELETE RESTRICT`) |
| `credit_hours_snapshot` | `DECIMAL(4,2)` | No | — | Snapshotted from `courses.credit_hours` at enrollment time (`CHECK >= 0`) |
| `status` | `VARCHAR(24)` | No | — | Enum: `pending`, `enrolled`, `waitlisted`, `dropped`, `withdrawn`, `rejected`, `completed` |
| `active_uniqueness_flag` | `TINYINT` | Yes | `GENERATED` | `CASE WHEN status IN ('pending','enrolled','waitlisted') THEN 1 ELSE NULL END` `STORED` — MySQL enforces max 1 active enrollment per `(student_id, course_offering_id)` while preserving dropped/withdrawn history |
| `waitlist_position` | `INT UNSIGNED` | Yes | `NULL` | Monotonic FIFO queue ticket (`NULL` unless `waitlisted`) |
| `source` | `VARCHAR(24)` | No | `'self_service'` | Enum: `self_service`, `advisor`, `admin_override`, `waitlist_promotion`, `bulk_import` |
| `enrolled_at` | `DATETIME` | Yes | `NULL` | UTC timestamp when status became `enrolled` |
| `dropped_at` | `DATETIME` | Yes | `NULL` | UTC timestamp when dropped/withdrawn |
| `approved_by` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `users.id` (`ON DELETE RESTRICT`) |
| `override_reason` | `VARCHAR(500)` | Yes | `NULL` | Mandatory if `source = admin_override` |
| `created_at` | `DATETIME` | No | — | UTC |
| `updated_at` | `DATETIME` | No | — | UTC |

**Indexes & Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_enrollments_public_id (public_id)`
- `UNIQUE uq_enrollments_active_student_offering (student_id, course_offering_id, active_uniqueness_flag)`
- `INDEX idx_enrollments_student_term_status (student_id, term_id, status)` (drives `/me/enrollments`, credit-limit calculation, and conflict checks)
- `INDEX idx_enrollments_offering_status_waitlist (course_offering_id, status, waitlist_position, id)` (drives deterministic FIFO waitlist promotion & offering roster)
- `INDEX idx_enrollments_section_status (course_section_id, status)`
- `INDEX idx_enrollments_inst_status (institution_id, status)`

### 1.2 `enrollment_status_history`
Immutable, append-only audit log of every enrollment transition (`UPDATED_AT = null`).

| Column | Type | Nullable | Default | Constraints / Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary Key |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `enrollment_id` | `BIGINT UNSIGNED` | No | — | FK → `enrollments.id` (`ON DELETE RESTRICT`) |
| `from_status` | `VARCHAR(24)` | Yes | `NULL` | Previous status (`NULL` on initial creation) |
| `to_status` | `VARCHAR(24)` | No | — | New status |
| `actor_id` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `users.id` (`ON DELETE RESTRICT`; `NULL` for automated waitlist promotion) |
| `reason` | `VARCHAR(500)` | Yes | `NULL` | Override/rejection/drop/promotion reason |
| `metadata_json` | `JSON` | Yes | `NULL` | Section change, bypass flags, etc. |
| `created_at` | `DATETIME` | No | — | UTC |

**Indexes:**
- `INDEX idx_enroll_hist_enrollment_time (enrollment_id, created_at)`
- `INDEX idx_enroll_hist_inst_time (institution_id, created_at)`

---

## 2. Enums, State Machine & Models

### 2.1 Enums (`App\Modules\Enrollment\Domain\Enums`)
- **`EnrollmentStatus: string`**: `Pending = 'pending'`, `Enrolled = 'enrolled'`, `Waitlisted = 'waitlisted'`, `Dropped = 'dropped'`, `Withdrawn = 'withdrawn'`, `Rejected = 'rejected'`, `Completed = 'completed'`
- **`EnrollmentSource: string`**: `SelfService`, `Advisor`, `AdminOverride`, `WaitlistPromotion`, `BulkImport`

### 2.2 `EnrollmentStateMachine` (`extends StateMachine`)
Allowed transitions:
- `pending` → `enrolled`, `waitlisted`, `rejected`, `dropped`
- `waitlisted` → `enrolled`, `dropped`, `rejected`
- `enrolled` → `dropped` (within add/drop window), `withdrawn` (after add/drop window), `completed` (grades published)
- `dropped`, `withdrawn`, `rejected`, `completed` → `[]` (terminal for that row; student re-enrollment creates a **new** `Enrollment` row preserving full history).

### 2.3 `Enrollment` Model
- **Traits:** `HasFactory`, `HasPublicId`, `ScopedToInstitution`
- **`$fillable`:** `['institution_id', 'student_id', 'term_id', 'course_offering_id', 'course_section_id', 'credit_hours_snapshot', 'status', 'waitlist_position', 'source', 'enrolled_at', 'dropped_at', 'approved_by', 'override_reason']`
- **`$casts`:** `'credit_hours_snapshot' => 'decimal:2'`, `'status' => EnrollmentStatus::class`, `'source' => EnrollmentSource::class`, `'waitlist_position' => 'integer'`, `'enrolled_at' => 'immutable_datetime'`, `'dropped_at' => 'immutable_datetime'`
- **Scopes:**
  - `scopeActive(Builder $q): Builder` → `whereIn('status', [EnrollmentStatus::Pending, EnrollmentStatus::Enrolled, EnrollmentStatus::Waitlisted])`
  - `scopeConfirmed(Builder $q): Builder` → `where('status', EnrollmentStatus::Enrolled)`
  - `scopeForStudent(Builder $q, int $studentId): Builder`
  - `scopeForTerm(Builder $q, int $termId): Builder`
  - `scopeForInstitution(Builder $q, int $institutionId): Builder`

---

## 3. Application Services (Concurrency-Safe Step-by-Step Logic)

### 3.1 `EnrollmentService::enroll(User $actor, CourseOffering $offering, EnrollDTO $dto): Enrollment`
Protected by `IdempotencyMiddleware` (`Idempotency-Key` mandatory).

1. **Resolve Target Student & Eligibility:**
   - Resolve `Student` record (`$actor->student` for self-service; or target student if advisor/admin with scoped permission).
   - Verify `$student->status === StudentStatus::Active` (`422 STUDENT_NOT_ACTIVE`).
   - Verify `$student->institution_id === $offering->institution_id`.
   - If `$offering->program_id !== null`, verify `$student->program_id === $offering->program_id` (`422 PROGRAM_RESTRICTION_VIOLATION`).
   - If `$offering->campus_id !== null`, verify `$student->campus_id === $offering->campus_id` (unless cross-campus policy permits).
2. **Registration Window Check:**
   - Verify `$offering->status === OfferingStatus::Open` and `Term::isRegistrationOpenAt(now('UTC'))` (respecting offering-level `enrollment_open_at`/`enrollment_close_at` if set). Otherwise `422 REGISTRATION_CLOSED`.
3. **Academic Rules Validation:**
   - **Prerequisites:** Check `course_prerequisites` (`mandatory`) via `GradeCheckContract::hasPassedCourse($student->id, $prereqId, $minGrade)` (which checks strictly `published` grades or completed enrollments — **never** draft grades). Missing → `422 PREREQUISITE_NOT_MET`.
   - **Credit Limit:** Sum `credit_hours_snapshot` of student's `pending` + `enrolled` rows for `$offering->term_id` using `bcadd(...)` + `$offering->course->credit_hours`; compare against institution `max_credits_per_term` (`422 CREDIT_LIMIT_EXCEEDED`).
   - **Timetable Conflicts:** If `$dto->sectionId` provided (or single default section), call `SchedulingConflictContract::studentHasConflict($student->id, $section->id, $offering->term_id)` (`409 SCHEDULE_CONFLICT`).
4. **Atomic Transaction & Deterministic Row Locking (`DB::transaction()`):**
   - Lock in deterministic order to eliminate deadlocks:
     1. Lock `CourseOffering::whereKey($offering->id)->lockForUpdate()->firstOrFail()`.
     2. Lock `CourseSection::whereKey($section->id)->lockForUpdate()->firstOrFail()` (must belong to `$offering->id` and be `active`).
     3. Check duplicate active enrollment (`Enrollment::where('student_id', $student->id)->where('course_offering_id', $offering->id)->active()->lockForUpdate()->exists()` → `409 ALREADY_ENROLLED`).
   - **Seat Allocation Branch:**
     - If `$offering->requires_approval`: create `pending` (reserves or awaits approval per policy).
     - Else if `$lockedOffering->enrolled_count < $lockedOffering->capacity && $lockedSection->enrolled_count < $lockedSection->capacity`:
       - `enrolled_count` incremented atomically on both `course_offerings` and `course_sections`.
       - Create `Enrollment` (`status = enrolled`, `enrolled_at = now('UTC')`).
     - Else if `$lockedOffering->waitlisted_count < $lockedOffering->waitlist_capacity`:
       - Compute `MAX(waitlist_position) + 1` under the offering lock.
       - Increment `course_offerings.waitlisted_count`.
       - Create `Enrollment` (`status = waitlisted`, `waitlist_position = $nextPos`).
     - Else: throw `ConcurrencyConflictException('CAPACITY_REACHED', 409)`.
   - Insert `EnrollmentStatusHistory`, insert `AuditLog`, insert `OutboxEvent` (`enrollment.created` / `enrollment.waitlisted`).
5. **Post-Commit:** Outbox dispatches confirmation notification asynchronously.

### 3.2 `EnrollmentService::drop(User $actor, Enrollment $enrollment, ?string $reason): Enrollment`
1. **Window Check:** If within `add_drop_ends_at`, transition target is `dropped`; if past `add_drop_ends_at` (within withdrawal window), transition target is `withdrawn` (if withdrawal permitted, else `422 ADD_DROP_CLOSED`).
2. **Transaction (`DB::transaction()`):**
   - Lock `CourseOffering`, `CourseSection`, and `Enrollment` in deterministic order.
   - Assert transition via `EnrollmentStateMachine`.
   - If transitioning from `enrolled`: decrement `course_offerings.enrolled_count` and `course_sections.enrolled_count`; update `dropped_at = now('UTC')`.
   - If transitioning from `waitlisted`: decrement `course_offerings.waitlisted_count`; clear `waitlist_position`.
   - Append `EnrollmentStatusHistory` and `OutboxEvent` (`enrollment.dropped`).
   - **Deterministic Waitlist Promotion (if freed an `enrolled` seat):**
     - Immediately inside the same transaction (or via dedicated locked helper `WaitlistPromotionService::promoteNext($lockedOffering, $lockedSection)`), query the lowest `waitlist_position` `waitlisted` enrollment whose `course_section_id` matches (or is null) and still has no timetable conflict (`SELECT ... FOR UPDATE`).
     - Promote to `enrolled`, increment `enrolled_count`, decrement `waitlisted_count`, write `EnrollmentStatusHistory(source = waitlist_promotion)`, and emit `OutboxEvent` (`enrollment.waitlist_promoted`).

### 3.3 `EnrollmentService::approve()` & `EnrollmentService::override()`
- **`approve`**: Transitions `pending` → `enrolled` under offering/section `lockForUpdate()`, sets `approved_by`, increments capacity counters if not pre-reserved.
- **`override`**: Requires `enrollments.override`, mandatory `reason` (min 10 chars), `Idempotency-Key`, and explicit `override_flags` (`bypass_prerequisites`, `bypass_capacity`, `bypass_window`, `bypass_credit_limit`, `bypass_conflict`). Records full `AuditLog` (`enrollment.overridden`) + `EnrollmentStatusHistory`.

---

## 4. Form Request Validation Rules

- **`CreateEnrollmentRequest`**: `section_id` (`nullable|string|size:26`) + validates `Idempotency-Key` header via middleware.
- **`DropEnrollmentRequest`**: `reason` (`nullable|string|max:500`).
- **`ApproveEnrollmentRequest`**: `note` (`nullable|string|max:500`).
- **`OverrideEnrollmentRequest`**: `student_id` (`sometimes|string|size:26`), `course_offering_id` (`sometimes|string|size:26`), `section_id` (`nullable|string|size:26`), `reason` (`required|string|min:10|max:500`), `bypass_flags` (`required|array|min:1`), `bypass_flags.*` (`in:prerequisites,capacity,registration_window,credit_limit,schedule_conflict`).
- **`ListMyEnrollmentsRequest` / `ListRosterRequest`**: allowlisted `term_id`, `status`, `section_id`, `per_page` (`1..100`).

---

## 5. API Resource Response Shapes

### `EnrollmentResource`
```json
{
  "data": {
    "id": "01J9XENR000000000000000001",
    "status": "enrolled",
    "source": "self_service",
    "credit_hours": "3.00",
    "waitlist_position": null,
    "enrolled_at": "2026-09-01T08:12:04Z",
    "dropped_at": null,
    "course_offering": {
      "id": "01J9XOFF000000000000000001",
      "capacity": 60,
      "enrolled_count": 48,
      "course": { "id": "01J9XCRS...", "code": "CS201", "title": "Data Structures" },
      "term": { "id": "01J9XTRM...", "code": "FALL26", "name": "Fall 2026" }
    },
    "section": { "id": "01J9XSEC...", "section_code": "01", "delivery_mode": "in_person" },
    "created_at": "2026-09-01T08:12:04Z"
  },
  "meta": { "request_id": "01J9XREQ...", "timestamp": "2026-09-01T08:12:04Z" }
}
```

---

## 6. Policy Authorization Rules (`EnrollmentPolicy`)

| Action | Rule |
| :--- | :--- |
| `view` | Self (`$actor->student?->id === $enrollment->student_id`) **OR** instructor assigned to `$enrollment->course_section_id` **OR** `enrollments.view` scoped to student/offering department |
| `create` | Student enrolling self **OR** advisor/admin with `enrollments.create` scoped to student's department |
| `drop` | Student dropping own active enrollment **OR** scoped `academic_affairs_officer`/`department_head` |
| `approve` | `enrollments.approve` scoped to offering's department/faculty |
| `override` | `enrollments.override` (`academic_affairs_officer` / `university_admin`) + same institution |
| `viewRoster` | Instructor/TA actively assigned to the offering's section **OR** scoped academic staff (`offerings.view_roster`) |

---

## 7. Error Codes & Edge Cases

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `409` | `CAPACITY_REACHED` | Seats full and waitlist full/disabled under `lockForUpdate()` |
| `409` | `ALREADY_ENROLLED` | Duplicate active enrollment prevented by DB unique generated key |
| `409` | `SCHEDULE_CONFLICT` | Section overlaps existing enrolled class session |
| `422` | `PREREQUISITE_NOT_MET` | Missing or unpublished prerequisite grade |
| `422` | `REGISTRATION_CLOSED` | Outside registration window without override |
| `422` | `CREDIT_LIMIT_EXCEEDED` | Exceeds maximum term credits (`bcadd` check) |
| `422` | `ADD_DROP_CLOSED` | Drop attempted past allowed window |
