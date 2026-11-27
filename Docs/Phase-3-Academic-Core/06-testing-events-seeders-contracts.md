# Task 06 — Cross-Module Contracts, Outbox Events, Seeders & Phase 3 Test Matrix

**Modules:** `Academic`, `Enrollment`, `Scheduling`  
**Dependencies:** Tasks 01–05

---

## 1. Objective

Finalize cross-module service contracts, domain outbox events, realistic seeders, model factories, and the full concurrency, authorization, and integration test matrix validating Phase 3 invariants.

---

## 2. Cross-Module Contracts (`App\Shared\Contracts`)

1. **`AcademicCatalogContract`**:
   - `getOfferingSummary(int $offeringId): OfferingSummaryData`
   - `isEmployeeAssignedToSection(int $employeeId, int $sectionId): bool` (consumed by Phases 4 & 5 policies for grading, attendance, materials, and course announcements).
   - `getSectionInstructorEmployeeIds(int $sectionId): array`
2. **`EnrollmentContract`**:
   - `isStudentEnrolledInOffering(int $studentId, int $offeringId): bool` (consumed by Phase 4 Materials/Assignments/Grades and Phase 5 Course Announcements).
   - `getEnrolledStudentIdsForOffering(int $offeringId): array` (chunked resolution for Phase 5 `AudienceTargetingService`).
3. **`SchedulingConflictContract`**:
   - `studentHasConflict(int $studentId, int $targetSectionId, int $termId): ?ConflictDetailData`
   - `employeeHasConflict(int $employeeId, CarbonInterface $start, CarbonInterface $end, ?int $excludeSessionId = null): bool`
4. **`GradeCheckContract` (Consumed by Enrollment, Implemented by Phase 4 `Grades`)**:
   - `hasSatisfiedPrerequisite(int $studentId, int $prerequisiteCourseId, ?string $minimumGrade): bool`
   - Until Phase 4 is wired, binds `CompletedEnrollmentPrerequisiteChecker` (checking `enrollments.status === 'completed'`). Once Phase 4 activates, swaps to `PublishedGradePrerequisiteChecker` verifying `student_course_grades.status === 'published'` and `total_score >= minimum_grade`.

---

## 3. Domain Events (`outbox_events`)

All emitted inside `DB::transaction()` and dispatched post-commit:
- `enrollment.confirmed` → queued welcome/confirmation notification
- `enrollment.waitlisted` → queued waitlist position notification
- `enrollment.waitlist_promoted` → queued promotion alert to promoted student
- `enrollment.dropped` → audit & capacity sync
- `class_session.rescheduled` → chunked notification to enrolled students + instructor
- `class_session.cancelled` → chunked notification to enrolled students + instructor
- `exam_session.scheduled` / `exam_session.updated` → chunked notification to enrolled students

---

## 4. Factories & Seeders

- **Factories:** `CourseFactory`, `CoursePrerequisiteFactory`, `ProgramCurriculumCourseFactory`, `CourseOfferingFactory`, `CourseSectionFactory`, `CourseInstructorFactory`, `EnrollmentFactory`, `ClassSessionFactory`, `ExamSessionFactory`.
- **`AcademicCoreDemoSeeder` (idempotent):** Seeds 8 CS/Math courses (`CS101` → `CS102` → `CS201` DAG), active offerings for `Fall 2026`, 2 sections each, assigned instructors, concrete weekly `class_sessions`, midterm `exam_sessions`, and sample enrollments.

---

## 5. Comprehensive Phase 3 Test Matrix

1. **Concurrency & Capacity Tests (`EnrollmentConcurrencyTest`)**:
   - Parallel workers attempt to enroll two eligible students simultaneously when `capacity = 1, waitlist_capacity = 0`: **strictly 1 succeeds (`201`), 1 receives `409 CAPACITY_REACHED`**, `enrolled_count === 1`.
   - Parallel drop + waitlist promotion test: dropping an enrolled seat deterministically promotes `waitlist_position = 1` without overbooking or race loss.
   - Retry test with identical `Idempotency-Key` returns cached `201` without duplicate `enrollments` rows; mutated payload with same `Idempotency-Key` returns `409 IDEMPOTENCY_CONFLICT`.
2. **Academic Rules Tests (`EnrollmentValidationTest`)**:
   - Unmet or unpublished prerequisite returns `422 PREREQUISITE_NOT_MET`.
   - Cycle in `PUT /courses/{id}/prerequisites` (`A -> B -> C -> A`) fails with `422 PREREQUISITE_CYCLE_DETECTED`.
   - Adding course pushing term credits above limit fails with `422 CREDIT_LIMIT_EXCEEDED`.
   - Student timetable overlap returns `409 SCHEDULE_CONFLICT`.
   - Student re-enrolling after dropping creates a new row while preserving historical `dropped` row and `enrollment_status_history`.
3. **Scheduling & Exam Conflict Tests (`SchedulingConflictTest`)**:
   - Overlapping room, instructor, or section class session rejected (`409 SCHEDULE_CONFLICT`), while exact boundary `10:00` end / `10:00` start succeeds (`201`).
   - Recurrence expansion skips institution holidays cleanly.
   - Student double-booked across two courses' exams fails (`409 STUDENT_EXAM_CONFLICT`).
4. **Policy & Org Scope Matrix Tests (`AcademicAuthorizationTest`)**:
   - Cross-institution queries return `404`.
   - Math `department_head` cannot edit CS courses, offerings, or sections (`403 INSUFFICIENT_SCOPE`).
   - Instructor A cannot view roster of Section B they do not teach (`403`).
   - Student cannot call `/approve`, `/override`, or `/roster` (`403`).
