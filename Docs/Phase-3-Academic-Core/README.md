# Phase 3 — Academic Core

**Module Scope:** `App\Modules\Academic`, `App\Modules\Enrollment`, `App\Modules\Scheduling`  
**Base API Prefix:** `/api/v1`  
**Stack:** Laravel 13 · PHP 8.3+ · MySQL 8.x (InnoDB, `utf8mb4`) · RabbitMQ 3.13+ · Stateless JWT  
**Phase Status:** Documentation Ready for Implementation

---

## 1. Objective

Phase 3 implements the **Academic Core** of Campus Hub — the reusable course catalog, prerequisite DAG, program curriculum mappings, term-specific course offerings, scheduled sections, instructor assignments, concurrency-safe student enrollment with waitlist management and idempotency, timetable class sessions with conflict detection and schedule history, and exam sessions.

This phase transforms the structural hierarchy from Phase 2 (faculties, departments, programs, academic years, terms, rooms) into an operational academic engine where:
- Catalog definitions (`courses`) remain stable across semesters while `course_offerings` instantiate them per term, campus, and program.
- Student seat reservations are strictly serialized at the database row level (`SELECT ... FOR UPDATE`), preventing over-enrollment under concurrent mobile/web traffic.
- Retryable enrollment mutations honor `Idempotency-Key` semantics with payload fingerprinting.
- Timetable and exam scheduling enforce room, instructor, section, and student conflict detection inside ACID transactions, recording immutable change histories and publishing transactional outbox events.

---

## 2. Prerequisites

Phase 3 depends directly on the following completed deliverables from Phases 0–2:

| Phase | Required Foundations & Tables |
| :--- | :--- |
| **Phase 0** | Modular Monolith directory structure (`app/Modules/*`, `app/Shared/*`), `HasPublicId` trait (ULID), `ScopedToInstitution` trait (global scope), `ApiResponse` envelope helpers, `RequestIdMiddleware`, `IdempotencyKey` infrastructure (`idempotency_keys`), `OutboxEvent` infrastructure (`outbox_events`), `AuditLog` infrastructure (`audit_logs`), standardized `DomainException` hierarchy |
| **Phase 1** | Stateless JWT authentication (access + refresh token rotation, reuse detection, `jwt_revoked_tokens` blacklist), `institutions`, `campuses`, `users`, `students`, `employees`, `roles`, `permissions`, `role_permissions`, `user_role_assignments` (with organizational scope), `scopeWithRole()` on `User` |
| **Phase 2** | `faculties`, `departments`, `programs`, `academic_levels`, `academic_cohorts`, `academic_years`, `terms` (with `registration_starts_at`, `registration_ends_at`, `add_drop_starts_at`, `add_drop_ends_at`), `rooms` (with `capacity`, `room_type`, `status`) |

---

## 3. Architecture & Module Boundaries

Phase 3 spans three cohesive domain modules inside the Laravel Modular Monolith:

```
app/Modules/
├── Academic/       # Course catalog, prerequisites, curriculum, offerings, sections, instructors
├── Enrollment/     # Student enrollment lifecycle, capacity locking, waitlist promotion, roster
└── Scheduling/     # Class sessions, recurrence expansion, conflict detection, schedule history, exams
```

### Cross-Module Dependency Rules
- **No direct cross-module table writes.** `Enrollment` never writes to `course_offerings` or `course_sections` without invoking `Academic`'s capacity reservation service or holding the lock via an explicit shared contract.
- **No circular dependencies:**
  - `Academic` → depends on `Organization` (Phase 2) and `Identity` (Phase 1).
  - `Scheduling` → depends on `Academic` (sections, offerings, instructors) and `Organization` (terms, rooms).
  - `Enrollment` → depends on `Academic` (courses, prerequisites, offerings, sections), `Organization` (terms, programs), `Scheduling` (student timetable conflict check contract), and `Grades` contract (Phase 4 interface for checking published prerequisite grades, defaulting to completed-enrollment / transfer-credit verification until Phase 4 is wired).
