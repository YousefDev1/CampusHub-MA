# Entity Relationship Diagrams

Domain-grouped Mermaid ER diagrams for the Campus Hub database.

## 1. Identity & Dossier

```mermaid
erDiagram
    institutions ||--o{ campuses : "has"
    institutions ||--o{ users : "scopes"
    institutions ||--o{ roles : "defines"
    users ||--o| profiles : "has"
    users ||--o| students : "is"
    users ||--o| employees : "is"
    users ||--o{ user_role_assignments : "assigned"
    roles ||--o{ user_role_assignments : "granted"
    roles ||--o{ role_permissions : "has"
    permissions ||--o{ role_permissions : "in"
    users ||--o{ refresh_tokens : "owns"
    users ||--o{ user_devices : "registers"
    users ||--o{ login_audits : "logs"
    students ||--o| student_personal_details : "has"
    students ||--o{ student_documents : "uploads"
```

## 2. Organization & Academic

```mermaid
erDiagram
    institutions ||--o{ faculties : "has"
    faculties ||--o{ departments : "contains"
    departments ||--o{ programs : "offers"
    programs ||--o{ program_curriculum_courses : "defines"
    courses ||--o{ program_curriculum_courses : "included_in"
    courses ||--o{ course_prerequisites : "requires"
    academic_years ||--o{ terms : "contains"
    courses ||--o{ course_offerings : "offered_as"
    terms ||--o{ course_offerings : "in_term"
    course_offerings ||--o{ course_sections : "has"
    course_sections ||--o{ course_instructors : "taught_by"
    employees ||--o{ course_instructors : "teaches"
    course_offerings ||--o{ enrollments : "receives"
    students ||--o{ enrollments : "enrolls"
    enrollments ||--o{ enrollment_status_history : "tracks"
    course_sections ||--o{ class_sessions : "schedules"
    rooms ||--o{ class_sessions : "hosts"
    class_sessions ||--o{ schedule_change_history : "logs"
    course_offerings ||--o{ exam_sessions : "schedules"
```

## 3. Academic Operations

```mermaid
erDiagram
    course_offerings ||--o{ grading_schemes : "uses"
    grading_schemes ||--o{ grading_components : "contains"
    enrollments ||--o| student_course_grades : "earns"
    student_course_grades ||--o{ student_component_grades : "breaks_down"
    grading_components ||--o{ student_component_grades : "scored_in"
    student_course_grades ||--o{ grade_status_history : "tracks"
    student_course_grades ||--o{ grade_amendments : "amended_by"
    students ||--o{ academic_standing : "evaluated_for"
    gpa_policy_versions ||--o{ academic_standing : "governs"
    course_offerings ||--o{ course_materials : "provides"
    course_offerings ||--o{ assignments : "assigns"
    assignments ||--o{ assignment_attachments : "has"
    assignments ||--o{ submissions : "receives"
    students ||--o{ submissions : "submits"
    submissions ||--o{ submission_attachments : "has"
    class_sessions ||--o{ attendance_records : "records"
    students ||--o{ attendance_records : "marked_in"
    attendance_records ||--o{ attendance_excuse_requests : "excused_by"
```

## 4. Communications & Support

```mermaid
erDiagram
    announcements ||--o{ announcement_audiences : "targets"
    announcements ||--o{ announcement_attachments : "has"
    announcements ||--o{ announcement_revisions : "tracks"
    announcements ||--o{ announcement_reads : "read_by"
    announcements ||--o{ announcement_delivery_batches : "delivered_via"
    users ||--o{ notifications : "receives"
    users ||--o{ notification_preferences : "configures"
    notifications ||--o{ notification_deliveries : "dispatched_via"
    events ||--o{ event_registrations : "registers"
    events ||--o{ event_waitlist : "waitlists"
    events ||--o{ event_feedback : "collects"
    service_catalogue ||--o{ service_workflows : "uses"
    service_catalogue ||--o{ service_requests : "instantiates"
    service_requests ||--o{ service_request_documents : "attaches"
    service_requests ||--o{ request_status_history : "tracks"
    service_requests ||--o{ request_comments : "discusses"
    support_tickets ||--o{ support_ticket_messages : "contains"
    conversations ||--o{ conversation_members : "includes"
    conversations ||--o{ messages : "contains"
    messages ||--o{ message_attachments : "has"
    messages ||--o{ message_receipts : "tracks"
    messages ||--o{ message_reactions : "has"
```

## 5. Finance & Library

```mermaid
erDiagram
    fee_types ||--o{ student_fee_assessments : "assesses"
    students ||--o{ student_fee_assessments : "owes"
    student_fee_assessments ||--o{ payment_intents : "paid_via"
    payment_intents ||--o{ payment_transactions : "settles"
    payment_transactions ||--o{ refunds : "refunded_by"
    students ||--o{ financial_holds : "restricted_by"
    books ||--o{ book_authors : "written_by"
    authors ||--o{ book_authors : "wrote"
    books ||--o{ book_copies : "stocked_as"
    book_copies ||--o{ book_loans : "loaned_in"
    users ||--o{ book_loans : "borrows"
    books ||--o{ book_reservations : "reserved_by"
```

## 6. Platform & Event Sourcing

```mermaid
erDiagram
    institutions ||--o{ audit_logs : "scopes"
    institutions ||--o{ platform_settings : "configures"
    institutions ||--o{ media_files : "stores"
    institutions ||--o{ security_incidents : "logs"
    domain_events ||--o{ event_deliveries : "dispatches"
    outbox_events ||--o{ processed_events : "deduplicates"
```
