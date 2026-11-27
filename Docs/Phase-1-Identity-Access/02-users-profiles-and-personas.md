# Task 02 — Users, Profiles, Students, Employees & Bulk Imports

**Module:** `App\Modules\Identity`  
**Tables:** `users`, `profiles`, `students`, `employees`, `user_imports` (supporting operational table)  
**Endpoints (10):** `GET /users`, `POST /users`, `GET /users/{userId}`, `PATCH /users/{userId}`, `PATCH /users/{userId}/status`, `POST /users/imports`, `GET /users/imports/{importId}`, `PATCH /me/profile`, `POST /me/avatar`, `PATCH /me/preferences`  
**Dependencies:** Task 01 (`institutions`, `campuses`), Task 04 (`roles`, `user_role_assignments` for role assignment on user creation)

---

## 1. Purpose

Model the core identity (`users`), personal preferences (`profiles`), and academic/staff personas (`students`, `employees`) cleanly without hard-coding a single `user_type` column. A single user may hold both student and employee records (e.g., a graduate student who is also a `teaching_assistant`) and multiple role assignments.

---

## 2. Database Migrations

> **Cross-Phase Foreign Key Note:**  
> `faculties`, `departments`, `programs`, `academic_levels`, and `academic_cohorts` are created in **Phase 2**, and `media_files` is created in the **Files** foundation/later phase. In Phase 1, columns referencing those tables (`avatar_media_id`, `faculty_id`, `department_id`, `program_id`, `academic_cohort_id`, `current_level_id`) are created as `BIGINT UNSIGNED NULL` (or non-null where required on `students` once Phase 2 runs — see note below) **with indexes**, and their `FOREIGN KEY` constraints are added via `ALTER TABLE` migrations in Phase 2 (and Files module setup). On `students`, `faculty_id`, `department_id`, and `program_id` are nullable during Phase 1 bootstrap/tests or populated with Phase 2 IDs once Phase 2 is seeded.

### 2.1 Migration: `2026_01_01_100003_create_users_table.php` (Replaces Laravel default stub)

**Engine / Charset:** `InnoDB` / `utf8mb4` / `utf8mb4_unicode_ci`

| Column | Type | Nullable | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | No | Auto-increment | Primary Key |
| `public_id` | `CHAR(26)` | No | — | `UNIQUE` (`uk_users_public_id`); ULID |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions(id)` `ON DELETE RESTRICT` |
| `name` | `VARCHAR(180)` | No | — | Full display name |
| `email` | `VARCHAR(255)` | No | — | User-entered email |
| `normalized_email` | `VARCHAR(255)` | No | — | Lowercased, trimmed canonical email |
| `phone` | `VARCHAR(32)` | Yes | `NULL` | E.164 normalized phone when provided |
| `password` | `VARCHAR(255)` | No | — | Argon2id / bcrypt hash; never serialized |
| `email_verified_at` | `TIMESTAMP` | Yes | `NULL` | UTC |
| `phone_verified_at` | `TIMESTAMP` | Yes | `NULL` | UTC |
| `avatar_media_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Indexed; FK to `media_files(id)` added when Files table is migrated |
| `status` | `VARCHAR(32)` | No | `'pending_verification'` | Enum: `pending_verification`, `active`, `suspended`, `deactivated` |
| `failed_login_attempts` | `SMALLINT UNSIGNED` | No | `0` | Reset to `0` on successful login |
| `locked_until` | `TIMESTAMP` | Yes | `NULL` | UTC lockout expiration for brute-force protection |
| `password_changed_at` | `TIMESTAMP` | Yes | `NULL` | UTC |
| `tokens_invalid_before` | `TIMESTAMP` | Yes | `NULL` | UTC revocation watermark invalidating older access JWTs (`iat <= tokens_invalid_before`) |
| `last_login_at` | `TIMESTAMP` | Yes | `NULL` | UTC |
| `created_at` | `TIMESTAMP` | Yes | `NULL` | UTC |
| `updated_at` | `TIMESTAMP` | Yes | `NULL` | UTC |

