# Phase 4: Academic Operations

**Target Directory:** `Docs/Phase-4-Academic-Operations`  
**Stack:** Laravel 13 (PHP 8.3+) · Modular Monolith · MySQL 8.x (InnoDB, `utf8mb4`) · RabbitMQ 3.13+ · Stateless JWT · REST API (`/api/v1`)  
**Domain Modules Owned:** `Grades`, `Learning`, `Attendance` (with cross-module contracts to `Files`, `Enrollment`, `Scheduling`, `Academic`, `Organization`, `Identity`, `Notifications`, and `Reporting`)

---

## 1. Objective

Phase 4 delivers the core day-to-day academic delivery and assessment operations for Campus Hub:

1. **Configurable Grading Schemes & Gradebook Lifecycle:** Institution-scoped grading schemes and weighted components, instructor draft entry, submission, optional academic approval, immutable publication, and an auditable post-publication amendment workflow.
2. **Versioned GPA Policies, Academic Standing & Transcripts:** Policy-driven term/cumulative GPA calculation, academic standing evaluation, and authoritative transcripts derived strictly from published grades.
3. **Course Materials & Private File Access:** Versioned, visibility-controlled learning materials backed by private object storage and short-lived authorized download URLs.
4. **Assignments & Submissions:** Deadline-aware, attempt-limited assignment distribution, attachment handling, idempotent submissions, late-submission policy enforcement, and instructor grading.
5. **Session Attendance & Excuse Workflows:** Class-session attendance marking (bulk/individual/optional signed QR check-in) with configurable edit-lock windows and a separate student excuse request and approval workflow.

---

## 2. Prerequisites (Phases 0–3)

Before implementing Phase 4, the following foundation and domain modules must be operational:

| Dependency | Required Components |
| --- | --- |
| **Phase 0: Foundation** | Modular structure (`app/Modules/*`, `app/Shared/*`), `HasPublicId` (ULID) trait, `ScopedToInstitution` global scope trait, `RequestIdMiddleware`, standard JSON success/error envelope renderer, `OutboxEvent` & outbox dispatcher, `IdempotencyKey` middleware/service, `AuditLog` writer, `platform_settings` reader, `media_files` storage & signed URL service (`Files` module). |
| **Phase 1: Identity & Access** | Stateless JWT authentication (short-lived access token + rotating refresh token with reuse detection and `jwt_revoked_tokens` blacklist), 13 actor roles, `permissions`, `user_role_assignments` with organizational scoping (`institution` → `campus` → `faculty` → `department`), `users`, `students`, `employees`. |
| **Phase 2: Organization & Structure** | `institutions` (with IANA `timezone`), `campuses`, `faculties`, `departments`, `programs`, `academic_levels`, `academic_years`, `terms`, `rooms`. |
| **Phase 3: Academic Core** | `courses`, `course_offerings` (including `grading_scheme_id`), `course_sections`, `course_instructors`, `enrollments` (status lifecycle + `SELECT FOR UPDATE` capacity locking + idempotency + prerequisite & timetable conflict validation), `class_sessions`. |

---

## 3. Scope

### 3.1 Database Tables (15 Tables)

