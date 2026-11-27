# Task 04 — Timetable, Class Sessions & Conflict Detection

**Module:** `App\Modules\Scheduling`  
**Tables:** `class_sessions`, `schedule_change_history`  
**Endpoints (6):**  
- `GET /api/v1/me/timetable`  
- `GET /api/v1/sections/{sectionId}/sessions`  
- `POST /api/v1/sections/{sectionId}/sessions`  
- `PATCH /api/v1/class-sessions/{sessionId}`  
- `POST /api/v1/class-sessions/{sessionId}/cancel`  
- `POST /api/v1/class-sessions/{sessionId}/reschedule`

**Dependencies:** Task 02 (`course_sections`, `course_instructors`), Phase 2 (`terms`, `rooms`), Task 03 (`enrollments` for student timetable resolution)

---

## 1. Database Migrations

### 1.1 `class_sessions`
Concrete dated instructional meetings belonging to a `course_section`. Recurring weekly patterns are expanded cleanly into concrete `class_sessions` rows so holidays, room swaps, cancellations, and attendance records attach to concrete dates without fragile RRULE evaluation bugs.

| Column | Type | Nullable | Default | Constraints & Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | No | — | `UNIQUE` (`uq_class_sessions_public_id`); ULID |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `term_id` | `BIGINT UNSIGNED` | No | — | FK → `terms.id` (`ON DELETE RESTRICT`) |
| `course_section_id` | `BIGINT UNSIGNED` | No | — | FK → `course_sections.id` (`ON DELETE RESTRICT`) |
| `room_id` | `BIGINT UNSIGNED` | Yes | `NULL` | `NULL` for online/asynchronous sessions; FK → `rooms.id` (`ON DELETE RESTRICT`) |
| `instructor_employee_id` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `employees.id` (`ON DELETE RESTRICT`) |
| `recurrence_group_id` | `CHAR(26)` | Yes | `NULL` | Optional ULID linking sessions generated from the same recurring schedule batch |
| `session_type` | `VARCHAR(24)` | No | `'lecture'` | Enum: `lecture`, `lab`, `tutorial`, `seminar`, `workshop` |
| `starts_at` | `DATETIME` | No | — | UTC start time |
| `ends_at` | `DATETIME` | No | — | UTC end time (`CHECK (ends_at > starts_at)`) |
| `status` | `VARCHAR(24)` | No | `'scheduled'` | Enum: `scheduled`, `rescheduled`, `cancelled`, `completed` |
| `cancellation_reason` | `VARCHAR(500)` | Yes | `NULL` | Required when `status = cancelled` |
| `notes` | `VARCHAR(500)` | Yes | `NULL` | Optional room/session note |
| `created_by` | `BIGINT UNSIGNED` | No | — | FK → `users.id` (`ON DELETE RESTRICT`) |
| `created_at` | `DATETIME` | No | — | UTC |
| `updated_at` | `DATETIME` | No | — | UTC |

**Indexes & Constraints (Optimized for Conflict & Range Queries):**
- `PRIMARY KEY (id)`
- `UNIQUE uq_class_sessions_public_id (public_id)`
- `INDEX idx_sessions_section_time (course_section_id, status, starts_at, ends_at)`
- `INDEX idx_sessions_room_time (room_id, status, starts_at, ends_at)`
- `INDEX idx_sessions_instructor_time (instructor_employee_id, status, starts_at, ends_at)`
- `INDEX idx_sessions_inst_term_time (institution_id, term_id, starts_at)`

### 1.2 `schedule_change_history`
Immutable audit log recording before/after values whenever a session is edited, rescheduled, or cancelled.

| Column | Type | Nullable | Default | Constraints & Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary Key |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `class_session_id` | `BIGINT UNSIGNED` | No | — | FK → `class_sessions.id` (`ON DELETE RESTRICT`) |
| `change_type` | `VARCHAR(32)` | No | — | `created`, `updated`, `rescheduled`, `cancelled` |
| `old_values_json` | `JSON` | Yes | `NULL` | Previous `room_id`, `instructor_employee_id`, `starts_at`, `ends_at`, `status` |
| `new_values_json` | `JSON` | No | — | Updated values |
| `reason` | `VARCHAR(500)` | Yes | `NULL` | Mandatory for cancel/reschedule |
| `changed_by` | `BIGINT UNSIGNED` | No | — | FK → `users.id` (`ON DELETE RESTRICT`) |
| `created_at` | `DATETIME` | No | — | UTC |

**Indexes:** `INDEX idx_sched_hist_session_time (class_session_id, created_at)`

---

## 2. Enums, State Machine & Models

- **`SessionType: string`**: `Lecture`, `Lab`, `Tutorial`, `Seminar`, `Workshop`
- **`ClassSessionStatus: string`**: `Scheduled = 'scheduled'`, `Rescheduled = 'rescheduled'`, `Cancelled = 'cancelled'`, `Completed = 'completed'`
  - Transitions: `scheduled -> rescheduled | cancelled | completed`, `rescheduled -> rescheduled | cancelled | completed`, `cancelled -> []`, `completed -> []`.
- **`ClassSession` (`App\Modules\Scheduling\Domain\Models\ClassSession`)**:
  - Traits: `HasFactory`, `HasPublicId`, `ScopedToInstitution`
  - `$casts`: `'session_type' => SessionType::class`, `'status' => ClassSessionStatus::class`, `'starts_at' => 'immutable_datetime'`, `'ends_at' => 'immutable_datetime'`
  - Scopes: `scopeActive()` (`whereIn('status', [Scheduled, Rescheduled])`), `scopeForInstitution()`, `scopeBetween(CarbonInterface $from, CarbonInterface $to)`.
- **`ScheduleChangeHistory`**: `const UPDATED_AT = null;`, immutable append-only model.

