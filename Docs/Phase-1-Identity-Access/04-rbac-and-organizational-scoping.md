# Task 04 — RBAC, Permissions & Hierarchical Organizational Scoping

**Module:** `App\Modules\Identity`  
**Tables:** `roles`, `permissions`, `role_permissions`, `user_role_assignments`  
**Endpoints (7):**  
- `GET /api/v1/roles`  
- `POST /api/v1/roles`  
- `PATCH /api/v1/roles/{roleId}`  
- `GET /api/v1/permissions`  
- `PUT /api/v1/roles/{roleId}/permissions`  
- `POST /api/v1/users/{userId}/role-assignments`  
- `DELETE /api/v1/users/{userId}/role-assignments/{assignmentId}`

**Dependencies:** Task 01 (`institutions`, `campuses`), Task 02 (`users`), Phase 2 `faculties`/`departments` (foreign scope IDs validated via `OrgScopeValidator` contract once Phase 2 exists)

---

## 1. Purpose

Implement multi-role RBAC with hierarchical organizational scoping (`global` → `institution` → `campus` → `faculty` → `department`). A user may hold multiple roles concurrently (e.g., `instructor` in Computer Science + `department_head` of Software Engineering) with temporal start/end windows and server-side anti-escalation/anti-lockout guarantees.

---

## 2. Database Migrations

### 2.1 `2026_01_01_100007_create_roles_table.php`
| Column | Type | Nullable | Default | Constraints / Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | No | — | `UNIQUE` (`uk_roles_public_id`); ULID |
| `institution_id` | `BIGINT UNSIGNED` | Yes | `NULL` | `NULL` for global `super_admin` template; FK → `institutions(id)` `ON DELETE RESTRICT` |
| `code` | `VARCHAR(64)` | No | — | Normalized snake_case e.g. `student`, `department_head` |
| `name` | `VARCHAR(120)` | No | — | Display label |
| `description` | `VARCHAR(500)` | Yes | `NULL` | Description |
| `is_system` | `BOOLEAN` | No | `false` | `true` for the 13 initial roles (cannot delete or mutate `code`) |
| `allowed_scope_types_json` | `JSON` | No | — | e.g. `["faculty", "department"]` |
| `scope_key` | `VARCHAR(40)` | No | — | Generated/stored deterministic tenant key (`inst:{id}` or `global`) so unique constraint handles global roles cleanly |
| `created_at`, `updated_at` | `DATETIME` | No | — | UTC |

**Indexes & Constraints:**
- `UNIQUE uk_roles_public_id (public_id)`
- `UNIQUE uk_roles_scope_code (scope_key, code)`
- `INDEX idx_roles_inst_system (institution_id, is_system)`

### 2.2 `2026_01_01_100008_create_permissions_table.php`
| Column | Type | Nullable | Default | Constraints / Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary Key |
| `code` | `VARCHAR(120)` | No | — | `UNIQUE` (`uk_permissions_code`); canonical `<module>.<resource>.<action>` |
| `name` | `VARCHAR(150)` | No | — | Display name |
| `module` | `VARCHAR(64)` | No | — | Owning domain module (`identity`, `academic`, `grades`, etc.) |
| `description` | `VARCHAR(500)` | Yes | `NULL` | Purpose |
| `created_at`, `updated_at` | `DATETIME` | No | — | UTC |

**Indexes:** `INDEX idx_permissions_module (module)`

### 2.3 `2026_01_01_100009_create_role_permissions_table.php`
- `role_id` (`BIGINT UNSIGNED`, FK → `roles.id` `ON DELETE CASCADE`)
- `permission_id` (`BIGINT UNSIGNED`, FK → `permissions.id` `ON DELETE CASCADE`)
- `PRIMARY KEY (role_id, permission_id)`

### 2.4 `2026_01_01_100010_create_user_role_assignments_table.php`
| Column | Type | Nullable | Default | Constraints / Notes |
| :--- | :--- | :--- | :--- | :--- |
| `id` | `BIGINT UNSIGNED` | No | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | No | — | `UNIQUE` (`uk_ura_public_id`); ULID |
| `institution_id` | `BIGINT UNSIGNED` | Yes | `NULL` | `NULL` only for `global` `super_admin`; FK → `institutions(id)` `ON DELETE RESTRICT` |
| `user_id` | `BIGINT UNSIGNED` | No | — | FK → `users(id)` `ON DELETE CASCADE` |
| `role_id` | `BIGINT UNSIGNED` | No | — | FK → `roles(id)` `ON DELETE RESTRICT` |
| `scope_type` | `VARCHAR(32)` | No | `'institution'` | Enum: `global`, `institution`, `campus`, `faculty`, `department` |
| `scope_id` | `BIGINT UNSIGNED` | Yes | `NULL` | Internal ID of institution/campus/faculty/department (`NULL` when `global`) |
| `starts_at` | `DATETIME` | No | — | UTC validity start |
| `ends_at` | `DATETIME` | Yes | `NULL` | UTC validity end (`NULL` = indefinite) |
| `assigned_by` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `users(id)` `ON DELETE SET NULL` |
| `revoked_at` | `DATETIME` | Yes | `NULL` | Set when explicitly revoked (preserves history instead of hard delete) |
| `revoked_by` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `users(id)` `ON DELETE SET NULL` |
| `revoke_reason` | `VARCHAR(255)` | Yes | `NULL` | Reason for revocation |
| `created_at`, `updated_at` | `DATETIME` | No | — | UTC |

