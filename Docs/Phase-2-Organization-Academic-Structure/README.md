# Phase 2: Organization & Academic Structure

**Module:** `App\Modules\Organization`  
**Stack:** Laravel 13 (PHP 8.3+) · MySQL 8.x (InnoDB, `utf8mb4`) · RabbitMQ 3.13+ · Stateless JWT · REST `/api/v1`  
**Status:** Ready for Implementation  
**Depends On:** Phase 0 (Foundation & Shared Infrastructure), Phase 1 (Identity, JWT Auth & Scoped RBAC)

---

## 1. Phase Objective

Phase 2 establishes the structural backbone of the university inside the `Organization` domain module. It models the institutional hierarchy (`institutions` → `campuses` → `faculties` → `departments` → `programs`), student progression metadata (`academic_levels`, `academic_cohorts`), the academic calendar (`academic_years`, `terms` with registration and add/drop windows), and physical/virtual instructional spaces (`rooms`).

Every downstream module in Campus Hub—Course Catalog, Enrollment, Timetable & Exams, Attendance, Grading, Announcements, Events, and Student Affairs—anchors its data, authorization scopes, and business windows to Phase 2 entities.

---

## 2. Prerequisites

Before starting Phase 2 implementation, verify the following Phase 0 and Phase 1 deliverables exist and pass tests:

1. **Phase 0 — Shared Infrastructure (`App\Shared`)**:
   - `HasPublicId` trait generating and binding ULID (`CHAR(26)`) `public_id` route keys.
   - `ScopedToInstitution` trait + global scope resolving the authenticated institution context safely (bypassed only via explicit super-admin/console context).
   - Standard JSON success (`ApiResponse::success`, `ApiResponse::paginated`) and error (`ApiResponse::error`) envelopes with `request_id` (ULID) and ISO 8601 UTC `timestamp`.
   - `BaseRequest` / allowlisted `FilterSortRequest` helpers, `OutboxEvent` writer, `AuditLogger` service, and `DomainException` base class.
2. **Phase 1 — Identity & Access (`App\Modules\Identity`)**:
   - `institutions` and `campuses` tables and models (`Institution`, `Campus`).
   - Stateless JWT authentication guard (`auth:api`) with access + refresh token rotation, reuse detection, and MySQL revocation blacklist (`jwt_revoked_tokens`).
   - RBAC tables (`roles`, `permissions`, `role_permissions`, `user_role_assignments`) supporting the 13 actor roles and hierarchical `scope_type` (`institution`, `campus`, `faculty`, `department`) + `scope_id`.
   - `AuthorizationContext` / `OrgScopeResolver` contract for evaluating whether a user's active role assignment covers a target organizational unit.

---

## 3. Scope Summary

### 3.1 Database Tables (8 Tables)

All Phase 2 tables live in MySQL 8.x (`InnoDB`, `utf8mb4_unicode_ci`), use `BIGINT UNSIGNED AUTO_INCREMENT` internal primary keys, `CHAR(26)` ULID `public_id` unique columns for external APIs, `institution_id` for tenant isolation, UTC timestamps, and `ON DELETE RESTRICT` on all structural foreign keys to protect historical academic integrity.

| # | Table | Owner Model | Key Parent FKs | Task Doc |
|---|-------|-------------|----------------|----------|
| 1 | `faculties` | `Faculty` | `institution_id`, `campus_id` (nullable) | [01-faculties-and-departments.md](./01-faculties-and-departments.md) |
| 2 | `departments` | `Department` | `institution_id`, `faculty_id` | [01-faculties-and-departments.md](./01-faculties-and-departments.md) |
| 3 | `programs` | `Program` | `institution_id`, `department_id` | [02-programs-levels-and-cohorts.md](./02-programs-levels-and-cohorts.md) |
| 4 | `academic_levels` | `AcademicLevel` | `institution_id` | [02-programs-levels-and-cohorts.md](./02-programs-levels-and-cohorts.md) |
| 5 | `academic_cohorts` | `AcademicCohort` | `institution_id`, `program_id` | [02-programs-levels-and-cohorts.md](./02-programs-levels-and-cohorts.md) |
| 6 | `academic_years` | `AcademicYear` | `institution_id` | [03-academic-years-and-terms.md](./03-academic-years-and-terms.md) |
| 7 | `terms` | `Term` | `institution_id`, `academic_year_id` | [03-academic-years-and-terms.md](./03-academic-years-and-terms.md) |
| 8 | `rooms` | `Room` | `institution_id`, `campus_id` | [04-rooms-and-facilities.md](./04-rooms-and-facilities.md) |

