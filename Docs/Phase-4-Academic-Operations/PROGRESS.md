# Phase 4 — Progress Tracker

**Phase:** 4 — Academic Operations (`Grades`, `Learning`, `Attendance`)  
**Overall Status:** 🔴 Not Started (`0 / 6` Tasks Completed)

---

## Task Checklist

### Task 01 — Grading Schemes & Components
- [ ] Create `grading_schemes` and `grading_components` migrations (`DECIMAL(6,2)`, `CHECK` constraints)
- [ ] Implement `GradingSchemeStatus`, `RoundingRule` enums & `GradingScheme`, `GradingComponent` models
- [ ] Implement `GradingSchemeService` (BCMath weight sum `= 100.00`, `409 GRADING_SCHEME_IN_USE` lock)
- [ ] Wire 5 `/grading-schemes*` endpoints with Form Requests, Policies, API Resources

### Task 02 — Gradebook Entry & Publication Workflow
- [ ] Create `student_course_grades`, `student_component_grades`, and append-only `grade_status_history` migrations + deferred FK on `course_offerings.grading_scheme_id`
- [ ] Implement `GradeStatus` enum, `GradeStateMachine`, & immutability guard once `published`
- [ ] Implement `GradebookService` (`saveDrafts`, `submit`, `approve`, `returnToDraft`, `publish` with BCMath + outbox fan-out)
- [ ] Wire 7 endpoints (`/me/grades`, `/course-offerings/{id}/gradebook*`)
- [ ] Verify students NEVER see unpublished grades

### Task 03 — Grade Amendments, Versioned GPA Policies & Transcripts
- [ ] Create `grade_amendments`, `gpa_policy_versions`, and `academic_standing` (`DECIMAL(4,3)`) migrations
- [ ] Implement `GradeAmendmentService` (requester != approver separation of duties, JSON snapshots, audit trail)
- [ ] Implement `GpaCalculationService` (versioned historical scales, `repeat_course_policy`, BCMath) & `TranscriptService`
- [ ] Wire 9 endpoints (`/student-course-grades/{id}/amendments`, `/grade-amendments/*`, `/me/transcript`, `/me/academic-progress`, `/gpa-policies*`, `/terms/{id}/academic-standing/calculate`)

### Task 04 — Course Materials & Secure Private File Downloads
- [ ] Create `course_materials` migration (`RESTRICT` FKs, no hard deletes)
- [ ] Implement `MaterialCategory`, `MaterialVisibility`, `MaterialStatus` enums & `CourseMaterial` model
- [ ] Implement `CourseMaterialService` + `FileStorageInterface` short-lived signed URLs + malware scan gate
- [ ] Wire 5 endpoints (`/course-offerings/{id}/materials`, `/materials/{id}*`)

### Task 05 — Assignments & Submissions
- [ ] Create `assignments`, `assignment_attachments`, `submissions`, `submission_attachments` migrations
- [ ] Implement `AssignmentService` & `SubmissionService` (`Idempotency-Key`, attempt counter under `lockForUpdate()`, server `is_late` check, MIME/size checks, grading)
- [ ] Wire 9 endpoints (`/course-offerings/{id}/assignments`, `/assignments/{id}*`, `/submissions/{id}*`)

### Task 06 — Class Session Attendance & Excuse Requests
- [ ] Create `attendance_records` and `attendance_excuse_requests` (`pending_lock_flag` unique constraint) migrations
- [ ] Implement `AttendanceService` (roster verification, duplicate rejection, lock-window override + mandatory reason, optional anti-replay QR check-in)
- [ ] Implement `AttendanceExcuseService` (atomic excuse approval updating `attendance_records.status = excused`)
- [ ] Wire 8 endpoints (`/class-sessions/{id}/attendance*`, `/attendance-records/*`, `/me/attendance*`, `/attendance-excuse-requests/*`)

### Phase 4 Verification Gate
- [ ] Unit tests for BCMath grading/GPA calculations & state transitions
- [ ] Concurrency tests (simultaneous gradebook draft saves, grade publication retries, duplicate submissions)
- [ ] Authorization tests (student blocked from unpublished grades & non-enrolled materials; unassigned instructor blocked; self-approval blocked)

---

## Notes & Decisions Log
- **Precision:** Zero `FLOAT`/`DOUBLE` columns; all calculations execute in PHP `bcmath` before applying `RoundingRule`.
- **Immutability:** `student_course_grades` once `published` can only be altered through approved `grade_amendments`.

## Blockers
_None._
