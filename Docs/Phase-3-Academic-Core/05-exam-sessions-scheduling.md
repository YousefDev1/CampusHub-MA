# Task 05 — Exam Sessions & Student Seating Assignments

**Module:** `App\Modules\Scheduling`  
**Tables:** `exam_sessions` (Phase 3 core table #11), plus `exam_student_assignments` extension blueprint (Master Spec §9.4 & §11.7)  
**Endpoints:**  
- `GET /api/v1/me/exams`  
- `GET /api/v1/exam-sessions`  
- `POST /api/v1/exam-sessions`  
- `GET /api/v1/exam-sessions/{examSessionId}`  
- `PATCH /api/v1/exam-sessions/{examSessionId}`  
- `POST /api/v1/exam-sessions/{examSessionId}/assign-students` *(Activated when `exam_student_assignments` migration is enabled)*

**Dependencies:** Task 02 (`course_offerings`), Task 03 (`enrollments`), Task 04 (`ConflictDetectionService`), Phase 2 (`rooms`)

---

## 1. Database Migrations

### 1.1 `exam_sessions`
| Column | Type | Nullable | Default | Constraints & Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | No | — | `UNIQUE` (`uq_exam_sessions_public_id`); ULID |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `term_id` | `BIGINT UNSIGNED` | No | — | FK → `terms.id` (`ON DELETE RESTRICT`) |
| `course_offering_id` | `BIGINT UNSIGNED` | No | — | FK → `course_offerings.id` (`ON DELETE RESTRICT`) |
| `exam_type` | `VARCHAR(24)` | No | — | Enum: `midterm`, `final`, `quiz`, `practical`, `makeup` |
| `room_id` | `BIGINT UNSIGNED` | No | — | FK → `rooms.id` (`ON DELETE RESTRICT`) |
| `starts_at` | `DATETIME` | No | — | UTC start time |
| `ends_at` | `DATETIME` | No | — | UTC end time (`CHECK (ends_at > starts_at)`) |
| `capacity` | `SMALLINT UNSIGNED` | No | — | Seat allocation limit (`<= room.exam_capacity` or `room.capacity`) |
| `status` | `VARCHAR(24)` | No | `'scheduled'` | Enum: `draft`, `scheduled`, `in_progress`, `completed`, `cancelled` |
| `instructions` | `TEXT` | Yes | `NULL` | Exam rules, allowed calculators, notes |
| `created_by` | `BIGINT UNSIGNED` | No | — | FK → `users.id` (`ON DELETE RESTRICT`) |
| `created_at`, `updated_at` | `DATETIME` | No | — | UTC |

**Indexes:**
- `UNIQUE uq_exam_sessions_public_id (public_id)`
- `INDEX idx_exam_sessions_offering_type (course_offering_id, exam_type, status)`
- `INDEX idx_exam_sessions_room_time (room_id, status, starts_at, ends_at)`
- `INDEX idx_exam_sessions_inst_term_time (institution_id, term_id, starts_at)`

### 1.2 `exam_student_assignments` (Extension Table — Master Spec §9.4)
Maps enrolled students to specific exam rooms and seat numbers when a large offering splits across multiple exam halls:
- `id` (`BIGINT UNSIGNED` PK), `institution_id` (`RESTRICT`), `exam_session_id` (FK `CASCADE`), `student_id` (FK `RESTRICT`), `seat_number` (`VARCHAR(16)` nullable), `attendance_status` (`VARCHAR(24)` nullable), timestamps.
- `UNIQUE uq_exam_assignment_student (exam_session_id, student_id)`
- `UNIQUE uq_exam_assignment_seat (exam_session_id, seat_number)`

---

## 2. Enums & Models

- **`ExamType: string`**: `Midterm`, `Final`, `Quiz`, `Practical`, `Makeup`
- **`ExamSessionStatus: string`**: `Draft`, `Scheduled`, `InProgress`, `Completed`, `Cancelled`
- **`ExamSession`**: Traits `HasFactory`, `HasPublicId`, `ScopedToInstitution`. Scopes: `scopeActive()`, `scopeForInstitution()`, `scopeForTerm()`.

---

## 3. Application Service (`ExamSchedulingService`)

1. **`create(User $actor, CreateExamSessionDTO $dto): ExamSession`**:
   - Inside `DB::transaction()`:
     - Lock `Room` and `CourseOffering` rows.
     - Verify `room.status === active` and `$dto->capacity <= ($room->exam_capacity ?? $room->capacity)` (`422 ROOM_CAPACITY_INSUFFICIENT`).
     - Verify no room time overlap with existing `exam_sessions` OR `class_sessions` (`409 SCHEDULE_CONFLICT`).
     - Verify no **student double-booking**: check whether any `enrolled` student in `$offering` already has another `exam_session` overlapping `[starts_at, ends_at)` across any of their other active enrollments in the same term (`409 STUDENT_EXAM_CONFLICT`).
     - Persist `ExamSession`, record `AuditLog`, emit `OutboxEvent` (`exam_session.scheduled`) if `status = scheduled`.
2. **`assignStudents(User $actor, ExamSession $exam, array $assignments): Collection`**:
   - Locks `ExamSession` row, verifies total assigned students `<= $exam->capacity`, verifies every student is `enrolled` in `$exam->course_offering_id`, assigns unique seat numbers cleanly.
3. **`getMyExams(User $actor, ?string $termPublicId): Collection`**:
   - Resolves student's `enrolled` `course_offering_id`s (or instructor's assigned offerings), fetches `scheduled`/`in_progress`/`completed` `exam_sessions` ordered by `starts_at ASC`, joining room & seat assignment if allocated.

---

## 4. Form Requests, API Resources & Policies

- **`StoreExamSessionRequest` / `UpdateExamSessionRequest`**: validate `course_offering_id`, `exam_type`, `room_id`, `starts_at`, `ends_at`, `capacity`, `instructions`, `status`.
- **`AssignExamStudentsRequest`**: `assignments` array (`student_id`, `seat_number`).
- **`ExamSessionResource`**: `id` (ULID), `exam_type`, `status`, `starts_at`, `ends_at`, `timezone`, `capacity`, `instructions`, `course`, `room`, `seat_number` (contextual for `/me/exams`).
- **`ExamSessionPolicy`**: `viewAny`/`view` (`exams.view` or enrolled/assigned user); `create`/`update`/`assignStudents` (`exams.create`/`exams.update` scoped to offering's department/faculty).

---

## 5. Error Codes & Edge Cases

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `409` | `SCHEDULE_CONFLICT` | Exam room already booked for a class or another exam |
| `409` | `STUDENT_EXAM_CONFLICT` | One or more enrolled students have another exam at overlapping time |
| `422` | `ROOM_CAPACITY_INSUFFICIENT` | Requested exam capacity exceeds `room.exam_capacity` |
| `422` | `STUDENT_NOT_ENROLLED_IN_OFFERING` | Seat assignment targets student not `enrolled` in offering |