| # | Table Name | Module | Purpose | `ON DELETE` Strategy |
| --- | --- | --- | --- | --- |
| 1 | `grading_schemes` | `Grades` | Institution-scoped grading scale, rounding policy, pass threshold, version | `RESTRICT` on `institution_id` |
| 2 | `grading_components` | `Grades` | Weighted assessment components belonging to a grading scheme | `CASCADE` on `grading_scheme_id` |
| 3 | `student_course_grades` | `Grades` | Authoritative 1:1 grade record per `enrollment_id` with publication state machine | `RESTRICT` on `enrollment_id`, `grading_scheme_id` |
| 4 | `student_component_grades` | `Grades` | Individual component scores & feedback per `student_course_grade_id` | `CASCADE` on `student_course_grade_id`; `RESTRICT` on `grading_component_id` |
| 5 | `grade_status_history` | `Grades` | Append-only audit trail of every gradebook/grade state transition | `RESTRICT` on `student_course_grade_id`, `actor_id` |
| 6 | `grade_amendments` | `Grades` | Post-publication grade correction requests, snapshots, and approval decisions | `RESTRICT` on `student_course_grade_id`, `requested_by`, `reviewed_by` |
| 7 | `gpa_policy_versions` | `Grades` | Versioned institution/program GPA calculation methods & grade-point scales | `RESTRICT` on `institution_id`, `program_id` |
| 8 | `academic_standing` | `Grades` | Per-student, per-term calculated GPA, cumulative GPA, credits, and standing | `RESTRICT` on `student_id`, `term_id`, `policy_version_id` |
| 9 | `course_materials` | `Learning` | Course offering learning materials linked to private `media_files` | `RESTRICT` on `course_offering_id`, `media_id`, `uploaded_by` |
| 10 | `assignments` | `Learning` | Course offering assignments with windows, `max_score`, late/file policies | `RESTRICT` on `course_offering_id`, `created_by` |
| 11 | `assignment_attachments` | `Learning` | Instructor reference attachments linked to assignments (`media_files`) | `CASCADE` on `assignment_id`; `RESTRICT` on `media_id` |
| 12 | `submissions` | `Learning` | Student assignment attempts, late flag, text response, grading metadata | `RESTRICT` on `assignment_id`, `student_id`, `graded_by` |
| 13 | `submission_attachments` | `Learning` | Student uploaded files linked to submissions (`media_files`) | `CASCADE` on `submission_id`; `RESTRICT` on `media_id` |
| 14 | `attendance_records` | `Attendance` | Per-session, per-student attendance status, source, and lock-override metadata | `RESTRICT` on `class_session_id`, `student_id`, `marked_by` |
| 15 | `attendance_excuse_requests` | `Attendance` | Student excuse requests for `absent`/`late` records with review workflow | `RESTRICT` on `attendance_record_id`, `student_id`, `attachment_media_id` |

> **Cross-Module Dependency:** `course_materials`, `assignment_attachments`, `submission_attachments`, and `attendance_excuse_requests` reference `media_files.id` owned by the `Files` module (`Phase 0` / shared file service). Never expose raw object keys or permanent public URLs for private files.

### 3.2 Module Relationship Diagram (ERD)

```mermaid
erDiagram
    institutions ||--o{ grading_schemes : defines
    institutions ||--o{ gpa_policy_versions : configures
    grading_schemes ||--o{ grading_components : contains
    course_offerings }o--|| grading_schemes : uses
    enrollments ||--o| student_course_grades : evaluates
    grading_schemes ||--o{ student_course_grades : governs
    student_course_grades ||--o{ student_component_grades : breaks_down
    grading_components ||--o{ student_component_grades : scores
    student_course_grades ||--o{ grade_status_history : audits
    student_course_grades ||--o{ grade_amendments : amends
    students ||--o{ academic_standing : tracks
    terms ||--o{ academic_standing : summarizes
    gpa_policy_versions ||--o{ academic_standing : calculates

    course_offerings ||--o{ course_materials : provides
    course_offerings ||--o{ assignments : assigns
    assignments ||--o{ assignment_attachments : attaches
    assignments ||--o{ submissions : receives
    students ||--o{ submissions : submits
    submissions ||--o{ submission_attachments : attaches

    class_sessions ||--o{ attendance_records : records
    students ||--o{ attendance_records : attends
    attendance_records ||--o{ attendance_excuse_requests : justifies
    students ||--o{ attendance_excuse_requests : requests
```

### 3.3 API Endpoints (`/api/v1`)

Phase 4 defines **20 primary operational endpoints** aligned with the mobile client workflows, plus supporting administrative/lifecycle endpoints from the Master Specification (38 total endpoints documented across Tasks 01–06):

