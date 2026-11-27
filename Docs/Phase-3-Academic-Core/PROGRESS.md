# Phase 3 — Progress Tracker

**Phase:** 3 — Academic Core (`Academic`, `Enrollment`, `Scheduling`)  
**Overall Status:** 🔴 Not Started (`0 / 6` Tasks Completed)

---

## Task Checklist

### Task 01 — Course Catalog, Prerequisites & Program Curriculum
- [ ] Create `courses` (`DECIMAL(4,2)` credits, `FULLTEXT` search index), `course_prerequisites` (no self-ref check), `program_curriculum_courses` migrations
- [ ] Implement `CourseType`, `CourseStatus`, `PrerequisiteType` enums & models (`HasPublicId`, `ScopedToInstitution`, `scopeActive`)
- [ ] Implement `CourseCatalogService`, `PrerequisiteGraphService` (BFS/DFS DAG cycle detector), `CurriculumService`
- [ ] Wire 8 endpoints (`/courses*`, `/courses/{id}/prerequisites`, `/programs/{id}/curriculum`) with Form Requests, Policies, API Resources

### Task 02 — Course Offerings, Sections & Instructor Assignments
- [ ] Create `course_offerings` (`scope_uniqueness_key`, `capacity`, `enrolled_count`, `waitlist_capacity`, `waitlisted_count`, `CHECK` constraints), `course_sections`, `course_instructors` (`active_lock_key`) migrations
- [ ] Implement `OfferingStatus`, `DeliveryMode`, `SectionStatus`, `InstructorRole` enums & models
- [ ] Implement `CourseOfferingService`, `CourseSectionService`, `CourseInstructorService` (verifies `instructor`/`teaching_assistant` role)
- [ ] Wire 9 endpoints (`/course-offerings*`, `/sections*`, `/sections/{id}/instructors*`) with Form Requests, Policies, API Resources

### Task 03 — Enrollment Lifecycle, Capacity Locking, Waitlist & Idempotency
- [ ] Create `enrollments` (generated `active_uniqueness_flag`, `DECIMAL` credit snapshot, no soft-deletes) and append-only `enrollment_status_history` migrations
- [ ] Implement `EnrollmentStatus`, `EnrollmentSource` enums & `EnrollmentStateMachine`
- [ ] Implement `EnrollmentService` (`enroll`, `drop`, `approve`, `override`, deterministic `lockForUpdate()`, `WaitlistPromotionService`, `Idempotency-Key`)
- [ ] Wire 8 endpoints (`/me/courses`, `/me/enrollments`, `/course-offerings/{id}/enrollments`, `/enrollments*`, `/course-offerings/{id}/roster`)

### Task 04 — Timetable, Class Sessions & Conflict Detection
- [ ] Create `class_sessions` (room/instructor/section time indexes) and append-only `schedule_change_history` migrations
- [ ] Implement `SessionType`, `ClassSessionStatus` enums & models
- [ ] Implement `ConflictDetectionService` (half-open interval `[start, end)` overlap for room, instructor, section, student) & `TimetableService` (recurrence + holiday skip, cancel, reschedule, max 90-day `/me/timetable`)
- [ ] Wire 6 endpoints (`/me/timetable`, `/sections/{id}/sessions`, `/class-sessions*`)

### Task 05 — Exam Sessions & Student Seating Assignments
- [ ] Create `exam_sessions` (and `exam_student_assignments` extension) migrations
- [ ] Implement `ExamType`, `ExamSessionStatus` enums & `ExamSchedulingService` (room capacity + student exam conflict detection)
- [ ] Wire `/me/exams` & `/exam-sessions*` endpoints with Form Requests, Policies, Resources

### Task 06 — Cross-Module Contracts, Outbox Events, Seeders & Verification
- [ ] Implement `AcademicCatalogContract`, `EnrollmentContract`, `SchedulingConflictContract`, `GradeCheckContract`
- [ ] Wire outbox events (`enrollment.*`, `class_session.*`, `exam_session.*`)
- [ ] Create Phase 3 Factories and `AcademicCoreDemoSeeder`
- [ ] Pass full test suite: concurrency seat-lock race, drop+waitlist promotion race, idempotency replay/conflict, prerequisite DAG cycle & unpublished grade block, interval conflict tests, cross-department/institution authorization matrix

---

## Notes & Decisions Log
- **Active Enrollment Uniqueness:** Uses MySQL generated column `active_uniqueness_flag` (`1` for `pending|enrolled|waitlisted`, `NULL` otherwise) so dropped/withdrawn history rows remain intact while concurrent duplicate enrollments are blocked at the DB layer.
- **Lock Ordering:** Always acquire `lockForUpdate()` in order `course_offerings` → `course_sections` → `enrollments` to guarantee deadlock freedom.

## Blockers
_None._
