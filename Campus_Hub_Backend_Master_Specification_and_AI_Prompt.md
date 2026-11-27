# Campus Hub --- Backend Engineering Specification & AI Implementation Master Prompt

**Target stack:** Laravel REST API · MySQL · Modular Monolith · Android
Kotlin/Jetpack Compose client\
**Document purpose:** Product requirements, business rules, domain
model, database blueprint, API contract, workflows, edge cases,
security, scalability, and an implementation prompt for an AI coding
agent.

> **Implementation rule:** Treat this document as the product and
> backend baseline. Inspect the existing Android frontend before
> implementation. Reuse its actual screen names, navigation, DTO
> expectations, field names, validation rules, and user journeys where
> they exist. Do not invent incompatible API contracts. If the frontend
> differs from this specification, produce a discrepancy report and
> propose a backward-compatible resolution before changing either side.

------------------------------------------------------------------------

# PART I --- PRODUCT DEFINITION

## 1. Product vision

Campus Hub is a unified digital university ecosystem. It supports
students, instructors, teaching assistants, academic and administrative
staff, and platform administrators through one secure platform.

It is not merely a student information display application. It provides
academic operations, course delivery support, university communications,
student services, events, community features, and administrative
workflows.

The backend must be designed as a **production-minded modular monolith**
using Laravel and MySQL. It must be maintainable by a team, testable,
observable, secure, and capable of horizontal application scaling.

## 2. Product objectives

1.  Provide one trusted source of truth for university academic and
    operational data.
2.  Give each user a role- and scope-appropriate experience.
3.  Support complete workflows, not isolated CRUD screens.
4.  Preserve data integrity for enrollments, schedules, grades,
    requests, and payments.
5.  Expose a consistent, versioned REST API for the Android application
    and future clients.
6.  Support realtime communication and notifications without coupling
    core business logic to a particular transport.
7.  Support offline reading of explicitly cacheable mobile data while
    keeping authoritative mutations online.
8.  Enable later expansion to multiple campuses or institutions without
    prematurely implementing distributed microservices.

## 3. Scope and release strategy

### Release 1 --- Core University Platform

-   Authentication, account lifecycle, profile.
-   Roles, permissions, and organizational scope.
-   Faculties, departments, programs, academic years, semesters.
-   Courses, course offerings, sections, instructors, enrollments.
-   Student dashboard data.
-   Timetable and rooms.
-   Announcements and notification center.
-   Course materials and secure file access.
-   Grades and publication workflow.
-   Events and RSVP.
-   Administrative user and academic setup.
-   Audit logging, reporting foundations, API documentation.

### Release 2 --- University Operations

-   Student affairs service catalogue.
-   Administrative requests and approval workflows.
-   Complaints and suggestions.
-   Support tickets.
-   Assignments and submissions.
-   Attendance.
-   Exam scheduling.
-   Instructor workflows.
-   Internal one-to-one and group chat.

### Release 3 --- Campus Ecosystem

-   Social feed, comments, reactions, groups, clubs.
-   Digital library and borrowing workflows.
-   Financial account statements and payment-provider integration.
-   Campus map and facilities.
-   Internship and career services.

### Release 4 --- Advanced capabilities

-   Multi-campus / multi-institution configuration.
-   Advanced analytics.
-   AI assistant grounded in authorized university content.
-   Advanced integrations and automation.
-   More sophisticated capacity planning and service isolation.

**Important:** The backend architecture must allow all releases, but
implementation must be incremental. Do not build speculative
infrastructure or unused modules merely because they appear in future
scope.

## 4. Actors and roles

Use users with one or more role assignments, not a single hard-coded
`user_type` field.

Initial roles:

-   `student`
-   `instructor`
-   `teaching_assistant`
-   `university_admin`
-   `faculty_admin`
-   `department_head`
-   `student_affairs_officer`
-   `academic_affairs_officer`
-   `finance_officer`
-   `library_staff`
-   `event_coordinator`
-   `support_agent`
-   `super_admin`

Roles grant permissions. Role assignments also have an optional
organizational scope such as institution, campus, faculty, or
department. A department head must not automatically access another
department's records.

A user may hold multiple roles. Authorization must evaluate the active
role/context and the target resource's organizational scope. Never trust
a role, user ID, faculty ID, student ID, or permission sent by the
client without server-side verification.

## 5. Core domain modules

Each module owns its business rules and exposes services/events rather
than allowing arbitrary cross-module table manipulation.

1.  Identity & Access
2.  Organization & Academic Structure
3.  Academic Catalog & Course Delivery
4.  Enrollment
5.  Timetable, Rooms & Exams
6.  Learning Resources & Assignments
7.  Attendance
8.  Grades & Academic Progress
9.  Announcements & Notifications
10. Events & Activities
11. Student Affairs & Requests
12. Support
13. Messaging
14. Campus Community
15. Library
16. Finance (integration-ready; never store card data)
17. Files & Media
18. Reporting & Audit
19. Platform Configuration

------------------------------------------------------------------------

# PART II --- BUSINESS DECISIONS AND RULES

## 6. Foundational business decisions

Implement these defaults unless the university provides an approved
policy override.

### 6.1 Institution and campus model

-   The first deployment may serve one university.
-   Model `institutions` and `campuses` from the beginning to avoid
    hard-coded single-campus assumptions.
-   Every academic/administrative record must belong to an institution;
    campus is nullable only where the record is institution-wide.
-   Do not implement cross-institution data sharing by default.
-   Enforce tenant/institution scoping in query services and policies,
    not only in frontend filtering.
-   A user may be affiliated with more than one institution only if
    explicitly supported and authorized.

### 6.2 Academic calendar

-   Academic year contains terms/semesters.
-   Terms have start/end dates, registration windows, add/drop windows,
    and publication settings.
-   Store dates/times in UTC where appropriate and store
    institution/campus timezone (IANA timezone identifier). API
    date-time values must be ISO 8601 with timezone.
-   Academic labels such as "Fall 2026" are display labels, not primary
    keys.
-   Do not assume a fixed number of semesters or academic levels.

### 6.3 Course catalog versus course offering

Separate reusable catalog courses from term-specific offerings:

-   `courses`: stable course definition and code.
-   `course_offerings`: a course offered in a specific
    term/program/campus.
-   `course_sections`: scheduled groups/sections within an offering.
-   `course_instructors`: instructor assignments.
-   `enrollments`: a student's registration in an offering or section.

This avoids duplicating course definitions every semester.

### 6.4 Enrollment policy

-   Enrollment must be within the configured registration window unless
    an authorized override is recorded.
-   Validate active student status, program eligibility, prerequisites,
    capacity, duplicate enrollment, timetable conflicts, credit limits,
    and course restrictions.
-   Use a database transaction and row-level locking when reserving a
    seat.
-   Prevent over-enrollment under concurrent requests.
-   Enrollment states: `pending`, `enrolled`, `waitlisted`, `dropped`,
    `withdrawn`, `rejected`, `completed`.
-   Keep history; do not hard-delete a completed or dropped enrollment.
-   Waitlist promotion must be deterministic and auditable.
-   A manual override requires permission, reason, actor, timestamp, and
    audit event.

### 6.5 Grades policy

-   Grade components and weights are configured per course offering.
-   The total must follow the configured grading scheme; do not
    hard-code a universal grading scale.
-   Grade records have lifecycle: `draft` → `submitted` → `approved` (if
    approval is required) → `published`.
-   Students can view only published grades, except a separately
    authorized provisional feedback feature.
-   Published grades are immutable to ordinary users.
-   Corrections use a grade amendment workflow with reason, previous
    value, new value, requester, approver, and audit trail.
-   Enforce component maximums, valid ranges, weight totals, and
    rounding policy.
-   GPA calculation must be policy-configurable by institution/program
    and versioned. Never assume all universities use the same GPA scale.
-   Transcript is derived from authoritative published academic records,
    not manually editable.

### 6.6 Timetable policy

-   A scheduled session belongs to a course section and term.
-   Validate instructor, room, and section time conflicts.
-   Support recurring sessions or explicit dated sessions. Store
    recurrence rules carefully; expand into concrete sessions where
    operationally necessary.
-   Handle holidays, cancellations, replacements, room changes, and time
    changes as explicit records/events.
-   Use the institution timezone for timetable display.
-   A schedule change must notify affected users.

### 6.7 Attendance policy

-   Attendance is recorded against a concrete class session.
-   Allowed statuses: `present`, `late`, `absent`, `excused`.
-   Only assigned instructors or authorized staff can mark attendance.
-   Attendance edits after a configurable lock time require elevated
    permission and reason.
-   QR codes, if used, must be short-lived, signed, one-time or
    replay-protected, and must not be treated as proof of physical
    presence by themselves.