- **Cross-module reactions** (e.g., notifying students on waitlist promotion, session cancellation, or exam rescheduling) are emitted via the transactional `outbox_events` table and dispatched asynchronously to queued listeners (`Notifications` module in Phase 5).

---

## 4. Database Scope (11 Tables)

All tables use InnoDB, `utf8mb4_unicode_ci`, UTC `DATETIME` timestamps, `BIGINT UNSIGNED` surrogate primary keys, and 26-character ULID `public_id` columns on API-addressable entities.

| # | Table Name | Spec Alias | Module | Soft Delete | Key Purpose |
| :--- | :--- | :--- | :--- | :--- | :--- |
| 1 | `courses` | `courses` | `Academic` | No (status `archived`) | Reusable catalog course definitions (`DECIMAL(4,2)` credit hours) |
| 2 | `course_prerequisites` | `prerequisites` | `Academic` | No | Directed acyclic graph (DAG) of required/corequisite courses |
| 3 | `program_curriculum_courses` | `curriculum` | `Academic` | No | Maps catalog courses to programs, academic levels, and elective groups |
| 4 | `course_offerings` | `offerings` | `Academic` | No (status `cancelled`) | Term/campus/program-specific offering of a catalog course + capacity counters |
| 5 | `course_sections` | `sections` | `Academic` | No (status `cancelled`) | Schedulable delivery groups (`in_person`, `online`, `hybrid`) under an offering |
| 6 | `course_instructors` | `instructors` | `Academic` | No (`removed_at` audit) | Assigns employees (`primary`, `co_instructor`, `teaching_assistant`, `lab_supervisor`) to sections |
| 7 | `enrollments` | `enrollments` | `Enrollment` | **Never** (history preserved) | Student registration in an offering/section with active uniqueness guard |
| 8 | `enrollment_status_history` | `enrollment_history` | `Enrollment` | **Never** (append-only) | Immutable audit trail of every enrollment state transition |
| 9 | `class_sessions` | `class_sessions` | `Scheduling` | No (status `cancelled`) | Concrete dated class meetings linked to section, room, and instructor |
| 10 | `schedule_change_history` | `schedule_history` | `Scheduling` | **Never** (append-only) | Immutable JSON before/after log for session reschedules, cancellations, room/instructor swaps |
| 11 | `exam_sessions` | `exam_sessions` | `Scheduling` | No (status `cancelled`) | Scheduled midterm, final, quiz, practical, and makeup exam slots |

> **Note on `exam_student_assignments`:** Master Specification §9.4 also defines `exam_student_assignments` for per-seat exam room splitting. In Phase 3, `GET /me/exams` resolves exam sessions directly from active student enrollments (`enrollments` → `course_offerings` → `exam_sessions`). Task 05 documents the `exam_student_assignments` extension point so `POST /exam-sessions/{examSessionId}/assign-students` can be activated cleanly without breaking the 11-table Phase 3 boundary.

### Entity Relationship Diagram

```mermaid
erDiagram
    institutions ||--o{ courses : owns
    departments ||--o{ courses : offers
    courses ||--o{ course_prerequisites : "requires"
    courses ||--o{ course_prerequisites : "is_prerequisite_for"
    programs ||--o{ program_curriculum_courses : defines
    courses ||--o{ program_curriculum_courses : included_in
    academic_levels ||--o{ program_curriculum_courses : placed_at

    courses ||--o{ course_offerings : instantiated_as
    terms ||--o{ course_offerings : scheduled_in
    campuses ||--o{ course_offerings : hosted_at
    programs ||--o{ course_offerings : scoped_to

    course_offerings ||--o{ course_sections : contains
    course_sections ||--o{ course_instructors : taught_by
    employees ||--o{ course_instructors : assigned_to

    students ||--o{ enrollments : registers
    course_offerings ||--o{ enrollments : has
    course_sections ||--o{ enrollments : placed_in
    enrollments ||--o{ enrollment_status_history : tracks

    course_sections ||--o{ class_sessions : meets_in
    rooms ||--o{ class_sessions : hosts
    employees ||--o{ class_sessions : leads
    class_sessions ||--o{ schedule_change_history : logs

    course_offerings ||--o{ exam_sessions : examined_in
    rooms ||--o{ exam_sessions : hosts_exam
```

