# Task 02 — Course Offerings, Sections & Instructor Assignments

**Module:** `App\Modules\Academic`  
**Tables:** `course_offerings`, `course_sections`, `course_instructors`  
**Endpoints:**  
- `GET /api/v1/course-offerings`  
- `POST /api/v1/course-offerings`  
- `GET /api/v1/course-offerings/{offeringId}`  
- `PATCH /api/v1/course-offerings/{offeringId}`  
- `GET /api/v1/course-offerings/{offeringId}/sections`  
- `POST /api/v1/course-offerings/{offeringId}/sections`  
- `PATCH /api/v1/sections/{sectionId}`  
- `POST /api/v1/sections/{sectionId}/instructors`  
- `DELETE /api/v1/sections/{sectionId}/instructors/{assignmentId}`  

---

## 1. Database Migrations

### 1.1 `course_offerings`
Instantiates a catalog `course` for a specific `term`, optional `campus`, and optional `program`.

| Column | Type | Nullable | Default | Constraints & Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary key |
| `public_id` | `CHAR(26)` | No | — | ULID (`UNIQUE`) |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `course_id` | `BIGINT UNSIGNED` | No | — | FK → `courses.id` (`ON DELETE RESTRICT`) |
| `term_id` | `BIGINT UNSIGNED` | No | — | FK → `terms.id` (`ON DELETE RESTRICT`) |
| `campus_id` | `BIGINT UNSIGNED` | Yes | `NULL` | `NULL` = institution-wide/online; FK → `campuses.id` (`ON DELETE RESTRICT`) |
| `program_id` | `BIGINT UNSIGNED` | Yes | `NULL` | `NULL` = open to all eligible programs; FK → `programs.id` (`ON DELETE RESTRICT`) |
| `grading_scheme_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Indexed placeholder in Phase 3; FK → `grading_schemes.id` (`ON DELETE RESTRICT`) attached in Phase 4 migration |
| `capacity` | `INT UNSIGNED` | No | — | Maximum enrolled seats across the offering (`CHECK (capacity >= 1)`) |
| `enrolled_count` | `INT UNSIGNED` | No | `0` | Atomically maintained under `SELECT ... FOR UPDATE`; `CHECK (enrolled_count <= capacity)` |
| `waitlist_capacity` | `INT UNSIGNED` | No | `0` | `0` disables waitlist; `CHECK (waitlisted_count <= waitlist_capacity)` |
| `waitlisted_count` | `INT UNSIGNED` | No | `0` | Atomically maintained under `SELECT ... FOR UPDATE` |
| `enrollment_open_at` | `DATETIME` | Yes | `NULL` | Optional override within term window (UTC) |
| `enrollment_close_at` | `DATETIME` | Yes | `NULL` | Optional override within term window (UTC) |
| `requires_approval` | `BOOLEAN` | No | `0` | If `true`, new enrollments enter `pending` instead of `enrolled` |
| `status` | `VARCHAR(24)` | No | `'draft'` | Enum: `draft`, `open`, `closed`, `in_progress`, `completed`, `cancelled` |
| `scope_uniqueness_key` | `VARCHAR(64)` | No | `GENERATED` | `CONCAT(COALESCE(campus_id, 0), ':', COALESCE(program_id, 0))` `STORED` column so MySQL `UNIQUE` handles `NULL` campus/program safely |
| `created_at` | `DATETIME` | No | — | UTC |
| `updated_at` | `DATETIME` | No | — | UTC |

**Indexes & Unique Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_offerings_public_id (public_id)`
- `UNIQUE uq_offerings_course_term_scope (course_id, term_id, scope_uniqueness_key)`
- `INDEX idx_offerings_inst_term_status (institution_id, term_id, status)`
- `INDEX idx_offerings_campus_term (campus_id, term_id, status)`
- `INDEX idx_offerings_program_term (program_id, term_id, status)`
- `INDEX idx_offerings_grading_scheme (grading_scheme_id)`