-   Excuse requests are separate workflow records; approval changes
    attendance through an auditable action.

### 6.8 Announcements

-   Announcements have an audience scope: institution, campus, faculty,
    department, program, course offering, or selected users.
-   Audience targeting must be resolved and authorized server-side.
-   Support draft, scheduled, published, archived, and cancelled states.
-   Only authorized publishers may publish to their scope.
-   Store read receipts only where needed; avoid forcing a large
    row-per-user fan-out for every announcement when a scalable read
    model is more suitable.
-   A published announcement's content changes should create a
    revision/audit record.
-   Urgent announcements may trigger high-priority notification
    delivery, subject to throttling.

### 6.9 Administrative requests

-   A service catalogue defines request type, required fields, required
    documents, eligibility, SLA target, fee (if any), and workflow.
-   A request has a stable reference number.
-   States: `draft`, `submitted`, `under_review`, `waiting_for_user`,
    `approved`, `rejected`, `completed`, `cancelled`.
-   Every transition is validated by a state machine and recorded in
    `request_status_history`.
-   Rejection requires a reason.
-   Requests waiting for student information may have a due date and
    reminder policy.
-   Approval authority is configurable by service type and
    organizational scope.
-   Do not allow a client to directly set request status.

### 6.10 Chat and social boundaries

-   Direct messages and group messages are private to conversation
    members.
-   A user can read a message only if they are a current or explicitly
    retained authorized participant.
-   Moderators can review reported content only through a
    permission-controlled moderation workflow.
-   Social posts are not official university announcements.
-   Reporting, blocking, moderation, retention, and deletion policies
    must be explicit.
-   Do not expose private student profile fields in public community
    endpoints.

### 6.11 Finance

-   Start with fee assessment, account statement, payment intents,
    transaction references, and receipts.
-   Integrate a PCI-compliant payment provider for card payments.
-   Never store raw card number, CVV, or payment credentials.
-   A payment callback must be signature-verified and idempotent.
-   A payment is not considered paid merely because the mobile client
    says so.
-   Reconciliation and refunds must be auditable.

------------------------------------------------------------------------

# PART III --- TECHNICAL ARCHITECTURE

## 7. Architecture decision

Use a **Modular Monolith**.

One Laravel deployable application, one primary MySQL database, clear
module boundaries, independent domain logic, and controlled
communication through application services and domain events.

Do not start with microservices. Extract a module only when measured
load, deployment independence, team ownership, or fault isolation
justifies the operational cost.

### 7.1 Architectural principles

-   Domain-oriented modules.
-   Thin controllers.
-   Form Request validation.
-   Policies and permission checks.
-   Application services / use cases.
-   Domain events for cross-module reactions.
-   Database transactions around multi-record business operations.
-   Repository abstractions only where they provide real value; do not
    create boilerplate repositories for every Eloquent model.
-   DTOs / API Resources for stable response contracts.
-   No business logic in models' controllers or frontend.
-   Avoid direct cross-module writes.
-   Use an outbox pattern for reliable event publication where an event
    must not be lost after a committed transaction.
-   Keep synchronous critical operations synchronous; move non-critical
    work to queues.

### 7.2 Suggested Laravel structure

``` text
app/
  Modules/
    Identity/
      Domain/
      Application/
      Infrastructure/
      Http/
        Controllers/
        Requests/
        Resources/
      Policies/
      routes.php
    Organization/
    Academic/
    Enrollment/
    Scheduling/
    Learning/
    Attendance/
    Grades/
    Announcements/
    Notifications/
    Events/
    StudentAffairs/
    Support/
    Messaging/
    Community/
    Library/
    Finance/
    Files/
    Reporting/
  Shared/
    Contracts/
    Exceptions/
    Support/
    Enums/
    ValueObjects/
  Providers/
  Http/
    Middleware/
    Kernel.php
routes/
  api.php
database/
  migrations/
  seeders/
tests/
  Unit/
  Feature/
  Architecture/
```

The exact folder conventions may be adapted to the installed Laravel
version, but module ownership must remain clear.

### 7.3 Runtime components

-   Laravel application instances: stateless and horizontally scalable.
-   MySQL: authoritative transactional database.
-   Redis: cache, rate-limit storage, queue broker, ephemeral presence,
    and locks where appropriate.
-   Queue workers: notifications, email, exports, media processing,
    scheduled jobs.
-   Object storage: S3-compatible storage or equivalent for documents
    and media.
-   Realtime transport: Laravel broadcasting with a supported WebSocket
    provider/server.
-   CDN: public/static assets only; private documents must use
    authorized temporary URLs.
-   Search: start with MySQL indexes and full-text search where
    adequate; introduce a dedicated search engine only when measured
    requirements justify it.

### 7.4 Scaling principles

-   Stateless API nodes behind a load balancer.
-   Centralized sessions only if session authentication is used; mobile
    API should use token auth.
-   Redis-backed shared cache and queues.
-   Database indexes based on query patterns.
-   Cursor pagination for high-volume timelines/messages where suitable.
-   Avoid unbounded eager loading and N+1 queries.
-   Read replicas only after measuring primary read pressure; define
    replication-lag behavior.
-   Partitioning or sharding only after real evidence and a migration
    plan.
-   Use object storage for files, not MySQL blobs.
-   Bulk notifications must be queued, chunked, throttled, and
    monitored.
-   Never promise unlimited scale; define and test target throughput,
    concurrency, latency, and recovery objectives.

------------------------------------------------------------------------

# PART IV --- DATABASE BLUEPRINT

## 8. Database standards

-   MySQL 8.x or the supported version selected for deployment.
-   InnoDB and `utf8mb4`.
-   Primary keys: `BIGINT UNSIGNED` or UUID/ULID consistently. Prefer
    ULID/UUID public identifiers if exposing opaque IDs; keep internal
    relational keys efficient.
-   Every table has appropriate timestamps.
-   Use `deleted_at` only when soft deletion is semantically correct. Do
    not soft-delete financial transactions, grade history, audit logs,
    or immutable academic records.
-   Use foreign keys and appropriate `ON DELETE` rules. Prefer
    `RESTRICT` for important historical data.
-   Use unique constraints for business identifiers and idempotency
    keys.
-   Use decimal types for money and precise grades; never floating point
    for financial values.
-   Store timestamps consistently; use UTC.
-   Add indexes for foreign keys, filtering columns, sorting columns,
    and common composite query patterns.
-   Use explicit status enums or lookup tables consistently. For
    evolving workflows, use validated string status fields backed by PHP
    enums and constraints where supported.
-   Store JSON only for genuinely flexible metadata, not as a
    replacement for relational columns.
-   Never store arrays of IDs as comma-separated strings.

## 9. Core schema catalogue

This is the logical schema baseline. The implementation agent must turn
it into complete Laravel migrations with data types, nullability,
constraints, indexes, FK behavior, and down migrations. Add supporting
tables where required by the frontend and workflows. Do not omit
join/history tables.

### 9.1 Identity & access

**`institutions`** - id, public_id, name, code, status, timezone,
default_locale, settings_json, timestamps.

**`campuses`** - id, institution_id FK, name, code, address fields,
timezone, status, timestamps. - Unique: institution_id + code.

**`users`** - id, public_id, institution_id FK (or institution
memberships if multi-institution users are enabled), name, email,
normalized_email, phone, password, email_verified_at, phone_verified_at,
avatar_media_id nullable, status, last_login_at, timestamps. - Unique
normalized email within institution according to policy. - Never return
password/hash/token fields in API resources.

**`user_profiles`** - user_id PK/FK, preferred_locale, timezone,
date_of_birth only if needed, gender only if legally and operationally
justified, address fields, bio, privacy settings, timestamps. - Minimize
sensitive data collection.

**`students`** - id, user_id unique FK, institution_id FK,
student_number, campus_id, faculty_id, department_id, program_id,
academic_cohort_id nullable, admission_date, current_level_id nullable,
status, timestamps. - Unique institution_id + student_number.

**`employees`** - id, user_id unique FK, institution_id FK,
employee_number, campus_id nullable, faculty_id nullable, department_id
nullable, employment_status, job_title, timestamps.

**`roles`**, **`permissions`**, **`role_permissions`**,
**`user_role_assignments`** - Role/permission code unique within
appropriate scope. - Assignment includes user_id, role_id, scope_type,
scope_id, starts_at, ends_at, assigned_by. - Enforce assignment validity
and avoid overlapping duplicate active assignments.

**`personal_access_tokens`** - Use Laravel Sanctum or an approved token
solution. Store hashed tokens according to framework behavior. Support
device name, last_used_at, expiry, and revocation.