---

## 5. API Endpoint Scope

Base path: `/api/v1` · Auth: `Authorization: Bearer <jwt>` (stateless JWT verified against `DatabaseTokenBlacklist`) · All IDs in URLs are 26-char ULIDs (`public_id`).

The 25 core Phase 3 endpoints (plus 10 supplementary catalog/curriculum/section/exam endpoints from Master Specification §11.6–§11.7 for full coverage) are grouped by task:

### Task 01 — Course Catalog, Prerequisites & Curriculum
| # | Method | Path | Permission / Role | Scope | Core |
| :--- | :--- | :--- | :--- | :--- | :--- |
| 1 | `GET` | `/courses` | `courses.view` (All authenticated institution users) | Institution | Core |
| 2 | `POST` | `/courses` | `courses.create` (`university_admin`, `academic_affairs_officer`, `faculty_admin`, `department_head`) | Department | Core |
| 3 | `GET` | `/courses/{courseId}` | `courses.view` | Institution | Core |
| 4 | `PATCH` | `/courses/{courseId}` | `courses.update` | Department | Core |
| 5 | `GET` | `/courses/{courseId}/prerequisites` | `courses.view` | Institution | Core |
| 6 | `PUT` | `/courses/{courseId}/prerequisites` | `courses.update` | Department | Core |
| 7 | `GET` | `/programs/{programId}/curriculum` | `curriculum.view` | Institution | Ext |
| 8 | `PUT` | `/programs/{programId}/curriculum` | `curriculum.manage` | Department/Program | Ext |

### Task 02 — Course Offerings, Sections & Instructors
| # | Method | Path | Permission / Role | Scope | Core |
| :--- | :--- | :--- | :--- | :--- | :--- |
| 9 | `GET` | `/course-offerings` | `offerings.view` | Institution / Campus / Program | Core |
| 10 | `POST` | `/course-offerings` | `offerings.create` | Department / Faculty | Core |
| 11 | `GET` | `/course-offerings/{offeringId}` | `offerings.view` | Institution | Core |
| 12 | `PATCH` | `/course-offerings/{offeringId}` | `offerings.update` | Department / Faculty | Core |
| 13 | `GET` | `/course-offerings/{offeringId}/sections` | `sections.view` | Institution | Core |
| 14 | `POST` | `/course-offerings/{offeringId}/sections` | `sections.create` | Department | Core |
| 15 | `PATCH` | `/sections/{sectionId}` | `sections.update` | Department | Ext |
| 16 | `POST` | `/sections/{sectionId}/instructors` | `sections.assign_instructors` | Department | Core |
| 17 | `DELETE` | `/sections/{sectionId}/instructors/{assignmentId}` | `sections.assign_instructors` | Department | Core |