#### Grades & Academic Progress (Tasks 01–03)
| Method | Endpoint | Summary | Task |
| --- | --- | --- | --- |
| `GET` | `/api/v1/grading-schemes` | List institution grading schemes | [01](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/01-grading-schemes-and-components.md) |
| `POST` | `/api/v1/grading-schemes` | Create grading scheme | [01](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/01-grading-schemes-and-components.md) |
| `GET` | `/api/v1/grading-schemes/{schemeId}` | Get grading scheme with components | [01](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/01-grading-schemes-and-components.md) |
| `PATCH` | `/api/v1/grading-schemes/{schemeId}` | Update grading scheme metadata | [01](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/01-grading-schemes-and-components.md) |
| `PUT` | `/api/v1/grading-schemes/{schemeId}/components` | Replace/sync weighted components (`sum = 100.00`) | [01](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/01-grading-schemes-and-components.md) |
| `GET` | `/api/v1/me/grades` | Student's published course grades (filterable by `term_id`) | [02](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/02-gradebook-and-publication-workflow.md) |
| `GET` | `/api/v1/course-offerings/{offeringId}/gradebook` | Instructor/staff offering gradebook | [02](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/02-gradebook-and-publication-workflow.md) |
| `PUT` | `/api/v1/course-offerings/{offeringId}/gradebook/drafts` | Save draft component grades | [02](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/02-gradebook-and-publication-workflow.md) |
| `POST` | `/api/v1/course-offerings/{offeringId}/gradebook/submit` | Submit gradebook (`draft` → `submitted`) | [02](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/02-gradebook-and-publication-workflow.md) |
| `POST` | `/api/v1/course-offerings/{offeringId}/gradebook/approve` | Approve gradebook (`submitted` → `approved`) | [02](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/02-gradebook-and-publication-workflow.md) |
| `POST` | `/api/v1/course-offerings/{offeringId}/gradebook/return` | Return gradebook to draft with reason | [02](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/02-gradebook-and-publication-workflow.md) |
| `POST` | `/api/v1/course-offerings/{offeringId}/gradebook/publish` | Freeze & publish grades (`approved`/`submitted` → `published`) | [02](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/02-gradebook-and-publication-workflow.md) |
| `POST` | `/api/v1/student-course-grades/{gradeId}/amendments` | Request post-publication grade amendment | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/03-grade-amendments-gpa-and-academic-standing.md) |
| `GET` | `/api/v1/student-course-grades/{gradeId}/amendments` | List amendment history for a grade | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/03-grade-amendments-gpa-and-academic-standing.md) |
| `POST` | `/api/v1/grade-amendments/{amendmentId}/approve` | Approve & apply amendment atomically | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/03-grade-amendments-gpa-and-academic-standing.md) |
| `POST` | `/api/v1/grade-amendments/{amendmentId}/reject` | Reject amendment with decision note | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/03-grade-amendments-gpa-and-academic-standing.md) |
| `GET` | `/api/v1/me/transcript` | Authoritative student transcript (published grades only) | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/03-grade-amendments-gpa-and-academic-standing.md) |
| `GET` | `/api/v1/me/academic-progress` | Term & cumulative GPA, credits, standing history | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/03-grade-amendments-gpa-and-academic-standing.md) |
| `GET` | `/api/v1/gpa-policies` | List versioned GPA policies | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/03-grade-amendments-gpa-and-academic-standing.md) |
| `POST` | `/api/v1/gpa-policies` | Create new GPA policy version | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/03-grade-amendments-gpa-and-academic-standing.md) |
| `POST` | `/api/v1/terms/{termId}/academic-standing/calculate` | Dispatch batch GPA & academic standing calculation | [03](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/03-grade-amendments-gpa-and-academic-standing.md) |