**`user_devices`** - user_id, device_id, platform, push_token,
app_version, last_seen_at, enabled, timestamps. - Unique provider token
or device/user pair as appropriate.

**`login_audits`** - user_id nullable, event_type, IP, user_agent,
device_id nullable, occurred_at, metadata_json. - Do not log passwords
or bearer tokens.

### 9.2 Organization & academic structure

**`faculties`** - id, institution_id, campus_id nullable, code, name,
status.

**`departments`** - id, faculty_id, code, name, status. - Unique
faculty_id + code.

**`programs`** - id, department_id, code, name, award_type, duration,
status.

**`academic_levels`** - id, institution_id, code, name, sequence,
status.

**`academic_cohorts`** - id, program_id, admission_year, cohort_code,
status.

**`academic_years`** - id, institution_id, name, starts_on, ends_on,
status.

**`terms`** - id, academic_year_id, name, code, starts_on, ends_on,
registration_starts_at, registration_ends_at, add_drop_starts_at,
add_drop_ends_at, status.

**`rooms`** - id, campus_id, building, room_code, capacity, room_type,
facilities_json, status. - Unique campus_id + building + room_code.

### 9.3 Courses and delivery

**`courses`** - id, institution_id, department_id, code, title,
description, credit_hours, course_type, status. - Unique
institution_id + code.

**`course_prerequisites`** - course_id, prerequisite_course_id,
minimum_grade nullable, prerequisite_type. - Prevent self-reference and
duplicate pairs.

**`program_curriculum_courses`** - program_id, course_id,
academic_level_id, recommended_term nullable, required_flag,
elective_group nullable.

**`course_offerings`** - id, course_id, term_id, campus_id nullable,
program_id nullable, capacity, enrollment_open_at, enrollment_close_at,
status, grading_scheme_id nullable. - Unique course_id + term_id +
campus/program scope as policy requires.

**`course_sections`** - id, course_offering_id, section_code, capacity,
delivery_mode, status. - Unique course_offering_id + section_code.

**`course_instructors`** - id, course_section_id, employee_id,
assignment_role, assigned_at. - Unique section + employee + role as
appropriate.

**`enrollments`** - id, public_id, student_id, course_offering_id,
course_section_id nullable, status, enrolled_at, dropped_at nullable,
source, approved_by nullable, override_reason nullable, created_at,
updated_at. - Unique active enrollment per student/offering (implement
safely; a generated active key or transactional service may be
needed). - Index student + term/status and offering + status.

**`enrollment_status_history`** - enrollment_id, from_status, to_status,
actor_id, reason, created_at.

### 9.4 Scheduling, exams, attendance

**`class_sessions`** - id, course_section_id, room_id nullable,
instructor_employee_id nullable, starts_at, ends_at, session_type,
status, cancellation_reason nullable, created_by. - Index section +
starts_at, room + starts_at, instructor + starts_at.

**`schedule_change_history`** - class_session_id, old_values_json,
new_values_json, reason, changed_by, created_at.

**`exam_sessions`** - id, course_offering_id, exam_type, room_id,
starts_at, ends_at, capacity, status, instructions.

**`exam_student_assignments`** - exam_session_id, student_id,
seat_number nullable, attendance_status nullable. - Unique
exam_session + student and seat number within session if assigned.

**`attendance_records`** - id, class_session_id, student_id, status,
marked_by, marked_at, note nullable, source. - Unique class_session_id +
student_id.

**`attendance_excuse_requests`** - id, attendance_record_id, student_id,
reason, attachment_media_id nullable, status, reviewed_by nullable,
reviewed_at nullable, decision_note nullable.

### 9.5 Learning resources and assignments

**`course_materials`** - id, course_offering_id, title, description,
media_id, category, visibility, published_at, uploaded_by, version,
status.

**`assignments`** - id, course_offering_id, title, description,
instructions, opens_at, due_at, max_score, late_submission_policy,
allowed_file_types_json, max_file_size, status, created_by.

**`assignment_attachments`** - assignment_id, media_id, sort_order.

**`assignment_submissions`** - id, assignment_id, student_id,
submitted_at, status, text_response nullable, attempt_number, is_late,
grade nullable, feedback nullable, graded_by nullable, graded_at
nullable. - Unique assignment + student + attempt_number.

**`submission_attachments`** - submission_id, media_id.

### 9.6 Grades and academic progress

**`grading_schemes`** - id, institution_id, name, version, status,
rounding_rule, pass_threshold nullable.

**`grading_components`** - id, grading_scheme_id, name, weight,
max_score, sequence.

**`student_course_grades`** - id, enrollment_id unique,
grading_scheme_id, total_score nullable, letter_grade nullable,
grade_points nullable, status, submitted_by nullable, submitted_at
nullable, approved_by nullable, approved_at nullable, published_at
nullable, calculation_version.

**`student_component_grades`** - id, student_course_grade_id,
grading_component_id, score, feedback nullable, entered_by, updated_by
nullable. - Unique student_course_grade + component.

**`grade_amendment_requests`** - id, student_course_grade_id,
requested_by, old_values_json, proposed_values_json, reason, status,
reviewed_by nullable, reviewed_at nullable, decision_note nullable.

**`gpa_policy_versions`** - id, institution_id, program_id nullable,
version, effective_from, effective_to nullable, calculation_method,
scale_json, status.

**`academic_standing_records`** - id, student_id, term_id, GPA,
cumulative_GPA, earned_credits, attempted_credits, standing,
calculated_at, policy_version_id.

### 9.7 Announcements and notifications

**`announcements`** - id, public_id, institution_id, author_id, title,
body, priority, status, publish_at, expires_at nullable, published_at
nullable, created_at, updated_at.

**`announcement_audiences`** - id, announcement_id, audience_type,
audience_id nullable. - Audience type must be validated; audience_id
references the corresponding domain record through application-level
validation or normalized audience join tables.

**`announcement_attachments`** - announcement_id, media_id.

**`announcement_revisions`** - announcement_id, revision_number, title,
body, changed_by, created_at.

**`announcement_reads`** - announcement_id, user_id, read_at. - Unique
announcement + user. For very large audiences, evaluate scalable read
tracking and do not eagerly create millions of rows at publish time.

**`notifications`** - id, user_id, type, title, body, data_json, read_at
nullable, delivered_at nullable, created_at. - Index user + read_at +
created_at.

**`notification_preferences`** - user_id, category, channel, enabled,
quiet_hours_json nullable. - Unique user + category + channel.

**`notification_deliveries`** - id, notification_id, channel, provider,
status, attempts, provider_message_id nullable, last_error nullable,
sent_at nullable.

### 9.8 Events

**`events`** - id, institution_id, campus_id nullable, organizer_id,
title, description, starts_at, ends_at, location, capacity nullable,
registration_opens_at nullable, registration_closes_at nullable, status,
visibility.

**`event_registrations`** - id, event_id, user_id, status,
registered_at, checked_in_at nullable, checkin_code_hash nullable. -
Unique event + user. - Capacity must be enforced transactionally.

**`event_waitlist`** - event_id, user_id, position, created_at. - Unique
event + user and event + position.

### 9.9 Student affairs and support

**`service_catalogue_items`** - id, institution_id, code, title,
description, category, eligibility_rules_json, required_fields_json,
required_documents_json, fee_amount nullable, currency nullable,
sla_hours nullable, status.

**`service_workflows`** - id, service_catalogue_item_id, version,
definition_json, active_from, status. - Version workflow definitions;
validate transitions server-side.

**`service_requests`** - id, public_id, reference_number,
service_catalogue_item_id, requester_id, institution_id, assigned_to
nullable, status, submitted_at nullable, completed_at nullable,
priority, form_data_json, fee_status nullable.

**`service_request_documents`** - service_request_id, media_id,
document_type, uploaded_by.

**`request_status_history`** - service_request_id, from_status nullable,
to_status, actor_id, note, created_at.

**`request_comments`** - service_request_id, author_id, body,
visibility, created_at.

**`complaints`** - id, public_id, requester_id, category, subject,
description, anonymity_mode, status, assigned_to nullable, created_at.

**`support_tickets`** - id, public_id, requester_id, assigned_agent_id
nullable, subject, category, priority, status, created_at, resolved_at
nullable.

**`support_ticket_messages`** - id, support_ticket_id, sender_id, body,
created_at.

### 9.10 Messaging and community

**`conversations`** - id, public_id, type (`direct`, `group`,
`department_support`), title nullable, created_by, created_at,
last_message_at nullable.

**`conversation_members`** - conversation_id, user_id, role, joined_at,
left_at nullable, last_read_message_id nullable, muted_until nullable. -
Unique active membership policy.

