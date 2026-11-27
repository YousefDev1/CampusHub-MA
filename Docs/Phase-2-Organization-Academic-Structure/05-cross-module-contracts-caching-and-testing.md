# Task 05: Cross-Module Contracts, Versioned Database Caching & Phase 2 Verification

**Module:** `App\Modules\Organization`  
**Scope:** Cross-module read contracts (`AcademicCalendarContract`, `OrganizationHierarchyContract`, `RoomCatalogContract`), `OrgScopeResolver` tree integration, shared database caching (`CACHE_STORE=database`) + `ETag` conditional GETs, Seeders, Factories, and full Phase 2 Test Matrix.  
**Dependencies:** Tasks 01–04

---

## 1. Objective

Connect `Organization` cleanly to `Identity` (hierarchical scope resolution) and expose read-only contracts for Phases 3–6 so downstream modules never query Organization internals directly or trigger N+1 hierarchy lookups. Add institution-scoped versioned database caching with `ETag` support for offline mobile caching, plus comprehensive tests covering every Phase 2 invariant.

---

## 2. Database & Model Alignment

No additional tables are added in Task 05. Instead, Task 05 ensures every Phase 2 model (`Faculty`, `Department`, `Program`, `AcademicLevel`, `AcademicCohort`, `AcademicYear`, `Term`, `Room`) passes automated checks:
- Uses `HasPublicId` (ULID `public_id` route key) and `ScopedToInstitution` (fail-closed `InstitutionScope`).
- Implements `scopeActive()`, `scopeForInstitution(Builder $q, int $institutionId)`, and role-aware `scopeAccessibleBy(Builder $q, User $actor)` / `scopeWithRole()` integration.
- Uses `DECIMAL(6,2)` for `programs.total_required_credits` (never `FLOAT`).
- Registers Laravel model observers / service invalidation hooks to bump Organization cache versions whenever hierarchy or calendar records change.

---

## 3. Cross-Module Contracts & Services

### 3.1 `OrganizationHierarchyContract` (`App\Shared\Contracts\OrganizationHierarchyContract`)
Implemented by `OrganizationHierarchyService` (`App\Modules\Organization\Application\Services\OrganizationHierarchyService`):
1. **`resolveFacultyAndInstitutionForDepartment(int $departmentId): ?OrgScopeNodeData`** — returns `(institution_id, campus_id, faculty_id, department_id)` from cached hierarchy map (`CACHE_STORE=database`) so `Identity`'s `OrganizationalScopeService` can verify `faculty_admin` and `department_head` containment in $O(1)$ without repeated joins.
2. **`departmentBelongsToFaculty(int $departmentId, int $facultyId): bool`** — used during policy checks (`BasePolicy::hasScopedPermission()`).
3. **`programBelongsToDepartment(int $programId, int $departmentId): bool`**.
4. **`listActiveDepartmentIdsInFaculty(int $facultyId): array`** — consumed by `Announcements` (`Phase 5`) when targeting a faculty audience.

### 3.2 `AcademicCalendarContract`
Implemented by `TermService`:
1. **`getActiveTermWindow(string $termPublicId, int $institutionId): ActiveTermWindowData`** — returns UTC `registration_starts_at`, `registration_ends_at`, `add_drop_starts_at`, `add_drop_ends_at`, `status`, and institution IANA `timezone`.
2. **`getCurrentActiveTerm(int $institutionId): ?ActiveTermWindowData`** — cached short-TTL lookup for mobile dashboards & default catalog filtering.

### 3.3 `OrganizationCacheManager` & `ETag` Conditional GETs
- **Versioned Institution Keys (No wildcard `FLUSH` / No `Cache::tags()`):**
  - `org:inst:{institutionId}:version` (integer counter incremented inside `DB::afterCommit()` whenever any Faculty/Department/Program/Level/Term/Room mutates).
  - Read caches include the version token: `org:inst:{institutionId}:v{ver}:tree`, `org:inst:{institutionId}:v{ver}:active_terms`, `org:inst:{institutionId}:v{ver}:rooms`.
- **Conditional Mobile GET (`ETag` / `If-None-Match`):**
  - Read-heavy catalog/reference endpoints (`GET /faculties`, `GET /departments`, `GET /programs`, `GET /academic-levels`, `GET /terms`) compute deterministic `ETag: W/"org-v{ver}-{queryHash}"`.
  - If client sends matching `If-None-Match`, controller/middleware returns `304 Not Modified` with zero JSON serialization cost, supporting safe Android Room caching (§24).