---

### 1.2 `course_sections`
Represents scheduled delivery groups (e.g., `SEC-01`, `LAB-A`) within a `course_offering`.

| Column | Type | Nullable | Default | Constraints & Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary key |
| `public_id` | `CHAR(26)` | No | — | ULID (`UNIQUE`) |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `course_offering_id` | `BIGINT UNSIGNED` | No | — | FK → `course_offerings.id` (`ON DELETE RESTRICT`) |
| `section_code` | `VARCHAR(32)` | No | — | Normalized uppercase (e.g., `01`, `LAB-A`) |
| `capacity` | `INT UNSIGNED` | No | — | Maximum seats in this section (`CHECK (capacity >= 1)`) |
| `enrolled_count` | `INT UNSIGNED` | No | `0` | Atomically maintained under `SELECT ... FOR UPDATE`; `CHECK (enrolled_count <= capacity)` |
| `delivery_mode` | `VARCHAR(24)` | No | `'in_person'` | Enum: `in_person`, `online`, `hybrid` |
| `status` | `VARCHAR(24)` | No | `'active'` | Enum: `active`, `full`, `closed`, `cancelled` |
| `created_at` | `DATETIME` | No | — | UTC |
| `updated_at` | `DATETIME` | No | — | UTC |

**Indexes & Unique Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_sections_public_id (public_id)`
- `UNIQUE uq_sections_offering_code (course_offering_id, section_code)`
- `INDEX idx_sections_inst_offering_status (institution_id, course_offering_id, status)`

---

### 1.3 `course_instructors`
Links assigned instructors and teaching assistants to a `course_section`.

| Column | Type | Nullable | Default | Constraints & Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary key |
| `public_id` | `CHAR(26)` | No | — | ULID (`UNIQUE`) |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `course_section_id` | `BIGINT UNSIGNED` | No | — | FK → `course_sections.id` (`ON DELETE RESTRICT`) |
| `employee_id` | `BIGINT UNSIGNED` | No | — | FK → `employees.id` (`ON DELETE RESTRICT`) |
| `assignment_role` | `VARCHAR(32)` | No | `'primary'` | Enum: `primary`, `co_instructor`, `teaching_assistant`, `lab_supervisor` |
| `assigned_by` | `BIGINT UNSIGNED` | No | — | FK → `users.id` (`ON DELETE RESTRICT`) |
| `assigned_at` | `DATETIME` | No | — | UTC |
| `removed_by` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `users.id` (`ON DELETE RESTRICT`) |
| `removed_at` | `DATETIME` | Yes | `NULL` | UTC; preserves assignment audit history |
| `active_lock_key` | `TINYINT` | Yes | `GENERATED` | `IF(removed_at IS NULL, 1, NULL)` `STORED` column |
| `created_at` | `DATETIME` | No | — | UTC |
| `updated_at` | `DATETIME` | No | — | UTC |

**Indexes & Unique Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_instructors_public_id (public_id)`
- `UNIQUE uq_instructors_active_assignment (course_section_id, employee_id, assignment_role, active_lock_key)`
- `INDEX idx_instructors_employee_active (employee_id, removed_at)`
- `INDEX idx_instructors_section_active (course_section_id, removed_at)`

---

## 2. Enums, State Machines & Models

### 2.1 Backed PHP 8.3 Enums
- `OfferingStatus: string`: `DRAFT = 'draft'`, `OPEN = 'open'`, `CLOSED = 'closed'`, `IN_PROGRESS = 'in_progress'`, `COMPLETED = 'completed'`, `CANCELLED = 'cancelled'`
  - **Transitions:**
    - `draft` → `open | cancelled`
    - `open` → `closed | in_progress | cancelled`
    - `closed` → `open | in_progress | cancelled`
    - `in_progress` → `completed | cancelled`
    - `completed` → `[]` (terminal)
    - `cancelled` → `[]` (terminal)