**`messages`** - id, public_id, conversation_id, sender_id,
message_type, body nullable, reply_to_message_id nullable, created_at,
edited_at nullable, deleted_at nullable. - Index conversation + id. -
Use cursor pagination.

**`message_attachments`** - message_id, media_id.

**`message_receipts`** - message_id, user_id, delivered_at nullable,
read_at nullable. - Consider aggregation/last-read pointers rather than
receipt fan-out for very large groups.

**`message_reactions`** - message_id, user_id, reaction_code,
created_at. - Unique message + user + reaction.

**`social_posts`** - id, public_id, author_id, scope_type, scope_id
nullable, body, status, created_at, updated_at.

**`social_post_media`** - social_post_id, media_id, sort_order.

**`social_comments`** - id, social_post_id, author_id, parent_comment_id
nullable, body, status, created_at.

**`social_reactions`** - social_post_id, user_id, reaction_type,
created_at. - Unique post + user + reaction type.

**`social_groups`**, **`social_group_members`** - Group
owner/moderators, privacy, membership status, joined_at.

**`content_reports`** - reporter_id, target_type, target_id, reason,
details, status, reviewed_by nullable, reviewed_at nullable.

**`user_blocks`** - blocker_id, blocked_id, created_at. - Unique pair;
disallow self-block.

### 9.11 Library

**`library_books`** - id, institution_id, isbn nullable, title,
description, publisher, publication_year, language, status.

**`library_authors`**, **`library_book_authors`** - Normalized authors
and many-to-many relationship.

**`library_copies`** - id, book_id, campus_id, barcode, location,
status. - Unique barcode.

**`library_loans`** - id, copy_id, borrower_id, borrowed_at, due_at,
returned_at nullable, status, issued_by, received_by nullable.

**`library_reservations`** - id, book_id, user_id, status, requested_at,
expires_at nullable.

### 9.12 Finance (if enabled)

**`fee_types`**, **`student_fee_assessments`**, **`payment_intents`**,
**`payment_transactions`**, **`payment_webhook_events`**, **`refunds`**.

-   Amounts use DECIMAL and ISO currency codes.
-   Unique provider transaction/event IDs.
-   Store provider references and minimal metadata only.
-   Verify webhook signatures and deduplicate events.
-   Do not store cardholder data.

### 9.13 Files, audit, configuration

**`media_files`** - id, public_id, owner_id, disk, object_key,
original_name, mime_type, size_bytes, checksum, visibility, scan_status,
created_at. - Do not expose raw object keys for private files.

**`audit_logs`** - id, actor_id nullable, institution_id, action,
subject_type, subject_id, before_json nullable, after_json nullable,
reason nullable, request_id, IP, user_agent, created_at. - Append-only;
restrict access and retention. - Redact secrets and unnecessary personal
data.

**`outbox_events`** - id, event_id unique, event_type, aggregate_type,
aggregate_id, payload_json, occurred_at, published_at nullable,
attempts, last_error nullable.

**`idempotency_keys`** - id, user_id nullable, key, request_fingerprint,
response_status nullable, response_body_json nullable, expires_at,
created_at. - Unique user + key.

**`platform_settings`** - institution_id, setting_key,
setting_value_json, updated_by, updated_at. - Validate allowed setting
keys and values.

## 10. Relationship summary

-   Institution 1---N Campuses, Users (or memberships), Faculties,
    Academic Years, Courses, Announcements, Events.
-   Faculty 1---N Departments.
-   Department 1---N Programs and Courses.
-   Program N---N Courses through curriculum mapping.
-   Academic Year 1---N Terms.
-   Course 1---N Course Offerings.
-   Course Offering 1---N Sections.
-   Section N---N Instructors through course_instructors.
-   Student N---N Course Offerings through Enrollments.
-   Section 1---N Class Sessions.
-   Class Session N---N Students through Attendance Records.
-   Enrollment 1---1 Student Course Grade; grade 1---N Component Grades.
-   User 1---N Role Assignments; Role N---N Permissions.
-   User N---N Conversations through Conversation Members.
-   Conversation 1---N Messages.
-   Event N---N Users through Event Registrations.
-   Service Request 1---N Status History, Documents, and Comments.
-   Book 1---N Copies; Copy 1---N Loans over time.
-   User 1---N Notifications and Audit-relevant actions.

The implementation agent must produce an ERD (Mermaid ER diagram or
equivalent) and a schema dictionary before coding migrations. Resolve
any polymorphic FK integrity limitations explicitly; prefer normalized
tables when strict database referential integrity is important.

------------------------------------------------------------------------

# PART V --- REST API CONTRACT

## 11. API standards

Base path: `/api/v1`

-   JSON request/response.
-   HTTPS only outside local development.
-   Use plural resource names and consistent nouns.
-   Use HTTP methods correctly.
-   Use ISO 8601 timestamps.
-   Use stable public IDs in URLs.
-   Never expose internal secrets or raw storage paths.
-   Use explicit API Resources; never return raw Eloquent models.
-   Use Form Requests for validation.
-   Use policies for authorization.
-   Use pagination for every potentially large collection.
-   Use filtering/sorting only from allowlists.
-   Include request/correlation ID in responses and logs.
-   Use consistent error envelope.
-   Version breaking changes; do not silently change DTO shape.

### 11.1 Standard success envelope

``` json
{
  "data": {},
  "meta": {
    "request_id": "01J...",
    "timestamp": "2026-01-01T10:00:00Z"
  }
}
```

For paginated responses:

``` json
{
  "data": [],
  "meta": {
    "current_page": 1,
    "per_page": 20,
    "total": 125,
    "last_page": 7,
    "request_id": "01J..."
  },
  "links": {
    "first": "...",
    "last": "...",
    "prev": null,
    "next": "..."
  }
}
```

For cursor pagination, return `next_cursor` and `has_more` rather than
calculating expensive totals.

### 11.2 Standard error envelope

``` json
{
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "The submitted data is invalid.",
    "details": {
      "email": ["The email field is required."]
    },
    "request_id": "01J..."
  }
}
```

Use correct HTTP status codes: - 200 successful read/update. - 201
created. - 202 accepted for asynchronous processing. - 204 successful
deletion where no body is needed. - 400 malformed request. - 401
unauthenticated. - 403 authenticated but forbidden. - 404 missing or
intentionally concealed resource. - 409 state conflict / duplicate /
concurrency conflict. - 422 validation or business-rule failure. - 429
rate limit. - 500 unexpected server error. - 503 temporary
dependency/service unavailability.

Do not return stack traces or SQL errors in production.

### 11.3 Authentication and account endpoints

-   `POST /auth/register` (only if self-registration is enabled)
-   `POST /auth/login`
-   `POST /auth/logout`
-   `POST /auth/logout-all`
-   `POST /auth/refresh` only if using a refresh-token design; otherwise
    use Sanctum token rotation/revocation policy.
-   `POST /auth/forgot-password`
-   `POST /auth/reset-password`
-   `POST /auth/email/verification-notification`
-   `GET /auth/me`
-   `GET /auth/sessions`
-   `DELETE /auth/sessions/{sessionId}`
-   `PATCH /me/profile`
-   `POST /me/avatar`
-   `PATCH /me/preferences`
-   `PATCH /me/password`
-   `GET /me/devices`
-   `POST /me/devices`
-   `DELETE /me/devices/{deviceId}`

Choose one mobile authentication approach and document it. Recommended
default: Laravel Sanctum personal access tokens for a first-party
Android API, with secure device token storage and server-side
revocation. Do not invent JWT refresh semantics on top of Sanctum. If
JWT is an explicit requirement, use a maintained library and define
access/refresh rotation, reuse detection, revocation, and key rotation
precisely.

### 11.4 Identity and administration endpoints

-   `GET /users`
-   `POST /users`
-   `GET /users/{userId}`
-   `PATCH /users/{userId}`
-   `PATCH /users/{userId}/status`
-   `POST /users/imports`
-   `GET /users/imports/{importId}`
-   `GET /roles`
-   `POST /roles`
-   `PATCH /roles/{roleId}`
-   `GET /permissions`
-   `PUT /roles/{roleId}/permissions`
-   `POST /users/{userId}/role-assignments`
-   `DELETE /users/{userId}/role-assignments/{assignmentId}`
-   `GET /audit-logs`

Bulk imports must be asynchronous, validated row-by-row, downloadable as
an error report, and idempotent where possible.

### 11.5 Organization and academic structure endpoints

-   `GET/POST /faculties`
-   `GET/PATCH/DELETE /faculties/{facultyId}`
-   `GET/POST /departments`
-   `GET/PATCH/DELETE /departments/{departmentId}`
-   `GET/POST /programs`
-   `GET/PATCH /programs/{programId}`
-   `GET/POST /academic-years`
-   `GET/PATCH /academic-years/{academicYearId}`
-   `GET/POST /terms`
-   `GET/PATCH /terms/{termId}`
-   `GET/POST /academic-levels`
-   `GET/POST /campuses`
-   `GET/POST /rooms`