### Task 03 — Enrollment, Waitlist & Roster
| # | Method | Path | Permission / Role | Scope | Core |
| :--- | :--- | :--- | :--- | :--- | :--- |
| 18 | `GET` | `/me/courses` | Authenticated (`student` or `instructor`/`teaching_assistant`) | Self | Core |
| 19 | `GET` | `/me/enrollments` | Authenticated (`student`) | Self | Core |
| 20 | `POST` | `/course-offerings/{offeringId}/enrollments` | `enrollments.create` (`student` or advisor) — **Requires `Idempotency-Key`** | Self / Department | Core |
| 21 | `GET` | `/enrollments/{enrollmentId}` | `enrollments.view` | Self / Instructor / Department | Core |
| 22 | `DELETE` | `/enrollments/{enrollmentId}` | `enrollments.drop` (`student` self or authorized staff) | Self / Department | Core |
| 23 | `POST` | `/enrollments/{enrollmentId}/approve` | `enrollments.approve` (`academic_affairs_officer`, `department_head`) | Department | Core |
| 24 | `POST` | `/enrollments/{enrollmentId}/override` | `enrollments.override` (`academic_affairs_officer`, `university_admin`) — **Requires `Idempotency-Key`** | Department / Institution | Core |
| 25 | `GET` | `/course-offerings/{offeringId}/roster` | `offerings.view_roster` (assigned `instructor`/`TA` or scoped staff) | Section / Department | Core |

### Task 04 — Timetable & Class Sessions
| # | Method | Path | Permission / Role | Scope | Core |
| :--- | :--- | :--- | :--- | :--- | :--- |
| 26 | `GET` | `/me/timetable` | Authenticated (`student`, `instructor`, `teaching_assistant`) | Self | Core |
| 27 | `GET` | `/sections/{sectionId}/sessions` | `sessions.view` | Institution / Section | Core |
| 28 | `POST` | `/sections/{sectionId}/sessions` | `sessions.create` | Department | Core |
| 29 | `PATCH` | `/class-sessions/{sessionId}` | `sessions.update` | Department | Core |
| 30 | `POST` | `/class-sessions/{sessionId}/cancel` | `sessions.cancel` (Department or assigned instructor per policy) | Department / Section | Core |
| 31 | `POST` | `/class-sessions/{sessionId}/reschedule` | `sessions.reschedule` | Department | Ext |

### Task 05 — Exam Sessions
| # | Method | Path | Permission / Role | Scope | Core |
| :--- | :--- | :--- | :--- | :--- | :--- |
| 32 | `GET` | `/me/exams` | Authenticated (`student`, `instructor`, `teaching_assistant`) | Self | Ext |
| 33 | `GET` | `/exam-sessions` | `exams.view` | Institution / Department | Ext |
| 34 | `POST` | `/exam-sessions` | `exams.create` | Department / Academic Affairs | Ext |
| 35 | `GET` | `/exam-sessions/{examSessionId}` | `exams.view` | Institution | Ext |
| 36 | `PATCH` | `/exam-sessions/{examSessionId}` | `exams.update` | Department / Academic Affairs | Ext |

> **Core Count Note:** Rows marked `Core` represent the 25 primary Release-1 endpoints; rows marked `Ext` complete the full Master Specification §11.6 & §11.7 surface (including curriculum and exam scheduling) and are fully specified in Tasks 01–05.

---

## 6. Critical Cross-Cutting Business & Technical Rules