---

## 3. Application Services (`ConflictDetectionService` & `TimetableService`)

### 3.1 `ConflictDetectionService` (Half-Open Interval Math `[starts_at, ends_at)`)
An existing non-cancelled session overlaps `[newStart, newEnd)` if and only if:
```sql
status IN ('scheduled', 'rescheduled')
AND starts_at < :newEnd
AND ends_at > :newStart
```
*(Note: If session A ends at `10:00:00` and session B starts at `10:00:00`, `10:00:00 > 10:00:00` is `false` — back-to-back sessions NEVER falsely collide!)*

Checks executed inside `DB::transaction()` (with `lockForUpdate()` on room/instructor scopes where applicable):
1. **Room Capacity Check:** If `$roomId` present and `section.delivery_mode !== online`, verify `room.status === active` and `room.capacity >= section.capacity` (`422 ROOM_CAPACITY_INSUFFICIENT`).
2. **Room Conflict Check:** No overlapping non-cancelled `class_sessions` OR `exam_sessions` in `$roomId`.
3. **Instructor Conflict Check:** No overlapping non-cancelled `class_sessions` for `$instructorEmployeeId`.
4. **Section Conflict Check:** No overlapping non-cancelled `class_sessions` for `$courseSectionId`.
5. **Student Timetable Conflict Check (used by Enrollment):** Given a student's active enrolled `course_section_id`s in the same `term_id`, verify none of their active `class_sessions` overlap any session of the target section.

### 3.2 `TimetableService`
1. **`createSessions(User $actor, CourseSection $section, CreateSessionsDTO $dto): Collection`**:
   - Supports either explicit dated sessions OR recurring weekly generation (`day_of_week`, `local_start_time`, `local_end_time`, `start_date`, `end_date` converted cleanly from institution/campus IANA timezone to UTC, skipping dates in institution holiday calendar!).
   - Checks all conflicts for every expanded occurrence before inserting any row inside `DB::transaction()`.
2. **`reschedule(User $actor, ClassSession $session, RescheduleSessionDTO $dto): ClassSession`**:
   - Locks session row, validates `ClassSessionStatus` transition, validates conflicts excluding `$session->id`, updates time/room/instructor, inserts `ScheduleChangeHistory`, and emits `OutboxEvent` (`class_session.rescheduled`) notifying affected enrolled students + instructor.
3. **`cancel(User $actor, ClassSession $session, string $reason): ClassSession`**:
   - Locks session, sets `status = cancelled`, `cancellation_reason = $reason`, inserts `ScheduleChangeHistory`, emits `OutboxEvent` (`class_session.cancelled`).
4. **`myTimetable(User $actor, CarbonInterface $from, CarbonInterface $to): Collection`**:
   - Resolves institution timezone; clamps `[from, to]` window to max 90 days (prevents unbounded queries); eager loads `courseSection.offering.course`, `room`, `instructor.user` to avoid N+1.

---

## 4. Form Request Validation Rules

- **`MyTimetableRequest`**: `from` (`required|date`), `to` (`required|date|after:from`), `include_cancelled` (`sometimes|boolean`). Enforce max 90-day span in `withValidator()`.
- **`StoreClassSessionRequest`**: supports single (`starts_at`, `ends_at`) OR `recurrence` block (`day_of_week`, `start_time` `H:i`, `end_time` `H:i`, `starts_on`, `ends_on`), `room_id` (`nullable|string|size:26`), `instructor_id` (`nullable|string|size:26`), `session_type` (`required|in:lecture,lab,tutorial,seminar,workshop`).
- **`RescheduleSessionRequest`**: `starts_at` (`required|date`), `ends_at` (`required|date|after:starts_at`), `room_id` (`sometimes|nullable|string|size:26`), `instructor_id` (`sometimes|nullable|string|size:26`), `reason` (`required|string|min:5|max:500`).
- **`CancelSessionRequest`**: `reason` (`required|string|min:5|max:500`).

---

## 5. API Resource Response Shapes

### `ClassSessionResource`
```json
{
  "id": "01J9XSES000000000000000001",
  "session_type": "lecture",
  "status": "scheduled",
  "starts_at": "2026-09-14T08:00:00Z",
  "ends_at": "2026-09-14T09:30:00Z",
  "timezone": "Africa/Cairo",
  "cancellation_reason": null,
  "course": { "id": "01J9XCRS...", "code": "CS201", "title": "Data Structures" },
  "section": { "id": "01J9XSEC...", "section_code": "01", "delivery_mode": "in_person" },
  "room": { "id": "01J9XRM...", "building": "Engineering Hall", "room_code": "B-204" },
  "instructor": { "id": "01J9XEMP...", "name": "Dr. Omar Khaled" }
}
```

---

## 6. Policy Authorization Rules (`ClassSessionPolicy`)

- **`viewAny` / `view`**: Institution-scoped authenticated user (`sessions.view`).
- **`create` / `update` / `reschedule`**: `academic_affairs_officer` / `department_head` / `faculty_admin` / `university_admin` holding `sessions.create`/`sessions.update` scoped to the offering's department/faculty.
- **`cancel`**: Scoped academic staff OR assigned primary `instructor` on `$session->course_section_id` when institutional setting allows instructor cancellation.

---

## 7. Error Codes & Edge Cases

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `409` | `SCHEDULE_CONFLICT` | Room, instructor, or section overlap detected (details identify conflict type + conflicting session ULID) |
| `422` | `ROOM_CAPACITY_INSUFFICIENT` | Room seats < section capacity |
| `422` | `TIMETABLE_RANGE_TOO_LARGE` | `from`..`to` exceeds 90-day limit |
| `422` | `INVALID_STATE_TRANSITION` | Editing or rescheduling a `cancelled` or `completed` session |