### 3.2 Entity Relationship Diagram

```mermaid
erDiagram
    INSTITUTIONS ||--o{ CAMPUSES : "has (Phase 1)"
    INSTITUTIONS ||--o{ FACULTIES : "owns"
    CAMPUSES ||--o{ FACULTIES : "hosts (nullable)"
    INSTITUTIONS ||--o{ DEPARTMENTS : "scopes"
    FACULTIES ||--o{ DEPARTMENTS : "contains"
    INSTITUTIONS ||--o{ PROGRAMS : "scopes"
    DEPARTMENTS ||--o{ PROGRAMS : "offers"
    INSTITUTIONS ||--o{ ACADEMIC_LEVELS : "defines"
    INSTITUTIONS ||--o{ ACADEMIC_COHORTS : "scopes"
    PROGRAMS ||--o{ ACADEMIC_COHORTS : "admits"
    INSTITUTIONS ||--o{ ACADEMIC_YEARS : "runs"
    INSTITUTIONS ||--o{ TERMS : "scopes"
    ACADEMIC_YEARS ||--o{ TERMS : "contains"
    INSTITUTIONS ||--o{ ROOMS : "scopes"
    CAMPUSES ||--o{ ROOMS : "locates"

    FACULTIES {
        bigint id PK
        char(26) public_id UK
        bigint institution_id FK
        bigint campus_id FK
        varchar code
        varchar name
        varchar status
    }
    DEPARTMENTS {
        bigint id PK
        char(26) public_id UK
        bigint institution_id FK
        bigint faculty_id FK
        varchar code
        varchar name
        varchar status
    }
    PROGRAMS {
        bigint id PK
        char(26) public_id UK
        bigint institution_id FK
        bigint department_id FK
        varchar code
        varchar name
        varchar award_type
        smallint duration_terms
        decimal total_required_credits
        varchar status
    }
    ACADEMIC_LEVELS {
        bigint id PK
        char(26) public_id UK
        bigint institution_id FK
        varchar code
        varchar name
        smallint sequence
        varchar status
    }
    ACADEMIC_COHORTS {
        bigint id PK
        char(26) public_id UK
        bigint institution_id FK
        bigint program_id FK
        smallint admission_year
        varchar cohort_code
        varchar status
    }
    ACADEMIC_YEARS {
        bigint id PK
        char(26) public_id UK
        bigint institution_id FK
        varchar name
        date starts_on
        date ends_on
        varchar status
    }
    TERMS {
        bigint id PK
        char(26) public_id UK
        bigint institution_id FK
        bigint academic_year_id FK
        varchar name
        varchar code
        date starts_on
        date ends_on
        datetime registration_starts_at
        datetime registration_ends_at
        datetime add_drop_starts_at
        datetime add_drop_ends_at
        varchar status
    }
    ROOMS {
        bigint id PK
        char(26) public_id UK
        bigint institution_id FK
        bigint campus_id FK
        varchar building
        varchar room_code
        int capacity
        varchar room_type
        json facilities_json
        varchar status
    }
```

### 3.3 API Endpoints (`/api/v1`)

The Master Specification (§11.5) defines **12 core endpoint groups** for Organization & Academic Structure (excluding `campuses`, which is delivered in Phase 1). To make every Phase 2 table fully operational and implementable without missing single-resource or lifecycle routes, the full Phase 2 HTTP route inventory expands those 12 endpoint groups into explicit REST endpoints and state-transition actions:

| Core §11.5 Group | Resource | Endpoints | Task Doc |
|------------------|----------|-----------|----------|
| 1–2 | Faculties | `GET /faculties`, `POST /faculties`, `GET /faculties/{facultyId}`, `PATCH /faculties/{facultyId}`, `DELETE /faculties/{facultyId}` | [01-faculties-and-departments.md](./01-faculties-and-departments.md) |
| 3–4 | Departments | `GET /departments`, `POST /departments`, `GET /departments/{departmentId}`, `PATCH /departments/{departmentId}`, `DELETE /departments/{departmentId}` | [01-faculties-and-departments.md](./01-faculties-and-departments.md) |
| 5–6 | Programs | `GET /programs`, `POST /programs`, `GET /programs/{programId}`, `PATCH /programs/{programId}` | [02-programs-levels-and-cohorts.md](./02-programs-levels-and-cohorts.md) |
| 7 | Academic Levels | `GET /academic-levels`, `POST /academic-levels`, `GET /academic-levels/{academicLevelId}`, `PATCH /academic-levels/{academicLevelId}` | [02-programs-levels-and-cohorts.md](./02-programs-levels-and-cohorts.md) |
| *(Cohort ext.)* | Academic Cohorts | `GET /academic-cohorts`, `POST /academic-cohorts`, `GET /academic-cohorts/{cohortId}`, `PATCH /academic-cohorts/{cohortId}` | [02-programs-levels-and-cohorts.md](./02-programs-levels-and-cohorts.md) |
| 8–9 | Academic Years | `GET /academic-years`, `POST /academic-years`, `GET /academic-years/{academicYearId}`, `PATCH /academic-years/{academicYearId}`, `POST /academic-years/{academicYearId}/transition` | [03-academic-years-and-terms.md](./03-academic-years-and-terms.md) |
| 10–11 | Terms | `GET /terms`, `POST /terms`, `GET /terms/{termId}`, `PATCH /terms/{termId}`, `POST /terms/{termId}/transition` | [03-academic-years-and-terms.md](./03-academic-years-and-terms.md) |
| 12 | Campuses & Rooms | `GET /campuses`, `POST /campuses`, `GET /campuses/{campusId}`, `PATCH /campuses/{campusId}`, `GET /rooms`, `POST /rooms`, `GET /rooms/{roomId}`, `PATCH /rooms/{roomId}` | [04-rooms-and-facilities.md](./04-rooms-and-facilities.md) |

> **Note on `campuses` Route Ownership:** The `campuses` table, `Campus` model, `CampusService`, `StoreCampusRequest`/`UpdateCampusRequest`, `CampusResource`, and `CampusPolicy` are implemented in Phase 1 (`Identity & Access` Task 01), while their HTTP endpoints (`/campuses` and `/campuses/{campusId}`) are exposed cleanly under `/api/v1` in Phase 2 (`CampusController`) alongside `rooms`. Phase 2 also exposes `GET /institutions/current` and `PATCH /institutions/current` via `InstitutionPolicy`.

---

## 4. Module Directory Structure

```text
app/Modules/Organization/
├── Application/
│   ├── Contracts/
│   │   ├── AcademicCalendarContract.php
│   │   ├── OrganizationHierarchyContract.php
│   │   └── RoomCatalogContract.php
│   ├── DTOs/
│   │   ├── ActiveTermWindowData.php
│   │   └── OrgScopeNodeData.php
│   └── Services/
│       ├── AcademicCohortService.php
│       ├── AcademicLevelService.php
│       ├── AcademicYearService.php
│       ├── DepartmentService.php
│       ├── FacultyService.php
│       ├── OrganizationHierarchyService.php
│       ├── ProgramService.php
│       ├── RoomService.php
│       └── TermService.php
├── Domain/
│   ├── Enums/
│   │   ├── AcademicLevelStatus.php
│   │   ├── AcademicYearStatus.php
│   │   ├── AwardType.php
│   │   ├── CohortStatus.php
│   │   ├── OrganizationUnitStatus.php
│   │   ├── ProgramStatus.php
│   │   ├── RoomStatus.php
│   │   ├── RoomType.php
│   │   └── TermStatus.php
│   ├── Events/
│   │   ├── AcademicYearTransitioned.php
│   │   ├── DepartmentArchived.php
│   │   ├── FacultyArchived.php
│   │   ├── RoomStatusChanged.php
│   │   └── TermTransitioned.php
│   └── Models/
│       ├── AcademicCohort.php
│       ├── AcademicLevel.php
│       ├── AcademicYear.php
│       ├── Department.php
│       ├── Faculty.php
│       ├── Program.php
│       ├── Room.php
│       └── Term.php
├── Http/
│   ├── Controllers/
│   │   ├── AcademicCohortController.php
│   │   ├── AcademicLevelController.php
│   │   ├── AcademicYearController.php
│   │   ├── DepartmentController.php
│   │   ├── FacultyController.php
│   │   ├── ProgramController.php
│   │   ├── RoomController.php
│   │   └── TermController.php
│   ├── Requests/
│   │   └── ... (Index/Store/Update/Transition Form Requests per resource)
│   └── Resources/
│       └── ... (Full & Summary API Resources per resource)
├── Infrastructure/
│   ├── Cache/
│   │   └── OrganizationCacheManager.php
│   └── Providers/
│       └── OrganizationServiceProvider.php
├── Policies/
│   ├── AcademicCohortPolicy.php
│   ├── AcademicLevelPolicy.php
│   ├── AcademicYearPolicy.php
│   ├── DepartmentPolicy.php
│   ├── FacultyPolicy.php
│   ├── ProgramPolicy.php
│   ├── RoomPolicy.php
│   └── TermPolicy.php
└── routes.php
```