#### Course Materials & Assignments (Tasks 04–05)
| Method | Endpoint | Summary | Task |
| --- | --- | --- | --- |
| `GET` | `/api/v1/course-offerings/{offeringId}/materials` | List visible materials for offering | [04](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/04-course-materials-and-secure-files.md) |
| `POST` | `/api/v1/course-offerings/{offeringId}/materials` | Create/publish material linked to validated `media_id` | [04](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/04-course-materials-and-secure-files.md) |
| `GET` | `/api/v1/materials/{materialId}` | Get material metadata | [04](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/04-course-materials-and-secure-files.md) |
| `POST` | `/api/v1/materials/{materialId}/download-url` | Issue short-lived signed download URL | [04](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/04-course-materials-and-secure-files.md) |
| `DELETE` | `/api/v1/materials/{materialId}` | Retire/archive material (retention-safe) | [04](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/04-course-materials-and-secure-files.md) |
| `GET` | `/api/v1/course-offerings/{offeringId}/assignments` | List assignments for offering | [05](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/05-assignments-and-submissions.md) |
| `POST` | `/api/v1/course-offerings/{offeringId}/assignments` | Create assignment with attachments & constraints | [05](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/05-assignments-and-submissions.md) |
| `GET` | `/api/v1/assignments/{assignmentId}` | Get assignment details & student's submission summary | [05](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/05-assignments-and-submissions.md) |
| `PATCH` | `/api/v1/assignments/{assignmentId}` | Update assignment metadata/status/deadlines | [05](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/05-assignments-and-submissions.md) |
| `POST` | `/api/v1/assignments/{assignmentId}/submissions` | Submit student attempt (supports `Idempotency-Key`) | [05](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/05-assignments-and-submissions.md) |
| `GET` | `/api/v1/assignments/{assignmentId}/submissions` | List submissions (instructor: all; student: own) | [05](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/05-assignments-and-submissions.md) |
| `GET` | `/api/v1/submissions/{submissionId}` | Get submission detail with attachments & grade | [05](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/05-assignments-and-submissions.md) |
| `POST` | `/api/v1/submissions/{submissionId}/attachments` | Attach validated file to submission | [05](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/05-assignments-and-submissions.md) |
| `POST` | `/api/v1/submissions/{submissionId}/grade` | Grade & provide feedback on submission | [05](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/05-assignments-and-submissions.md) |

#### Attendance & Excuse Requests (Task 06)
| Method | Endpoint | Summary | Task |
| --- | --- | --- | --- |
| `GET` | `/api/v1/class-sessions/{sessionId}/attendance` | Get session roster & attendance records | [06](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/06-attendance-and-excuse-requests.md) |
| `POST` | `/api/v1/class-sessions/{sessionId}/attendance/bulk` | Bulk mark/upsert session attendance | [06](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/06-attendance-and-excuse-requests.md) |
| `PATCH` | `/api/v1/attendance-records/{recordId}` | Update single attendance record (lock-window aware) | [06](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/06-attendance-and-excuse-requests.md) |
| `GET` | `/api/v1/me/attendance` | Student attendance records & rate summary per offering | [06](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/06-attendance-and-excuse-requests.md) |
| `POST` | `/api/v1/attendance-records/{recordId}/excuse-requests` | Submit excuse request for `absent`/`late` record | [06](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/06-attendance-and-excuse-requests.md) |
| `GET` | `/api/v1/me/attendance-excuse-requests` | List student's own excuse requests | [06](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/06-attendance-and-excuse-requests.md) |
| `POST` | `/api/v1/attendance-excuse-requests/{requestId}/approve` | Approve excuse request & mark record `excused` | [06](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/06-attendance-and-excuse-requests.md) |
| `POST` | `/api/v1/attendance-excuse-requests/{requestId}/reject` | Reject excuse request with decision note | [06](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/06-attendance-and-excuse-requests.md) |

---

## 4. Core Business Rules & Architectural Standards