*(Also include Laravel's `password_reset_tokens` table in a dedicated or same Phase 0/1 migration: `email VARCHAR(255) PRIMARY KEY`, `token VARCHAR(255)`, `created_at TIMESTAMP NULL` — or keyed by `(institution_id, normalized_email)` for multi-institution safety! Making `password_reset_tokens` keyed by `(institution_id, email)` with `INDEX(created_at)` prevents cross-institution collisions.)*

**Indexes & Constraints on `users`:**
- `PRIMARY KEY (id)`
- `UNIQUE uk_users_public_id (public_id)`
- `UNIQUE uk_users_inst_normalized_email (institution_id, normalized_email)`
- `INDEX idx_users_inst_status (institution_id, status)`
- `INDEX idx_users_inst_name (institution_id, name(64))`
- `INDEX idx_users_avatar_media (avatar_media_id)`
- `CONSTRAINT fk_users_institution FOREIGN KEY (institution_id) REFERENCES institutions(id) ON DELETE RESTRICT ON UPDATE CASCADE`

---

### 2.2 Migration: `2026_01_01_100004_create_profiles_table.php`

**Engine / Charset:** `InnoDB` / `utf8mb4` / `utf8mb4_unicode_ci`

| Column | Type | Nullable | Default | Constraints / Notes |
|---|---|---|---|---|
| `user_id` | `BIGINT UNSIGNED` | No | — | `PRIMARY KEY`, FK → `users(id)` `ON DELETE CASCADE` |
| `preferred_locale` | `VARCHAR(16)` | No | `'en'` | `en`, `ar` |
| `timezone` | `VARCHAR(64)` | Yes | `NULL` | IANA timezone override; falls back to campus/institution timezone |
| `date_of_birth` | `DATE` | Yes | `NULL` | Collected only when operationally justified; hidden by default in non-self/non-admin views |
| `gender` | `VARCHAR(24)` | Yes | `NULL` | Enum: `male`, `female`, `prefer_not_to_say` |
| `address_line_1` | `VARCHAR(255)` | Yes | `NULL` | Private field |
| `city` | `VARCHAR(100)` | Yes | `NULL` | Private field |
| `country_code` | `CHAR(2)` | Yes | `NULL` | ISO 3166-1 alpha-2 |
| `bio` | `TEXT` | Yes | `NULL` | Max 500 chars validated at request layer |
| `privacy_settings_json` | `JSON` | Yes | `NULL` | e.g., `{"show_email": false, "show_phone": false, "show_bio": true}` |
| `created_at` | `TIMESTAMP` | Yes | `NULL` | UTC |
| `updated_at` | `TIMESTAMP` | Yes | `NULL` | UTC |

**Constraints:**
- `PRIMARY KEY (user_id)`
- `CONSTRAINT fk_profiles_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE ON UPDATE CASCADE`

---

### 2.3 Migration: `2026_01_01_100005_create_students_table.php`

**Engine / Charset:** `InnoDB` / `utf8mb4` / `utf8mb4_unicode_ci`

| Column | Type | Nullable | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | No | Auto-increment | Primary Key |
| `public_id` | `CHAR(26)` | No | — | `UNIQUE` (`uk_students_public_id`); ULID |
| `user_id` | `BIGINT UNSIGNED` | No | — | `UNIQUE` (`uk_students_user_id`), FK → `users(id)` `ON DELETE RESTRICT` |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions(id)` `ON DELETE RESTRICT` |
| `student_number` | `VARCHAR(64)` | No | — | University student ID (e.g. `2026-001425`) |
| `campus_id` | `BIGINT UNSIGNED` | No | — | FK → `campuses(id)` `ON DELETE RESTRICT` |
| `faculty_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Indexed; FK → `faculties(id)` added in Phase 2 |
| `department_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Indexed; FK → `departments(id)` added in Phase 2 |
| `program_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Indexed; FK → `programs(id)` added in Phase 2 |
| `academic_cohort_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Indexed; FK → `academic_cohorts(id)` added in Phase 2 |
| `current_level_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Indexed; FK → `academic_levels(id)` added in Phase 2 |
| `admission_date` | `DATE` | No | — | Official admission date |
| `status` | `VARCHAR(32)` | No | `'active'` | Enum: `active`, `on_leave`, `suspended`, `graduated`, `withdrawn`, `dismissed` |
| `created_at` | `TIMESTAMP` | Yes | `NULL` | UTC |
| `updated_at` | `TIMESTAMP` | Yes | `NULL` | UTC |

**Indexes & Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uk_students_public_id (public_id)`
- `UNIQUE uk_students_user_id (user_id)`
- `UNIQUE uk_students_inst_number (institution_id, student_number)`
- `INDEX idx_students_inst_campus_status (institution_id, campus_id, status)`
- `INDEX idx_students_faculty_dept (faculty_id, department_id)`
- `INDEX idx_students_program_level (program_id, current_level_id)`
- `INDEX idx_students_cohort (academic_cohort_id)`
- `CONSTRAINT fk_students_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE CASCADE`
- `CONSTRAINT fk_students_institution FOREIGN KEY (institution_id) REFERENCES institutions(id) ON DELETE RESTRICT ON UPDATE CASCADE`
- `CONSTRAINT fk_students_campus FOREIGN KEY (campus_id) REFERENCES campuses(id) ON DELETE RESTRICT ON UPDATE CASCADE`

---

### 2.4 Migration: `2026_01_01_100006_create_employees_table.php`

**Engine / Charset:** `InnoDB` / `utf8mb4` / `utf8mb4_unicode_ci`

| Column | Type | Nullable | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | No | Auto-increment | Primary Key |
| `public_id` | `CHAR(26)` | No | — | `UNIQUE` (`uk_employees_public_id`); ULID |
| `user_id` | `BIGINT UNSIGNED` | No | — | `UNIQUE` (`uk_employees_user_id`), FK → `users(id)` `ON DELETE RESTRICT` |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions(id)` `ON DELETE RESTRICT` |
| `employee_number` | `VARCHAR(64)` | No | — | Staff/HR identifier |
| `campus_id` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `campuses(id)` `ON DELETE RESTRICT` (nullable for institution-wide staff) |
| `faculty_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Indexed; FK → `faculties(id)` added in Phase 2 |
| `department_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Indexed; FK → `departments(id)` added in Phase 2 |
| `employment_status` | `VARCHAR(32)` | No | `'active'` | Enum: `active`, `on_leave`, `suspended`, `terminated`, `retired` |
| `job_title` | `VARCHAR(120)` | No | — | e.g., `Associate Professor`, `Student Affairs Officer` |
| `hire_date` | `DATE` | Yes | `NULL` | Optional hire date |
| `created_at` | `TIMESTAMP` | Yes | `NULL` | UTC |
| `updated_at` | `TIMESTAMP` | Yes | `NULL` | UTC |

**Indexes & Constraints:**
- `PRIMARY KEY (id)`
- `UNIQUE uk_employees_public_id (public_id)`
- `UNIQUE uk_employees_user_id (user_id)`
- `UNIQUE uk_employees_inst_number (institution_id, employee_number)`
- `INDEX idx_employees_inst_status (institution_id, employment_status)`
- `INDEX idx_employees_campus_faculty_dept (campus_id, faculty_id, department_id)`
- `CONSTRAINT fk_employees_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT ON UPDATE CASCADE`
- `CONSTRAINT fk_employees_institution FOREIGN KEY (institution_id) REFERENCES institutions(id) ON DELETE RESTRICT ON UPDATE CASCADE`
- `CONSTRAINT fk_employees_campus FOREIGN KEY (campus_id) REFERENCES campuses(id) ON DELETE RESTRICT ON UPDATE CASCADE`

---

### 2.5 Supporting Migration: `2026_01_01_100014_create_user_imports_table.php`

Tracks asynchronous CSV bulk user imports (`POST /users/imports`, `GET /users/imports/{importId}`).

| Column | Type | Nullable | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | No | Auto-increment | Primary Key |
| `public_id` | `CHAR(26)` | No | — | `UNIQUE` (`uk_user_imports_public_id`); ULID |
| `institution_id` | `BIGINT UNSIGNED` | No | — | FK → `institutions(id)` `ON DELETE RESTRICT` |
| `uploaded_by` | `BIGINT UNSIGNED` | No | — | FK → `users(id)` `ON DELETE RESTRICT` |
| `source_disk` | `VARCHAR(32)` | No | `'private'` | Storage disk name |
| `source_object_key` | `VARCHAR(512)` | No | — | Internal private object key; never exposed raw |
| `error_report_key` | `VARCHAR(512)` | Yes | `NULL` | Generated CSV report of failed rows |
| `idempotency_key` | `VARCHAR(128)` | Yes | `NULL` | Prevents duplicate import dispatch on retry |
| `status` | `VARCHAR(32)` | No | `'queued'` | Enum: `queued`, `processing`, `completed`, `completed_with_errors`, `failed` |
| `total_rows` | `INT UNSIGNED` | No | `0` | Total data rows parsed |
| `processed_rows` | `INT UNSIGNED` | No | `0` | Rows attempted |
| `succeeded_rows` | `INT UNSIGNED` | No | `0` | Rows created/updated |
| `failed_rows` | `INT UNSIGNED` | No | `0` | Rows rejected with validation error |
| `started_at` | `TIMESTAMP` | Yes | `NULL` | UTC |
| `finished_at` | `TIMESTAMP` | Yes | `NULL` | UTC |
| `created_at` | `TIMESTAMP` | Yes | `NULL` | UTC |
| `updated_at` | `TIMESTAMP` | Yes | `NULL` | UTC |

**Indexes & Constraints:**
- `UNIQUE uk_user_imports_public_id (public_id)`
- `UNIQUE uk_user_imports_inst_idempotency (institution_id, idempotency_key)`
- `INDEX idx_user_imports_inst_status (institution_id, status, created_at)`

---

## 3. Enums & Models

### 3.1 Enums (`App\Modules\Identity\Domain\Enums`)
- **`UserStatus`:** `PendingVerification = 'pending_verification'`, `Active = 'active'`, `Suspended = 'suspended'`, `Deactivated = 'deactivated'`
- **`StudentStatus`:** `Active = 'active'`, `OnLeave = 'on_leave'`, `Suspended = 'suspended'`, `Graduated = 'graduated'`, `Withdrawn = 'withdrawn'`, `Dismissed = 'dismissed'`
- **`EmploymentStatus`:** `Active = 'active'`, `OnLeave = 'on_leave'`, `Suspended = 'suspended'`, `Terminated = 'terminated'`, `Retired = 'retired'`
- **`Gender`:** `Male = 'male'`, `Female = 'female'`, `PreferNotToSay = 'prefer_not_to_say'`
- **`ImportStatus`:** `Queued = 'queued'`, `Processing = 'processing'`, `Completed = 'completed'`, `CompletedWithErrors = 'completed_with_errors'`, `Failed = 'failed'`

### 3.2 Model: `User` (`App\Modules\Identity\Domain\Models\User`)
- **Extends:** `Illuminate\Foundation\Auth\User` (implements `Authenticatable`)
- **Traits:** `HasFactory`, `HasPublicId`, `ScopedToInstitution`
- **`$fillable`:** `['institution_id', 'name', 'email', 'normalized_email', 'phone', 'password', 'status', 'avatar_media_id']` (note: `failed_login_attempts`, `locked_until`, `email_verified_at` are **never** `$fillable` — mutated explicitly via service methods)
- **`$hidden`:** `['id', 'password', 'normalized_email', 'failed_login_attempts', 'locked_until']`
- **`$casts`:**
  - `status` => `UserStatus::class`
  - `password` => `'hashed'`
  - `email_verified_at` => `'immutable_datetime'`
  - `phone_verified_at` => `'immutable_datetime'`
  - `locked_until` => `'immutable_datetime'`
  - `password_changed_at` => `'immutable_datetime'`
  - `last_login_at` => `'immutable_datetime'`
- **Relationships:**
  - `institution(): BelongsTo` → `Institution::class`
  - `profile(): HasOne` → `Profile::class` (`user_id`)
  - `student(): HasOne` → `Student::class` (`user_id`)
  - `employee(): HasOne` → `Employee::class` (`user_id`)
  - `roleAssignments(): HasMany` → `UserRoleAssignment::class`
  - `activeRoleAssignments(): HasMany` → `UserRoleAssignment::class` constrained with `->active()`
  - `devices(): HasMany` → `UserDevice::class`
  - `refreshTokens(): HasMany` → `RefreshToken::class`
  - `loginAudits(): HasMany` → `LoginAudit::class`
- **Required Model Scopes:**
  - `scopeActive(Builder $query): Builder` → `where('status', UserStatus::Active)`
  - `scopeForInstitution(Builder $query, int $institutionId): Builder` (via `ScopedToInstitution`)
  - `scopeWithRole(Builder $query, string $roleCode, ?string $scopeType = null, ?int $scopeId = null): Builder`:
    ```php
    $query->whereHas('roleAssignments', function (Builder $q) use ($roleCode, $scopeType, $scopeId): void {
        $q->active()
          ->whereHas('role', fn (Builder $rq) => $rq->where('code', $roleCode))
          ->when($scopeType !== null, fn (Builder $sq) => $sq->where('scope_type', $scopeType))
          ->when($scopeId !== null, fn (Builder $sq) => $sq->where('scope_id', $scopeId));
    });
    ```
  - `scopeInDepartment(Builder $query, int $departmentId): Builder` (matches `student.department_id` OR `employee.department_id`)
  - `scopeInFaculty(Builder $query, int $facultyId): Builder` (matches `student.faculty_id` OR `employee.faculty_id`)

### 3.3 Model: `Profile`
- Primary key: `user_id`, `$incrementing = false`.
- **`$fillable`:** `['user_id', 'preferred_locale', 'timezone', 'date_of_birth', 'gender', 'address_line_1', 'city', 'country_code', 'bio', 'privacy_settings_json']`
- **`$casts`:** `date_of_birth => 'date'`, `gender => Gender::class`, `privacy_settings_json => 'array'`
- Relationship: `user(): BelongsTo`

### 3.4 Model: `Student`
- **Traits:** `HasFactory`, `HasPublicId`, `ScopedToInstitution`
- **`$fillable`:** `['user_id', 'institution_id', 'student_number', 'campus_id', 'faculty_id', 'department_id', 'program_id', 'academic_cohort_id', 'current_level_id', 'admission_date', 'status']`
- **`$casts`:** `admission_date => 'date'`, `status => StudentStatus::class`
- **Scopes:** `scopeActive()` (`status = StudentStatus::Active`), `scopeForInstitution()`
- **Relationships:** `user(): BelongsTo`, `institution(): BelongsTo`, `campus(): BelongsTo` (Phase 2 adds `faculty()`, `department()`, `program()`, `academicCohort()`, `currentLevel()`)

### 3.5 Model: `Employee`
- **Traits:** `HasFactory`, `HasPublicId`, `ScopedToInstitution`
- **`$fillable`:** `['user_id', 'institution_id', 'employee_number', 'campus_id', 'faculty_id', 'department_id', 'employment_status', 'job_title', 'hire_date']`
- **`$casts`:** `employment_status => EmploymentStatus::class`, `hire_date => 'date'`
- **Scopes:** `scopeActive()` (`employment_status = EmploymentStatus::Active`), `scopeForInstitution()`
- **Relationships:** `user(): BelongsTo`, `institution(): BelongsTo`, `campus(): BelongsTo`

---

## 4. Application Services & Background Jobs

### 4.1 `UserManagementService`
- **Email Normalization Helper:** `normalizeEmail(string $email): string` → `mb_strtolower(trim($email), 'UTF-8')`.
- **`listUsers(User $actor, array $filters, int $perPage = 20): LengthAwarePaginator`**
  1. Resolve actor's visible scope via `OrganizationalScopeService::applyVisibilityScope($query, $actor)`.
  2. Apply allowlisted filters only: `status`, `role`, `campus_id` (public ULID resolved to internal ID), `faculty_id`, `department_id`, `persona` (`student` | `employee`), `search` (prefix/like on `name`, `normalized_email`, `student.student_number`, `employee.employee_number`).
  3. Apply allowlisted sort (`name`, `created_at`, `last_login_at`, default `-created_at`).
  4. Eager load `['profile', 'student.campus', 'employee.campus', 'activeRoleAssignments.role']` to prevent N+1 queries.
- **`createUser(array $data, User $actor): User`**
  1. Inside `DB::transaction`:
     - Normalize email; verify `(institution_id, normalized_email)` uniqueness (`409 EMAIL_ALREADY_EXISTS`).
     - Create `User` with `status = $data['status'] ?? UserStatus::Active` (admin-provisioned users default to `active` or `pending_verification` per option), hashed random/temporary password if omitted.
     - Create default `Profile` row (`preferred_locale` from institution default).
     - If `student` payload provided: verify `campus_id` belongs to same `institution_id`, verify `(institution_id, student_number)` uniqueness, create `Student`.
     - If `employee` payload provided: verify `campus_id` belongs to same `institution_id`, verify `(institution_id, employee_number)` uniqueness, create `Employee`.
     - If `role_assignments` provided: delegate to `RbacService::assignRole()` (which enforces anti-escalation & org scope).
     - Record `AuditLogger` event (`user.created`) + `OutboxWriter` event (`UserRegistered`).
  2. Return loaded `User`.
- **`updateUser(User $target, array $data, User $actor): User`**
  1. Verify actor's policy scope covers `$target`.
  2. Inside `DB::transaction`: capture `$before`, update allowed fields (`name`, `phone`, `email` — if email changes, reset `email_verified_at = null` and check uniqueness), update student/employee sub-records if authorized, write `AuditLogger` (`user.updated`).
- **`changeStatus(User $target, UserStatus $newStatus, string $reason, User $actor): User`**
  1. Prevent self-suspension/self-deactivation (`422 CANNOT_CHANGE_OWN_STATUS`).
  2. Validate state transition matrix:
     - `pending_verification` → `active` | `suspended` | `deactivated`
     - `active` → `suspended` | `deactivated`
     - `suspended` → `active` | `deactivated`
     - `deactivated` → `active` (reactivation requires `university_admin` / `super_admin` + reason)
  3. Inside `DB::transaction`: update `status`, write `AuditLogger` (`user.status_changed`, `reason`, `before`, `after`), and if transitioning to `suspended` or `deactivated`, invoke `AuthService::revokeAllSessionsForUser($target, TokenRevocationReason::AccountSuspended)` + `JwtBlacklistService::invalidateUserTokensBefore($target->id, now())`!

### 4.2 `ProfileService`
- **`updateProfile(User $user, array $data): User`**
  - Updates `users.name` / `users.phone` (if changed, clears `phone_verified_at`) and `profiles` fields (`date_of_birth`, `gender`, `address_line_1`, `city`, `country_code`, `bio`) inside `DB::transaction`.
- **`updatePreferences(User $user, array $data): Profile`**
  - Updates `preferred_locale`, `timezone`, and merges validated keys in `privacy_settings_json` (`show_email`, `show_phone`, `show_bio`).
- **`updateAvatar(User $user, UploadedFile $file): User`**
  - Validates actual MIME via `finfo` (`image/jpeg`, `image/png`, `image/webp` only, max 5 MB; rejects SVG/HTML/polyglot files).
  - Delegates private/processed avatar storage to `MediaStorageContract::storeAvatar($user, $file)` and updates `$user->avatar_media_id`.

### 4.3 `UserImportService` & `ProcessUserImportJob`
- **`dispatchImport(UploadedFile $csvFile, ?string $idempotencyKey, User $actor): UserImport`**
  1. Check `(institution_id, idempotency_key)` if provided: if existing import found, return existing `UserImport` (`200`/`202` idempotent response).
  2. Validate actual MIME (`text/csv`, `text/plain`) and max file size (10 MB, max 10,000 rows).
  3. Store CSV on `private` disk under `imports/{institution_public_id}/{ulid}.csv`.
  4. Create `UserImport` (`status = queued`), dispatch `ProcessUserImportJob($import->id)` onto the `imports` queue.
- **`ProcessUserImportJob` (`ShouldQueue`, `$tries = 3`, `$backoff = [30, 120, 300]`):**
  1. Bind `TenantContext` for `$import->institution_id`.
  2. Atomically claim job (`status = queued` → `processing`, `started_at = now()`).
  3. Stream CSV in chunks of `100` rows (using `League\Csv` or `SplFileObject`) to keep memory flat.
  4. For each row: validate email, name, persona (`student`/`employee`), campus code, role code, and uniqueness. Wrap each row in a savepoint/transaction so one bad row does not abort valid rows; skip already-imported `(institution_id, normalized_email)` cleanly or record row-level error (`row_number`, `email`, `error_code`, `message`).
  5. Write any row errors to `imports/{institution_public_id}/{public_id}_errors.csv` on `private` disk.
  6. Update `UserImport` counters and final status (`completed`, `completed_with_errors`, or `failed`), `finished_at = now()`.

---

## 5. Form Requests (Validation Rules)

1. **`ListUsersRequest`:**
   - `status`: `['sometimes', Rule::enum(UserStatus::class)]`
   - `role`: `['sometimes', 'string', 'max:64']`
   - `campus_id`: `['sometimes', 'string', 'size:26']`
   - `persona`: `['sometimes', Rule::in(['student', 'employee'])]`
   - `search`: `['sometimes', 'string', 'min:2', 'max:100']`
   - `sort`: `['sometimes', Rule::in(['name', '-name', 'created_at', '-created_at', 'last_login_at', '-last_login_at'])]`
   - `per_page`: `['sometimes', 'integer', 'min:1', 'max:100']`
2. **`StoreUserRequest`:**
   - `name`: `['required', 'string', 'min:2', 'max:180']`
   - `email`: `['required', 'email:rfc,dns', 'max:255']`
   - `phone`: `['nullable', 'string', 'regex:/^\+[1-9]\d{6,14}$/']`
   - `password`: `['sometimes', 'string', Password::min(10)->mixedCase()->numbers()->symbols()]`
   - `status`: `['sometimes', Rule::in([UserStatus::Active->value, UserStatus::PendingVerification->value])]`
   - `student`: `['sometimes', 'array']`, `student.student_number`: `['required_with:student', 'string', 'max:64']`, `student.campus_id`: `['required_with:student', 'string', 'size:26']`, `student.admission_date`: `['required_with:student', 'date']`
   - `employee`: `['sometimes', 'array']`, `employee.employee_number`: `['required_with:employee', 'string', 'max:64']`, `employee.job_title`: `['required_with:employee', 'string', 'max:120']`, `employee.campus_id`: `['nullable', 'string', 'size:26']`
   - `role_assignments`: `['sometimes', 'array', 'min:1']`, `role_assignments.*.role_code`: `['required', 'string', 'max:64']`, `role_assignments.*.scope_type`: `['required', Rule::enum(ScopeType::class)]`, `role_assignments.*.scope_id`: `['nullable', 'string', 'size:26']`
3. **`UpdateUserRequest`:** `sometimes` variants of `name`, `email`, `phone`, `student.*`, `employee.*`.
4. **`UpdateUserStatusRequest`:**
   - `status`: `['required', Rule::enum(UserStatus::class)]`
   - `reason`: `['required', 'string', 'min:5', 'max:500']`
5. **`ImportUsersRequest`:**
   - `file`: `['required', 'file', 'mimes:csv,txt', 'max:10240']`
6. **`UpdateSelfProfileRequest`:**
   - `name`: `['sometimes', 'string', 'min:2', 'max:180']`
   - `phone`: `['sometimes', 'nullable', 'string', 'regex:/^\+[1-9]\d{6,14}$/']`
   - `bio`: `['sometimes', 'nullable', 'string', 'max:500']`
   - `date_of_birth`: `['sometimes', 'nullable', 'date', 'before:today']`
   - `gender`: `['sometimes', 'nullable', Rule::enum(Gender::class)]`
   - `address_line_1`: `['sometimes', 'nullable', 'string', 'max:255']`
   - `city`: `['sometimes', 'nullable', 'string', 'max:100']`
   - `country_code`: `['sometimes', 'nullable', 'string', 'size:2', 'alpha']`
7. **`UploadAvatarRequest`:**
   - `avatar`: `['required', 'file', 'mimetypes:image/jpeg,image/png,image/webp', 'max:5120', 'dimensions:min_width=64,min_height=64,max_width=4096,max_height=4096']`
8. **`UpdatePreferencesRequest`:**
   - `preferred_locale`: `['sometimes', Rule::in(['en', 'ar'])]`
   - `timezone`: `['sometimes', 'nullable', 'string', 'timezone:all']`
   - `privacy_settings`: `['sometimes', 'array']`
   - `privacy_settings.show_email`: `['sometimes', 'boolean']`
   - `privacy_settings.show_phone`: `['sometimes', 'boolean']`
   - `privacy_settings.show_bio`: `['sometimes', 'boolean']`

---

## 6. API Resources (Response Shapes)

### 6.1 `UserResource` (Full authorized view — self or scoped admin)
```json
{
  "data": {
    "id": "01JDXA9K2M...",
    "institution_id": "01JDXA0001...",
    "name": "Sara Ahmed",
    "email": "sara.ahmed@university.edu",
    "phone": "+201001234567",
    "status": "active",
    "email_verified_at": "2026-09-01T08:00:00Z",
    "phone_verified_at": null,
    "avatar_url": "https://cdn.example.com/signed/...",
    "last_login_at": "2026-11-27T01:10:00Z",
    "profile": {
      "preferred_locale": "en",
      "timezone": "Africa/Cairo",
      "bio": "CS Senior",
      "privacy_settings": {
        "show_email": false,
        "show_phone": false,
        "show_bio": true
      }
    },
    "student": {
      "id": "01JDXB...",
      "student_number": "2023-004120",
      "campus_id": "01JDXC...",
      "faculty_id": null,
      "department_id": null,
      "program_id": null,
      "admission_date": "2023-09-15",
      "status": "active"
    },
    "employee": null,
    "roles": [
      {
        "assignment_id": "01JDXD...",
        "code": "student",
        "name": "Student",
        "scope_type": "institution",
        "scope_id": "01JDXA0001...",
        "starts_at": "2023-09-15T00:00:00Z",
        "ends_at": null
      }
    ],
    "created_at": "2026-09-01T07:55:00Z",
    "updated_at": "2026-11-27T01:10:00Z"
  },
  "meta": {
    "request_id": "01J...",
    "timestamp": "2026-11-27T01:44:24Z"
  }
}
```
> **PII Redaction Rule:** Private fields (`date_of_birth`, `address_line_1`, `phone`, `email`) are omitted when `UserResource` is rendered for a peer/unauthorized viewer unless `privacy_settings` allows it or the viewer is `self` / authorized scoped admin (`identity.users.view_pii`).

### 6.2 `UserImportResource`
Returns `id`, `status`, `total_rows`, `processed_rows`, `succeeded_rows`, `failed_rows`, `has_error_report` (boolean) + short-lived signed `error_report_url` when `error_report_key !== null`, `started_at`, `finished_at`, `created_at`.

---

## 7. Policies (`UserPolicy`, `ProfilePolicy`)

- **`UserPolicy`:**
  - `viewAny(User $actor)`: requires `identity.users.view`; query itself is filtered to actor's organizational scope (`institution` / `campus` / `faculty` / `department`).
  - `view(User $actor, User $target)`: `$actor->id === $target->id` OR (`identity.users.view` AND `OrganizationalScopeService::canAccessUser($actor, $target)`). Cross-institution returns `false` (`403` or `404` via global scope).
  - `create(User $actor)`: requires `identity.users.create` and target `institution_id` / `campus_id` within actor's scope.
  - `update(User $actor, User $target)`: requires `identity.users.update` AND `OrganizationalScopeService::canAccessUser($actor, $target)`.
  - `updateStatus(User $actor, User $target)`: `$actor->id !== $target->id` AND `identity.users.manage_status` AND `OrganizationalScopeService::canAccessUser($actor, $target)`.
  - `import(User $actor)`: requires `identity.users.import`.
- **`ProfilePolicy`:**
  - `updateSelf(User $actor)`: always `true` for authenticated `active` user (only updates own `user_id`).

---

## 8. Error Codes & Edge Cases

| Error Code | HTTP | Trigger Condition |
|---|---:|---|
| `EMAIL_ALREADY_EXISTS` | `409` | Normalized email already exists in target institution |
| `STUDENT_NUMBER_EXISTS` | `409` | `(institution_id, student_number)` collision |
| `EMPLOYEE_NUMBER_EXISTS` | `409` | `(institution_id, employee_number)` collision |
| `INVALID_STATUS_TRANSITION` | `422` | Disallowed `UserStatus` transition |
| `CANNOT_CHANGE_OWN_STATUS` | `422` | Admin attempts to suspend/deactivate themselves |
| `INVALID_FILE_TYPE` | `422` | Magic-byte / `finfo` MIME mismatch on avatar or CSV import |
| `CAMPUS_OUT_OF_SCOPE` | `403` | Campus belongs to a different institution or outside actor's scope |
| `IMPORT_NOT_FOUND` | `404` | Import job ID missing or belongs to another institution |

**Edge Cases:**
1. **Case/Whitespace Email Variations:** `Sara.Ahmed@University.edu ` and `sara.ahmed@university.edu` normalize to the same `normalized_email`; rejected as duplicate within the same institution.
2. **Dual-Persona User:** A user who is both a graduate `Student` and a `teaching_assistant` `Employee` has both `students` and `employees` rows linked to the same `users.id`.
3. **Concurrent Bulk Import Retry:** Retrying `POST /users/imports` with the same `Idempotency-Key` returns the original `UserImport` resource (`202` / `200`) without queuing a duplicate job.
4. **Partial CSV Failures:** Invalid rows in CSV never poison valid rows; error report lists exact 1-based CSV row numbers and error reasons.