---

## 5. Business Rules & Architectural Standards

### 5.1 Core Business Rules

1. **Strict Institution Isolation:** Every queryable Organization record carries `institution_id` and uses `ScopedToInstitution`. Cross-institution references (e.g., creating a `Department` with a `faculty_id` belonging to another institution, or a `Faculty` referencing a `campus_id` in another institution) are rejected with `422` (`ORG_CROSS_INSTITUTION_REFERENCE`).
2. **Hierarchical Organizational Scoping:** Policies evaluate `institution → campus → faculty → department`.
   - `super_admin`: platform-wide (with explicit institution header/scope parameter if acting on a tenant).
   - `university_admin` / `academic_affairs_officer`: full institution scope for academic structure.
   - `faculty_admin`: restricted to their assigned `faculty_id` and descendant `departments`, `programs`, and `academic_cohorts`.
   - `department_head`: restricted to their assigned `department_id` and descendant `programs` and `academic_cohorts`; read-only on parent `faculty` and institution calendar (`academic_years`, `terms`, `academic_levels`, `rooms`).
   - `student`, `instructor`, `teaching_assistant`, and operational staff: read-only access to `active` catalog/calendar records (and `registration_open`/`active`/`grading` terms as appropriate); never exposed to `draft` or `archived` internal admin drafts unless holding an administrative permission.
3. **No Arbitrary Status Mutations & No History Loss:**
   - Academic years and terms use explicit state machines (`POST .../transition`) validated server-side inside transactions with `SELECT ... FOR UPDATE` when activating an academic year or term.
   - All FKs use `ON DELETE RESTRICT`. Deleting a faculty or department is permitted **only** when zero child departments, programs, students, employees, or courses reference it; otherwise `409 CONFLICT` (`ORG_RESOURCE_IN_USE`) is returned, and administrators must archive/deactivate instead.
4. **Calendar & Timezone Integrity:**
   - Academic labels (e.g., `"Fall 2026"`, `"2026-2027"`) are display fields, never primary keys.
   - `academic_years.starts_on < ends_on`; non-overlapping active/planned years within an institution.
   - `terms.starts_on >= academic_year.starts_on` and `terms.ends_on <= academic_year.ends_on`; non-overlapping terms within an academic year.
   - Registration and add/drop windows are stored in UTC `DATETIME` and serialized in ISO 8601 (`2026-09-01T08:00:00Z`) alongside institution IANA timezone metadata.
5. **Precision & Identifiers:**
   - All numeric credits/weights (e.g., `programs.total_required_credits`) use `DECIMAL(6,2)`, never `FLOAT`/`DOUBLE`.
   - Every table exposes a ULID `public_id` via `HasPublicId` (`getRouteKeyName()` returns `'public_id'`); internal auto-increment `id` is never exposed in API payloads.
6. **Required Model Scopes:**
   - Every Phase 2 model implements `scopeActive()`, `scopeForInstitution(Builder $query, int $institutionId)`, and `scopeWithRole(Builder $query, User $user, ?string $roleCode = null)`.