- `SectionStatus: string`: `ACTIVE = 'active'`, `FULL = 'full'`, `CLOSED = 'closed'`, `CANCELLED = 'cancelled'`
- `DeliveryMode: string`: `IN_PERSON = 'in_person'`, `ONLINE = 'online'`, `HYBRID = 'hybrid'`
- `InstructorAssignmentRole: string`: `PRIMARY = 'primary'`, `CO_INSTRUCTOR = 'co_instructor'`, `TEACHING_ASSISTANT = 'teaching_assistant'`, `LAB_SUPERVISOR = 'lab_supervisor'`

### 2.2 Models

#### `CourseOffering` (`App\Modules\Academic\Domain\Models\CourseOffering`)
- **Traits:** `HasFactory`, `HasPublicId`, `ScopedToInstitution`
- **`$fillable`:** `['institution_id', 'course_id', 'term_id', 'campus_id', 'program_id', 'grading_scheme_id', 'capacity', 'waitlist_capacity', 'enrollment_open_at', 'enrollment_close_at', 'requires_approval', 'status']` *(Note: `enrolled_count` and `waitlisted_count` are NEVER mass-assignable; mutated only atomically under row lock)*
- **`$casts`:** `'capacity' => 'integer'`, `'enrolled_count' => 'integer'`, `'waitlist_capacity' => 'integer'`, `'waitlisted_count' => 'integer'`, `'enrollment_open_at' => 'immutable_datetime'`, `'enrollment_close_at' => 'immutable_datetime'`, `'requires_approval' => 'boolean'`, `'status' => OfferingStatus::class`
- **Relationships:** `course()`, `term()`, `campus()`, `program()`, `sections()`, `enrollments()`, `examSessions()`
- **Scopes:**
  - `scopeActive(Builder $q)`: `whereIn('status', [OfferingStatus::OPEN, OfferingStatus::IN_PROGRESS])`
  - `scopeOpenForEnrollment(Builder $q)`: `where('status', OfferingStatus::OPEN)`
  - `scopeForInstitution(Builder $q, int $institutionId)`
  - `scopeForTerm(Builder $q, int $termId)`
- **Computed Helpers:** `remainingSeats(): int` (`max(0, $this->capacity - $this->enrolled_count)`), `remainingWaitlistSeats(): int`

#### `CourseSection` (`App\Modules\Academic\Domain\Models\CourseSection`)
- **Traits:** `HasFactory`, `HasPublicId`, `ScopedToInstitution`
- **`$fillable`:** `['institution_id', 'course_offering_id', 'section_code', 'capacity', 'delivery_mode', 'status']`
- **`$casts`:** `'capacity' => 'integer'`, `'enrolled_count' => 'integer'`, `'delivery_mode' => DeliveryMode::class`, `'status' => SectionStatus::class`
- **Relationships:** `offering()`, `instructors()` (`hasMany(CourseInstructor::class)->whereNull('removed_at')`), `allInstructorHistory()`, `classSessions()`, `enrollments()`
- **Scopes:** `scopeActive()` (`whereIn('status', [SectionStatus::ACTIVE, SectionStatus::FULL])`), `scopeForInstitution()`

#### `CourseInstructor` (`App\Modules\Academic\Domain\Models\CourseInstructor`)
- **Traits:** `HasFactory`, `HasPublicId`, `ScopedToInstitution`
- **`$fillable`:** `['institution_id', 'course_section_id', 'employee_id', 'assignment_role', 'assigned_by', 'assigned_at', 'removed_by', 'removed_at']`
- **`$casts`:** `'assignment_role' => InstructorAssignmentRole::class`, `'assigned_at' => 'immutable_datetime'`, `'removed_at' => 'immutable_datetime'`
- **Relationships:** `section()`, `employee()`, `assignedBy()`, `removedBy()`
- **Scopes:** `scopeActive()` (`whereNull('removed_at')`), `scopeForInstitution()`, `scopeWithRole(Builder $q, InstructorAssignmentRole|string $role)`

