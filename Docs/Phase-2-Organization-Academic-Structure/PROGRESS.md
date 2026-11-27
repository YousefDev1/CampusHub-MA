# Phase 2 — Progress Tracker

**Phase:** 2 — Organization & Academic Structure  
**Overall Status:** 🔴 Not Started (`0 / 5` Tasks Completed)

---

## Task Checklist

### Task 01 — Faculties & Departments
- [ ] Create `2026_01_02_000001_create_faculties_table.php` (`public_id`, `institution_id` `RESTRICT`, `campus_id`, unique `(institution_id, code)`)
- [ ] Create `2026_01_02_000002_create_departments_table.php` (`faculty_id` `RESTRICT`, unique `(faculty_id, code)`)
- [ ] Implement `OrganizationUnitStatus` enum and `Faculty`, `Department` models (`HasPublicId`, `ScopedToInstitution`, `scopeActive`, `scopeForInstitution`)
- [ ] Implement `FacultyService`, `DepartmentService` (safe `RESTRICT` dependency check on delete, `409 ORG_RESOURCE_IN_USE`)
- [ ] Wire `GET/POST/PATCH/DELETE` `/faculties` & `/departments` with Form Requests, scoped Policies (`FacultyPolicy`, `DepartmentPolicy`), and API Resources

### Task 02 — Programs, Academic Levels & Academic Cohorts
- [ ] Create `programs` (`DECIMAL(6,2)` credits), `academic_levels`, and `academic_cohorts` migrations
- [ ] Implement enums (`AwardType`, `DurationUnit`, `ProgramStatus`, `AcademicLevelStatus`, `CohortStatus`)
- [ ] Implement `Program`, `AcademicLevel`, `AcademicCohort` models + Services + Form Requests + Policies + API Resources
- [ ] Wire `GET/POST/PATCH` `/programs`, `/academic-levels`, `/academic-cohorts`

### Task 03 — Academic Years & Terms
- [ ] Create `academic_years` and `terms` migrations with UTC registration/add-drop windows and `CHECK` constraints
- [ ] Implement `AcademicYearStatus` and `TermStatus` state machines (`POST .../transition` with `lockForUpdate()`)
- [ ] Implement overlap validation (academic years within institution, terms within academic year)
- [ ] Implement `Term::isRegistrationOpenAt()` / `Term::isAddDropOpenAt()` timezone-aware helpers
- [ ] Wire `GET/POST/PATCH` & `POST .../transition` for `/academic-years` and `/terms`

### Task 04 — Rooms & Instructional Facilities
- [ ] Create `rooms` migration (`unique(campus_id, building, room_code)`, `capacity`, `exam_capacity`, `facilities_json`, `CHECK` constraints)
- [ ] Create `2026_01_02_000009_add_organization_foreign_keys_to_identity_tables.php` attaching deferred FKs on `students` & `employees`
- [ ] Implement `RoomType`, `RoomStatus` enums, `Room` model (`scopeActive`, `scopeForCampus`, `scopeMinCapacity`), `RoomService`, `RoomPolicy`, `RoomResource`
- [ ] Wire `GET/POST/PATCH` `/campuses` & `/campuses/{campusId}` (to Phase 1 `CampusService`/`CampusPolicy`/`CampusResource`) + `GET/POST/PATCH` `/rooms` with validated `facilities` JSON schema

### Task 05 — Cross-Module Contracts, Caching & Phase 2 Verification
- [ ] Implement `OrganizationHierarchyContract`, `AcademicCalendarContract`, `RoomCatalogContract`
- [ ] Connect `OrganizationHierarchyService` into Phase 1 `OrganizationalScopeService` (`faculty_admin` / `department_head` scope verification)
- [ ] Implement versioned database caching (`OrganizationCacheManager`, `CACHE_STORE=database`) + `ETag`/`If-None-Match` (`304 Not Modified`)
- [ ] Create all Phase 2 Factories and idempotent `OrganizationDemoSeeder`
- [ ] Pass full test matrix (Unit, Feature, Policy/Scope Matrix for all 13 roles, DB overlap/RESTRICT constraint tests, concurrent term activation, ETag tests)

---

## Notes & Decisions Log
- **Hierarchical Scoping Integration:** `OrganizationalScopeService` resolves `department -> faculty -> institution` containment via cached `OrganizationHierarchyContract` instead of cross-module model queries.
- **No Soft Deletes on Academic Structure:** Units use `status = 'archived'` and `ON DELETE RESTRICT` so historical enrollments/transcripts never orphan.

## Blockers
_None._