### 5.2 Alignment with System-Wide Platform Standards

- **Stateless JWT:** Every route requires `auth:api` (stateless JWT verified against `DatabaseTokenBlacklist` and active user status). Role and organizational scope are resolved server-side from `user_role_assignments`—never from client-submitted role/scope fields.
- **Validation & Serialization:** 100% Form Request validation (zero validation logic in controllers); 100% API Resources wrapped in standard `{ "data": ..., "meta": ... }` / `{ "error": ... }` envelopes.
- **Downstream Readiness (Phases 3–6):**
  - Phase 3 (`Enrollment`, `Scheduling`) depends on `Term::isRegistrationOpenAt()`, `Term::isAddDropOpenAt()`, `AcademicCalendarContract` (locked reads), and `RoomCatalogContract` (campus + capacity + status checks before `SELECT ... FOR UPDATE` seat/room locking).
  - Phase 4 (`Grades`) depends on `Program`, `AcademicLevel`, and `TermStatus::GRADING` / `TermStatus::CLOSED`.
  - Phase 5 (`Announcements`, `Events`) depends on `OrganizationHierarchyContract` to resolve and authorize `faculty` and `department` audience scopes for queued, chunked notification fan-out.

---

## 6. Task Breakdown

| File | Scope | Key Deliverables |
|------|-------|------------------|
| [01-faculties-and-departments.md](./01-faculties-and-departments.md) | `faculties`, `departments` | Migrations, Models, `OrganizationUnitStatus`, Services, Form Requests, Resources, Policies, Routes, Error Codes |
| [02-programs-levels-and-cohorts.md](./02-programs-levels-and-cohorts.md) | `programs`, `academic_levels`, `academic_cohorts` | Migrations, Models, Enums (`AwardType`, `ProgramStatus`, `CohortStatus`), Services, Requests, Resources, Policies |
| [03-academic-years-and-terms.md](./03-academic-years-and-terms.md) | `academic_years`, `terms` | Migrations, Models, State Machines (`AcademicYearStatus`, `TermStatus`), Transactional Window/Overlap Validation, `AcademicCalendarContract` |
| [04-rooms-and-facilities.md](./04-rooms-and-facilities.md) | `rooms` | Migration, `Room` Model, `RoomType`/`RoomStatus` Enums, `facilities_json` validation, `RoomCatalogContract`, Policies |
| [05-cross-module-contracts-caching-and-testing.md](./05-cross-module-contracts-caching-and-testing.md) | Cross-cutting | `OrgScopeResolver` integration, Versioned DB Cache & ETag strategy, Factories, Seeders, Full Test Matrix |
| [PROGRESS.md](./PROGRESS.md) | Tracker | Granular task-by-task implementation checklist, notes, and blockers |

---

## 7. Phase 2 Definition of Done Checklist

- [ ] All 8 migrations run cleanly on a fresh MySQL 8.x database and roll back cleanly (`migrate:fresh` & `migrate:rollback`).
- [ ] Every table has `public_id` (ULID), `institution_id` FK (`RESTRICT`), UTC timestamps, and documented composite indexes.
- [ ] All 8 models implement `HasPublicId`, `ScopedToInstitution`, `scopeActive()`, `scopeForInstitution()`, `scopeWithRole()`, and PHP 8.3+ backed enums via `casts()`.
- [ ] Zero business logic in controllers or models; all mutations run inside `DB::transaction()` with audit logs and outbox events where specified.
- [ ] All endpoints validate input via Form Requests, authorize via scoped Policies (`institution → campus → faculty → department`), and serialize via API Resources in standard envelopes.
- [ ] Versioned `CACHE_STORE=database` caching + key-version invalidation and `ETag` / `If-None-Match` conditional GETs work for read-heavy reference endpoints.
- [ ] All Unit, Feature, Policy/Scope Matrix (all 13 roles + cross-tenant/cross-faculty/cross-department denial), DB constraint, and concurrency tests pass.
- [ ] OpenAPI 3.1 paths/schemas and `API_ENDPOINT_MATRIX.md` updated for all Phase 2 endpoints.