---

## 3. Application Services (Step-by-Step Logic)

### 3.1 `CourseOfferingService`
1. **`list(array $filters, User $actor): LengthAwarePaginator`**
   - Filter allowlist: `term_id`, `course_id`, `campus_id`, `program_id`, `department_id` (joined via `course`), `status`, `has_available_seats` (`enrolled_count < capacity`), `search` (`course.code` / `course.title`).
   - Students see only `open` (or `in_progress` if enrolled) offerings scoped to their `institution_id`, matching their `campus_id` (or `campus_id IS NULL`) and `program_id` (or `program_id IS NULL`).
   - Eager load `course.department`, `term`, `campus`, `program`, plus `sections.instructors.employee.user` (`withCount` where needed) — zero N+1.
2. **`create(CreateOfferingDTO $dto, User $actor): CourseOffering`**
   - Inside `DB::transaction()`:
     - Verify `course` is `active` in actor's institution.
     - Verify `term` belongs to actor's institution and is not `archived`/`closed`.
     - If `campus_id` provided, verify campus belongs to same institution and is `active`.
     - If `program_id` provided, verify program belongs to same institution and is `active`.
     - Validate `enrollment_open_at < enrollment_close_at` and both lie within term bounds (if configured).
     - Insert `CourseOffering` (catch unique collision → `409 OFFERING_ALREADY_EXISTS`).
     - Write `audit_logs` (`action: 'offering.created'`).
3. **`update(CourseOffering $offering, UpdateOfferingDTO $dto, User $actor): CourseOffering`**
   - Inside `DB::transaction()`:
     - Lock `$offering` row (`lockForUpdate()`).
     - Cannot lower `capacity` below current `$offering->enrolled_count` (`422 CAPACITY_BELOW_ENROLLED_COUNT`).
     - Cannot lower `waitlist_capacity` below current `$offering->waitlisted_count` (`422 WAITLIST_CAPACITY_BELOW_COUNT`).
     - Validate status transition via `OfferingStatus::canTransitionTo()`.
     - If transitioning to `cancelled`: reject if active `enrolled` students exist unless `force_cancel` is explicitly authorized and accompanied by cancellation workflow (`409 OFFERING_HAS_ACTIVE_ENROLLMENTS`).
     - Record `audit_logs` + emit `CourseOfferingUpdated` `outbox_events` if enrollment window/status changed.

### 3.2 `CourseSectionService`
1. **`create(CourseOffering $offering, CreateSectionDTO $dto, User $actor): CourseSection`**
   - Inside `DB::transaction()`:
     - Lock `$offering` (`lockForUpdate()`).
     - Ensure `$offering->status` is not `completed` or `cancelled`.
     - Normalize `section_code = strtoupper(trim($dto->sectionCode))`.
     - Validate section capacity policy: `section.capacity <= offering.capacity` (and optionally warn/enforce sum of active section capacities).
     - Create `CourseSection` and log `audit_logs`.
2. **`update(CourseSection $section, UpdateSectionDTO $dto, User $actor): CourseSection`**
   - Lock `$section` (`lockForUpdate()`).
   - Cannot reduce `capacity` below `$section->enrolled_count` (`422 CAPACITY_BELOW_ENROLLED_COUNT`).
   - If `capacity > enrolled_count` and status was `full`, automatically flip status back to `active`.

