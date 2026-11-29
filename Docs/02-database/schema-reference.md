# Database Schema Reference

Complete table-by-table reference generated from `database/migrations/` (116 tables).

## Table of Contents

- [1. Identity & Dossier](#1-identity-dossier)
- [2. Organization & Academic Structure](#2-organization-academic-structure)
- [3. Academic Operations](#3-academic-operations)
- [4. Communications & Support](#4-communications-support)
- [5. Community, Finance & Library](#5-community-finance-library)
- [6. Platform, Event Sourcing & Core](#6-platform-event-sourcing-core)

## 1. Identity & Dossier

### `institutions`

- **Created in:** `2026_02_01_000001_create_institutions_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->string('name')` |
| `$table->string('code', 64)->unique()` |
| `$table->string('status', 24)->default('active')` |
| `$table->string('timezone', 64)->default('UTC')` |
| `$table->string('default_locale', 16)->default('en')` |
| `$table->json('settings_json')->nullable()` |
| `$table->timestamps()` |

### `campuses`

- **Created in:** `2026_02_01_000002_create_campuses_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->string('name')` |
| `$table->string('code', 64)` |
| `$table->string('timezone', 64)->nullable()` |
| `$table->string('status', 24)->default('active')` |
| `$table->timestamps()` |
| `$table->unique(['institution_id', 'code'])` |

### `users`

- **Created in:** `0001_01_01_000000_create_users_table.php`
- **Altered in:** `2026_02_01_000003_alter_users_table_for_identity.php`, `2026_09_01_000001_add_profile_fields_to_users_table.php`, `2026_11_28_000003_add_user_code_to_users_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->string('name')` |
| `$table->string('email')->unique()` |
| `$table->timestamp('email_verified_at')->nullable()` |
| `$table->string('password')` |
| `$table->rememberToken()` |
| `$table->timestamps()` |
| `$table->char('public_id', 26)->unique()->after('id')` |
| `$table->foreignId('institution_id')->nullable()->after('public_id')->constrained('institutions')->nullOnDelete()` |
| `$table->string('phone', 32)->nullable()->after('email')` |
| `$table->string('status', 24)->default('active')->after('password')` |
| `$table->timestamp('tokens_invalid_before')->nullable()->after('status')` |
| `$table->timestamp('last_login_at')->nullable()->after('tokens_invalid_before')` |
| `$table->dropForeign(['institution_id'])` |
| `$table->dropColumn([ 'public_id', 'institution_id', 'phone', 'status', 'tokens_invalid_before', 'last_login_at', ])` |
| `if (! Schema::hasColumn('users', 'name_ar')) { $table->string('name_ar', 120)->nullable()->after('name')` |
| `} if (! Schema::hasColumn('users', 'avatar_media_id')) { $table->char('avatar_media_id', 26)->nullable()->after('phone')` |
| `} if (! Schema::hasColumn('users', 'two_factor_enabled')) { $table->boolean('two_factor_enabled')->default(false)->after('status')` |
| `} if (! Schema::hasColumn('users', 'two_factor_secret')) { $table->string('two_factor_secret', 128)->nullable()->after('two_factor_enabled')` |
| `} } if (! empty($cols)) { $table->dropColumn($cols)` |
| `$table->string('user_code', 16)->nullable()->unique()->after('public_id')` |
| `$table->dropUnique(['user_code'])` |
| `$table->dropColumn('user_code')` |

### `profiles`

- **Created in:** `2026_02_01_000004_create_profiles_table.php`

| Statement / Definition |
| --- |
| `$table->foreignId('user_id')->primary()->constrained('users')->cascadeOnDelete()` |
| `$table->string('preferred_locale', 16)->default('en')` |
| `$table->string('timezone', 64)->nullable()` |
| `$table->text('bio')->nullable()` |
| `$table->json('privacy_settings')->nullable()` |
| `$table->timestamps()` |

### `students`

- **Created in:** `2026_02_01_000005_create_students_table.php`
- **Altered in:** `2026_11_28_100001_add_mobile_parity_columns_to_tables.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('user_id')->constrained('users')->restrictOnDelete()` |
| `$table->string('student_number', 64)` |
| `$table->string('status', 24)->default('active')` |
| `$table->timestamps()` |
| `$table->unique(['institution_id', 'student_number'])` |
| `if (! Schema::hasColumn('students', 'department_id')) { $table->unsignedBigInteger('department_id')->nullable()->after('user_id')` |
| `} if (! Schema::hasColumn('students', 'program_id')) { $table->unsignedBigInteger('program_id')->nullable()->after('department_id')` |
| `} if (! Schema::hasColumn('students', 'advisor_employee_id')) { $table->unsignedBigInteger('advisor_employee_id')->nullable()->after('program_id')` |
| `} if (! Schema::hasColumn('students', 'academic_level')) { $table->string('academic_level', 64)->nullable()->after('advisor_employee_id')` |
| `} if (! Schema::hasColumn('students', 'gpa')) { $table->decimal('gpa', 4, 3)->nullable()->after('academic_level')` |
| `} if (! Schema::hasColumn('students', 'completed_credits')) { $table->decimal('completed_credits', 6, 2)->nullable()->after('gpa')` |
| `} if (! Schema::hasColumn('students', 'total_required_credits')) { $table->decimal('total_required_credits', 6, 2)->nullable()->after('completed_credits')` |
| `if ($cols !== []) { $table->dropColumn($cols)` |

### `student_personal_details`

- **Created in:** `2026_11_29_000005_create_student_personal_details_and_documents_tables.php`
- **Altered in:** `2026_11_29_000006_add_military_education_to_student_personal_details_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('student_id')->unique()->constrained('students')->cascadeOnDelete()` |
| `$table->text('passport_number')->nullable()` |
| `$table->date('date_of_birth')->nullable()` |
| `$table->string('gender', 20)->nullable()` |
| `$table->string('nationality', 80)->nullable()` |
| `$table->string('city', 80)->nullable()` |
| `$table->string('address', 500)->nullable()` |
| `$table->string('housing_type', 32)->nullable(); // campus_dorm, off_campus, family // Emergency Contact $table->string('emergency_contact_name', 120)->nullable()` |
| `$table->string('emergency_contact_relation', 60)->nullable()` |
| `$table->text('emergency_contact_phone')->nullable()` |
| `$table->text('medical_notes')->nullable()` |
| `$table->string('accessibility_needs', 500)->nullable()` |
| `$table->unsignedSmallInteger('graduation_year')->nullable()` |
| `$table->decimal('high_school_score', 5, 2)->nullable()` |
| `$table->string('scholarship_type', 80)->nullable()` |
| `$table->string('military_status', 40)->nullable()` |
| `$table->timestamps()` |
| `$table->softDeletes()` |
| `$table->string('military_education_status', 32)->nullable()->after('military_status')` |
| `$table->string('military_education_batch', 64)->nullable()->after('military_education_status')` |
| `$table->string('military_education_grade', 32)->nullable()->after('military_education_batch')` |
| `$table->string('military_education_certificate_number', 80)->nullable()->after('military_education_grade')` |
| `$table->date('military_education_completed_at')->nullable()->after('military_education_certificate_number')` |
| `$table->dropColumn([ 'military_education_status', 'military_education_batch', 'military_education_grade', 'military_education_certificate_number', 'military_education_completed_at', ])` |

### `student_documents`

- **Created in:** `2026_11_29_000005_create_student_personal_details_and_documents_tables.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('student_id')->constrained('students')->cascadeOnDelete()` |
| `$table->string('document_type', 60); // national_id, military_service, birth_certificate, high_school_certificate, other $table->string('title', 160)` |
| `$table->string('disk', 32)->default('local')` |
| `$table->string('file_path', 500)` |
| `$table->string('mime_type', 100)` |
| `$table->unsignedBigInteger('file_size')` |
| `$table->string('status', 24)->default('pending'); // pending, verified, rejected $table->string('rejection_reason', 500)->nullable()` |
| `$table->foreignId('verified_by')->nullable()->constrained('users')->nullOnDelete()` |
| `$table->timestamp('verified_at')->nullable()` |
| `$table->date('expires_at')->nullable()` |
| `$table->timestamps()` |
| `$table->softDeletes()` |
| `$table->index(['student_id', 'document_type'], 'idx_student_docs_student_type')` |
| `$table->index(['institution_id', 'status'], 'idx_student_docs_tenant_status')` |

### `employees`

- **Created in:** `2026_02_01_000006_create_employees_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('user_id')->constrained('users')->restrictOnDelete()` |
| `$table->string('employee_number', 64)` |
| `$table->string('title', 128)->nullable()` |
| `$table->string('status', 24)->default('active')` |
| `$table->timestamps()` |
| `$table->unique(['institution_id', 'employee_number'])` |

### `roles`

- **Created in:** `2026_02_01_000007_create_roles_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->string('slug', 64)->unique()` |
| `$table->string('name', 128)` |
| `$table->string('scope_level', 24)` |
| `$table->boolean('is_system')->default(true)` |
| `$table->timestamps()` |

### `permissions`

- **Created in:** `2026_02_01_000008_create_permissions_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->string('slug', 128)->unique()` |
| `$table->string('name', 128)` |
| `$table->string('module', 64)` |
| `$table->timestamps()` |

### `role_permissions`

- **Created in:** `2026_02_01_000009_create_role_permissions_table.php`

| Statement / Definition |
| --- |
| `$table->foreignId('role_id')->constrained('roles')->cascadeOnDelete()` |
| `$table->foreignId('permission_id')->constrained('permissions')->cascadeOnDelete()` |
| `$table->primary(['role_id', 'permission_id'])` |

### `user_role_assignments`

- **Created in:** `2026_02_01_000010_create_user_role_assignments_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('user_id')->constrained('users')->cascadeOnDelete()` |
| `$table->foreignId('role_id')->constrained('roles')->restrictOnDelete()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->string('scope_type', 24)->default('institution')` |
| `$table->unsignedBigInteger('scope_id')->nullable()` |
| `$table->boolean('is_active')->default(true)` |
| `$table->timestamps()` |

### `refresh_tokens`

- **Created in:** `2026_02_01_000011_create_refresh_tokens_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('user_id')->constrained('users')->cascadeOnDelete()` |
| `$table->char('family_id', 26)->index()` |
| `$table->char('jti', 26)->unique()` |
| `$table->char('token_hash', 64)->unique()` |
| `$table->unsignedBigInteger('parent_id')->nullable()` |
| `$table->unsignedBigInteger('replaced_by_id')->nullable()` |
| `$table->unsignedBigInteger('device_id')->nullable()` |
| `$table->string('ip_address', 45)->nullable()` |
| `$table->timestamp('last_used_at')->nullable()` |
| `$table->timestamp('revoked_at')->nullable()` |
| `$table->string('revoked_reason', 64)->nullable()` |
| `$table->timestamp('expires_at')->useCurrent()` |
| `$table->timestamps()` |

### `user_devices`

- **Created in:** `2026_02_01_000012_create_user_devices_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('user_id')->constrained('users')->cascadeOnDelete()` |
| `$table->string('device_uuid', 128)` |
| `$table->string('platform', 24)` |
| `$table->string('push_token', 512)->nullable()` |
| `$table->boolean('is_active')->default(true)` |
| `$table->timestamp('last_seen_at')->nullable()` |
| `$table->timestamps()` |

### `login_audits`

- **Created in:** `2026_02_01_000013_create_login_audits_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->unsignedBigInteger('institution_id')->nullable()` |
| `$table->unsignedBigInteger('user_id')->nullable()` |
| `$table->string('email', 255)->nullable()` |
| `$table->string('event_type', 48)` |
| `$table->string('ip_address', 45)->nullable()` |
| `$table->text('user_agent')->nullable()` |
| `$table->timestamp('occurred_at')` |

### `jwt_revoked_tokens`

- **Created in:** `2026_01_01_000006_create_jwt_revoked_tokens_table.php`

| Statement / Definition |
| --- |
| `$table->char('jti', 26)->primary()` |
| `$table->string('reason', 64)->nullable()` |
| `$table->timestamp('expires_at')->index()` |
| `$table->timestamp('created_at')->useCurrent()` |

## 2. Organization & Academic Structure

### `faculties`

- **Created in:** `2026_03_01_000001_create_faculties_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('campus_id')->nullable()->constrained('campuses')->restrictOnDelete()` |
| `$table->string('name')` |
| `$table->string('code', 64)` |
| `$table->boolean('is_active')->default(true)` |
| `$table->timestamps()` |
| `$table->unique(['institution_id', 'code'])` |

### `departments`

- **Created in:** `2026_03_01_000002_create_departments_table.php`
- **Altered in:** `2026_11_28_100001_add_mobile_parity_columns_to_tables.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('faculty_id')->constrained('faculties')->restrictOnDelete()` |
| `$table->string('name')` |
| `$table->string('code', 64)` |
| `$table->boolean('is_active')->default(true)` |
| `$table->timestamps()` |
| `$table->unique(['institution_id', 'code'])` |
| `if (! Schema::hasColumn('departments', 'phone')) { $table->string('phone', 64)->nullable()->after('code')` |
| `} if (! Schema::hasColumn('departments', 'email')) { $table->string('email')->nullable()->after('phone')` |
| `} if (! Schema::hasColumn('departments', 'office_location')) { $table->string('office_location')->nullable()->after('email')` |
| `} if (! Schema::hasColumn('departments', 'head_name')) { $table->string('head_name')->nullable()->after('office_location')` |
| `if ($cols !== []) { $table->dropColumn($cols)` |

### `programs`

- **Created in:** `2026_03_01_000003_create_programs_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('department_id')->constrained('departments')->restrictOnDelete()` |
| `$table->string('name')` |
| `$table->string('code', 64)` |
| `$table->string('degree_type', 32)` |
| `$table->decimal('total_credits', 6, 2)` |
| `$table->boolean('is_active')->default(true)` |
| `$table->timestamps()` |
| `$table->unique(['institution_id', 'code'])` |

### `academic_levels`

- **Created in:** `2026_03_01_000004_create_academic_levels_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->string('name')` |
| `$table->string('code', 64)` |
| `$table->unsignedTinyInteger('sort_order')` |
| `$table->timestamps()` |
| `$table->unique(['institution_id', 'code'])` |

### `academic_cohorts`

- **Created in:** `2026_03_01_000005_create_academic_cohorts_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('program_id')->constrained('programs')->restrictOnDelete()` |
| `$table->string('name')` |
| `$table->unsignedSmallInteger('entry_year')` |
| `$table->timestamps()` |

### `academic_years`

- **Created in:** `2026_03_01_000006_create_academic_years_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->string('name')` |
| `$table->date('starts_on')` |
| `$table->date('ends_on')` |
| `$table->boolean('is_current')->default(false)` |
| `$table->timestamps()` |

### `terms`

- **Created in:** `2026_03_01_000007_create_terms_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('academic_year_id')->constrained('academic_years')->restrictOnDelete()` |
| `$table->string('name')` |
| `$table->string('code', 64)` |
| `$table->date('starts_on')` |
| `$table->date('ends_on')` |
| `$table->timestamp('registration_starts_at')->nullable()` |
| `$table->timestamp('registration_ends_at')->nullable()` |
| `$table->timestamp('add_drop_ends_at')->nullable()` |
| `$table->boolean('is_current')->default(false)` |
| `$table->timestamps()` |
| `$table->unique(['institution_id', 'code'])` |

### `rooms`

- **Created in:** `2026_03_01_000008_create_rooms_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('campus_id')->nullable()->constrained('campuses')->restrictOnDelete()` |
| `$table->string('building', 64)` |
| `$table->string('code', 64)` |
| `$table->unsignedSmallInteger('capacity')` |
| `$table->string('room_type', 32)->default('classroom')` |
| `$table->boolean('is_active')->default(true)` |
| `$table->timestamps()` |
| `$table->unique(['institution_id', 'code'])` |

### `courses`

- **Created in:** `2026_04_01_000001_create_courses_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('department_id')->constrained('departments')->restrictOnDelete()` |
| `$table->string('code', 64)` |
| `$table->string('title')` |
| `$table->decimal('credits', 4, 2)` |
| `$table->boolean('is_active')->default(true)` |
| `$table->timestamps()` |
| `$table->unique(['institution_id', 'code'])` |

### `course_prerequisites`

- **Created in:** `2026_04_01_000002_create_course_prerequisites_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('course_id')->constrained('courses')->cascadeOnDelete()` |
| `$table->foreignId('prerequisite_course_id')->constrained('courses')->restrictOnDelete()` |
| `$table->string('min_grade', 8)->nullable()` |
| `$table->timestamps()` |
| `$table->unique(['course_id', 'prerequisite_course_id'])` |

### `program_curriculum_courses`

- **Created in:** `2026_04_01_000003_create_program_curriculum_courses_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('program_id')->constrained('programs')->cascadeOnDelete()` |
| `$table->foreignId('course_id')->constrained('courses')->restrictOnDelete()` |
| `$table->foreignId('academic_level_id')->nullable()->constrained('academic_levels')->restrictOnDelete()` |
| `$table->boolean('is_mandatory')->default(true)` |
| `$table->timestamps()` |

### `course_offerings`

- **Created in:** `2026_04_01_000004_create_course_offerings_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('course_id')->constrained('courses')->restrictOnDelete()` |
| `$table->foreignId('term_id')->constrained('terms')->restrictOnDelete()` |
| `$table->unsignedSmallInteger('capacity')` |
| `$table->unsignedSmallInteger('enrolled_count')->default(0)` |
| `$table->string('status', 24)->default('open')` |
| `$table->timestamps()` |
| `$table->unique(['institution_id', 'course_id', 'term_id'])` |

### `course_sections`

- **Created in:** `2026_04_01_000005_create_course_sections_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('course_offering_id')->constrained('course_offerings')->restrictOnDelete()` |
| `$table->string('section_code', 16)` |
| `$table->unsignedSmallInteger('capacity')` |
| `$table->unsignedSmallInteger('enrolled_count')->default(0)` |
| `$table->timestamps()` |

### `course_instructors`

- **Created in:** `2026_04_01_000006_create_course_instructors_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('course_section_id')->constrained('course_sections')->cascadeOnDelete()` |
| `$table->foreignId('employee_id')->constrained('employees')->restrictOnDelete()` |
| `$table->string('role', 24)->default('primary')` |
| `$table->timestamps()` |

### `enrollments`

- **Created in:** `2026_04_01_000007_create_enrollments_table.php`
- **Altered in:** `2026_11_28_000001_add_composite_performance_indexes.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('student_id')->constrained('students')->restrictOnDelete()` |
| `$table->foreignId('course_offering_id')->constrained('course_offerings')->restrictOnDelete()` |
| `$table->foreignId('course_section_id')->nullable()->constrained('course_sections')->restrictOnDelete()` |
| `$table->string('status', 24)->default('enrolled')` |
| `$table->timestamp('enrolled_at')->nullable()` |
| `$table->timestamp('dropped_at')->nullable()` |
| `$table->timestamps()` |
| `$table->unique(['student_id', 'course_offering_id'])` |
| `$table->index(['institution_id', 'status', 'course_offering_id'], 'idx_enrollments_inst_status_offering')` |

### `enrollment_status_history`

- **Created in:** `2026_04_01_000008_create_enrollment_status_history_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('enrollment_id')->constrained('enrollments')->restrictOnDelete()` |
| `$table->string('from_status', 24)->nullable()` |
| `$table->string('to_status', 24)` |
| `$table->foreignId('changed_by')->nullable()->constrained('users')->nullOnDelete()` |
| `$table->text('reason')->nullable()` |
| `$table->timestamp('created_at')->useCurrent()` |

### `class_sessions`

- **Created in:** `2026_04_01_000009_create_class_sessions_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('course_section_id')->constrained('course_sections')->restrictOnDelete()` |
| `$table->foreignId('room_id')->nullable()->constrained('rooms')->restrictOnDelete()` |
| `$table->foreignId('instructor_employee_id')->nullable()->constrained('employees')->restrictOnDelete()` |
| `$table->unsignedTinyInteger('day_of_week')` |
| `$table->time('starts_at')` |
| `$table->time('ends_at')` |
| `$table->timestamps()` |
| `$table->index(['room_id', 'day_of_week', 'starts_at', 'ends_at'])` |

### `schedule_change_history`

- **Created in:** `2026_04_01_000010_create_schedule_change_history_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('class_session_id')->constrained('class_sessions')->restrictOnDelete()` |
| `$table->foreignId('changed_by')->nullable()->constrained('users')->nullOnDelete()` |
| `$table->json('change_summary')` |
| `$table->timestamp('created_at')->useCurrent()` |

### `exam_sessions`

- **Created in:** `2026_04_01_000011_create_exam_sessions_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('course_offering_id')->constrained('course_offerings')->restrictOnDelete()` |
| `$table->foreignId('room_id')->nullable()->constrained('rooms')->restrictOnDelete()` |
| `$table->string('exam_type', 24)` |
| `$table->timestamp('starts_at')` |
| `$table->timestamp('ends_at')->useCurrent()` |
| `$table->timestamps()` |

## 3. Academic Operations

### `grading_schemes`

- **Created in:** `2026_05_01_000001_create_grading_schemes_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->string('name')` |
| `$table->json('scale_json')` |
| `$table->boolean('is_default')->default(false)` |
| `$table->timestamps()` |

### `grading_components`

- **Created in:** `2026_05_01_000002_create_grading_components_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('grading_scheme_id')->constrained('grading_schemes')->cascadeOnDelete()` |
| `$table->string('name')` |
| `$table->decimal('weight_percent', 5, 2)` |
| `$table->decimal('max_score', 6, 2)` |
| `$table->timestamps()` |

### `student_course_grades`

- **Created in:** `2026_05_01_000003_create_student_course_grades_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('enrollment_id')->unique()->constrained('enrollments')->restrictOnDelete()` |
| `$table->foreignId('grading_scheme_id')->constrained('grading_schemes')->restrictOnDelete()` |
| `$table->decimal('total_score', 6, 2)->default(0.00)` |
| `$table->string('letter_grade', 8)->nullable()` |
| `$table->decimal('grade_points', 4, 3)->nullable()` |
| `$table->string('status', 24)->default('draft')` |
| `$table->timestamp('published_at')->nullable()` |
| `$table->timestamps()` |

### `student_component_grades`

- **Created in:** `2026_05_01_000004_create_student_component_grades_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('student_course_grade_id')->constrained('student_course_grades')->restrictOnDelete()` |
| `$table->foreignId('grading_component_id')->constrained('grading_components')->restrictOnDelete()` |
| `$table->decimal('score', 6, 2)` |
| `$table->unsignedBigInteger('graded_by')->nullable()` |
| `$table->timestamps()` |
| `$table->unique(['student_course_grade_id', 'grading_component_id'], 'scg_component_unique')` |

### `grade_status_history`

- **Created in:** `2026_05_01_000005_create_grade_status_history_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('student_course_grade_id')->constrained('student_course_grades')->restrictOnDelete()` |
| `$table->string('from_status', 24)->nullable()` |
| `$table->string('to_status', 24)` |
| `$table->unsignedBigInteger('changed_by')->nullable()` |
| `$table->text('reason')->nullable()` |
| `$table->timestamp('created_at')->useCurrent()` |

### `grade_amendments`

- **Created in:** `2026_05_01_000006_create_grade_amendments_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('student_course_grade_id')->constrained('student_course_grades')->restrictOnDelete()` |
| `$table->decimal('previous_score', 6, 2)` |
| `$table->decimal('new_score', 6, 2)` |
| `$table->text('reason')` |
| `$table->string('status', 24)->default('pending')` |
| `$table->unsignedBigInteger('requested_by')->nullable()` |
| `$table->unsignedBigInteger('approved_by')->nullable()` |
| `$table->timestamp('approved_at')->nullable()` |
| `$table->timestamps()` |

### `gpa_policy_versions`

- **Created in:** `2026_05_01_000007_create_gpa_policy_versions_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->string('name')` |
| `$table->json('rules_json')` |
| `$table->boolean('is_active')->default(true)` |
| `$table->timestamps()` |

### `academic_standing`

- **Created in:** `2026_05_01_000008_create_academic_standing_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('student_id')->constrained('students')->restrictOnDelete()` |
| `$table->foreignId('term_id')->constrained('terms')->restrictOnDelete()` |
| `$table->decimal('term_gpa', 4, 3)` |
| `$table->decimal('cumulative_gpa', 4, 3)` |
| `$table->string('standing', 32)` |
| `$table->timestamps()` |
| `$table->unique(['student_id', 'term_id'])` |

### `course_materials`

- **Created in:** `2026_05_01_000009_create_course_materials_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('course_offering_id')->constrained('course_offerings')->restrictOnDelete()` |
| `$table->unsignedBigInteger('media_file_id')->nullable()` |
| `$table->string('title')` |
| `$table->boolean('is_published')->default(false)` |
| `$table->timestamps()` |

### `assignments`

- **Created in:** `2026_05_01_000010_create_assignments_table.php`
- **Altered in:** `2026_11_29_000007_add_audit_fixes_columns_and_indexes.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('course_offering_id')->constrained('course_offerings')->restrictOnDelete()` |
| `$table->string('title')` |
| `$table->decimal('max_score', 6, 2)` |
| `$table->timestamp('due_at')->nullable()` |
| `$table->timestamps()` |
| `$table->index(['institution_id', 'course_offering_id'], 'idx_assignments_inst_offering')` |

### `assignment_attachments`

- **Created in:** `2026_05_01_000011_create_assignment_attachments_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('assignment_id')->constrained('assignments')->cascadeOnDelete()` |
| `$table->unsignedBigInteger('media_file_id')` |
| `$table->timestamps()` |

### `submissions`

- **Created in:** `2026_05_01_000012_create_submissions_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('assignment_id')->constrained('assignments')->restrictOnDelete()` |
| `$table->foreignId('student_id')->constrained('students')->restrictOnDelete()` |
| `$table->decimal('score', 6, 2)->nullable()` |
| `$table->string('status', 24)->default('submitted')` |
| `$table->text('feedback')->nullable()` |
| `$table->foreignId('graded_by')->nullable()->constrained('users')->nullOnDelete()` |
| `$table->timestamp('graded_at')->nullable()` |
| `$table->timestamp('submitted_at')` |
| `$table->timestamps()` |
| `$table->unique(['assignment_id', 'student_id'])` |

### `submission_attachments`

- **Created in:** `2026_05_01_000013_create_submission_attachments_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('submission_id')->constrained('submissions')->cascadeOnDelete()` |
| `$table->unsignedBigInteger('media_file_id')` |
| `$table->timestamps()` |

### `attendance_records`

- **Created in:** `2026_05_01_000014_create_attendance_records_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('class_session_id')->constrained('class_sessions')->restrictOnDelete()` |
| `$table->foreignId('student_id')->constrained('students')->restrictOnDelete()` |
| `$table->string('status', 24)` |
| `$table->timestamp('recorded_at')` |
| `$table->timestamps()` |
| `$table->unique(['class_session_id', 'student_id'])` |

### `attendance_excuse_requests`

- **Created in:** `2026_05_01_000015_create_attendance_excuse_requests_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('attendance_record_id')->constrained('attendance_records')->restrictOnDelete()` |
| `$table->foreignId('student_id')->constrained('students')->restrictOnDelete()` |
| `$table->text('reason')` |
| `$table->string('status', 24)->default('pending')` |
| `$table->unsignedBigInteger('reviewed_by')->nullable()` |
| `$table->timestamps()` |

## 4. Communications & Support

### `announcements`

- **Created in:** `2026_06_01_000001_create_announcements_table.php`
- **Altered in:** `2026_09_01_000002_add_is_pinned_to_announcements_table.php`, `2026_11_28_000001_add_composite_performance_indexes.php`, `2026_11_29_000007_add_audit_fixes_columns_and_indexes.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->unsignedBigInteger('author_id')->nullable()` |
| `$table->string('title')` |
| `$table->text('body')` |
| `$table->string('priority', 24)->default('normal')` |
| `$table->string('status', 24)->default('draft')` |
| `$table->timestamp('published_at')->nullable()` |
| `$table->timestamps()` |
| `if (! Schema::hasColumn('announcements', 'is_pinned')) { $table->boolean('is_pinned')->default(false)->after('status')` |
| `if (Schema::hasColumn('announcements', 'is_pinned')) { $table->dropColumn('is_pinned')` |
| `$table->index(['institution_id', 'status', 'published_at'], 'idx_announcements_inst_status_published')` |
| `$table->index(['institution_id', 'is_pinned', 'id'], 'idx_announcements_inst_pinned_id')` |

### `announcement_audiences`

- **Created in:** `2026_06_01_000002_create_announcement_audiences_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('announcement_id')->constrained('announcements')->cascadeOnDelete()` |
| `$table->string('target_type', 32)` |
| `$table->unsignedBigInteger('target_id')->nullable()` |
| `$table->timestamps()` |

### `announcement_attachments`

- **Created in:** `2026_06_01_000003_create_announcement_attachments_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('announcement_id')->constrained('announcements')->cascadeOnDelete()` |
| `$table->unsignedBigInteger('media_file_id')` |
| `$table->timestamps()` |

### `announcement_revisions`

- **Created in:** `2026_06_01_000004_create_announcement_revisions_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('announcement_id')->constrained('announcements')->restrictOnDelete()` |
| `$table->unsignedBigInteger('edited_by')->nullable()` |
| `$table->string('title')` |
| `$table->text('body')` |
| `$table->timestamp('created_at')` |

### `announcement_reads`

- **Created in:** `2026_06_01_000005_create_announcement_reads_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('announcement_id')->constrained('announcements')->cascadeOnDelete()` |
| `$table->unsignedBigInteger('user_id')` |
| `$table->timestamp('read_at')` |
| `$table->unique(['announcement_id', 'user_id'])` |

### `announcement_delivery_batches`

- **Created in:** `2026_06_01_000006_create_announcement_delivery_batches_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('announcement_id')->constrained('announcements')->cascadeOnDelete()` |
| `$table->unsignedInteger('total_recipients')->default(0)` |
| `$table->unsignedInteger('processed_count')->default(0)` |
| `$table->string('status', 24)->default('pending')` |
| `$table->timestamps()` |

### `notifications`

- **Created in:** `2026_06_01_000007_create_notifications_table.php`
- **Altered in:** `2026_11_29_000004_add_operation_key_to_notifications_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->unsignedBigInteger('user_id')->index()` |
| `$table->string('type', 64)` |
| `$table->string('title')` |
| `$table->text('body')` |
| `$table->json('data_json')->nullable()` |
| `$table->timestamp('read_at')->nullable()` |
| `$table->timestamp('created_at')->useCurrent()` |
| `$table->index(['user_id', 'read_at', 'id'])` |
| `$table->string('operation_key', 64)->nullable()->unique('notifications_operation_key_unique')->after('id')` |
| `$table->dropUnique('notifications_operation_key_unique')` |
| `$table->dropColumn('operation_key')` |

### `notification_preferences`

- **Created in:** `2026_06_01_000008_create_notification_preferences_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->unsignedBigInteger('user_id')` |
| `$table->string('channel', 24)` |
| `$table->string('category', 48)` |
| `$table->boolean('is_enabled')->default(true)` |
| `$table->time('quiet_hours_start')->nullable()` |
| `$table->time('quiet_hours_end')->nullable()` |
| `$table->timestamps()` |
| `$table->unique(['user_id', 'channel', 'category'])` |

### `notification_deliveries`

- **Created in:** `2026_06_01_000009_create_notification_deliveries_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('notification_id')->constrained('notifications')->cascadeOnDelete()` |
| `$table->string('channel', 24)` |
| `$table->string('status', 24)->default('queued')` |
| `$table->timestamp('sent_at')->nullable()` |
| `$table->text('error_message')->nullable()` |
| `$table->timestamps()` |

### `events`

- **Created in:** `2026_06_01_000010_create_events_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->string('title')` |
| `$table->text('description')->nullable()` |
| `$table->string('location', 255)->nullable()` |
| `$table->unsignedInteger('capacity')->default(0)` |
| `$table->unsignedInteger('registered_count')->default(0)` |
| `$table->timestamp('starts_at')` |
| `$table->timestamp('ends_at')->useCurrent()` |
| `$table->string('status', 24)->default('published')` |
| `$table->timestamps()` |

### `event_registrations`

- **Created in:** `2026_06_01_000011_create_event_registrations_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('event_id')->constrained('events')->restrictOnDelete()` |
| `$table->unsignedBigInteger('user_id')` |
| `$table->string('status', 24)->default('registered')` |
| `$table->timestamp('checked_in_at')->nullable()` |
| `$table->timestamps()` |
| `$table->unique(['event_id', 'user_id'])` |

### `event_waitlist`

- **Created in:** `2026_06_01_000012_create_event_waitlist_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('event_id')->constrained('events')->cascadeOnDelete()` |
| `$table->unsignedBigInteger('user_id')` |
| `$table->unsignedInteger('position')` |
| `$table->timestamp('created_at')` |
| `$table->unique(['event_id', 'user_id'])` |

### `event_feedback`

- **Created in:** `2026_09_01_000005_create_event_feedback_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('event_id')->constrained('events')->cascadeOnDelete()` |
| `$table->unsignedBigInteger('user_id')` |
| `$table->unsignedTinyInteger('rating')` |
| `$table->text('comment')->nullable()` |
| `$table->timestamps()` |
| `$table->unique(['event_id', 'user_id'])` |

### `service_catalogue`

- **Created in:** `2026_07_01_000001_create_service_catalogue_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->string('name')` |
| `$table->string('code', 64)` |
| `$table->decimal('fee_amount', 10, 2)->default(0.00)` |
| `$table->boolean('is_active')->default(true)` |
| `$table->timestamps()` |
| `$table->unique(['institution_id', 'code'])` |

### `service_workflows`

- **Created in:** `2026_07_01_000002_create_service_workflows_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('service_catalogue_id')->constrained('service_catalogue')->restrictOnDelete()` |
| `$table->unsignedSmallInteger('version')->default(1)` |
| `$table->json('steps_json')` |
| `$table->boolean('is_active')->default(true)` |
| `$table->timestamps()` |

### `service_requests`

- **Created in:** `2026_07_01_000003_create_service_requests_table.php`
- **Altered in:** `2026_11_28_000001_add_composite_performance_indexes.php`, `2026_11_28_100001_add_mobile_parity_columns_to_tables.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('service_catalogue_id')->constrained('service_catalogue')->restrictOnDelete()` |
| `$table->unsignedBigInteger('requester_user_id')` |
| `$table->string('status', 24)->default('submitted')` |
| `$table->json('payload_json')->nullable()` |
| `$table->timestamps()` |
| `$table->index(['institution_id', 'status', 'created_at'], 'idx_service_requests_inst_status_created')` |
| `if (! Schema::hasColumn('service_requests', 'title')) { $table->string('title')->nullable()->after('status')` |
| `} if (! Schema::hasColumn('service_requests', 'notes')) { $table->text('notes')->nullable()->after('payload_json')` |
| `} if (! Schema::hasColumn('service_requests', 'staff_note')) { $table->text('staff_note')->nullable()->after('notes')` |
| `if ($cols !== []) { $table->dropColumn($cols)` |

### `service_request_documents`

- **Created in:** `2026_07_01_000004_create_service_request_documents_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('service_request_id')->constrained('service_requests')->cascadeOnDelete()` |
| `$table->unsignedBigInteger('media_file_id')` |
| `$table->timestamps()` |

### `request_status_history`

- **Created in:** `2026_07_01_000005_create_request_status_history_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('service_request_id')->constrained('service_requests')->restrictOnDelete()` |
| `$table->string('from_status', 24)->nullable()` |
| `$table->string('to_status', 24)` |
| `$table->unsignedBigInteger('changed_by')->nullable()` |
| `$table->text('note')->nullable()` |
| `$table->timestamp('created_at')` |

### `request_comments`

- **Created in:** `2026_07_01_000006_create_request_comments_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('service_request_id')->constrained('service_requests')->cascadeOnDelete()` |
| `$table->unsignedBigInteger('user_id')` |
| `$table->text('body')` |
| `$table->boolean('is_internal')->default(false)` |
| `$table->timestamps()` |

### `complaints`

- **Created in:** `2026_07_01_000007_create_complaints_table.php`
- **Altered in:** `2026_11_28_100001_add_mobile_parity_columns_to_tables.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->unsignedBigInteger('user_id')->nullable()` |
| `$table->boolean('is_anonymous')->default(false)` |
| `$table->string('category', 64)` |
| `$table->string('subject')` |
| `$table->text('description')` |
| `$table->string('status', 24)->default('open')` |
| `$table->timestamps()` |
| `if (! Schema::hasColumn('complaints', 'resolution_note')) { $table->text('resolution_note')->nullable()->after('status')` |
| `} if (! Schema::hasColumn('complaints', 'resolved_by')) { $table->unsignedBigInteger('resolved_by')->nullable()->after('resolution_note')` |
| `} if (! Schema::hasColumn('complaints', 'resolved_at')) { $table->timestamp('resolved_at')->nullable()->after('resolved_by')` |
| `if ($cols !== []) { $table->dropColumn($cols)` |

### `support_tickets`

- **Created in:** `2026_07_01_000008_create_support_tickets_table.php`
- **Altered in:** `2026_09_01_000006_add_category_and_description_to_support_tickets_table.php`, `2026_11_28_000001_add_composite_performance_indexes.php`, `2026_11_28_100001_add_mobile_parity_columns_to_tables.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->unsignedBigInteger('user_id')` |
| `$table->string('subject')` |
| `$table->string('priority', 24)->default('normal')` |
| `$table->string('status', 24)->default('open')` |
| `$table->timestamps()` |
| `if (! Schema::hasColumn('support_tickets', 'category')) { $table->string('category', 100)->default('general')->after('user_id')` |
| `} if (! Schema::hasColumn('support_tickets', 'description')) { $table->text('description')->nullable()->after('subject')` |
| `if (Schema::hasColumn('support_tickets', 'category')) { $table->dropColumn('category')` |
| `} if (Schema::hasColumn('support_tickets', 'description')) { $table->dropColumn('description')` |
| `$table->index(['institution_id', 'status', 'created_at'], 'idx_support_tickets_inst_status_created')` |
| `if (! Schema::hasColumn('support_tickets', 'rating')) { $table->unsignedTinyInteger('rating')->nullable()->after('status')` |
| `} if (! Schema::hasColumn('support_tickets', 'feedback')) { $table->text('feedback')->nullable()->after('rating')` |
| `if ($cols !== []) { $table->dropColumn($cols)` |

### `support_ticket_messages`

- **Created in:** `2026_07_01_000009_create_support_ticket_messages_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('support_ticket_id')->constrained('support_tickets')->cascadeOnDelete()` |
| `$table->unsignedBigInteger('user_id')` |
| `$table->text('body')` |
| `$table->timestamps()` |

### `faqs`

- **Created in:** `2026_09_01_000003_create_faqs_table.php`
- **Altered in:** `2026_11_28_100001_add_mobile_parity_columns_to_tables.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->string('category', 64)->default('general')` |
| `$table->string('question')` |
| `$table->text('answer')` |
| `$table->unsignedInteger('display_order')->default(0)` |
| `$table->boolean('is_published')->default(true)` |
| `$table->timestamps()` |
| `if (! Schema::hasColumn('faqs', 'helpful_count')) { $table->unsignedInteger('helpful_count')->default(0)->after('is_published')` |
| `} if (! Schema::hasColumn('faqs', 'not_helpful_count')) { $table->unsignedInteger('not_helpful_count')->default(0)->after('helpful_count')` |
| `if ($cols !== []) { $table->dropColumn($cols)` |

### `conversations`

- **Created in:** `2026_07_01_000010_create_conversations_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->string('type', 32)->default('direct')` |
| `$table->char('direct_pair_hash', 64)->nullable()->unique()` |
| `$table->string('title', 160)->nullable()` |
| `$table->foreignId('department_id')->nullable()->constrained('departments')->nullOnDelete()` |
| `$table->foreignId('created_by')->nullable()->constrained('users')->nullOnDelete()` |
| `$table->unsignedBigInteger('last_message_id')->nullable()` |
| `$table->dateTime('last_message_at')->nullable()` |
| `$table->timestamps()` |
| `$table->index(['institution_id', 'last_message_at'])` |

### `conversation_members`

- **Created in:** `2026_07_01_000011_create_conversation_members_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('conversation_id')->constrained('conversations')->cascadeOnDelete()` |
| `$table->foreignId('user_id')->constrained('users')->restrictOnDelete()` |
| `$table->string('role', 24)->default('member')` |
| `$table->timestamp('joined_at')` |
| `$table->timestamp('left_at')->nullable()` |
| `$table->unsignedBigInteger('last_read_message_id')->nullable()` |
| `$table->timestamp('muted_until')->nullable()` |
| `$table->timestamps()` |
| `$table->unique(['conversation_id', 'user_id'])` |
| `$table->index(['user_id', 'left_at'])` |

### `messages`

- **Created in:** `2026_07_01_000012_create_messages_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->nullable()->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('conversation_id')->constrained('conversations')->cascadeOnDelete()` |
| `$table->foreignId('sender_id')->constrained('users')->restrictOnDelete()` |
| `$table->string('client_message_id', 128)->nullable()` |
| `$table->string('message_type', 24)->default('text')` |
| `$table->text('body')->nullable()` |
| `$table->unsignedBigInteger('reply_to_message_id')->nullable()` |
| `$table->timestamp('edited_at')->nullable()` |
| `$table->timestamp('deleted_at')->nullable()` |
| `$table->timestamp('created_at')` |
| `$table->index(['conversation_id', 'id'])` |
| `$table->index(['conversation_id', 'sender_id', 'client_message_id'])` |

### `message_attachments`

- **Created in:** `2026_07_01_000013_create_message_attachments_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('message_id')->constrained('messages')->cascadeOnDelete()` |
| `$table->foreignId('media_file_id')->constrained('media_files')->restrictOnDelete()` |
| `$table->integer('sort_order')->default(0)` |
| `$table->timestamps()` |
| `$table->unique(['message_id', 'media_file_id'])` |

### `message_receipts`

- **Created in:** `2026_07_01_000014_create_message_receipts_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('message_id')->constrained('messages')->cascadeOnDelete()` |
| `$table->foreignId('user_id')->constrained('users')->cascadeOnDelete()` |
| `$table->timestamp('delivered_at')->nullable()` |
| `$table->timestamp('read_at')->nullable()` |
| `$table->unique(['message_id', 'user_id'])` |

### `message_reactions`

- **Created in:** `2026_07_01_000015_create_message_reactions_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('message_id')->constrained('messages')->cascadeOnDelete()` |
| `$table->foreignId('user_id')->constrained('users')->cascadeOnDelete()` |
| `$table->string('emoji', 32)` |
| `$table->timestamp('created_at')` |
| `$table->unique(['message_id', 'user_id', 'emoji'])` |

### `content_reports`

- **Created in:** `2026_07_01_000016_create_content_reports_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('reporter_user_id')->constrained('users')->restrictOnDelete()` |
| `$table->string('target_type', 64)` |
| `$table->string('target_id', 64)` |
| `$table->text('reason')` |
| `$table->text('details')->nullable()` |
| `$table->json('target_snapshot_json')->nullable()` |
| `$table->string('status', 24)->default('pending')` |
| `$table->string('moderation_action', 48)->nullable()` |
| `$table->foreignId('reviewed_by')->nullable()->constrained('users')->nullOnDelete()` |
| `$table->timestamp('reviewed_at')->nullable()` |
| `$table->text('review_note')->nullable()` |
| `$table->timestamps()` |
| `$table->index(['institution_id', 'status', 'created_at'])` |

### `user_blocks`

- **Created in:** `2026_07_01_000017_create_user_blocks_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('blocker_user_id')->constrained('users')->cascadeOnDelete()` |
| `$table->foreignId('blocked_user_id')->constrained('users')->cascadeOnDelete()` |
| `$table->timestamp('created_at')` |
| `$table->unique(['blocker_user_id', 'blocked_user_id'])` |
| `$table->index(['blocked_user_id', 'blocker_user_id'])` |

## 5. Community, Finance & Library

### `social_groups`

- **Created in:** `2026_08_01_000001_create_social_groups_table.php`
- **Altered in:** `2026_11_29_000007_add_audit_fixes_columns_and_indexes.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->string('name')` |
| `$table->string('slug')` |
| `$table->string('type', 24)->default('group')->after('slug')` |
| `$table->boolean('is_private')->default(false)` |
| `$table->timestamps()` |
| `$table->unique(['institution_id', 'slug'])` |
| `$table->index(['institution_id', 'type'], 'idx_social_groups_inst_type')` |

### `social_group_members`

- **Created in:** `2026_08_01_000002_create_social_group_members_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('social_group_id')->constrained('social_groups')->cascadeOnDelete()` |
| `$table->unsignedBigInteger('user_id')` |
| `$table->string('role', 24)->default('member')` |
| `$table->timestamp('created_at')->useCurrent()` |
| `$table->unique(['social_group_id', 'user_id'])` |

### `social_posts`

- **Created in:** `2026_08_01_000003_create_social_posts_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('social_group_id')->nullable()->constrained('social_groups')->cascadeOnDelete()` |
| `$table->unsignedBigInteger('author_id')` |
| `$table->text('body')` |
| `$table->string('status', 24)->default('published')` |
| `$table->timestamps()` |

### `social_comments`

- **Created in:** `2026_08_01_000004_create_social_comments_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('social_post_id')->constrained('social_posts')->cascadeOnDelete()` |
| `$table->unsignedBigInteger('author_id')` |
| `$table->text('body')` |
| `$table->timestamps()` |

### `social_reactions`

- **Created in:** `2026_08_01_000005_create_social_reactions_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('social_post_id')->constrained('social_posts')->cascadeOnDelete()` |
| `$table->unsignedBigInteger('user_id')` |
| `$table->string('type', 16)` |
| `$table->timestamp('created_at')->useCurrent()` |
| `$table->unique(['social_post_id', 'user_id'])` |

### `social_post_saves`

- **Created in:** `2026_09_01_000007_create_social_post_saves_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->foreignId('social_post_id')->constrained('social_posts')->cascadeOnDelete()` |
| `$table->unsignedBigInteger('user_id')` |
| `$table->timestamp('created_at')->useCurrent()` |
| `$table->unique(['social_post_id', 'user_id'])` |

### `authors`

- **Created in:** `2026_08_01_000006_create_authors_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->string('name')` |
| `$table->timestamps()` |

### `books`

- **Created in:** `2026_08_01_000007_create_books_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->string('isbn', 32)->nullable()` |
| `$table->string('title')` |
| `$table->unsignedInteger('total_copies')->default(1)` |
| `$table->unsignedInteger('available_copies')->default(1)` |
| `$table->timestamps()` |

### `book_authors`

- **Created in:** `2026_08_01_000008_create_book_authors_table.php`

| Statement / Definition |
| --- |
| `$table->foreignId('book_id')->constrained('books')->cascadeOnDelete()` |
| `$table->foreignId('author_id')->constrained('authors')->restrictOnDelete()` |
| `$table->primary(['book_id', 'author_id'])` |

### `book_copies`

- **Created in:** `2026_08_01_000009_create_book_copies_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('book_id')->constrained('books')->restrictOnDelete()` |
| `$table->string('barcode', 64)->unique()` |
| `$table->string('status', 24)->default('available')` |
| `$table->timestamps()` |

### `book_loans`

- **Created in:** `2026_08_01_000010_create_book_loans_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('book_copy_id')->constrained('book_copies')->restrictOnDelete()` |
| `$table->unsignedBigInteger('user_id')` |
| `$table->timestamp('borrowed_at')->useCurrent()` |
| `$table->timestamp('due_at')->useCurrent()` |
| `$table->timestamp('returned_at')->nullable()` |
| `$table->string('status', 24)->default('active')` |
| `$table->timestamps()` |

### `book_reservations`

- **Created in:** `2026_09_01_000004_create_book_reservations_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('book_id')->constrained('books')->cascadeOnDelete()` |
| `$table->unsignedBigInteger('user_id')` |
| `$table->string('status', 24)->default('reserved')` |
| `$table->timestamp('expires_at')` |
| `$table->timestamps()` |
| `$table->index(['institution_id', 'user_id'])` |

### `fee_types`

- **Created in:** `2026_08_01_000011_create_fee_types_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->string('code', 32)` |
| `$table->string('name')` |
| `$table->decimal('default_amount', 12, 2)` |
| `$table->timestamps()` |
| `$table->unique(['institution_id', 'code'])` |

### `student_fee_assessments`

- **Created in:** `2026_08_01_000012_create_student_fee_assessments_table.php`
- **Altered in:** `2026_11_28_000001_add_composite_performance_indexes.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->unsignedBigInteger('student_id')` |
| `$table->foreignId('fee_type_id')->constrained('fee_types')->restrictOnDelete()` |
| `$table->decimal('total_amount', 12, 2)` |
| `$table->decimal('paid_amount', 12, 2)->default(0.00)` |
| `$table->char('currency', 3)->default('EGP')` |
| `$table->string('status', 24)->default('unpaid')` |
| `$table->date('due_date')->nullable()` |
| `$table->timestamps()` |
| `$table->index(['institution_id', 'student_id', 'status'], 'idx_fee_assessments_inst_student_status')` |

### `payment_intents`

- **Created in:** `2026_08_01_000013_create_payment_intents_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('assessment_id')->constrained('student_fee_assessments')->restrictOnDelete()` |
| `$table->unsignedBigInteger('user_id')` |
| `$table->string('provider', 32)` |
| `$table->string('provider_intent_id', 128)->nullable()` |
| `$table->string('idempotency_key', 128)->unique()` |
| `$table->decimal('amount', 12, 2)` |
| `$table->char('currency', 3)->default('EGP')` |
| `$table->string('status', 24)->default('pending')` |
| `$table->string('client_secret', 255)->nullable()` |
| `$table->timestamps()` |

### `payment_transactions`

- **Created in:** `2026_08_01_000014_create_payment_transactions_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('payment_intent_id')->constrained('payment_intents')->restrictOnDelete()` |
| `$table->string('provider_transaction_id', 128)->unique()` |
| `$table->decimal('amount', 12, 2)` |
| `$table->char('currency', 3)->default('EGP')` |
| `$table->string('type', 24)->default('charge')` |
| `$table->string('status', 24)->default('succeeded')` |
| `$table->timestamp('created_at')->useCurrent()` |

### `payment_webhook_events`

- **Created in:** `2026_08_01_000015_create_payment_webhook_events_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->string('provider', 32)` |
| `$table->string('provider_event_id', 128)` |
| `$table->json('payload_json')` |
| `$table->timestamp('processed_at')->useCurrent()` |
| `$table->unique(['provider', 'provider_event_id'])` |

### `refunds`

- **Created in:** `2026_08_01_000016_create_refunds_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->foreignId('payment_transaction_id')->constrained('payment_transactions')->restrictOnDelete()` |
| `$table->decimal('amount', 12, 2)` |
| `$table->text('reason')` |
| `$table->string('status', 24)->default('pending')` |
| `$table->unsignedBigInteger('requested_by')` |
| `$table->timestamps()` |

### `financial_holds`

- **Created in:** `2026_08_01_000017_create_financial_holds_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete()` |
| `$table->unsignedBigInteger('student_id')` |
| `$table->text('reason')` |
| `$table->boolean('is_active')->default(true)` |
| `$table->timestamps()` |

## 6. Platform, Event Sourcing & Core

### `idempotency_keys`

- **Created in:** `2026_01_01_000001_create_idempotency_keys_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('key_hash', 64)->unique()` |
| `$table->char('request_fingerprint', 64)` |
| `$table->smallInteger('response_status')` |
| `$table->json('response_body')->nullable()` |
| `$table->timestamp('expires_at')` |
| `$table->timestamps()` |

### `outbox_events`

- **Created in:** `2026_01_01_000002_create_outbox_events_table.php`
- **Altered in:** `2026_11_28_000001_add_composite_performance_indexes.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('event_id', 26)->unique()` |
| `$table->string('aggregate_type')` |
| `$table->string('aggregate_id')` |
| `$table->string('event_type')` |
| `$table->json('payload')` |
| `$table->timestamp('available_at')` |
| `$table->timestamp('published_at')->nullable()` |
| `$table->timestamp('failed_at')->nullable()` |
| `$table->unsignedTinyInteger('attempts')->default(0)` |
| `$table->text('last_error')->nullable()` |
| `$table->timestamps()` |
| `$table->index(['published_at', 'failed_at', 'available_at', 'id'], 'outbox_events_poll_idx')` |
| `$table->index(['published_at', 'failed_at', 'created_at'], 'idx_outbox_events_relay')` |

### `domain_events`

- **Created in:** `2026_11_29_000001_create_domain_events_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('event_id', 26)->unique()` |
| `$table->string('stream_name', 100)` |
| `$table->string('stream_id', 64)` |
| `$table->string('event_type', 120)` |
| `$table->unsignedInteger('version')->default(1)` |
| `$table->unsignedBigInteger('institution_id')->nullable()` |
| `$table->unsignedBigInteger('actor_id')->nullable()` |
| `$table->string('actor_type', 40)->nullable()` |
| `$table->string('request_id', 64)->nullable()` |
| `$table->string('message', 500)` |
| `$table->json('payload')` |
| `$table->json('metadata')->nullable()` |
| `$table->timestamp('occurred_at', 6)->useCurrent()` |
| `$table->index(['stream_name', 'stream_id', 'version'], 'idx_domain_events_stream')` |
| `$table->index(['institution_id', 'occurred_at'], 'idx_domain_events_tenant_time')` |
| `$table->index(['event_type', 'occurred_at'], 'idx_domain_events_type_time')` |
| `$table->index(['actor_id', 'occurred_at'], 'idx_domain_events_actor_time')` |
| `$table->index('request_id', 'idx_domain_events_request_id')` |

### `processed_events`

- **Created in:** `2026_11_29_000002_create_processed_events_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('event_id', 26)` |
| `$table->string('consumer', 120)` |
| `$table->timestamp('processed_at')->useCurrent()` |
| `$table->unique(['event_id', 'consumer'], 'processed_events_unique')` |

### `event_deliveries`

- **Created in:** `2026_11_29_000003_create_event_deliveries_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('event_id', 26)` |
| `$table->string('consumer', 120)` |
| `$table->string('status', 20)->default('pending')` |
| `$table->unsignedTinyInteger('attempts')->default(0)` |
| `$table->timestamp('available_at')->useCurrent()` |
| `$table->timestamp('processed_at')->nullable()` |
| `$table->text('last_error')->nullable()` |
| `$table->timestamps()` |
| `$table->unique(['event_id', 'consumer'], 'event_deliveries_unique')` |
| `$table->index(['status', 'available_at', 'id'], 'event_deliveries_poll_idx')` |

### `audit_logs`

- **Created in:** `2026_01_01_000003_create_audit_logs_table.php`
- **Altered in:** `2026_11_28_000001_add_composite_performance_indexes.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->unsignedBigInteger('institution_id')->nullable()` |
| `$table->unsignedBigInteger('actor_id')->nullable()` |
| `$table->string('action')` |
| `$table->string('subject_type')` |
| `$table->string('subject_id')` |
| `$table->json('metadata_json')->nullable()` |
| `$table->string('ip_address', 45)->nullable()` |
| `$table->timestamp('created_at')->useCurrent()` |
| `$table->index(['institution_id', 'created_at'], 'idx_audit_logs_inst_created')` |
| `$table->index(['actor_id', 'created_at'], 'idx_audit_logs_actor_created')` |
| `$table->dropIndex('idx_audit_logs_inst_created')` |
| `$table->dropIndex('idx_audit_logs_actor_created')` |

### `platform_settings`

- **Created in:** `2026_01_01_000004_create_platform_settings_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->unsignedBigInteger('institution_id')->nullable()` |
| `$table->string('key', 120)` |
| `$table->json('value_json')` |
| `$table->boolean('is_public')->default(false)` |
| `$table->timestamps()` |
| `$table->unique(['institution_id', 'key'])` |

### `media_files`

- **Created in:** `2026_01_01_000005_create_media_files_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->unsignedBigInteger('institution_id')->nullable()` |
| `$table->unsignedBigInteger('uploaded_by')->nullable()` |
| `$table->string('disk', 32)` |
| `$table->string('object_key', 512)` |
| `$table->string('original_name', 255)` |
| `$table->string('mime_type', 127)` |
| `$table->unsignedBigInteger('size_bytes')` |
| `$table->string('scan_status', 24)->default('pending')` |
| `$table->timestamps()` |

### `security_incidents`

- **Created in:** `2026_07_15_000001_create_security_incidents_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->char('public_id', 26)->unique()` |
| `$table->unsignedBigInteger('institution_id')->nullable()->index()` |
| `$table->unsignedBigInteger('user_id')->nullable()->index()` |
| `$table->string('incident_type', 64)->index()` |
| `$table->string('severity', 24)->default('medium')->index()` |
| `$table->json('metadata_json')->nullable()` |
| `$table->string('ip_address', 45)->nullable()` |
| `$table->timestamp('created_at')->useCurrent()->index()` |

### `cache`

- **Created in:** `0001_01_01_000001_create_cache_table.php`

| Statement / Definition |
| --- |
| `$table->string('key')->primary()` |
| `$table->mediumText('value')` |
| `$table->bigInteger('expiration')->index()` |

### `cache_locks`

- **Created in:** `0001_01_01_000001_create_cache_table.php`

| Statement / Definition |
| --- |
| `$table->string('key')->primary()` |
| `$table->string('owner')` |
| `$table->bigInteger('expiration')->index()` |

### `jobs`

- **Created in:** `0001_01_01_000002_create_jobs_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->string('queue')->index()` |
| `$table->longText('payload')` |
| `$table->unsignedSmallInteger('attempts')` |
| `$table->unsignedInteger('reserved_at')->nullable()` |
| `$table->unsignedInteger('available_at')` |
| `$table->unsignedInteger('created_at')` |

### `job_batches`

- **Created in:** `0001_01_01_000002_create_jobs_table.php`

| Statement / Definition |
| --- |
| `$table->string('id')->primary()` |
| `$table->string('name')` |
| `$table->integer('total_jobs')` |
| `$table->integer('pending_jobs')` |
| `$table->integer('failed_jobs')` |
| `$table->longText('failed_job_ids')` |
| `$table->mediumText('options')->nullable()` |
| `$table->integer('cancelled_at')->nullable()` |
| `$table->integer('created_at')` |
| `$table->integer('finished_at')->nullable()` |

### `failed_jobs`

- **Created in:** `0001_01_01_000002_create_jobs_table.php`

| Statement / Definition |
| --- |
| `$table->id()` |
| `$table->string('uuid')->unique()` |
| `$table->string('connection')` |
| `$table->string('queue')` |
| `$table->longText('payload')` |
| `$table->longText('exception')` |
| `$table->timestamp('failed_at')->useCurrent()` |
| `$table->index(['connection', 'queue', 'failed_at'])` |

### `password_reset_tokens`

- **Created in:** `0001_01_01_000000_create_users_table.php`

| Statement / Definition |
| --- |
| `$table->string('email')->primary()` |
| `$table->string('token')` |
| `$table->timestamp('created_at')->nullable()` |

### `sessions`

- **Created in:** `0001_01_01_000000_create_users_table.php`

| Statement / Definition |
| --- |
| `$table->string('id')->primary()` |
| `$table->foreignId('user_id')->nullable()->index()` |
| `$table->string('ip_address', 45)->nullable()` |
| `$table->text('user_agent')->nullable()` |
| `$table->longText('payload')` |
| `$table->integer('last_activity')->index()` |