**Indexes & Constraints:**
- `INDEX idx_ura_user_active (user_id, revoked_at, starts_at, ends_at)`
- `INDEX idx_ura_scope_role (scope_type, scope_id, role_id)`
- `INDEX idx_ura_inst_user (institution_id, user_id)`

---

## 3. Enums & Models

### 3.1 `SystemRole: string` (The 13 Initial University Roles)
`Student = 'student'`, `Instructor = 'instructor'`, `TeachingAssistant = 'teaching_assistant'`, `UniversityAdmin = 'university_admin'`, `FacultyAdmin = 'faculty_admin'`, `DepartmentHead = 'department_head'`, `StudentAffairsOfficer = 'student_affairs_officer'`, `AcademicAffairsOfficer = 'academic_affairs_officer'`, `FinanceOfficer = 'finance_officer'`, `LibraryStaff = 'library_staff'`, `EventCoordinator = 'event_coordinator'`, `SupportAgent = 'support_agent'`, `SuperAdmin = 'super_admin'`.

### 3.2 `ScopeType: string`
`Global = 'global'`, `Institution = 'institution'`, `Campus = 'campus'`, `Faculty = 'faculty'`, `Department = 'department'`.

### 3.3 Models & Scopes
- **`Role` (`App\Modules\Identity\Domain\Models\Role`)**:
  - Traits: `HasFactory`, `HasPublicId`
  - `$fillable`: `['institution_id', 'code', 'name', 'description', 'is_system', 'allowed_scope_types_json', 'scope_key']`
  - `$casts`: `'is_system' => 'boolean'`, `'allowed_scope_types_json' => 'array'`
  - Scopes: `scopeForInstitution(Builder $q, int $institutionId)`, `scopeSystem(Builder $q)`.
- **`Permission` (`App\Modules\Identity\Domain\Models\Permission`)**:
  - `$fillable`: `['code', 'name', 'module', 'description']`
- **`UserRoleAssignment` (`App\Modules\Identity\Domain\Models\UserRoleAssignment`)**:
  - Traits: `HasFactory`, `HasPublicId`, `ScopedToInstitution`
  - `$casts`: `'scope_type' => ScopeType::class`, `'starts_at' => 'immutable_datetime'`, `'ends_at' => 'immutable_datetime'`, `'revoked_at' => 'immutable_datetime'`
  - Scopes:
    - `scopeActive(Builder $q): Builder` → `whereNull('revoked_at')->where('starts_at', '<=', now('UTC'))->where(fn ($sub) => $sub->whereNull('ends_at')->orWhere('ends_at', '>', now('UTC')))`
    - `scopeForScope(Builder $q, ScopeType $type, ?int $id): Builder`
    - `scopeWithRole(Builder $q, string $roleCode): Builder`

---

## 4. Application Services

### 4.1 `RbacService` (`App\Modules\Identity\Application\Services\RbacService`)
1. **`createRole` / `updateRole` / `syncPermissions`**:
   - Protects system roles: `is_system === true` forbids changing `code` or deleting; `super_admin` permissions cannot be stripped via HTTP API.
   - Invalidates cached permission maps (`rbac:user:{userId}:permissions`) in shared database cache for users holding that role.
2. **`assignRole(User $actor, User $target, AssignRoleDTO $dto): UserRoleAssignment`**:
   - **Same-institution check:** `$target->institution_id === $actor->institution_id` (unless global `super_admin`).
   - **Scope type validation:** `scope_type` MUST appear in `$role->allowed_scope_types_json` (`422 INVALID_ROLE_SCOPE`).
   - **Target scope existence check:** Resolve `scope_public_id` inside the target institution (`campus`, `faculty`, or `department` via `OrganizationalScopeService`), rejecting foreign institution scopes (`404`/`422`).
   - **Anti-escalation check:** An actor cannot assign a role containing permissions they do not possess (unless `super_admin` or `university_admin` assigning non-`super_admin` roles).
   - **Overlap check (under `lockForUpdate()` on user):** Reject duplicate overlapping active `(user_id, role_id, scope_type, scope_id)` where time intervals intersect (`409 ROLE_ASSIGNMENT_OVERLAP`).
   - Insert `UserRoleAssignment`, write `AuditLog` (`role_assignment.created`) & `OutboxEvent`, invalidate user permission cache.