### 4.1 Critical Domain Invariants
1. **No Floating Point for Grades or Credits:** All scores, weights, grade points, GPAs, and credit hours MUST use MySQL `DECIMAL` columns (`DECIMAL(6,2)` for scores/weights/credits, `DECIMAL(4,3)` for GPA/grade points) and string/BCMath arithmetic in PHP (`bcadd`, `bcmul`, `bcdiv`) before applying the scheme's explicit rounding rule.
2. **Grade State Machine & Immutability:**
   - Lifecycle: `draft` → `submitted` → `approved` (when institutional policy requires approval) → `published`.
   - `submitted` and `approved` gradebooks may be explicitly returned to `draft` with a mandatory reason.
   - **Once `published`, `student_course_grades` and `student_component_grades` are strictly IMMUTABLE.** Any subsequent change MUST go through `grade_amendments` (requester != approver, mandatory reason, before/after JSON snapshots, audit log, and outbox event).
   - Students NEVER see `draft`, `submitted`, or `approved` course grades in `/me/grades`, `/me/transcript`, or `/me/academic-progress`.
3. **Versioned GPA & Transcript Integrity:**
   - GPA scales and calculation methods (`weighted_average`, `credit_weighted_4_0`, `percentage_band`) live in `gpa_policy_versions`. Historical terms retain the `policy_version_id` under which they were evaluated.
   - Transcripts are computed read-only projections of `published` `student_course_grades` joined with `enrollments`, `course_offerings`, `courses`, and `terms`.
4. **Private Files & Signed Downloads:**
   - All learning materials, assignment instructions, student submissions, and excuse attachments reference `media_files` stored on a private disk (local private disk in dev, S3 private bucket in production).
   - Downloads require policy authorization and return a short-lived signed URL (default TTL: 5 minutes) — never raw storage paths or unauthenticated public URLs.
5. **Attendance Lock Window & Excuse Separation:**
   - Only instructors/TAs assigned to the section (or scoped academic staff) can mark attendance.
   - After `attendance_lock_hours` (default 48h after `class_sessions.ends_at`), ordinary instructors cannot edit attendance; edits require the `attendance.override_locked` permission and a mandatory `reason`.
   - Excuse requests never let students directly change attendance status; only staff/instructor approval triggers an atomic transition of `attendance_records.status` to `excused`.

### 4.2 Non-Negotiable Technical Standards
- **Stateless JWT Auth:** Requests authenticate via `Authorization: Bearer <access_jwt>`. Refresh token rotation, reuse detection, and `DatabaseTokenBlacklist` (`jwt_revoked_tokens`) are enforced by Phase 1 auth middleware.
- **Thin Controllers & Service Layer:** Controllers only authorize, validate via Form Requests, invoke an Application Service, and return an API Resource.
- **Form Request Validation:** 100% of input validation lives in `App\Modules\<Module>\Http\Requests\*`. Never validate inside controllers.
- **API Resources:** Every endpoint returns explicit `JsonResource` / `ResourceCollection` classes wrapped in the standard envelope (`data`, `meta.request_id`, `meta.timestamp`). Never return raw Eloquent models.
- **Authorization Policies with Org Scoping:** Every resource uses Laravel Policies checking RBAC permissions plus organizational hierarchy (`institution → campus → faculty → department`) and resource ownership/instructor assignment.
- **Model Traits & Scopes:**
  - `HasPublicId`: auto-generates ULID (`public_id`, `CHAR(26)`) on creating; route model binding resolves by `public_id`.
  - `ScopedToInstitution`: applies global scope filtering by authenticated tenant's `institution_id` (bypassed only for `super_admin` cross-tenant CLI/maintenance tasks).
  - Required scopes where applicable: `scopeActive()`, `scopeWithRole()`, `scopeForInstitution()`.