---

## 4. Seeders & Factories

### 4.1 Factories (`database/factories/` or `app/Modules/Organization/Database/Factories/`)
`FacultyFactory`, `DepartmentFactory`, `ProgramFactory`, `AcademicLevelFactory`, `AcademicCohortFactory`, `AcademicYearFactory`, `TermFactory` (states: `registrationOpen()`, `addDropOpen()`, `closed()`), `RoomFactory` (states: `lectureHall()`, `lab()`, `maintenance()`).

### 4.2 `OrganizationDemoSeeder` (Idempotent for dev/testing)
Seeds realistic university structure:
- 2 Faculties (`ENG`, `SCI`), 4 Departments (`CS`, `CE`, `MATH`, `PHYS`), 4 Programs (`BSC-CS`, `MSC-AI`, `BSC-CE`, `BSC-MATH`), 4 Academic Levels (`L1`–`L4`), current `AcademicYear` (`AY2026-2027`) with `Fall 2026` (`registration_open`) and `Spring 2027` (`planned`), and 10 Rooms across `MAIN`/`WEST` campuses.

---

## 5. Form Requests, Resources & Policies Verification

- Every Phase 2 endpoint uses a `BaseFormRequest` subclass with allowlisted `sort` & `filter` fields (zero inline `$request->validate()`).
- Every Phase 2 endpoint returns a `BaseResource` subclass wrapped in `ApiResponse::success` / `ApiResponse::paginated` with ULID `id`, UTC ISO 8601 dates, and fixed decimal strings.
- Every Phase 2 Policy extends `BasePolicy`, validating both RBAC permission AND organizational scope (`institution -> campus -> faculty -> department`).

---

## 6. Comprehensive Phase 2 Test Matrix

### 6.1 Unit Tests
- **`AcademicCalendarStateMachineTest`**: tests every allowed/disallowed transition for `AcademicYearStatus` and `TermStatus`.
- **`DecimalPrecisionTest`**: asserts `Program::total_required_credits` preserves exact `DECIMAL(6,2)` strings without float rounding.
- **`OrganizationHierarchyCacheTest`**: verifies cache hit, version bump on `DB::afterCommit()`, and zero stale reads on rollback.

### 6.2 Feature, Constraint & Policy Matrix Tests
1. **Cross-Tenant Isolation:** User in Inst A calling `GET /faculties/{instBFacultyId}`, `POST /departments` with Inst B `faculty_id`, or `POST /rooms` with Inst B `campus_id` returns `404`/`422 ORG_CROSS_INSTITUTION_REFERENCE`.
2. **Hierarchical Scope Matrix:**
   - `faculty_admin` of Faculty A can create/update Departments & Programs inside Faculty A, **denied (`403`)** on Faculty B.
   - `department_head` of Dept A can manage Programs/Cohorts in Dept A, **denied (`403`)** on sibling Dept B in the same Faculty and **denied (`403`)** on creating a new Faculty.
   - `student` / `instructor` receive `200` on `active` structure endpoints, **never see `draft`/`archived`**, and receive `403` on all `POST`/`PATCH`/`DELETE` routes.
3. **Calendar Overlap & Concurrency Tests:**
   - Overlapping `academic_years` dates within the same institution fail (`422`).
   - Term dates outside parent `academic_year` `[starts_on, ends_on]` fail (`422`).
   - Two concurrent requests activating different `terms` in the same institution serialize via `lockForUpdate()`, leaving system invariants intact.
4. **Restrict Delete Integrity:** `DELETE /faculties/{id}` with child departments or students returns `409 ORG_RESOURCE_IN_USE`; deleting an empty draft faculty succeeds (`204`).
5. **Conditional `ETag` Test:** Second `GET /terms` with matching `If-None-Match` returns `304 Not Modified`; updating a term bumps cache version and subsequent GET returns `200` with new `ETag`.

---

## 7. Error Codes Summary

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `403` | `INSUFFICIENT_SCOPE` | `faculty_admin`/`department_head` targets sibling organizational unit |
| `409` | `ORG_RESOURCE_IN_USE` | `DELETE` attempted on faculty/department with active children/records |
| `422` | `ORG_CROSS_INSTITUTION_REFERENCE` | Foreign institution `campus_id`/`faculty_id`/`department_id` referenced |
| `422` | `ACADEMIC_YEAR_OVERLAP` | Overlapping active/planned academic year interval |
| `422` | `TERM_OUTSIDE_ACADEMIC_YEAR` | Term boundary or registration window violates calendar constraints |