3. **`revokeAssignment(User $actor, User $target, UserRoleAssignment $assignment, ?string $reason): void`**:
   - **Anti-lockout guard:** Prevent revoking the **last active** `university_admin` or `super_admin` role in an institution (`409 LAST_ADMIN_CANNOT_BE_REVOKED`).
   - Set `revoked_at = now('UTC')`, `revoked_by = $actor->id`, `revoke_reason = $reason` (never hard-delete so historical role audit stays intact).
   - Invalidate permissions cache (`Cache::forget("rbac:user:{$target->id}:perms")`) and write `AuditLog`.

### 4.2 `OrganizationalScopeService` (`implements PermissionEvaluatorInterface`)
1. Resolves active assignments for `$user` (cached 60s in database cache, bypassed or narrowed if `X-Active-Role` header specifies one of the user's own active `assignment.public_id`s).
2. Evaluates hierarchical containment:
   - `global` → covers everything.
   - `institution(X)` → covers institution `X` and all campuses, faculties, departments inside `X`.
   - `campus(C)` → covers campus `C` and units attached to campus `C`.
   - `faculty(F)` → covers faculty `F` and all departments where `department.faculty_id === F`.
   - `department(D)` → covers **only** department `D` (strictly denies sibling departments!).

---

## 5. Form Request Validation Rules

- **`StoreRoleRequest`**: `code` (`required|string|max:64|regex:/^[a-z][a-z0-9_]+$/`), `name` (`required|string|max:120`), `description` (`nullable|string|max:500`), `allowed_scope_types` (`required|array|min:1`), `allowed_scope_types.*` (`in:institution,campus,faculty,department`).
- **`UpdateRoleRequest`**: `name` (`sometimes|string|max:120`), `description` (`sometimes|nullable|string|max:500`).
- **`SyncRolePermissionsRequest`**: `permission_codes` (`required|array|min:0`), `permission_codes.*` (`string|exists:permissions,code`).
- **`AssignUserRoleRequest`**: `role_id` (`required|string|size:26`), `scope_type` (`required|in:global,institution,campus,faculty,department`), `scope_id` (`nullable|string|size:26|required_unless:scope_type,global`), `starts_at` (`sometimes|date`), `ends_at` (`nullable|date|after:starts_at`).

---

## 6. API Resource Response Shapes

### `RoleResource` (`GET /roles`)
```json
{
  "id": "01J9XROLE00000000000000001",
  "code": "department_head",
  "name": "Department Head",
  "description": "Manages academic operations within an assigned department",
  "is_system": true,
  "allowed_scope_types": ["department"],
  "permissions": ["courses.view", "courses.create", "offerings.view", "grades.approve"],
  "created_at": "2026-01-01T00:00:00Z"
}
```

### `UserRoleAssignmentResource`
```json
{
  "id": "01J9XURA000000000000000001",
  "role": { "id": "01J9XROLE...", "code": "department_head", "name": "Department Head" },
  "scope_type": "department",
  "scope_id": "01J9XDEPT00000000000000001",
  "starts_at": "2026-09-01T00:00:00Z",
  "ends_at": null,
  "is_active": true,
  "created_at": "2026-09-01T00:00:00Z"
}
```

---

## 7. Policy Authorization Rules (`RolePolicy`, `UserRoleAssignmentPolicy`)

- **`RolePolicy`**: `viewAny` → `identity.roles.view`; `create`/`update`/`syncPermissions` → `identity.roles.manage` + same `institution_id` (system role code immutable; `super_admin` role uneditable via tenant admin).
- **`UserRoleAssignmentPolicy`**: `assign`/`revoke` → `identity.role_assignments.manage` + actor's org scope covers both `$targetUser` AND target `scope_id`.

---

## 8. Error Codes & Edge Cases

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `403` | `PRIVILEGE_ESCALATION_DENIED` | Actor tries to assign `super_admin` or permissions above their own scope |
| `403` | `SYSTEM_ROLE_PROTECTED` | Attempt to delete or rename `code` of a system role |
| `409` | `ROLE_ASSIGNMENT_OVERLAP` | Active assignment with intersecting `[starts_at, ends_at)` already exists |
| `409` | `LAST_ADMIN_CANNOT_BE_REVOKED` | Attempting to revoke the sole remaining active institution admin |
| `422` | `INVALID_ROLE_SCOPE` | Selected `scope_type` is not permitted for the target role |