All list endpoints support allowlisted filters, search, sort, and
pagination.

### 11.6 Course catalog, offering, and enrollment endpoints

-   `GET /courses`
-   `POST /courses`
-   `GET /courses/{courseId}`
-   `PATCH /courses/{courseId}`
-   `GET /courses/{courseId}/prerequisites`
-   `PUT /courses/{courseId}/prerequisites`
-   `GET /course-offerings`
-   `POST /course-offerings`
-   `GET /course-offerings/{offeringId}`
-   `PATCH /course-offerings/{offeringId}`
-   `GET /course-offerings/{offeringId}/sections`
-   `POST /course-offerings/{offeringId}/sections`
-   `POST /sections/{sectionId}/instructors`
-   `DELETE /sections/{sectionId}/instructors/{assignmentId}`
-   `GET /me/courses`
-   `GET /me/enrollments`
-   `POST /course-offerings/{offeringId}/enrollments`
-   `DELETE /enrollments/{enrollmentId}` for policy-compliant drop
-   `GET /enrollments/{enrollmentId}`
-   `POST /enrollments/{enrollmentId}/approve`
-   `POST /enrollments/{enrollmentId}/override`
-   `GET /course-offerings/{offeringId}/roster`

Enrollment endpoints must support `Idempotency-Key` for retryable
operations and return clear business error codes such as
`REGISTRATION_CLOSED`, `PREREQUISITE_NOT_MET`, `CAPACITY_REACHED`,
`SCHEDULE_CONFLICT`, `ALREADY_ENROLLED`, and `CREDIT_LIMIT_EXCEEDED`.

### 11.7 Timetable and exams endpoints

-   `GET /me/timetable?from=...&to=...`
-   `GET /sections/{sectionId}/sessions`
-   `POST /sections/{sectionId}/sessions`
-   `PATCH /class-sessions/{sessionId}`
-   `POST /class-sessions/{sessionId}/cancel`
-   `POST /class-sessions/{sessionId}/reschedule`
-   `GET /me/exams`
-   `GET /exam-sessions/{examSessionId}`
-   `POST /exam-sessions`
-   `PATCH /exam-sessions/{examSessionId}`
-   `POST /exam-sessions/{examSessionId}/assign-students`

Conflict detection must validate room, instructor, section, student, and
relevant campus constraints inside a transaction.

### 11.8 Attendance endpoints

-   `GET /class-sessions/{sessionId}/attendance`
-   `POST /class-sessions/{sessionId}/attendance/bulk`
-   `PATCH /attendance-records/{recordId}`
-   `GET /me/attendance`
-   `POST /attendance-records/{recordId}/excuse-requests`
-   `GET /me/attendance-excuse-requests`
-   `POST /attendance-excuse-requests/{requestId}/approve`
-   `POST /attendance-excuse-requests/{requestId}/reject`

Bulk attendance must validate that the actor is assigned/authorized for
the session, every student belongs to the roster, and no duplicate
student entries are accepted.

### 11.9 Course materials, assignments endpoints

-   `GET /course-offerings/{offeringId}/materials`
-   `POST /course-offerings/{offeringId}/materials`
-   `GET /materials/{materialId}`
-   `DELETE /materials/{materialId}` (soft/retire according to retention
    policy)
-   `GET /course-offerings/{offeringId}/assignments`
-   `POST /course-offerings/{offeringId}/assignments`
-   `GET /assignments/{assignmentId}`
-   `PATCH /assignments/{assignmentId}`
-   `POST /assignments/{assignmentId}/submissions`
-   `GET /assignments/{assignmentId}/submissions`
-   `GET /submissions/{submissionId}`
-   `POST /submissions/{submissionId}/grade`
-   `POST /submissions/{submissionId}/attachments`

Enforce file limits, deadlines, allowed types, attempt limits, and
ownership.

### 11.10 Grades endpoints

-   `GET /me/grades`
-   `GET /me/transcript`
-   `GET /me/academic-progress`
-   `GET /course-offerings/{offeringId}/gradebook`
-   `PUT /course-offerings/{offeringId}/gradebook/drafts`
-   `POST /course-offerings/{offeringId}/gradebook/submit`
-   `POST /course-offerings/{offeringId}/gradebook/approve`
-   `POST /course-offerings/{offeringId}/gradebook/publish`
-   `POST /student-course-grades/{gradeId}/amendments`
-   `GET /student-course-grades/{gradeId}/amendments`

Never expose unpublished grades through general course or student
endpoints. Grade publication should trigger notifications asynchronously
after the transaction commits.

### 11.11 Announcements and notifications endpoints

-   `GET /announcements`
-   `POST /announcements`
-   `GET /announcements/{announcementId}`
-   `PATCH /announcements/{announcementId}`
-   `POST /announcements/{announcementId}/publish`
-   `POST /announcements/{announcementId}/schedule`
-   `POST /announcements/{announcementId}/archive`
-   `POST /announcements/{announcementId}/read`
-   `GET /me/notifications`
-   `GET /me/notifications/unread-count`
-   `POST /me/notifications/{notificationId}/read`
-   `POST /me/notifications/read-all`
-   `GET /me/notification-preferences`
-   `PUT /me/notification-preferences`

Audience resolution must be permission checked and must not allow
arbitrary user targeting by an unprivileged author.

### 11.12 Events endpoints

-   `GET /events`
-   `POST /events`
-   `GET /events/{eventId}`
-   `PATCH /events/{eventId}`
-   `POST /events/{eventId}/publish`
-   `POST /events/{eventId}/register`
-   `DELETE /events/{eventId}/registration`
-   `GET /me/events`
-   `POST /events/{eventId}/check-in`
-   `GET /events/{eventId}/registrations` (authorized staff only)

Enforce capacity and waitlist promotion transactionally.

### 11.13 Student affairs endpoints

-   `GET /service-catalogue`
-   `GET /service-catalogue/{serviceId}`
-   `POST /service-requests`
-   `GET /me/service-requests`
-   `GET /service-requests/{requestId}`
-   `POST /service-requests/{requestId}/documents`
-   `POST /service-requests/{requestId}/comments`
-   `POST /service-requests/{requestId}/submit`
-   `POST /service-requests/{requestId}/assign`
-   `POST /service-requests/{requestId}/request-information`
-   `POST /service-requests/{requestId}/approve`
-   `POST /service-requests/{requestId}/reject`
-   `POST /service-requests/{requestId}/complete`
-   `POST /service-requests/{requestId}/cancel`

Use a single transition service to validate all state changes. Do not
expose generic `PATCH status`.

### 11.14 Support endpoints

-   `POST /support/tickets`
-   `GET /me/support/tickets`
-   `GET /support/tickets/{ticketId}`
-   `POST /support/tickets/{ticketId}/messages`
-   `POST /support/tickets/{ticketId}/assign`
-   `POST /support/tickets/{ticketId}/resolve`
-   `POST /support/tickets/{ticketId}/reopen`
-   `POST /support/tickets/{ticketId}/rating`

### 11.15 Chat endpoints

-   `GET /conversations`
-   `POST /conversations`
-   `GET /conversations/{conversationId}`
-   `GET /conversations/{conversationId}/messages?cursor=...`
-   `POST /conversations/{conversationId}/messages`
-   `PATCH /messages/{messageId}`
-   `DELETE /messages/{messageId}`
-   `POST /messages/{messageId}/reactions`
-   `DELETE /messages/{messageId}/reactions/{reactionCode}`
-   `POST /conversations/{conversationId}/read`
-   `POST /conversations/{conversationId}/members`
-   `DELETE /conversations/{conversationId}/members/{userId}`
-   `POST /users/{userId}/block`
-   `DELETE /users/{userId}/block`
-   `POST /content-reports`

Every endpoint must check conversation membership and membership state.
Message history must use cursor pagination. Broadcast events only to
authorized private channels.

### 11.16 Social community endpoints

-   `GET /community/feed`
-   `POST /community/posts`
-   `GET /community/posts/{postId}`
-   `PATCH /community/posts/{postId}`
-   `DELETE /community/posts/{postId}`
-   `GET /community/posts/{postId}/comments`
-   `POST /community/posts/{postId}/comments`
-   `POST /community/posts/{postId}/reactions`
-   `DELETE /community/posts/{postId}/reactions`
-   `GET /community/groups`
-   `POST /community/groups`
-   `GET /community/groups/{groupId}`
-   `POST /community/groups/{groupId}/join`
-   `POST /community/groups/{groupId}/leave`
-   `GET /community/groups/{groupId}/feed`
-   `POST /community/groups/{groupId}/moderators`