### 3.3 `InstructorAssignmentService`
1. **`assign(CourseSection $section, AssignInstructorDTO $dto, User $actor): CourseInstructor`**
   - Inside `DB::transaction()`:
     - Lock `$section` (`lockForUpdate()`).
     - Resolve `Employee` within `$section->institution_id`; verify `employment_status === 'active'`.
     - Verify the employee's `User` holds an active `instructor` or `teaching_assistant` role via `User::scopeWithRole()` in the appropriate organizational scope (`institution`, `campus`, `faculty`, or `department` owning the course). Specifically, `primary` and `co_instructor` require `instructor` role; `teaching_assistant` requires `teaching_assistant` or `instructor` role.
     - Check active class sessions of `$section`: if `$section` already has scheduled `class_sessions`, call `SchedulingConflictContract::assertInstructorAvailable()` across those session windows (`409 SCHEDULE_CONFLICT` if assigning this instructor creates a double-booking).
     - Create `CourseInstructor` row (catch duplicate active assignment → `409 INSTRUCTOR_ALREADY_ASSIGNED`).
     - Write `audit_logs` and `OutboxEvent` (`InstructorAssignedToSection`).
2. **`unassign(CourseSection $section, CourseInstructor $assignment, User $actor): void`**
   - Verify `$assignment->course_section_id === $section->id` and `$assignment->removed_at === null` (`404` otherwise).
   - Inside `DB::transaction()`:
     - Set `removed_at = now('UTC')`, `removed_by = $actor->id` (preserves historical assignment for grade/attendance audit!).
     - Clear `instructor_employee_id` on future unstarted `class_sessions` of this section where this employee was assigned (or flag for reassignment) and log `audit_logs` + `OutboxEvent` (`InstructorRemovedFromSection`).

---

## 4. Form Request Validation Rules

### `IndexOfferingsRequest`
- `term_id`: `sometimes|string|size:26`
- `course_id`: `sometimes|string|size:26`
- `campus_id`: `sometimes|string|size:26`
- `program_id`: `sometimes|string|size:26`
- `department_id`: `sometimes|string|size:26`
- `status`: `sometimes|string|in:draft,open,closed,in_progress,completed,cancelled`
- `has_available_seats`: `sometimes|boolean`
- `search`: `sometimes|string|max:100`
- `sort`: `sometimes|string|in:created_at,capacity,enrolled_count`
- `direction`: `sometimes|string|in:asc,desc`
- `per_page`: `sometimes|integer|min:1|max:100`

### `StoreOfferingRequest`
- `course_id`: `required|string|size:26|exists:courses,public_id`
- `term_id`: `required|string|size:26|exists:terms,public_id`
- `campus_id`: `nullable|string|size:26|exists:campuses,public_id`
- `program_id`: `nullable|string|size:26|exists:programs,public_id`
- `capacity`: `required|integer|min:1|max:5000`
- `waitlist_capacity`: `sometimes|integer|min:0|max:1000`
- `enrollment_open_at`: `nullable|date`
- `enrollment_close_at`: `nullable|date|after:enrollment_open_at`
- `requires_approval`: `sometimes|boolean`
- `status`: `sometimes|string|in:draft,open`

### `UpdateOfferingRequest`
- `capacity`: `sometimes|integer|min:1|max:5000`
- `waitlist_capacity`: `sometimes|integer|min:0|max:1000`
- `enrollment_open_at`: `nullable|date`
- `enrollment_close_at`: `nullable|date|after:enrollment_open_at`
- `requires_approval`: `sometimes|boolean`
- `status`: `sometimes|string|in:draft,open,closed,in_progress,completed,cancelled`

### `StoreSectionRequest` / `UpdateSectionRequest`
- `section_code`: `required|string|min:1|max:32|regex:/^[A-Za-z0-9\-_]+$/` (`sometimes` on update)
- `capacity`: `required|integer|min:1|max:2000` (`sometimes` on update)
- `delivery_mode`: `required|string|in:in_person,online,hybrid` (`sometimes` on update)
- `status`: `sometimes|string|in:active,closed,cancelled`

### `AssignInstructorRequest`
- `employee_id`: `required|string|size:26|exists:employees,public_id`
- `assignment_role`: `required|string|in:primary,co_instructor,teaching_assistant,lab_supervisor`

---

