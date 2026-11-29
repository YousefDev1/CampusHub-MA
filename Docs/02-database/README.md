# Database Architecture & Conventions

The Campus Hub backend uses a relational database managed via Laravel migrations (`database/migrations/`), comprising **116 tables** across 123 migration files.

For the full table-by-table column, constraint, and index listing, see [schema-reference.md](schema-reference.md). For entity-relationship diagrams, see [erd.md](erd.md).

## 1. Core Conventions

- **Primary Keys:** Auto-incrementing `id` (`bigIncrements` / `id()`).
- **Public Identifiers:** External-facing entities use `HasPublicId` (`public_id` UUID/ULID column, indexed/unique) to avoid exposing sequential internal IDs in API responses.
- **Multi-Tenancy (`institution_id`):** Tenant-scoped tables include an `institution_id` foreign key referencing `institutions(id)`. Models use the `ScopedToInstitution` trait (`App\Shared\Domain\Traits\ScopedToInstitution`), which applies a global Eloquent scope filtering queries by the active `InstitutionContext`.
- **Timestamps:** Standard `created_at` and `updated_at` (`$table->timestamps()`), with append-only audit/history/event tables using `created_at` (and `occurred_at` / `recorded_at` where applicable).
- **Naming:** `snake_case` for all table names (plural), column names, and index names.

## 2. Soft Deletes

Soft deletes (`deleted_at` nullable timestamp + index on `deleted_at`) are enabled on core domain and academic/financial record tables via:

- **`2026_11_28_000002_add_soft_deletes_to_core_tables.php`:**
  - `users`, `students`, `employees`, `faculties`, `departments`, `programs`, `courses`, `course_offerings`, `enrollments`, `student_fee_assessments`, `books`
- **`2026_11_28_000003_add_soft_deletes_to_grades_and_academic_records.php`:**
  - `student_course_grades`, `student_component_grades`, `grade_amendments`, `assignments`, `submissions`, `attendance_records`, `exam_sessions`, `payment_transactions`

Additional tables (such as `announcements`, `events`, `social_posts`, `social_comments`, `social_groups`, `service_requests`, `support_tickets`, `media_files`, etc.) also define `softDeletes()` in their creation migrations.

## 3. Composite & Performance Indexes

In addition to single-column foreign key indexes (including those backfilled in `2026_11_29_000001_add_missing_foreign_key_indexes.php`), `2026_11_28_000001_add_composite_performance_indexes.php` defines composite indexes for high-traffic multi-tenant queries:

| Table | Index Name | Columns |
| --- | --- | --- |
| `enrollments` | `idx_enrollments_inst_status_offering` | `institution_id`, `status`, `course_offering_id` |
| `student_fee_assessments` | `idx_fee_assessments_inst_student_status` | `institution_id`, `student_id`, `status` |
| `support_tickets` | `idx_support_tickets_inst_status_created` | `institution_id`, `status`, `created_at` |
| `service_requests` | `idx_service_requests_inst_status_created` | `institution_id`, `status`, `created_at` |
| `announcements` | `idx_announcements_inst_status_published` | `institution_id`, `status`, `published_at` |
| `audit_logs` | `idx_audit_logs_inst_created` | `institution_id`, `created_at` |
| `audit_logs` | `idx_audit_logs_actor_created` | `actor_id`, `created_at` |
| `outbox_events` | `idx_outbox_events_relay` | `published_at`, `failed_at`, `created_at` |

Additional schema updates and composite indexes added in `2026_11_29_000007_add_audit_fixes_columns_and_indexes.php`:

| Table | Change / Index Name | Details |
| --- | --- | --- |
| `social_groups` | `type` column + `idx_social_groups_inst_type` | `string('type', 24)->default('group')`, index on `institution_id`, `type` |
| `announcements` | `idx_announcements_inst_pinned_id` | `institution_id`, `is_pinned`, `id` |
| `assignments` | `idx_assignments_inst_offering` | `institution_id`, `course_offering_id` |

## 4. Retention & Lifecycle

- **Idempotency & Auth Tokens:**
  - `idempotency_keys`: Stores `expires_at` for request deduplication windows.
  - `jwt_revoked_tokens`: Stores `expires_at` for blacklisted JWTs; entries past `expires_at` can be safely pruned.
  - `refresh_tokens`: Tracks `expires_at` and `revoked_at` for session rotation.
- **Event Sourcing & Outbox:**
  - `outbox_events`: Tracks `published_at` and `failed_at` for reliable event relay.
  - `domain_events`, `processed_events`, `event_deliveries`: Provide immutable event history, consumer idempotency, and per-handler delivery tracking.
- **Audit & History Tables:**
  - `audit_logs`, `login_audits`, `enrollment_status_history`, `schedule_change_history`, `grade_status_history`, `request_status_history`, and `security_incidents` are append-only records retained for compliance and traceability.

## 5. Seeders

Database seeders live in `database/seeders/` and are orchestrated in strict foreign-key dependency order:

- **`DatabaseSeeder`:** Main entrypoint that runs the 7 core module seeders below and records a `system.seeded` event via `EventRecorder`.
- **`DemoDatabaseSeeder`:** Backward-compatible entrypoint that runs the same 7 core module seeders while preserving landmark demo credentials and codes (`admin@cu.edu.eg`, `instructor@cu.edu.eg`, `student@cu.edu.eg`, `CS101`, `FALL26`, `TUITION_FALL26`, etc.).
- **Core Module Seeders (run in order):**
  1. `RolesAndPermissionsSeeder` — Roles, permissions, and role-permission mappings.
  2. `OrganizationAndIdentitySeeder` — Institutions, campuses, faculties, departments, programs, academic years/terms, users, profiles, students, employees, and role assignments.
  3. `PlatformAndMediaSeeder` — Platform settings, media files, and baseline platform records.
  4. `AcademicAndOperationsSeeder` — Courses, offerings, sections, enrollments, schedules, grading schemes, grades, assignments, and attendance.
  5. `CommunicationsSeeder` — Announcements, notifications, and campus events.
  6. `ServicesAndChatSeeder` — Service catalogue, service requests, support tickets, complaints, and chat conversations/messages.
  7. `CampusEcosystemSeeder` — Community social groups/posts, library books/loans, and finance fee assessments/payments.
- **`SguMassiveFactoriesSeeder`:** Standalone stress-test seeder for Al-Saleheya Al-Gadida University (`SGU`) using Eloquent Factories (40 extra staff users, 1,000 extra students, plus social, communications, support, and chat records) while preserving landmark seeders and FK integrity.