### 11.17 Library endpoints

-   `GET /library/books`
-   `GET /library/books/{bookId}`
-   `GET /library/books/{bookId}/availability`
-   `POST /library/books/{bookId}/reservations`
-   `GET /me/library/loans`
-   `GET /me/library/reservations`
-   `POST /library/loans/{loanId}/renew` subject to policy
-   Staff: issue, receive, and manage copies through authorized
    endpoints.

### 11.18 File endpoints

-   `POST /media`
-   `GET /media/{mediaId}`
-   `DELETE /media/{mediaId}` where permitted
-   `POST /media/{mediaId}/download-url`

Use private storage by default. Verify file ownership/authorization on
every download. Scan uploads for malware where infrastructure supports
it. Validate actual MIME/type and size; do not trust filename or client
MIME header.

### 11.19 Dashboard and search endpoints

-   `GET /me/dashboard`
-   `GET /instructor/dashboard`
-   `GET /staff/dashboard`
-   `GET /admin/dashboard`
-   `GET /search?q=...&types=...`

Dashboard responses should be purpose-built aggregates, not a cascade of
dozens of mobile requests. Respect authorization and cache only safe,
appropriately scoped data.

------------------------------------------------------------------------

# PART VI --- COMPLETE WORKFLOWS

## 12. Authentication workflow

1.  Client submits credentials over HTTPS.
2.  Validate format and rate limit by IP/account/device signals.
3.  Verify password using framework hashing.
4.  Check account status and verification policy.
5.  Issue a scoped/revocable token.
6.  Record login audit metadata without secrets.
7.  Return user summary, permissions/context needed by client, and token
    metadata.
8.  Client stores token in Android secure storage.
9.  Every protected request authenticates token and evaluates policies.
10. Logout revokes the current token; logout-all revokes all user
    tokens.

Edge cases: - Invalid credentials: generic response to avoid account
enumeration. - Disabled/suspended account: controlled response and
audit. - Expired/revoked token: 401. - Excessive attempts: throttled
response. - Lost device: revoke device token/session. - Password reset:
invalidate existing tokens according to security policy.

## 13. Enrollment workflow

1.  Student opens eligible course offerings.
2.  API filters offerings by institution, program, term, status, and
    visibility.
3.  Student requests enrollment with idempotency key.
4.  Validate identity, status, term window, prerequisites, restrictions,
    credit limits, duplicate enrollment, and timetable conflicts.
5.  Begin transaction.
6.  Lock offering/section capacity row.
7.  Recheck capacity and active enrollment.
8.  Create enrollment or waitlist entry.
9.  Write status history and outbox event.
10. Commit.
11. Queue confirmation notification.
12. Return authoritative enrollment status and refreshed capacity
    metadata.

Edge cases: - Two students claim final seat concurrently. - Client
retries after network timeout. - Registration closes during request. -
Prerequisite grade is unpublished. - Student drops and re-enrolls. -
Course section changes. - Manual override. - Waitlist promotion race. -
Schedule conflict introduced after enrollment.

## 14. Grade publication workflow

1.  Instructor opens authorized gradebook.
2.  API returns only assigned offering roster and editable grade
    components.
3.  Instructor saves draft grades.
4.  Validate each student belongs to offering; validate score bounds and
    grading scheme.
5.  Submit gradebook.
6.  Optional approval workflow reviews submission.
7.  Authorized approver approves or returns it with reason.
8.  Publish operation freezes the published version.
9.  Write audit/history and outbox event in transaction.
10. Queue notifications.
11. Student can now retrieve published grades and transcript.
12. Corrections use amendment request, not direct overwrite.

Edge cases: - Duplicate submissions. - Concurrent grade edits. - Course
instructor loses assignment. - Missing component grades. - Component
weights do not total required weight. - Student has withdrawn status. -
Grade publication is retried. - Correction after transcript issuance. -
GPA policy changes after a historical term.

## 15. Announcement workflow

1.  Authorized author creates draft.
2.  Server validates author scope and audience.
3.  Author adds attachments.
4.  Draft may be scheduled.
5.  Scheduler publishes at publish time.
6.  Publication records revision and outbox event.
7.  Notification fan-out runs in batches.
8.  Users fetch announcements based on their actual audience membership.
9.  Read receipts are recorded when client opens/marks read.
10. Expired announcements are archived/hidden according to policy.

Edge cases: - Author loses permission before scheduled publication. -
Audience is empty. - Very large audience. - Duplicate scheduler
execution. - Attachment becomes unavailable. - Announcement edited after
publication. - User belongs to multiple targeted scopes; avoid duplicate
display/notifications.

## 16. Administrative request workflow

1.  Student views eligible service catalogue.
2.  Client fetches dynamic form schema and requirements.
3.  Student saves draft or submits.
4.  Server validates eligibility, required fields, documents, and fee
    rules.
5.  Generate unique reference number.
6.  Create request and initial history in transaction.
7.  Assign queue/team based on service workflow.
8.  Staff reviews request.
9.  Staff may request missing information, approve, or reject with
    reason.
10. Student receives status notification.
11. Approved request moves to fulfillment.
12. Staff completes and attaches result/document if applicable.
13. Request becomes read-only except authorized correction/reopen
    workflow.

Edge cases: - Duplicate submission due to retry. - Document upload
fails. - Student no longer eligible. - Staff conflict of interest. - SLA
overdue. - Request cancelled after approval. - Reassignment. - Rejection
appeal. - Workflow version changes while request is in progress.

## 17. Messaging workflow

1.  Authenticated user requests or creates conversation.
2.  Server verifies recipient eligibility and messaging policy.
3.  Membership rows are created transactionally.
4.  Sender submits message with client-generated idempotency/message ID.
5.  Validate membership, content, rate limits, attachment permissions.
6.  Persist message and outbox event.
7.  Commit.
8.  Broadcast to private authorized channel.
9.  Queue push notification for offline recipients.
10. Recipients fetch messages with cursor pagination.
11. Read state updates using last-read message pointer or receipts.
12. Edits/deletes follow retention and moderation policy.

Edge cases: - Sender removed from conversation. - Duplicate send after
timeout. - Recipient blocks sender. - Group membership changes. - Large
attachment. - Offline recipient. - Reordered or delayed websocket
events. - Message is reported. - User attempts to access another
conversation ID.

## 18. Event registration workflow

-   Validate event visibility and registration window.
-   Lock event capacity row during registration.
-   Prevent duplicate registration.
-   Register or enqueue waitlist.
-   Promote next eligible waitlisted user when a seat opens.
-   Use signed, short-lived check-in credentials and verify server-side.
-   Prevent replay and duplicate check-in.

## 19. File upload workflow

-   Authenticate and authorize intended use.
-   Validate size, extension allowlist, MIME sniffing, and upload quota.
-   Store in private object storage under generated key.
-   Compute checksum and record metadata.
-   Scan file if available.
-   Associate media with domain record only after successful validation.
-   Generate short-lived signed download URL after authorization.
-   Do not rely on a permanent public URL for private student documents.

------------------------------------------------------------------------

# PART VII --- NON-FUNCTIONAL REQUIREMENTS

## 20. Performance and scale

Define measurable SLOs after obtaining expected user counts and usage
patterns. Initial engineering targets for a controlled production-like
environment:

-   Read API p95: target under 300 ms for ordinary indexed reads.
-   Write API p95: target under 500 ms for ordinary transactional
    writes.
-   99.9% monthly availability as a future production objective, not a
    claim.
-   No lost committed enrollment, grade, payment, or request
    transitions.
-   Queue lag and notification delivery latency monitored.
-   Mobile dashboard served through a small number of aggregated
    endpoints.
-   Pagination mandatory for high-volume data.
-   No unbounded collection endpoints.
-   Load test normal, peak, burst, and failure scenarios.

The AI agent must not claim a throughput figure without benchmark
evidence. Produce a load-test plan with concurrency, request mix, test
data size, p50/p95/p99, error rate, DB saturation, queue lag, and
resource consumption.

## 21. Security

-   Follow OWASP API Security Top 10.
-   HTTPS everywhere.
-   Strong password hashing using Laravel Hash (Argon2id or bcrypt
    according to deployment policy).
-   Token revocation and secure storage.
-   RBAC plus resource-level policies and organizational scope.
-   Rate limiting for login, password reset, search, message creation,
    and sensitive operations.
-   Validate all inputs server-side.
-   Prevent mass assignment.
-   Protect against SQL injection using parameterized ORM/query builder
    usage.