- **Database Integrity:**
  - `InnoDB`, `utf8mb4_unicode_ci`, UTC timestamps, ISO 8601 output (`Y-m-d\TH:i:s\Z`).
  - `ON DELETE RESTRICT` for all academic history, grade records, submissions, and attendance records; `ON DELETE CASCADE` only for strictly owned dependent child rows (`grading_components`, `assignment_attachments`, `submission_attachments`).
  - No `SoftDeletes` on `student_course_grades`, `student_component_grades`, `grade_status_history`, `grade_amendments`, `academic_standing`, or `attendance_records`.
- **Async Fan-Out & Outbox:** Grade publication, amendment approval, assignment creation/grading, and excuse review commit an `outbox_events` row inside the database transaction and dispatch queued, chunked notification jobs after commit.

---

## 5. Task Breakdown

| Task File | Coverage | Tables |
| --- | --- | --- |
| [01-grading-schemes-and-components.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/01-grading-schemes-and-components.md) | Grading schemes, weighted components, rounding rules, scheme locking | `grading_schemes`, `grading_components` |
| [02-gradebook-and-publication-workflow.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/02-gradebook-and-publication-workflow.md) | Gradebook entry, draft/submit/approve/publish state machine, immutability, student grades | `student_course_grades`, `student_component_grades`, `grade_status_history` |
| [03-grade-amendments-gpa-and-academic-standing.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/03-grade-amendments-gpa-and-academic-standing.md) | Post-publication amendments, versioned GPA policies, academic standing, transcripts | `grade_amendments`, `gpa_policy_versions`, `academic_standing` |
| [04-course-materials-and-secure-files.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/04-course-materials-and-secure-files.md) | Course materials, visibility/versioning, private media signed downloads | `course_materials` |
| [05-assignments-and-submissions.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/05-assignments-and-submissions.md) | Assignments, attachments, idempotent student submissions, late policy, grading | `assignments`, `assignment_attachments`, `submissions`, `submission_attachments` |
| [06-attendance-and-excuse-requests.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/06-attendance-and-excuse-requests.md) | Session bulk/single attendance, lock window, optional QR check-in, excuse workflow | `attendance_records`, `attendance_excuse_requests` |
| [PROGRESS.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-4-Academic-Operations/PROGRESS.md) | Full implementation, testing, and verification checklist | All 15 tables |

---

## 6. Definition of Done (Phase 4)

Phase 4 is complete **only** when all items below are verified:

- [ ] All 15 migrations run cleanly forward (`php artisan migrate`) and backward (`php artisan migrate:rollback`) on a clean MySQL 8 database.
- [ ] All models use `HasPublicId` (ULID) and `ScopedToInstitution` where institution-scoped, with `DECIMAL` casts (never `float`), PHP 8.3 backed Enums, and required query scopes (`scopeActive()`, `scopeForInstitution()`).
- [ ] All 38 documented endpoints (including all 20 core operational endpoints) are wired under `/api/v1` with stateless JWT auth, Form Request validation, Policies with organizational scoping, and explicit API Resources.
- [ ] Gradebook state machine (`draft → submitted → approved → published`) enforces immutability after publication; amendments require separate requester/approver and preserve full JSON history.
- [ ] Student grade, transcript, and academic progress endpoints strictly exclude unpublished grades in all query paths.
- [ ] Concurrency & idempotency tests prove safe handling of simultaneous gradebook draft saves, grade publication retries, and duplicate assignment submissions.
- [ ] Authorization matrix tests prove cross-institution, cross-department, unassigned-instructor, and cross-student access returns `403`/`404`.
- [ ] Private file download tests confirm unauthenticated or non-enrolled users cannot obtain signed URLs or access material/submission/excuse attachments.
- [ ] Outbox events and queued notification jobs are dispatched only after DB transaction commit (chunked for offering-wide fan-out).
- [ ] OpenAPI 3.1 specification and `PROGRESS.md` are fully updated with zero stubbed endpoints or skipped tests.
