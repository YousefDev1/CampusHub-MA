# Task 01 — Course Catalog, Prerequisites & Program Curriculum

**Module:** `App\Modules\Academic`  
**Tables:** `courses`, `course_prerequisites`, `program_curriculum_courses`  
**Endpoints:**  
- `GET /api/v1/courses`  
- `POST /api/v1/courses`  
- `GET /api/v1/courses/{courseId}`  
- `PATCH /api/v1/courses/{courseId}`  
- `GET /api/v1/courses/{courseId}/prerequisites`  
- `PUT /api/v1/courses/{courseId}/prerequisites`  
- `GET /api/v1/programs/{programId}/curriculum`  
- `PUT /api/v1/programs/{programId}/curriculum`  

---

## 1. Database Migrations

### 1.1 `courses`
Stores reusable catalog course definitions independent of academic terms.

| Column | Type | Nullable | Default | Constraints & Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary key |
| `public_id` | `CHAR(26)` | No | — | ULID (`UNIQUE`) |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `department_id` | `BIGINT UNSIGNED` | No | — | FK → `departments.id` (`ON DELETE RESTRICT`) |
| `code` | `VARCHAR(32)` | No | — | Normalized uppercase (e.g. `CS201`) |
| `title` | `VARCHAR(255)` | No | — | Course title |
| `description` | `TEXT` | Yes | `NULL` | Syllabus summary |
| `credit_hours` | `DECIMAL(4,2)` | No | — | `CHECK (credit_hours >= 0.00 AND credit_hours <= 24.00)` (never `FLOAT`) |
| `lecture_hours` | `DECIMAL(4,2)` | No | `0.00` | Weekly lecture contact hours |
| `lab_hours` | `DECIMAL(4,2)` | No | `0.00` | Weekly lab/tutorial contact hours |
| `course_type` | `VARCHAR(32)` | No | `'core'` | Enum: `core`, `elective`, `general_education`, `lab`, `capstone`, `internship` |
| `status` | `VARCHAR(24)` | No | `'active'` | Enum: `draft`, `active`, `inactive`, `archived` |
| `created_at` | `DATETIME` | No | — | UTC |
| `updated_at` | `DATETIME` | No | — | UTC |