1. **Catalog vs. Offering Separation:** Never duplicate catalog course definitions per semester. Catalog `courses` define code, title, credits, and prerequisites; `course_offerings` bind a course to a `term_id`, optional `campus_id`/`program_id`, capacity, and enrollment dates.
2. **Capacity Locking & Concurrency:** All seat reservations (`enroll`, `approve`, `override`, `waitlist_promotion`) MUST run inside `DB::transaction()` acquiring `lockForUpdate()` in deterministic order: `course_offerings` → `course_sections` → `enrollments`.
3. **Idempotency Keys:** `POST /course-offerings/{offeringId}/enrollments` and `POST /enrollments/{enrollmentId}/override` require an `Idempotency-Key` header (UUID/ULID, max 128 chars). Retries with the same `(user_id, key)` and identical SHA-256 request fingerprint replay the original HTTP status and JSON body; mismatched payloads return `409 IDEMPOTENCY_CONFLICT`.
4. **Prerequisite Verification & Grade Immutability:** Prerequisites are satisfied ONLY by a **published** passing grade (`student_course_grades.status = 'published'` in Phase 4) or an approved transfer/completed enrollment. Draft, submitted, or unapproved grades NEVER satisfy prerequisites.
5. **State Machines Everywhere:** Never allow generic `PATCH status` on `enrollments`, `class_sessions`, or `exam_sessions` to bypass transition validation. All transitions run through explicit state machine classes and append to history tables (`enrollment_status_history`, `schedule_change_history`).
6. **Timetable Conflict Detection:** Overlap uses strict half-open interval math (`existing.starts_at < new.ends_at AND existing.ends_at > new.starts_at`) so back-to-back sessions do not falsely collide. All times are stored in UTC and formatted in API responses as ISO 8601 (`Y-m-d\TH:i:s\Z`) alongside the institution/campus IANA timezone metadata.
7. **Precision & Identifiers:** Credit hours and minimum prerequisite grades use `DECIMAL(4,2)` and `DECIMAL(5,2)` — never `FLOAT`/`DOUBLE`. All external URLs and JSON payloads expose ULID `public_id`s, never auto-increment integer primary keys.
8. **Foreign Key Delete Behavior:** `ON DELETE RESTRICT` for all academic/historical records (`courses`, `course_offerings`, `course_sections`, `enrollments`, `enrollment_status_history`, `class_sessions`, `schedule_change_history`, `exam_sessions`); `ON DELETE CASCADE` only for purely dependent structural join rows (`course_prerequisites` when deleting an unused draft course, `program_curriculum_courses`).
9. **Controller / Validation / Serialization Hygiene:** Controllers contain zero business logic or inline `$request->validate()`. Every endpoint uses a dedicated `FormRequest`, authorizes via a Laravel `Policy` with organizational scope (`institution → campus → faculty → department`), delegates to an Application Service, and returns an `ApiResource` inside the standard `{ "data", "meta" }` envelope.
10. **Model Traits & Standard Scopes:** Every primary Phase 3 model uses `HasPublicId` and `ScopedToInstitution`, and implements `scopeActive()`, `scopeForInstitution()`, plus `scopeWithRole()` where role-filtered user/instructor queries apply.

---

## 7. Phase 3 Error Codes Summary

| HTTP | Error Code | Trigger Condition |
| :--- | :--- | :--- |
| `400` | `IDEMPOTENCY_KEY_MISSING` | Retryable enrollment/override endpoint called without `Idempotency-Key` header |
| `403` | `INSUFFICIENT_SCOPE` | Actor lacks role/permission within target `institution → campus → faculty → department` |
| `404` | `RESOURCE_NOT_FOUND` | ULID does not exist or belongs to another institution (concealed as 404) |
| `409` | `CAPACITY_REACHED` | Offering or section seats full and waitlist disabled/full |
| `409` | `ALREADY_ENROLLED` | Student already holds an active (`pending`, `enrolled`, `waitlisted`) enrollment in offering |
| `409` | `SCHEDULE_CONFLICT` | Room, instructor, section, or student timetable overlap detected |
| `409` | `IDEMPOTENCY_CONFLICT` | Same `Idempotency-Key` reused with a different request payload or still in-flight |
| `409` | `DUPLICATE_COURSE_CODE` | Course code already exists in institution |
| `422` | `PREREQUISITE_CYCLE_DETECTED` | Prerequisite graph update creates a directed cycle |
| `422` | `PREREQUISITE_NOT_MET` | Missing or unpublished/below-minimum prerequisite course grade |
| `422` | `REGISTRATION_CLOSED` | Current UTC time is outside term/offering registration window |
| `422` | `ADD_DROP_CLOSED` | Drop requested after `add_drop_ends_at` (must use withdrawal workflow) |
| `422` | `CREDIT_LIMIT_EXCEEDED` | Adding course exceeds term maximum credit hours (`DECIMAL` check) |
| `422` | `INVALID_STATE_TRANSITION` | Requested state transition is illegal for current entity status |
| `422` | `ROOM_CAPACITY_INSUFFICIENT` | Assigned room capacity is less than section/exam capacity |
| `422` | `INSTRUCTOR_ROLE_INVALID` | Target employee lacks active `instructor` or `teaching_assistant` role in scope |

