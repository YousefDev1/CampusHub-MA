# Member 1 — Authentication & Profiles (Team Leader)

## Scope & Responsibilities
- **UI:** Splash, Login, Register, Profile / Edit Profile with form validation and avatar upload.
- **API:** `POST /api/v1/auth/register`, `POST /api/v1/auth/login` (RS256 JWT), `POST /api/v1/auth/refresh`, `POST /api/v1/auth/logout`, `GET /api/v1/users/me`, `PUT /api/v1/users/me`, and role middleware (`jwt.auth`, `role:...`).
- **Database:** `users`, `profiles`, `roles`, `user_role_assignments`, `refresh_tokens`, `jwt_revoked_tokens`, `students`, `employees`, `user_devices` (with Bcrypt hashed passwords).
- **Extra (Team Leader):** Git repository management (`CampusHub-MA` monorepo), branch merging, final integration, navigation shell & RBAC routing, root `README.md`.

---

## 1. Frontend (`SGU-Mobile/`)

### Files Owned

| Layer | File Path | Purpose |
| --- | --- | --- |
| **App Entry** | `app/src/main/java/com/sgu/app/CampusApplication.kt` | Hilt `@HiltAndroidApp` bootstrap |
| **App Entry** | `app/src/main/java/com/sgu/app/MainActivity.kt` | Launch logo animation, `POST_NOTIFICATIONS` permission, deep-link intent capture |
| **App Entry** | `app/src/main/java/com/sgu/app/MainComposeHost.kt` | Mounts `SguApp` Compose root |
| **Navigation** | `app/src/main/java/com/sgu/app/navigation/AppRoute.kt` | Typed `SguRoute` sealed interface, role-based 5-tab bottom nav, `SguRbac` access rules |
| **Navigation** | `app/src/main/java/com/sgu/app/navigation/CampusApp.kt` | Root `SguApp` shell: `SguTheme`, `HorizontalPager`, `NavHost`, edge-swipe back, `SnackbarHost` |
| **Global State** | `app/src/main/java/com/sgu/app/state/AppState.kt` | Global `SguAppState` ViewModel holding `StateFlow<SguUiState>` |
| **Global State** | `app/src/main/java/com/sgu/app/state/AppStateSession.kt` | Session restore, login hydration, logout cleanup |
| **Global State** | `app/src/main/java/com/sgu/app/state/UiState.kt` | `SguUiState` and `SguDataSnapshot` data classes |
| **Auth UI** | `app/src/main/java/com/sgu/app/features/auth/SplashScreen.kt` | Branded splash screen with university logo and auto-advance |
| **Auth UI** | `app/src/main/java/com/sgu/app/features/auth/WelcomeLoginScreen.kt` | Sign-in form (email/user code + password) with validation & error banner |
| **Auth UI** | `app/src/main/java/com/sgu/app/features/auth/RegisterScreen.kt` | Student registration form (name, email, password, phone, faculty & department picker) |
| **Auth UI** | `app/src/main/java/com/sgu/app/features/auth/AuthSharedComponents.kt` | `InlineFeedbackBanner` for inline validation/server feedback |
| **Auth State** | `app/src/main/java/com/sgu/app/features/auth/AuthUiState.kt` | Immutable `AuthUiState` |
| **Auth VM** | `app/src/main/java/com/sgu/app/features/auth/AuthViewModel.kt` | Handles `loginWithCredentials()`, `registerStudent()`, public catalog fetch |
| **Profile UI** | `app/src/main/java/com/sgu/app/features/profile/ProfileScreen.kt` | Combined Profile + Edit Profile form, photo picker, 1.8s auto-dismiss save toast, sign-out dialog |
| **Profile Helper** | `app/src/main/java/com/sgu/app/features/profile/ProfileAvatarUploadHelper.kt` | Reads selected image URI, saves local copy, uploads to `/media` |
| **Profile VM** | `app/src/main/java/com/sgu/app/features/profile/ProfileViewModel.kt` | `ProfileUiState`, `updateProfile()`, `updateProfileAvatar()`, `clearBanner()` |
| **Session & Security** | `app/src/main/java/com/sgu/app/core/data/UserSessionStore.kt` | Thread-safe session state + auth generation counter (prevents stale responses after logout) |
| **Network** | `app/src/main/java/com/sgu/app/core/network/AuthAndUserApi.kt` | Retrofit interface for `/auth/*`, `/users/me`, `/devices` |
| **Network** | `app/src/main/java/com/sgu/app/core/network/AuthApiModels.kt` | Request/response DTOs (`LoginRequest`, `RegisterRequest`, `UpdateProfileRequest`, `UserDto`) |
| **Network** | `app/src/main/java/com/sgu/app/core/network/TokenStorage.kt` | Encrypted storage for JWT access & refresh tokens |
| **Network** | `app/src/main/java/com/sgu/app/core/network/ApiAuthAndErrorSupport.kt` | OkHttp Bearer token interceptor + automatic token refresh on HTTP 401 |
| **Models** | `app/src/main/java/com/sgu/app/core/model/UserModels.kt` | `User`, `UserRole` (`STUDENT`, `TEACHING_ASSISTANT`, `ADMIN`) |
| **Design System** | `app/src/main/java/com/sgu/app/core/designsystem/theme/Theme.kt` | Light-only Material 3 `SguTheme` & responsive width helpers |