**Indexes & Unique Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uq_courses_public_id (public_id)`
- `UNIQUE uq_courses_institution_code (institution_id, code)`
- `INDEX idx_courses_inst_dept_status (institution_id, department_id, status)`
- `INDEX idx_courses_inst_type_status (institution_id, course_type, status)`
- `FULLTEXT INDEX ft_courses_search (code, title)` (for MySQL full-text catalog search)

**Foreign Key Behavior:**
- `institution_id` → `ON DELETE RESTRICT`
- `department_id` → `ON DELETE RESTRICT` (a department cannot be deleted while owning courses)

---

### 1.2 `course_prerequisites`
Stores directed prerequisite/corequisite edges between catalog courses (`course_id` requires `prerequisite_course_id`).

| Column | Type | Nullable | Default | Constraints & Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary key |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `course_id` | `BIGINT UNSIGNED` | No | — | Target course; FK → `courses.id` (`ON DELETE CASCADE`) |
| `prerequisite_course_id` | `BIGINT UNSIGNED` | No | — | Required course; FK → `courses.id` (`ON DELETE RESTRICT`) |
| `prerequisite_type` | `VARCHAR(24)` | No | `'mandatory'` | Enum: `mandatory`, `corequisite`, `recommended` |
| `minimum_grade` | `DECIMAL(5,2)` | Yes | `NULL` | Minimum numeric score/percentage required (e.g. `60.00`); `CHECK (minimum_grade IS NULL OR (minimum_grade >= 0.00 AND minimum_grade <= 100.00))` |
| `created_at` | `DATETIME` | No | — | UTC |
| `updated_at` | `DATETIME` | No | — | UTC |

**Database Constraints & Indexes:**
- `UNIQUE uq_course_prereq_pair (course_id, prerequisite_course_id)`
- `CHECK chk_no_self_prerequisite (course_id <> prerequisite_course_id)`
- `INDEX idx_prereq_inst_course (institution_id, course_id)`
- `INDEX idx_prereq_reverse (prerequisite_course_id, course_id)` (speeds up impact/cycle checks)

**Foreign Key Behavior:**
- `course_id` → `ON DELETE CASCADE` (removing an unused draft course removes its outgoing prerequisite rows)
- `prerequisite_course_id` → `ON DELETE RESTRICT` (cannot delete a course that other courses depend on)

---

### 1.3 `program_curriculum_courses`
Maps catalog courses into a degree program's curriculum structure by academic level.

| Column | Type | Nullable | Default | Constraints & Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary key |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `program_id` | `BIGINT UNSIGNED` | No | — | FK → `programs.id` (`ON DELETE CASCADE`) |
| `course_id` | `BIGINT UNSIGNED` | No | — | FK → `courses.id` (`ON DELETE RESTRICT`) |
| `academic_level_id` | `BIGINT UNSIGNED` | No | — | FK → `academic_levels.id` (`ON DELETE RESTRICT`) |
| `recommended_term` | `TINYINT UNSIGNED` | Yes | `NULL` | e.g., `1`, `2`, `3` within the level (`CHECK (recommended_term IS NULL OR recommended_term >= 1)`) |
| `required_flag` | `BOOLEAN` | No | `1` | `true` = mandatory for graduation; `false` = elective |
| `elective_group` | `VARCHAR(64)` | Yes | `NULL` | Optional pool key (e.g., `TECH_ELECTIVE_A`) |
| `created_at` | `DATETIME` | No | — | UTC |
| `updated_at` | `DATETIME` | No | — | UTC |

**Indexes & Unique Constraints:**
- `UNIQUE uq_curriculum_program_course (program_id, course_id)`
- `INDEX idx_curriculum_program_level (program_id, academic_level_id, required_flag)`
- `INDEX idx_curriculum_inst_course (institution_id, course_id)`

---

## 2. Enums, Traits & Models

### 2.1 Backed PHP 8.3 Enums (`App\Modules\Academic\Domain\Enums`)
- `CourseType: string`: `CORE = 'core'`, `ELECTIVE = 'elective'`, `GENERAL_EDUCATION = 'general_education'`, `LAB = 'lab'`, `CAPSTONE = 'capstone'`, `INTERNSHIP = 'internship'`
- `CourseStatus: string`: `DRAFT = 'draft'`, `ACTIVE = 'active'`, `INACTIVE = 'inactive'`, `ARCHIVED = 'archived'`
  - Allowed transitions: `draft -> active | archived`, `active -> inactive | archived`, `inactive -> active | archived`, `archived -> []` (terminal; historical offerings preserved).
- `PrerequisiteType: string`: `MANDATORY = 'mandatory'`, `COREQUISITE = 'corequisite'`, `RECOMMENDED = 'recommended'`

### 2.2 `Course` (`App\Modules\Academic\Domain\Models\Course`)
- **Traits:** `HasFactory`, `HasPublicId` (generates ULID on `creating`, configures `getRouteKeyName()` to `'public_id'`), `ScopedToInstitution` (global scope filtering by authenticated/active `institution_id`).
- **`$fillable`:** `['institution_id', 'department_id', 'code', 'title', 'description', 'credit_hours', 'lecture_hours', 'lab_hours', 'course_type', 'status']`
- **`$casts`:**
  - `'credit_hours' => 'decimal:2'`
  - `'lecture_hours' => 'decimal:2'`
  - `'lab_hours' => 'decimal:2'`
  - `'course_type' => CourseType::class`
  - `'status' => CourseStatus::class`
- **Relationships:**
  - `institution()`: `belongsTo(Institution::class)`
  - `department()`: `belongsTo(Department::class)`
  - `prerequisites()`: `hasMany(CoursePrerequisite::class, 'course_id')`
  - `prerequisiteCourses()`: `belongsToMany(Course::class, 'course_prerequisites', 'course_id', 'prerequisite_course_id')->withPivot(['prerequisite_type', 'minimum_grade'])->withTimestamps()`
  - `dependentCourses()`: `belongsToMany(Course::class, 'course_prerequisites', 'prerequisite_course_id', 'course_id')`
  - `curriculumEntries()`: `hasMany(ProgramCurriculumCourse::class, 'course_id')`
  - `offerings()`: `hasMany(CourseOffering::class, 'course_id')`
- **Scopes:**
  - `scopeActive(Builder $query): Builder` → `where('status', CourseStatus::ACTIVE)`
  - `scopeForInstitution(Builder $query, int $institutionId): Builder` → `withoutGlobalScope(InstitutionScope::class)->where('institution_id', $institutionId)`
  - `scopeForDepartment(Builder $query, int $departmentId): Builder` → `where('department_id', $departmentId)`
  - `scopeSearch(Builder $query, string $term): Builder` → safe parameterized `LIKE` on `code` / `title` (or `MATCH ... AGAINST` for >= 3 chars).

### 2.3 `CoursePrerequisite` (`App\Modules\Academic\Domain\Models\CoursePrerequisite`)
- **Traits:** `HasFactory`, `ScopedToInstitution`
- **`$fillable`:** `['institution_id', 'course_id', 'prerequisite_course_id', 'prerequisite_type', 'minimum_grade']`
- **`$casts`:** `'prerequisite_type' => PrerequisiteType::class`, `'minimum_grade' => 'decimal:2'`
- **Relationships:** `course()`, `prerequisiteCourse()`
- **Scopes:** `scopeForInstitution()`, `scopeMandatory()` (`where('prerequisite_type', PrerequisiteType::MANDATORY)`)

### 2.4 `ProgramCurriculumCourse` (`App\Modules\Academic\Domain\Models\ProgramCurriculumCourse`)
- **Traits:** `HasFactory`, `ScopedToInstitution`
- **`$fillable`:** `['institution_id', 'program_id', 'course_id', 'academic_level_id', 'recommended_term', 'required_flag', 'elective_group']`
- **`$casts`:** `'recommended_term' => 'integer'`, `'required_flag' => 'boolean'`
- **Relationships:** `program()`, `course()`, `academicLevel()`
- **Scopes:** `scopeForInstitution()`, `scopeForProgram(int $programId)`, `scopeRequired()`

---

## 3. Application Services (Step-by-Step Logic)

### 3.1 `CourseCatalogService`
1. **`list(array $filters, User $actor): LengthAwarePaginator`**
   - Apply allowlisted filters: `department_id` (resolved from ULID), `course_type`, `status` (students/non-admins restricted to `active` unless actor has `courses.view_inactive`), `search` (allowlisted `code`/`title`).
   - Apply allowlisted sort (`code`, `title`, `credit_hours`, `created_at`) and direction (`asc`/`desc`), default `code asc`.
   - Eager load `department.faculty` to prevent N+1 queries.
   - Return `paginate($perPage)` (bounded `1..100`, default `20`).
2. **`create(CreateCourseDTO $dto, User $actor): Course`**
   - Resolve `department` within `$actor->institution_id`; verify department is `active`.
   - Normalize `code = strtoupper(trim($dto->code))`.
   - Inside `DB::transaction()`:
     - Check uniqueness of `(institution_id, code)` (catch SQLSTATE `23000` as backup → throw `409 DUPLICATE_COURSE_CODE`).
     - Create `Course` (ULID `public_id` auto-assigned by `HasPublicId`).
     - Write `audit_logs` record (`action: 'course.created'`, `after_json`).
   - Return freshly loaded `Course` with `department`.
3. **`update(Course $course, UpdateCourseDTO $dto, User $actor): Course`**
   - Inside `DB::transaction()`:
     - Lock `Course` row (`lockForUpdate()`).
     - Validate status transition via `CourseStatus::canTransitionTo()` (`422 INVALID_STATE_TRANSITION`).
     - Prevent changing `department_id` or `credit_hours` if active/in-progress `course_offerings` exist for the current or future terms unless actor holds `courses.override_locked_fields` (otherwise `409 COURSE_HAS_ACTIVE_OFFERINGS`).
     - Snapshot `before_json`, apply updates, save, write `audit_logs` (`action: 'course.updated'`).
   - Return updated `Course`.

### 3.2 `PrerequisiteGraphService`
1. **`syncPrerequisites(Course $course, array $items, User $actor): Collection`**
   - Each item contains `{ prerequisite_course_public_id, prerequisite_type, minimum_grade }`.
   - Inside `DB::transaction()`:
     - Lock target `$course` row.
     - Resolve all `prerequisite_course_public_id`s inside `$course->institution_id` (any missing or cross-institution course throws `422 INVALID_PREREQUISITE_COURSE`).
     - Reject self-reference (`$prereqCourse->id === $course->id` → `422 SELF_PREREQUISITE_NOT_ALLOWED`).
     - Reject duplicate `prerequisite_course_id` entries in the payload (`422 DUPLICATE_PREREQUISITE`).
     - **DAG Cycle Detection (BFS/DFS):**
       - For each proposed `prerequisite_course_id` (say $P$), traverse existing prerequisite edges starting from $P$ (`P -> ...`).
       - If traversal reaches `$course->id`, adding `$course -> P` creates a cycle → abort with `422 PREREQUISITE_CYCLE_DETECTED` and include the cycle path in `error.details`.
       - Also guard against `corequisite` mutual loops if `corequisite` is asymmetric, or document symmetric corequisites explicitly (Campus Hub treats prerequisites as a strict DAG; mutual corequisites are rejected unless explicitly configured as symmetric pair).
     - Delete existing `course_prerequisites` for `$course->id` and bulk-insert validated rows.
     - Record `audit_logs` (`action: 'course.prerequisites_synced'`, `before_json`, `after_json`).
   - Return `CoursePrerequisite` collection eager-loading `prerequisiteCourse.department`.

### 3.3 `CurriculumService`
1. **`getForProgram(Program $program, array $filters): Collection|LengthAwarePaginator`**
   - Verify `$program` belongs to current institution.
   - Filter optionally by `academic_level_id`, `required_flag`, `recommended_term`.
   - Eager load `course.department`, `academicLevel`, ordered by `academic_levels.sequence ASC`, `recommended_term ASC`, `courses.code ASC`.
2. **`syncForProgram(Program $program, array $items, User $actor): Collection`**
   - Inside `DB::transaction()`:
     - Lock `$program` row.
     - Resolve all `course_id`s and `academic_level_id`s inside `$program->department->faculty->institution_id`.
     - Validate no duplicate `course_id` in payload.
     - Validate `elective_group` is null when `required_flag = true` (or allowed per curriculum policy).
     - Replace `program_curriculum_courses` rows for `$program->id`.
     - Write `audit_logs` (`action: 'program.curriculum_synced'`).
   - Return synced curriculum items.

---

## 4. Form Request Validation Rules

### `IndexCoursesRequest`
- `department_id`: `sometimes|string|size:26` (ULID)
- `course_type`: `sometimes|string|in:core,elective,general_education,lab,capstone,internship`
- `status`: `sometimes|string|in:draft,active,inactive,archived`
- `search`: `sometimes|string|max:100`
- `sort`: `sometimes|string|in:code,title,credit_hours,created_at`
- `direction`: `sometimes|string|in:asc,desc`
- `per_page`: `sometimes|integer|min:1|max:100`

### `StoreCourseRequest`
- `department_id`: `required|string|size:26|exists:departments,public_id`
- `code`: `required|string|min:2|max:32|regex:/^[A-Za-z0-9\-_]+$/`
- `title`: `required|string|min:3|max:255`
- `description`: `nullable|string|max:5000`
- `credit_hours`: `required|numeric|decimal:0,2|min:0|max:24`
- `lecture_hours`: `sometimes|numeric|decimal:0,2|min:0|max:40`
- `lab_hours`: `sometimes|numeric|decimal:0,2|min:0|max:40`
- `course_type`: `required|string|in:core,elective,general_education,lab,capstone,internship`
- `status`: `sometimes|string|in:draft,active`

### `UpdateCourseRequest`
- Same field rules with `sometimes` instead of `required`; `status` allows `draft,active,inactive,archived`.

### `SyncPrerequisitesRequest`
- `prerequisites`: `required|array|max:20`
- `prerequisites.*.course_id`: `required|string|size:26|distinct`
- `prerequisites.*.prerequisite_type`: `required|string|in:mandatory,corequisite,recommended`
- `prerequisites.*.minimum_grade`: `nullable|numeric|decimal:0,2|min:0|max:100`

### `SyncCurriculumRequest`
- `items`: `required|array|max:150`
- `items.*.course_id`: `required|string|size:26|distinct`
- `items.*.academic_level_id`: `required|string|size:26`
- `items.*.recommended_term`: `nullable|integer|min:1|max:6`
- `items.*.required_flag`: `required|boolean`
- `items.*.elective_group`: `nullable|string|max:64|required_if:items.*.required_flag,false`

---

## 5. API Resource Response Shapes

### `CourseResource` (`GET /courses/{courseId}`)
```json
{
  "data": {
    "id": "01J9X2K4M8P9Q2R3S4T5V6W7X8",
    "code": "CS201",
    "title": "Data Structures & Algorithms",
    "description": "Linear and non-linear data structures, algorithm analysis.",
    "credit_hours": "3.00",
    "lecture_hours": "2.00",
    "lab_hours": "2.00",
    "course_type": "core",
    "status": "active",
    "department": {
      "id": "01J9X1A2B3C4D5E6F7G8H9J0K1",
      "code": "CS",
      "name": "Computer Science"
    },
    "prerequisites_count": 1,
    "created_at": "2026-08-15T10:00:00Z",
    "updated_at": "2026-08-20T12:30:00Z"
  },
  "meta": {
    "request_id": "01J9Z0...",
    "timestamp": "2026-09-01T08:00:00Z"
  }
}
```
> **Precision Note:** `credit_hours`, `lecture_hours`, `lab_hours`, and `minimum_grade` are serialized as fixed-scale decimal strings (`"3.00"`, `"60.00"`) or verified numeric decimals consistent with Android DTO expectations so floating-point precision loss never occurs.

### `CoursePrerequisiteResource` (`GET /courses/{courseId}/prerequisites`)
```json
{
  "data": [
    {
      "prerequisite_type": "mandatory",
      "minimum_grade": "60.00",
      "course": {
        "id": "01J9X2K4M8P9Q2R3S4T5V6W7X1",
        "code": "CS102",
        "title": "Object-Oriented Programming",
        "credit_hours": "3.00",
        "status": "active"
      }
    }
  ],
  "meta": {
    "request_id": "01J9Z0...",
    "timestamp": "2026-09-01T08:00:00Z"
  }
}
```

### `CurriculumCourseResource` (`GET /programs/{programId}/curriculum`)
```json
{
  "data": [
    {
      "academic_level": {
        "id": "01J9X1LVL200...",
        "code": "L2",
        "name": "Level 2",
        "sequence": 2
      },
      "recommended_term": 1,
      "required_flag": true,
      "elective_group": null,
      "course": {
        "id": "01J9X2K4M8P9Q2R3S4T5V6W7X8",
        "code": "CS201",
        "title": "Data Structures & Algorithms",
        "credit_hours": "3.00",
        "course_type": "core"
      }
    }
  ],
  "meta": {
    "request_id": "01J9Z0...",
    "timestamp": "2026-09-01T08:00:00Z"
  }
}
```

---

## 6. Policy Authorization Rules (`CoursePolicy`, `CurriculumPolicy`)

| Action | Allowed Roles | Organizational Scope Check |
| :--- | :--- | :--- |
| `viewAny` / `view` | All authenticated users with `courses.view` | `user.institution_id === course.institution_id`. Students see `active` courses only; admins/staff see all statuses within their scope. |
| `create` | `super_admin`, `university_admin`, `academic_affairs_officer`, `faculty_admin`, `department_head` | Actor must hold `courses.create` scoped to: `institution` (all depts), `faculty` (`targetDepartment.faculty_id === assignment.scope_id`), or `department` (`targetDepartment.id === assignment.scope_id`). |
| `update` / `syncPrerequisites` | Same roles with `courses.update` | Actor scope must cover `course.department` (`institution → campus → faculty → department`). |
| `syncCurriculum` | `super_admin`, `university_admin`, `academic_affairs_officer`, `faculty_admin`, `department_head` with `curriculum.manage` | Actor scope must cover `program.department` (`institution → faculty → department`). |

---

## 7. Error Codes & Edge Cases

| Edge Case | Expected Behavior | HTTP & Error Code |
| :--- | :--- | :--- |
| Creating `CS201` twice in same institution (even `cs201` lowercase) | Normalized uppercase check rejects duplicate | `409 DUPLICATE_COURSE_CODE` |
| Setting `CS201 -> CS102` when `CS102 -> CS201` (or indirect `A -> B -> C -> A`) exists | BFS/DFS cycle detector aborts transaction | `422 PREREQUISITE_CYCLE_DETECTED` |
| Linking prerequisite course from another institution | Cross-tenant lookup returns not found/invalid | `422 INVALID_PREREQUISITE_COURSE` |
| Self-prerequisite (`CS201 -> CS201`) | Rejected in service & DB `CHECK` constraint | `422 SELF_PREREQUISITE_NOT_ALLOWED` |
| Changing `credit_hours` on a course with active/in-progress offerings | Blocked unless actor holds override permission | `409 COURSE_HAS_ACTIVE_OFFERINGS` |
| Archiving a course that is a mandatory prerequisite for an active course | Allowed only if marked `inactive`/`archived` without deleting row; warns or blocks if active offerings exist | `422 INVALID_STATE_TRANSITION` |
| Department head of Math attempts `PATCH /courses/{csCourseId}` | Policy denies cross-department mutation | `403 INSUFFICIENT_SCOPE` |