-   Escape user-generated content at rendering boundaries.
-   CORS allowlist for web clients; mobile API does not require
    permissive wildcard CORS.
-   CSRF protections for cookie-based browser flows.
-   Secure private file access.
-   Encrypt sensitive fields at rest when justified; manage keys outside
    source control.
-   Redact PII/secrets from logs.
-   Audit sensitive actions.
-   Define data retention, deletion, and export policies.
-   Protect webhook endpoints with signature validation and idempotency.
-   Use least-privilege DB and infrastructure credentials.
-   Keep dependencies patched and run security scanning.

## 22. Reliability and recovery

-   Health/readiness endpoints.
-   Database backup and restore drills.
-   Point-in-time recovery where available.
-   Queue retry with bounded attempts and dead-letter/failure
    monitoring.
-   Idempotent background jobs.
-   Transactional outbox for critical events.
-   Graceful degradation if push provider or realtime service is
    unavailable.
-   No dependency failure should silently corrupt core academic records.
-   Define RPO/RTO with university stakeholders.
-   Incident response and rollback procedures.

## 23. Observability

Implement: - Structured JSON logs. - Request/correlation IDs. -
Exception tracking. - API latency metrics. - DB query metrics. - Queue
depth/lag/failure metrics. - Cache hit ratio. - Websocket
connection/error metrics. - Notification delivery metrics. - Audit
trail. - Health checks for MySQL, Redis, object storage, and realtime
transport.

Never log bearer tokens, passwords, full payment data, or sensitive
document contents.

## 24. Offline mobile contract

The backend must support safe mobile caching:

-   Provide `updated_at` or version/ETag metadata for cacheable
    resources.
-   Support conditional requests (`ETag` / `If-None-Match`) where
    useful.
-   Support delta/since cursors for announcements or other syncable
    feeds where justified.
-   Define which data can be cached and for how long.
-   Room is the Android local source for offline display.
-   Mutations requiring authoritative validation remain online.
-   Do not create a generic offline mutation queue for grades, payments,
    enrollment, or approvals without explicit conflict semantics.
-   Provide clear stale-data metadata so the UI can indicate last
    synchronization time.

------------------------------------------------------------------------

# PART VIII --- ANDROID FRONTEND INTEGRATION

## 25. Frontend compatibility requirements

The Android application uses Kotlin, Jetpack Compose, Material 3,
Navigation Compose, MVVM, ViewModel, StateFlow, Retrofit, OkHttp, Kotlin
Coroutines, JSON serialization, Room, and DataStore/SharedPreferences as
required by the project baseline.

Backend must provide stable DTOs for:

-   Authentication and current user.
-   Role-aware dashboard.
-   Courses and course details.
-   Timetable.
-   Announcements.
-   Notifications.
-   Materials.
-   Grades.
-   Events.
-   Requests.
-   Chat.
-   Profile and preferences.

Before implementation: 1. Inspect the existing Android source code. 2.
Identify every Retrofit service/interface and DTO. 3. Identify each
screen's data needs and actions. 4. Build a frontend-to-backend endpoint
matrix. 5. Compare current DTOs to the proposed contract. 6. Record
missing fields and mismatches. 7. Prefer adapting backend resources to
existing frontend expectations when safe. 8. If a frontend contract is
incorrect or insecure, document and correct both sides explicitly.

Do not return one generic object for every screen. Create
purpose-specific resources and dashboard aggregates.

## 26. API contract deliverables

Generate: - OpenAPI 3.1 specification. - Endpoint matrix with method,
path, auth, permission, request schema, response schema, status codes,
pagination, and side effects. - Example success and error payloads. -
Enum/status reference. - Postman collection or equivalent. - API
versioning policy. - Frontend mapping document linking each
screen/action to endpoint(s).

------------------------------------------------------------------------

# PART IX --- TESTING AND ACCEPTANCE

## 27. Required test layers

-   Unit tests for domain/business rules.
-   Feature tests for every endpoint.
-   Policy/authorization tests for every role and scope.
-   Database constraint and transaction tests.
-   Concurrency tests for capacity, duplicate registration, payment
    callbacks, and idempotency.
-   Queue and event tests.
-   File access/security tests.
-   API contract tests against OpenAPI.
-   Integration tests for push, storage, realtime, and payment sandbox.
-   Performance/load tests.
-   Regression tests for critical flows.

Use factories and deterministic seeders. Do not make tests depend on
production data or real external services.

## 28. Minimum acceptance criteria

A feature is not complete until:

1.  Its business rules are documented.
2.  Its schema/migrations are complete.
3.  Its endpoint and DTO are documented.
4.  Authentication and authorization are enforced.
5.  Validation and edge cases are covered.
6.  Transaction/idempotency requirements are implemented.
7.  Audit/history requirements are implemented.
8.  Automated tests pass.
9.  OpenAPI documentation is updated.
10. Android integration is verified.
11. Logs/metrics are sufficient to diagnose failures.

Critical acceptance scenarios: - A student cannot view another student's
grades or documents. - An instructor cannot edit grades for a course
they do not teach. - A department admin cannot access another
department's records. - Concurrent enrollment cannot exceed capacity. -
Retried enrollment/payment/message requests do not create duplicates. -
Unpublished grades are never exposed to students. - Request status
cannot be changed outside valid transitions. - Private chat messages
cannot be accessed by non-members. - Private media cannot be downloaded
without authorization. - Duplicate payment webhooks do not duplicate
payments. - Timetable conflicts are detected. - Audit records exist for
sensitive changes.

------------------------------------------------------------------------

# PART X --- IMPLEMENTATION PLAN

## 29. Build sequence

### Stage 0 --- Repository and frontend discovery

-   Inspect repository, Laravel version, Android project, existing UI
    screens, DTOs, API calls, and current database.
-   Produce a gap analysis.
-   Do not overwrite working frontend code.
-   Confirm environment and conventions.

### Stage 1 --- Architecture and contract

-   Create module map.
-   Define dependency rules.
-   Produce ERD and data dictionary.
-   Produce OpenAPI skeleton.
-   Produce endpoint-to-screen matrix.
-   Confirm business decisions.

### Stage 2 --- Foundation

-   Laravel setup.
-   Environment configuration.
-   MySQL and Redis.
-   API versioning.
-   Exception handling.
-   Request ID middleware.
-   Authentication.
-   RBAC and scoped policies.
-   Audit logging.
-   CI and test setup.

### Stage 3 --- Core academic platform

-   Organization structure.
-   Academic calendar.
-   Course catalog and offerings.
-   Sections and instructors.
-   Enrollment.
-   Timetable.
-   Materials.
-   Announcements.
-   Notifications.
-   Grades.

### Stage 4 --- Operational modules

-   Events.
-   Student affairs.
-   Requests and workflows.
-   Support tickets.
-   Assignments.
-   Attendance.
-   Exams.

### Stage 5 --- Realtime and community

-   Chat.
-   Private broadcasting.
-   Push notifications.
-   Social feed and groups.
-   Moderation and reports.

### Stage 6 --- Hardening

-   Query optimization.
-   Caching.
-   Queue tuning.
-   Security review.
-   Load and stress testing.
-   Backup/restore test.
-   Deployment runbook.
-   Production observability.

------------------------------------------------------------------------

# PART XI --- MASTER PROMPT FOR THE AI CODING AGENT

## 30. Copy this prompt into the AI coding agent

You are acting as a principal backend architect, senior Laravel
engineer, database architect, API designer, security engineer, and QA
lead.

Your task is to implement the Campus Hub backend described in this
document as a complete, maintainable, production-minded Laravel Modular
Monolith backed by MySQL.

### Non-negotiable technology choices

-   Backend: Laravel (use the version already installed or the current
    stable version compatible with the repository).
-   Database: MySQL with InnoDB and utf8mb4.
-   Architecture: Modular Monolith.
-   API: Versioned REST API under `/api/v1`.
-   Cache/queue: Redis where available; provide local-development
    configuration.
-   File storage: private local disk for development and S3-compatible
    object storage for production.
-   Android client: Kotlin + Jetpack Compose; backend must integrate
    with the actual existing frontend contract.

### First: inspect before coding

1.  Inspect the entire repository structure.
2.  Inspect Laravel version, installed packages, environment examples,
    migrations, routes, models, tests, and existing conventions.
3.  Inspect the Android project and all existing screens, navigation,
    Retrofit interfaces, DTOs, repositories, and expected API calls if
    the frontend repository is available.
4.  Identify which screens are already built and map each to backend
    data/actions.
5.  Do not assume the frontend matches this specification exactly.
6.  Produce `docs/FRONTEND_BACKEND_GAP_ANALYSIS.md`.
7.  Produce `docs/IMPLEMENTATION_PLAN.md`.
8.  Produce `docs/ARCHITECTURE_DECISIONS.md` with explicit decisions and
    trade-offs.