### How the UI Is Built (Screen-by-Screen)
1. **Splash (`SplashScreen.kt`)**: Displays the university logo inside a rounded `Surface`, title ("Campus Hub"), and auto-advances after `1800ms` via `LaunchedEffect` (or immediately on tapping **Continue**). If a cached JWT session exists, `SguAppState` restores it directly to the user's role home.
2. **Login (`WelcomeLoginScreen.kt`)**: Uses `Scaffold` + scrollable `Column` with `imePadding()`. Collects `AuthViewModel.uiState` via `collectAsStateWithLifecycle()`. Validates identifier (≥ 2 chars) and password (≥ 4 chars) before calling `authViewModel.loginWithCredentials()`. Shows inline field errors and `InlineFeedbackBanner` for invalid credentials or suspended accounts.
3. **Register (`RegisterScreen.kt`)**: Loads public `faculties` and `departments` on launch so new students pick their exact faculty & department. Validates full name, email format, password length (≥ 8 chars), password confirmation match, and optional phone number before calling `POST /api/v1/auth/register`.
4. **Profile / Edit Profile (`ProfileScreen.kt`)**: Single unified screen with:
   - **Identity Card:** Tappable `SguAvatar` + `ActivityResultContracts.PickVisualMedia` photo picker, user name, university ID & email.
   - **Edit Form Card:** `SguTextField` inputs for Full Name (≥ 2 chars), Phone (optional, ≥ 8 digits if provided), and Bio (max 240 chars with counter).
   - **Short-Lived Feedback:** `LaunchedEffect` auto-dismisses the success banner after `1800ms` via `profileViewModel.clearBanner()`.
   - **Sign Out:** `SguDestructiveButton` opens `SguConfirmationDialog` before revoking session & clearing caches.

---

## 2. Backend (`Mobile-Project/`)

### Files Owned & Backend Structure Location

```text
Mobile-Project/
├── routes/api.php
├── app/Shared/
│   ├── Auth/DatabaseTokenBlacklist.php
│   ├── Http/Middleware/JwtAuthenticate.php
│   ├── Http/Middleware/RequireRole.php
│   └── Infrastructure/Models/JwtRevokedToken.php
└── app/Modules/Identity/
    ├── Application/Services/
    │   ├── AuthService.php
    │   ├── JwtTokenService.php
    │   └── DeviceService.php
    ├── Domain/Models/
    │   ├── User.php
    │   ├── Profile.php
    │   ├── Role.php
    │   ├── UserRoleAssignment.php
    │   ├── RefreshToken.php
    │   ├── Student.php
    │   ├── Employee.php
    │   ├── Institution.php
    │   └── Campus.php
    └── Http/
        ├── Controllers/AuthController.php
        ├── Controllers/DeviceController.php
        ├── Requests/LoginRequest.php
        ├── Requests/RegisterUserRequest.php
        ├── Requests/RefreshTokenRequest.php
        ├── Requests/UpdateProfileRequest.php
        ├── Requests/RegisterDeviceRequest.php
        └── Resources/UserResource.php
```

### API Endpoints