---

## 8. Task Documents

1. [01-course-catalog-prerequisites-curriculum.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-3-Academic-Core/01-course-catalog-prerequisites-curriculum.md) — `courses`, `course_prerequisites`, `program_curriculum_courses`, DAG cycle detection, catalog & curriculum endpoints
2. [02-offerings-sections-instructors.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-3-Academic-Core/02-offerings-sections-instructors.md) — `course_offerings`, `course_sections`, `course_instructors`, offering lifecycle, section & instructor endpoints
3. [03-enrollment-capacity-waitlist-idempotency.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-3-Academic-Core/03-enrollment-capacity-waitlist-idempotency.md) — `enrollments`, `enrollment_status_history`, `SELECT FOR UPDATE`, waitlist FIFO promotion, idempotency, override & roster endpoints
4. [04-timetable-class-sessions-conflict-detection.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-3-Academic-Core/04-timetable-class-sessions-conflict-detection.md) — `class_sessions`, `schedule_change_history`, recurrence expansion, interval conflict detection, timetable endpoints
5. [05-exam-sessions-scheduling.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-3-Academic-Core/05-exam-sessions-scheduling.md) — `exam_sessions`, exam conflict detection, student/instructor exam endpoints, Phase 4 seat-assignment extension
6. [06-testing-events-seeders-contracts.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-3-Academic-Core/06-testing-events-seeders-contracts.md) — Cross-module contracts, outbox events, factories, seeders, concurrency & authorization test matrix
7. [PROGRESS.md](file:///c:/Users/Khalid/Desktop/Mobile%20Project/campus-hub-backend/Docs/Phase-3-Academic-Core/PROGRESS.md) — Deliverable tracking checklist, notes, and blockers

---

## 9. Definition of Done (Phase 3)

Phase 3 is complete only when **all** of the following are verified:

- [ ] All 11 migrations run cleanly forward (`php artisan migrate`) and roll back safely (`php artisan migrate:rollback`) on MySQL 8.x.
- [ ] Every table uses InnoDB, `utf8mb4`, UTC timestamps, explicit `ON DELETE` rules (`RESTRICT` for historical/core records), and indexes matching every query pattern.
- [ ] All models implement `HasPublicId` (ULID), `ScopedToInstitution`, `scopeActive()`, `scopeForInstitution()`, typed casts, and PHP 8.3 backed enums.
- [ ] Zero raw Eloquent models returned; all responses pass through API Resources in the standard JSON envelope with ISO 8601 dates.
- [ ] Zero inline validation in controllers; every endpoint uses a dedicated `FormRequest`.
- [ ] Every endpoint enforces stateless JWT authentication and `Policy` authorization with `institution → campus → faculty → department` scoping.
- [ ] Concurrency tests prove two simultaneous requests for the final seat never exceed `capacity` and waitlist promotion is deterministic and race-free.
- [ ] Idempotency tests prove retried enrollment/override requests return identical responses without duplicate records.
- [ ] Prerequisite DAG tests reject cycles and reject unpublished/draft prerequisite grades.
- [ ] Timetable and exam conflict tests verify room, instructor, section, and student overlap detection (allowing back-to-back non-overlapping boundaries).
- [ ] Cross-department, cross-faculty, cross-campus, and cross-institution isolation tests pass with `403`/`404`.
- [ ] OpenAPI 3.1 spec, `API_ENDPOINT_MATRIX.md`, and Android DTO mapping are updated for all Phase 3 endpoints.
- [ ] `composer test` (Unit, Feature, Concurrency, Policy, Architecture tests) passes 100% with no skipped assertions.