9.  If essential business information is unknown, use the defaults in
    this specification and record assumptions in `docs/ASSUMPTIONS.md`.
    Do not block on non-critical questions.

### Architecture requirements

-   Implement clear domain modules.
-   Keep controllers thin.
-   Put business rules in application/domain services.
-   Use Form Requests for validation.
-   Use API Resources for response serialization.
-   Use Policies and scoped authorization.
-   Use domain events for cross-module communication.
-   Use transactions for multi-record operations.
-   Use idempotency for retryable critical writes.
-   Use an outbox pattern for critical asynchronous events.
-   Avoid circular module dependencies.
-   Do not implement microservices.
-   Do not create unnecessary abstractions or generic CRUD frameworks.
-   Do not use raw SQL concatenation.
-   Do not expose Eloquent models directly.

### Database requirements

1.  Produce a complete ERD in `docs/ERD.md`.
2.  Produce a data dictionary in `docs/DATA_DICTIONARY.md`.
3.  Implement all required migrations with correct types, nullability,
    indexes, unique constraints, foreign keys, and delete behavior.
4.  Add seeders for roles, permissions, institution structure, academic
    years, terms, demo users, and realistic demo data.
5.  Use factories for tests.
6.  Keep academic and financial history.
7.  Add database constraints wherever they can enforce invariants.
8.  Avoid polymorphic relationships when they prevent important
    foreign-key integrity; document any chosen polymorphic design.
9.  Never store file binaries or payment card data in MySQL.
10. Ensure migrations work on a clean database and can be rolled back
    safely.

### API requirements

-   Implement all in-scope endpoints from the API catalogue.
-   Match the actual Android frontend DTOs where appropriate.
-   Use consistent JSON success and error envelopes.
-   Use correct HTTP status codes.
-   Validate every input server-side.
-   Use pagination for every collection.
-   Use cursor pagination for high-volume chat/feed data where
    appropriate.
-   Support filtering and sorting only through allowlisted fields.
-   Include request IDs.
-   Document every endpoint and example in OpenAPI 3.1.
-   Generate `docs/API_ENDPOINT_MATRIX.md`.
-   Generate `docs/FRONTEND_API_MAPPING.md`.
-   Never expose unpublished grades, private files, private messages, or
    out-of-scope user data.

### Business logic requirements

Implement complete workflows, not only CRUD:

-   Account registration/login/revocation/password reset.
-   Scoped role and permission assignment.
-   Academic calendar management.
-   Course offerings and section assignment.
-   Prerequisite and enrollment validation.
-   Capacity-safe enrollment and waitlist promotion.
-   Timetable conflict detection.
-   Attendance and excuse workflows.
-   Assignment submission and grading.
-   Grade draft/submission/approval/publication/amendment.
-   Announcement draft/schedule/publish/archive and audience targeting.
-   Notification preference and delivery tracking.
-   Event capacity and waitlist.
-   Administrative service request lifecycle.
-   Support ticket lifecycle.
-   Private conversation membership and message lifecycle.
-   Social moderation and reporting.
-   Private media upload/download authorization.
-   Payment-provider webhook idempotency if finance is enabled.

For each workflow, implement: - Preconditions. - Authorization. -
Validation. - Transaction boundaries. - State transitions. -
Audit/history. - Events/jobs. - Error codes. - Edge-case handling. -
Automated tests.

### Security requirements

-   Use secure Laravel password hashing.
-   Choose and document one token strategy. Prefer Sanctum for
    first-party Android API unless the repository already has a
    justified JWT implementation.
-   Never invent a partial JWT refresh-token system.
-   Enforce resource-level policies and institution/faculty/department
    scope.
-   Prevent IDOR and mass-assignment vulnerabilities.
-   Rate limit sensitive endpoints.
-   Validate file contents and access.
-   Verify external webhook signatures.
-   Redact secrets and sensitive information from logs.
-   Never return stack traces in production.
-   Add tests proving cross-user and cross-department access is denied.

### Performance and scale requirements

-   Keep API application nodes stateless.
-   Use Redis for shared cache, queues, and rate-limit state.
-   Optimize actual query patterns and add indexes.
-   Prevent N+1 queries.
-   Use eager loading deliberately.
-   Use chunking for bulk operations.
-   Queue non-critical notification and file-processing tasks.
-   Use bounded retries and failed-job monitoring.
-   Use cursor pagination for high-volume timelines.
-   Cache only data with safe invalidation and authorization scope.
-   Avoid premature sharding or microservices.
-   Provide a load-test plan and benchmark results; never claim
    unmeasured throughput.

### Testing requirements

Create: - Unit tests. - Feature/API tests. - Authorization matrix
tests. - Database constraint tests. - Transaction and concurrency
tests. - Idempotency tests. - Queue/event tests. - File authorization
tests. - OpenAPI contract validation. - Critical workflow regression
tests.

Tests must cover all important success, failure, boundary, and
unauthorized cases.

### Required project documentation

Create and maintain:

-   `README.md`
-   `docs/PRODUCT_SCOPE.md`
-   `docs/ASSUMPTIONS.md`
-   `docs/ARCHITECTURE_DECISIONS.md`
-   `docs/MODULE_BOUNDARIES.md`
-   `docs/ERD.md`
-   `docs/DATA_DICTIONARY.md`
-   `docs/API_ENDPOINT_MATRIX.md`
-   `docs/OPENAPI.yaml`
-   `docs/FRONTEND_API_MAPPING.md`
-   `docs/BUSINESS_WORKFLOWS.md`
-   `docs/AUTHORIZATION_MATRIX.md`
-   `docs/ERROR_CODES.md`
-   `docs/SECURITY.md`
-   `docs/DEPLOYMENT.md`
-   `docs/BACKUP_AND_RECOVERY.md`
-   `docs/TESTING.md`
-   `docs/LOAD_TEST_PLAN.md`

### Execution discipline

Work in small, reviewable phases.

At the end of each phase: 1. Summarize files created/changed. 2. Explain
architectural decisions. 3. Run migrations and tests. 4. Report failing
tests honestly. 5. Update documentation. 6. Identify unresolved
assumptions and risks. 7. Do not claim completion when functionality is
stubbed or untested.

Do not: - Generate a giant unreviewable code dump. - Implement every
module in one uncontrolled step. - Use placeholder controllers returning
fake success. - Hard-code user IDs, institution IDs, role IDs, or
academic policy values. - Trust client-provided permissions or
ownership. - Delete academic/financial history. - Use synchronous loops
to send thousands of notifications. - Return unpaginated large
datasets. - Expose private file URLs permanently. - Mark payments
successful from client input. - Allow direct arbitrary status updates to
workflow records.

### Definition of done

The backend is considered complete for a module only when its
migrations, models, services, policies, controllers, requests,
resources, endpoints, OpenAPI documentation, frontend mapping, tests,
and operational behavior are implemented and verified.

Begin with repository discovery and the architecture/data/API
documentation. Then implement the foundation and Release 1 modules in
dependency order. Do not skip the discovery and contract phases.

------------------------------------------------------------------------

# PART XII --- FINAL NOTES AND OPEN DECISIONS

## 31. Decisions that require university policy confirmation

The defaults in this document are safe engineering defaults, but the
following policies must eventually be confirmed by the university:

1.  Student number format and account provisioning source.
2.  Whether self-registration is allowed or accounts are imported by
    administration.
3.  Email/phone verification requirements.
4.  Academic grading scale, component weights, rounding, and GPA policy.
5.  Prerequisite and credit-limit rules.
6.  Registration windows, drop/withdrawal rules, and waitlist policy.
7.  Attendance thresholds and excuse policy.
8.  Grade approval authority and correction windows.
9.  Which staff roles may approve each student service.
10. Document retention and privacy requirements.
11. Chat retention, moderation, and blocking policy.
12. Whether students may create public posts and groups.
13. Library lending and renewal rules.
14. Finance/payment provider and refund rules.
15. Institution timezone, languages, and accessibility requirements.
16. Multi-campus and multi-institution deployment scope.
17. Availability, RPO, RTO, and target peak concurrency.

## 32. Final architectural recommendation

Build Campus Hub as a Laravel Modular Monolith with MySQL, Redis, queued
background processing, private object storage, and a versioned REST API.
Keep domain boundaries strong and cross-module communication explicit.
Scale the stateless application horizontally, optimize MySQL using
measured query patterns, and extract services only when evidence
justifies it.

The objective is not the most complicated architecture. The objective is
a correct, secure, observable, testable university platform whose
business rules and data remain trustworthy as usage and feature scope
grow.