| Method | Endpoint | Middleware | Controller Action | Description |
| --- | --- | --- | --- | --- |
| `POST` | `/api/v1/auth/register` | `throttle:auth` | `AuthController@register` | Creates `User` (hashed password), `Profile`, `student` role assignment, `Student` record, and returns JWT pair |
| `POST` | `/api/v1/auth/login` | `throttle:auth` | `AuthController@login` | Authenticates by email or `user_code`, verifies active status, issues RS256 access + refresh tokens |
| `POST` | `/api/v1/auth/refresh` | `throttle:auth` | `AuthController@refresh` | Rotates refresh token with token-family reuse detection |
| `POST` | `/api/v1/auth/logout` | `jwt.auth` | `AuthController@logout` | Blacklists current access token `jti` in `jwt_revoked_tokens` and revokes refresh tokens |
| `GET` | `/api/v1/users/me` | `jwt.auth` | `AuthController@me` | Returns authenticated user profile, roles, student GPA/credits/faculty/department, or employee info |
| `PUT` / `PATCH` | `/api/v1/users/me` | `jwt.auth` | `AuthController@updateProfile` | Updates `name`, `phone`, `avatar_media_id`, `bio`, `timezone` |
| `GET/POST/DELETE` | `/api/v1/devices` | `jwt.auth` | `DeviceController` | Registers/lists/removes Android device FCM push tokens |

### Middleware Details
- **`JwtAuthenticate` (`jwt.auth`)**: Verifies RS256 JWT signature & expiry, checks `jwt_revoked_tokens` blacklist, checks `tokens_invalid_before`, checks user `status === 'active'`, and binds `InstitutionContext`.
- **`RequireRole` (`role:admin,instructor`)**: Checks `$user->hasRole(...)` against active `user_role_assignments`; returns `403 PERMISSION_DENIED` on mismatch.

---

## 3. Database

### Migration & Seeder Location
- **Migration:** `Mobile-Project/database/migrations/2026_01_01_000001_create_identity_and_roles_tables.php`
- **Framework Migration:** `Mobile-Project/database/migrations/0001_01_01_000001_create_framework_tables.php` (`jwt_revoked_tokens`)
- **Seeders:** `RolesAndPermissionsSeeder.php` (creates `admin`, `instructor`, `student` roles) & `OrganizationAndIdentitySeeder.php` (seeds 2 admins, 25 instructors, 25 students across 5 faculties).

### Tables & Key Columns

| Table | Key Columns | Constraints & Notes |
| --- | --- | --- |
| `users` | `id`, `public_id` (ULID), `institution_id`, `user_code`, `name`, `email`, `phone`, `avatar_media_id`, `password` (Bcrypt), `status`, `tokens_invalid_before`, `last_login_at`, `deleted_at` | Unique `public_id`, `user_code`, `email`; soft deletes enabled |
| `profiles` | `user_id` (PK, FK → `users.id`), `preferred_locale` (`en`), `timezone`, `bio` | 1:1 with `users`, cascade delete |
| `roles` | `id`, `slug` (`admin`/`instructor`/`student`), `name`, `scope_level`, `is_system` | Unique `slug` |
| `user_role_assignments` | `id`, `user_id`, `role_id`, `institution_id`, `scope_type`, `scope_id`, `is_active` | Indexed `(user_id, is_active)` |
| `refresh_tokens` | `id`, `user_id`, `family_id`, `jti`, `token_hash`, `parent_id`, `replaced_by_id`, `revoked_at`, `expires_at` | Supports secure token rotation |
| `jwt_revoked_tokens` | `id`, `jti` (unique), `user_id`, `expires_at`, `revoked_at` | Immediate logout invalidation |
| `students` | `id`, `public_id`, `institution_id`, `user_id`, `department_id`, `program_id`, `advisor_employee_id`, `student_number`, `academic_level`, `gpa`, `completed_credits`, `total_required_credits`, `status` | Unique `(institution_id, student_number)` |
| `employees` | `id`, `public_id`, `institution_id`, `user_id`, `employee_number`, `title`, `status` | Unique `(institution_id, employee_number)` |
| `user_devices` | `id`, `public_id`, `user_id`, `device_uuid`, `device_name`, `platform`, `push_token`, `is_active`, `last_seen_at` | Unique `(user_id, device_uuid)` |

---

## 4. End-to-End Flow (Login & Profile Update)

```mermaid
sequenceDiagram
    participant UI as WelcomeLoginScreen / ProfileScreen
    participant VM as AuthViewModel / ProfileViewModel
    participant API as AuthAndUserApi (Retrofit)
    participant CTRL as AuthController (Laravel)
    participant DB as users & profiles

    UI->>VM: loginWithCredentials(email, password)
    VM->>API: POST /api/v1/auth/login
    API->>CTRL: LoginRequest validated
    CTRL->>DB: Verify hashed password + load roles/student
    CTRL-->>API: 200 { user, access_token, refresh_token }
    API-->>VM: Save tokens in TokenStorage + hydrate SguAppState
    VM-->>UI: Navigate to role home (StudentHome / InstructorHome / AdminDashboard)
```