## 5. API Resource Response Shapes

### `CourseOfferingResource` (`GET /course-offerings/{offeringId}`)
```json
{
  "data": {
    "id": "01J9X5OFF0001...",
    "status": "open",
    "capacity": 60,
    "enrolled_count": 42,
    "remaining_seats": 18,
    "waitlist_capacity": 15,
    "waitlisted_count": 0,
    "requires_approval": false,
    "enrollment_open_at": "2026-08-25T06:00:00Z",
    "enrollment_close_at": "2026-09-10T20:59:59Z",
    "course": {
      "id": "01J9X2K4M8P9Q2R3S4T5V6W7X8",
      "code": "CS201",
      "title": "Data Structures & Algorithms",
      "credit_hours": "3.00",
      "course_type": "core"
    },
    "term": {
      "id": "01J9X1TERM01...",
      "code": "FALL2026",
      "name": "Fall 2026"
    },
    "campus": {
      "id": "01J9X1CAMP01...",
      "code": "MAIN",
      "name": "Main Campus",
      "timezone": "Africa/Cairo"
    },
    "program": null,
    "sections": [
      {
        "id": "01J9X5SEC0001...",
        "section_code": "01",
        "capacity": 30,
        "enrolled_count": 22,
        "delivery_mode": "in_person",
        "status": "active",
        "instructors": [
          {
            "assignment_id": "01J9X5INS0001...",
            "employee_id": "01J9X1EMP0001...",
            "name": "Dr. Nadia Hassan",
            "assignment_role": "primary",
            "assigned_at": "2026-08-20T09:00:00Z"
          }
        ]
      }
    ],
    "created_at": "2026-08-18T11:00:00Z",
    "updated_at": "2026-08-20T09:00:00Z"
  },
  "meta": {
    "request_id": "01J9Z1...",
    "timestamp": "2026-09-01T08:00:00Z"
  }
}
```

---

## 6. Policy Authorization Rules (`CourseOfferingPolicy`, `CourseSectionPolicy`)

| Action | Allowed Roles | Organizational Scope |
| :--- | :--- | :--- |
| `viewAny` / `view` | Any authenticated user with `offerings.view` / `sections.view` | Institution match. Students see `open` (or `in_progress` if enrolled) offerings; staff see all statuses in their scope (`institution → campus → faculty → department`). |
| `create` / `update` (offering & section) | `super_admin`, `university_admin`, `academic_affairs_officer`, `faculty_admin`, `department_head` | Actor's role assignment scope must cover: (1) `course.department` (`institution`, `faculty`, or `department`), and (2) `offering.campus_id` if actor has a campus-scoped assignment. |
| `assignInstructor` / `removeInstructor` | Same roles with `sections.assign_instructors` | Actor's scope covers `course_offering.course.department` (`institution → faculty → department`). |

---

## 7. Error Codes & Edge Cases

| Edge Case | Expected Behavior | HTTP & Error Code |
| :--- | :--- | :--- |
| Duplicate offering for same `(course, term, campus, program)` | Blocked by service + `uq_offerings_course_term_scope` | `409 OFFERING_ALREADY_EXISTS` |
| Offering `capacity` lowered below `enrolled_count` | Transaction aborts | `422 CAPACITY_BELOW_ENROLLED_COUNT` |
| Assigning an employee who lacks active `instructor`/`teaching_assistant` role | `scopeWithRole()` check fails | `422 INSTRUCTOR_ROLE_INVALID` |
| Assigning an instructor whose section sessions conflict with their existing schedule | Conflict check aborts assignment | `409 SCHEDULE_CONFLICT` |
| Removing an instructor who previously marked attendance or grades | `removed_at` set instead of row deletion; historical attribution intact | `204 No Content` |
| Cancelling an offering while `enrolled` students remain | Rejected unless formal drop/transfer workflow executed | `409 OFFERING_HAS_ACTIVE_ENROLLMENTS` |
