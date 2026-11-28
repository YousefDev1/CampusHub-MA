# Campus Hub — Complete Mobile API Integration Reference (`api/v1`)

> **Exhaustive Request/Response Contract for Mobile Engineers (Android Kotlin / Flutter / React Native / iOS)**
> Every endpoint, HTTP method, header, path/query parameter, JSON request format, validation rule, accepted response, and rejection error in this reference is verified directly against `routes/api.php` and every FormRequest, Controller, Service, Policy, and JsonResource in `campus-hub-backend`.
>
> **Companion Architecture Handbook:** See [CAMPUS_HUB_BACKEND_SPECIFICATION.md](./CAMPUS_HUB_BACKEND_SPECIFICATION.md) for RS256 cryptography, single-flight token refresh mutex code, all 5 response envelope structures, error code catalog, WebSocket channels, R2 upload flow, and integration gotchas.

---

## Global Connection & Request Contract

- **Production Base URL:** `https://ro2ya-tech.com/api/v1`
- **Local Development URLs:** `http://10.0.2.2:8000/api/v1` (Android Emulator) · `http://localhost:8000/api/v1` (iOS Simulator / Web)
- **Standard Request Headers:**
  ```http
  Accept: application/json
  Content-Type: application/json
  Authorization: Bearer <RS256-JWT-Access-Token>   # Required on all jwt.auth routes
  X-Request-Id: <UUID-v4-or-26-char-ULID>          # Optional; echoed in response headers & meta
  Idempotency-Key: <UUID-v4-or-ULID>               # Recommended on POST /enrollments & POST /finance/payment-intents
  ```
- **Time Standard:** UTC ISO-8601 (`YYYY-MM-DDTHH:mm:ssZ`).
- **Standard Failure Envelope (all non-2xx unless explicitly noted):**
  ```json
  {
    "error": {
      "code": "VALIDATION_ERROR",
      "message": "The given data was invalid.",
      "details": {
        "field_name": ["Validation error message."]
      },
      "request_id": "01J..."
    }
  }
  ```

### Global Acceptance & Rejection Rules (Every `jwt.auth` Endpoint)
- **Rejected `401 UNAUTHENTICATED`:** Missing/empty Bearer header, malformed JWT, missing/unknown `kid`, invalid RS256 signature, expired (`exp` + `5s` leeway), `typ !== "access"`, missing `jti`/`sub`/`iat`/`exp`, blacklisted `jti` (`jwt_revoked_tokens`), `iat <= tokens_invalid_before`, user not found, or `user.status !== "active"`.
- **Rejected `404 NOT_FOUND`:** Target missing or belongs to another `institution_id` (fail-closed `ScopedToInstitution`).
- **Rejected `422 VALIDATION_ERROR`:** Any `FormRequest` rule fails (`details` contains `{ field: [messages] }`).

---

## 1. Platform Health, Settings & Global Search

### 1.1 `GET /api/v1/health`
- **Auth:** Public · **Request Body / Query / Path Params:** None.
- **Accepted (`200 OK`):** Raw JSON (no `data`/`meta` wrapper):
  ```json
  { "status": "ok" }
  ```

### 1.2 `GET /api/v1/health/ready`
- **Auth:** Public · **Request Body / Query / Path Params:** None.
- **Accepted (`200 OK`):** DB (`SELECT 1`) and Cache (`put`/`get`/`forget`) pass:
  ```json
  { "status": "ok", "checks": { "database": "ok", "cache": "ok" } }
  ```
- **Rejected (`503 Service Unavailable`):** DB or Cache fails (`"status": "degraded"`).

### 1.3 `GET /api/v1/platform/settings` & `GET /api/v1/system-settings`
- **Auth:** `/platform/settings` is **Public** (optional Bearer JWT); `/system-settings` requires `jwt.auth`.
- **Query / Path / Request Body:** None.
- **Accepted (`200 OK`, Variant A):** Unauthenticated returns only `is_public = true`; authenticated returns rows for `user.institution_id` or `institution_id IS NULL`.
  ```json
  {
    "data": [
      {
        "id": "01J...",
        "key": "maintenance_mode",
        "value": { "enabled": false, "banner": "OK" },
        "value_json": { "enabled": false, "banner": "OK" },
        "is_public": true,
        "updated_at": "2026-11-27 20:00:00"
      }
    ],
    "meta": { "request_id": "...", "timestamp": "..." }
  }
  ```

### 1.4 `PUT /api/v1/system-settings/{key}` & `PUT /api/v1/platform/settings/{key}`
- **Auth:** `jwt.auth`.
- **Path Parameters:** `key` (`string`, setting key e.g. `maintenance_mode`).
- **Request Body (`UpdatePlatformSettingRequest`):**
  ```json
  {
    "value": { "enabled": false, "banner": "System healthy" },
    "description": "Maintenance banner configuration",
    "is_public": true
  }
  ```
  - `value` (`required`, any JSON value — stored JSON-encoded in `value_json`)
  - `description` (`sometimes|nullable|string|max:500` — validated only, not stored in query update)
  - `is_public` (`sometimes|boolean`, defaults to existing value or `false`)
- **Accepted (`200 OK`, Variant A):** Upserts setting for `user.institution_id` (or `null` if global admin) and returns `PlatformSettingResource`.
- **Rejected:** `401 UNAUTHENTICATED`, `422 VALIDATION_ERROR` (missing `value` or invalid types).

### 1.5 `GET /api/v1/search`
- **Auth:** Public (optional Bearer JWT scopes to `user.institution_id`).
- **Query Parameters (`SearchRequest`):**
  - `q` (`required|string|min:1|max:200`)
  - `type` (`sometimes|string|max:50`, default `"all"`; supported: `"all"`, `"courses"`, `"announcements"`, `"events"`, `"books"`)
  - `limit` (`sometimes|integer|min:1|max:50`, default `20`)
- **Example Request:** `GET /api/v1/search?q=Algorithms&type=courses&limit=10`
- **Accepted (`200 OK`, Variant A):**
  ```json
  {
    "data": {
      "query": "Algorithms",
      "type": "courses",
      "results": [
        { "type": "course", "id": "01J...", "title": "Algorithms" }
      ],
      "meta": { "limit": 10, "total": 1 }
    },
    "meta": { "request_id": "...", "timestamp": "..." }
  }
  ```
- **Rejected:** `422 VALIDATION_ERROR` (`q` missing/empty, `limit < 1` or `> 50`).

---

## 2. Authentication, Sessions, Profile, 2FA & Account Lifecycle (`/auth`)

### Shared `UserResource` Shape
```json
{
  "id": "01J...",
  "name": "Omar Ahmed",
  "name_ar": "عمر أحمد",
  "email": "student@cu.edu.eg",
  "phone": "+201012345678",
  "avatar_media_id": "01J...",
  "bio": "Computer Science senior.",
  "preferred_locale": "ar",
  "timezone": "Africa/Cairo",
  "status": "active",
  "two_factor_enabled": false,
  "privacy_settings": { "show_email": false },
  "institution": {
    "id": "01J...",
    "name": "Cairo University",
    "code": "CU",
    "status": "active",
    "timezone": "Africa/Cairo",
    "default_locale": "ar",
    "settings": null,
    "created_at": "2026-11-27T20:00:00Z",
    "updated_at": "2026-11-27T20:00:00Z"
  },
  "roles": [
    { "id": 9, "slug": "student", "name": "Student", "scope_level": "self", "is_system": true }
  ],
  "last_login_at": "2026-11-27T20:00:00Z",
  "created_at": "2026-11-27T20:00:00Z",
  "updated_at": "2026-11-27T20:00:00Z"
}
```

### 2.1 `POST /api/v1/auth/login`
- **Auth:** Public.
- **Request Body (`LoginRequest`):**
  ```json
  {
    "email": "student@cu.edu.eg",
    "password": "Secret123!",
    "device_name": "Samsung Galaxy S24"
  }
  ```
  - `email` (`required|email`, normalized lowercase + trimmed)
  - `password` (`required|string`)
  - `device_name` (`nullable|string|max:128`) *(Note: `device_id` is stripped by `LoginRequest`; register push devices via `POST /devices`)*
- **Accepted (`200 OK`, Variant A):** Credentials match and `user.status === "active"`:
  ```json
  {
    "data": {
      "user": { "...UserResource..." },
      "access_token": "eyJhbGciOiJSUzI1NiIs...",
      "refresh_token": "01JREFRESHJTI000000000000001.a1b2c3d4...",
      "token_type": "Bearer",
      "expires_in": 900
    },
    "meta": { "request_id": "...", "timestamp": "..." }
  }
  ```
- **Rejected:** `422 VALIDATION_ERROR`; `401 UNAUTHENTICATED` (`"Invalid credentials."` or `"Account is not active."`).

### 2.2 `POST /api/v1/auth/register`
- **Auth:** Public.
- **Request Body (`RegisterUserRequest`):**
  ```json
  {
    "name": "Ahmed Ali",
    "name_ar": "أحمد علي",
    "email": "ahmed.ali@cu.edu.eg",
    "password": "SecretPassword123!",
    "phone": "+201012345678",
    "institution_id": 1
  }
  ```
  - `name` (`required|string|max:255`)
  - `name_ar` (`sometimes|nullable|string|max:120`)
  - `email` (`required|email|max:255|unique:users,email`)
  - `password` (`required|string|min:8`)
  - `phone` (`sometimes|nullable|string|max:32`)
  - `institution_id` (`sometimes|nullable`, integer `institutions.id`; defaults to `Institution::first()?->id` if omitted)
- **Accepted (`201 Created`, Variant A):** Creates active user, `Profile` (`preferred_locale: "ar"`, `timezone: "Africa/Cairo"`), assigns `student` role, returns `{ user, access_token, refresh_token, token_type: "Bearer", expires_in: 900 }`.
- **Rejected:** `422 VALIDATION_ERROR` (duplicate email, password `< 8`, missing required fields).

### 2.3 `POST /api/v1/auth/refresh`
- **Auth:** Public (authenticated via single-use `refresh_token`).
- **Request Body (`RefreshTokenRequest`):**
  ```json
  {
    "refresh_token": "01JREFRESHJTI000000000000001.a1b2c3d4..."
  }
  ```
  - `refresh_token` (`required|string` in `"{jti}.{secret}"` format)
- **Accepted (`200 OK`, Variant A):** Returns new `{ access_token, refresh_token, token_type: "Bearer", expires_in: 900 }`.
- **Rejected:** `422 VALIDATION_ERROR`; `401 UNAUTHENTICATED` (`"AUTH_TOKEN_REUSED"` — revokes whole family! — `"AUTH_TOKEN_EXPIRED"`, `"USER_INACTIVE"`, `"AUTH_TOKEN_REVOKED"`); `500 INTERNAL_SERVER_ERROR` if malformed/missing `.` or unknown `jti`/secret.

### 2.4 Password Reset Flow (`/auth/forgot-password`, `verify-otp`, `reset-password`)
1. **`POST /api/v1/auth/forgot-password` (`ForgotPasswordRequest`, Public):**
   - Body: `{ "email": "student@cu.edu.eg" }` (`required|email`)
   - **Accepted (`200 OK`, Variant A):** `{ "message": "Verification code sent if email exists.", "expires_in_minutes": 10 }` · **Rejected:** `422`.
2. **`POST /api/v1/auth/verify-otp` (`VerifyOtpRequest`, Public):**
   - Body: `{ "email": "student@cu.edu.eg", "otp": "123456" }` (`email`: `required|email`; `otp`: `required|string|min:4|max:8`)
   - **Accepted (`200 OK`, Variant A):** `{ "reset_token": "<48-char>", "message": "Code verified successfully." }` · **Rejected:** `422` (`details.otp`).
3. **`POST /api/v1/auth/reset-password` (`ResetPasswordRequest`, Public):**
   - Body: `{ "reset_token": "<48-char>", "password": "NewPassword123!" }` (`reset_token`: `required|string`; `password`: `required|string|min:8`)
   - **Accepted (`200 OK`, Variant A):** `{ "message": "Password reset successfully. Please login with your new password." }` (revokes all user tokens) · **Rejected:** `422` (`details.reset_token`/`password`), `404` if user missing.

### 2.5 `POST /api/v1/auth/logout` & `POST /api/v1/auth/logout-all`
- **Auth:** `jwt.auth` · **Request Body:** None.
- **Accepted (`204 No Content`):** `/logout` blacklists current access `jti` + revokes token's `fam` refresh tokens; `/logout-all` revokes all refresh tokens & sets watermark.

### 2.6 `GET /api/v1/auth/me` & `PATCH /api/v1/auth/me`
- **Auth:** `jwt.auth`.
- **`GET /api/v1/auth/me`:** No body/params. **Accepted (`200 OK`, Variant A):** Returns `UserResource`.
- **`PATCH /api/v1/auth/me` (`UpdateProfileRequest`):**
  ```json
  {
    "name": "Updated Name",
    "name_ar": "اسم محدث",
    "phone": "+201112223334",
    "bio": "Computer Science senior.",
    "preferred_locale": "en",
    "timezone": "Africa/Cairo",
    "avatar_media_id": "01JEXAMPLEAVATARMEDIA00001"
  }
  ```
  - All fields optional (`sometimes`): `name` (`string|max:255`), `name_ar` (`nullable|string|max:120`), `phone` (`nullable|string|max:32`), `bio` (`nullable|string|max:500`), `preferred_locale` (`string|in:en,ar`), `timezone` (`string|max:64`), `avatar_media_id` (`nullable|string|max:26`).
  - **Accepted (`200 OK`, Variant A):** Returns updated `UserResource`. · **Rejected:** `401`, `422`.

### 2.7 `POST /api/v1/auth/change-password`
- **Auth:** `jwt.auth`.
- **Request Body (`ChangePasswordRequest`):**
  ```json
  { "current_password": "Secret123!", "new_password": "BrandNewPassword123!" }
  ```
  - `current_password` (`required|string`), `new_password` (`required|string|min:8|different:current_password`).
- **Accepted (`200 OK`, Variant A):** `{ "message": "Password updated successfully." }` (revokes ALL user tokens & updates watermark).
- **Rejected:** `401`, `422` (`details.current_password` if wrong, or `new_password` rules fail).

### 2.8 `GET /api/v1/auth/sessions` & `DELETE /api/v1/auth/sessions/{sessionId}`
- **Auth:** `jwt.auth`.
- **`GET /api/v1/auth/sessions` (`200 OK`, Variant A):** No params. Returns `[{ "session_id", "device_id", "ip_address", "last_active_at", "expires_at" }]`.
- **`DELETE /api/v1/auth/sessions/{sessionId}` (`204 No Content`):** `{sessionId}` is 26-char `family_id`. Revokes active refresh tokens in that family for current user.

### 2.9 Two-Factor Authentication (`/auth/2fa*`)
- **Auth:** `jwt.auth`.
- **`GET /api/v1/auth/2fa` (`200 OK`, Variant A):** No params. `{ "two_factor_enabled": bool, "has_secret": bool }`.
- **`POST /api/v1/auth/2fa` & `POST /api/v1/auth/2fa/setup` (`200 OK`, Variant A):** No body. Returns `{ "secret", "otpauth_uri", "status": "pending_verification" }`.
- **`POST /api/v1/auth/2fa/verify` (`Verify2FaRequest`):**
  - Body: `{ "code": "123456" }` (`required|string`, 6-digit TOTP).
  - **Accepted (`200 OK`, Variant A):** `{ "two_factor_enabled": true, "message": "Two-factor authentication enabled successfully." }` · **Rejected:** `422` if uninitialized or invalid code.
- **`POST /api/v1/auth/2fa/disable` (`Disable2FaRequest`):**
  - Body: `{ "password": "Secret123!" }` (`required|string`).
  - **Accepted (`200 OK`, Variant A):** `{ "two_factor_enabled": false, "message": "Two-factor authentication disabled." }` · **Rejected:** `422` if password wrong.

### 2.10 `PUT /auth/privacy`, `POST /auth/export-data`, `POST /auth/deactivate`
- **Auth:** `jwt.auth`.
- **`PUT /api/v1/auth/privacy` (`UpdatePrivacyRequest`, `200 OK`, Variant A):**
  - Body: `{ "privacy_settings": { "show_email": false, "show_phone": false } }` (`privacy_settings`: `sometimes|array`; if omitted, saves `$request->all()`).
  - Response: `{ "privacy_settings": { ... }, "message": "Privacy settings updated successfully." }`.
- **`POST /api/v1/auth/export-data` (`200 OK`, Variant A):** No body. Returns `{ "exported_at", "user", "profile", "roles" }`.
- **`POST /api/v1/auth/deactivate` (`DeactivateAccountRequest`, `200 OK`, Variant A):**
  - Body: `{ "password": "Secret123!" }` (`required|string`).
  - Marks `status = "deactivated"`, revokes all tokens, returns `{ "message": "Account deactivated successfully." }`. · **Rejected:** `422` if password incorrect.

---

## 3. Devices, Institutions, Users & RBAC

All endpoints require `jwt.auth`.

### 3.1 Mobile Devices (`/devices`)
- **`GET /api/v1/devices` (`200 OK`, Variant A):** No params. Returns `DeviceResource[]` (`id`, `device_uuid`, `platform`, `device_name`, `is_active`, `last_seen_at`, `last_used_at`, `created_at`, `updated_at`).
- **`POST /api/v1/devices` (`RegisterDeviceRequest`):**
  ```json
  {
    "device_uuid": "e5b8e90e-128a-4f51-93bf-474d284f1b8a",
    "platform": "android",
    "push_token": "fcm_token_string...",
    "device_name": "Pixel 8 Pro"
  }
  ```
  - `device_uuid` (`required_without:device_token|string|max:128`)
  - `device_token` (`required_without:device_uuid|string|max:512` — legacy alias fallback for `device_uuid` and `push_token`)
  - `push_token` (`sometimes|nullable|string|max:512`)
  - `platform` (`required|string|in:ios,android,web`)
  - `device_name` (`nullable|string|max:128` — validated, not persisted in `UserDevice`)
  - **Accepted (`201 Created`, Variant A):** Upserts by `(user_id, device_uuid)`, returns `DeviceResource`. · **Rejected:** `422`.
- **`DELETE /api/v1/devices/{device}` (`204 No Content`):** `{device}` is 26-char ULID. Marks `is_active = false`. **Rejected:** `403 FORBIDDEN` (not owner), `404 NOT_FOUND`.

### 3.2 Institutions (`/institutions`)
- **`GET /api/v1/institutions` (`200 OK`, Variant B):** Query `?page=1` (15/page). Returns `InstitutionResource[]`.
- **`POST /api/v1/institutions` (`StoreInstitutionRequest`):**
  ```json
  {
    "name": "Cairo University",
    "code": "CU",
    "timezone": "Africa/Cairo",
    "default_locale": "ar",
    "settings_json": { "max_credits": 21 }
  }
  ```
  - `name` (`required|string|max:255`), `code` (`required|string|max:64|unique:institutions,code`), `timezone` (`nullable|string|max:64`), `default_locale` (`nullable|string|max:16`), `settings_json` (`nullable|array`).
  - **Accepted (`201 Created`, Variant A):** Returns `InstitutionResource`. · **Rejected:** `422`.
- **`GET /api/v1/institutions/{institution}` (`200 OK`, Variant A):** `{institution}` is 26-char ULID. · **Rejected:** `404`.

### 3.3 Users & RBAC (`/users`, `/roles`, `/permissions`)
- **`GET /api/v1/users` (`200 OK`, Variant B):** Query `?page=1&per_page=15`. Scoped to `user.institution_id`.
- **`POST /api/v1/users` (`StoreUserRequest`):** *(Requires `super_admin`, `university_admin`, `campus_admin`, or `registrar`)*
  ```json
  {
    "name": "Prof Hany",
    "name_ar": "أ.د هاني",
    "email": "hany@cu.edu.eg",
    "password": "Password123!",
    "phone": "+201099998888",
    "institution_id": 1,
    "status": "active",
    "role_slug": "instructor",
    "preferred_locale": "ar",
    "timezone": "Africa/Cairo"
  }
  ```
  - `name` (`required|string|max:255`), `name_ar` (`nullable|string|max:120`), `email` (`required|email|max:255|unique:users,email`), `password` (`required|string|min:8`), `phone` (`nullable|string|max:32`), `institution_id` (`nullable|integer|exists:institutions,id` — overridden by actor's `institution_id` if set), `status` (`nullable|in:active,inactive,suspended,deactivated`), `role_slug` (`nullable|exists:roles,slug`), `preferred_locale` (`nullable|in:en,ar`), `timezone` (`nullable|max:64`).
  - **Accepted (`201 Created`, Variant A):** Returns `UserResource`. · **Rejected:** `403 FORBIDDEN`, `422`.
- **`GET /api/v1/users/{user}` (`200 OK`, Variant A):** `{user}` is 26-char ULID. Self or admin (`403` otherwise; `404` cross-institution).
- **`PUT|PATCH /api/v1/users/{user}` (`UpdateUserRequest`):**
  ```json
  {
    "name": "Updated Name",
    "name_ar": "الاسم المحدث",
    "phone": "+201099998888",
    "avatar_media_id": "01J...",
    "status": "active"
  }
  ```
  - All fields `sometimes`: `name` (`string|max:255`), `name_ar` (`nullable|string|max:120`), `phone` (`nullable|string|max:32`), `avatar_media_id` (`nullable|string|max:26`), `status` (`in:active,inactive,suspended,deactivated` — stripped if non-admin editing self).
  - **Accepted (`200 OK`, Variant A):** Setting inactive/suspended/deactivated revokes all tokens. Returns `UserResource`. · **Rejected:** `403`, `404`, `422`.
- **`DELETE /api/v1/users/{user}` (`200 OK`, Variant A):** Admin only. Soft-deactivates (`status = "inactive"`), revokes all tokens. Returns `{ "message": "User deleted successfully." }`. · **Rejected:** `403`, `404`.
- **`POST /api/v1/users/{user}/roles` (`AssignRoleRequest`):** *(Requires `super_admin` or `university_admin`)*
  ```json
  { "role_slug": "teaching_assistant", "institution_id": 1, "campus_id": null }
  ```
  - `role_slug` (`required|string|exists:roles,slug`), `institution_id` (`nullable|integer|exists:institutions,id`), `campus_id` (`nullable|integer|exists:campuses,id`).
  - **Accepted (`200 OK`, Variant A):** Returns updated `UserResource`. · **Rejected:** `403`, `404`, `422`.
- **`GET /api/v1/roles` (`200 OK`, Variant A):** No params. Returns `RoleResource[]`.
- **`GET /api/v1/roles/matrix` (`200 OK`, Variant A):** No params. Returns roles with nested `permissions[]`.
- **`GET /api/v1/permissions` (`200 OK`, Variant A):** No params. Returns `[{ "id", "slug", "name", "module" }]`.

---

## 4. Organization & Academic Structure

All routes require `jwt.auth` and are institution-scoped. All `POST` bodies require **integer DB IDs** (`exists:table,id`), while path `{id}` params and returned `"id"` fields are **26-char ULIDs**.

### 4.1 Faculties (`/faculties`)
- **`GET /api/v1/faculties` (`200 OK`, Variant B):** Query `?page=1` (15/page). Returns `FacultyResource[]`.
- **`POST /api/v1/faculties` (`StoreFacultyRequest`):**
  ```json
  { "institution_id": 1, "campus_id": 1, "name": "Faculty of Computers & AI", "code": "FCAI", "is_active": true }
  ```
  - `institution_id` (`required|integer|exists:institutions,id`), `campus_id` (`nullable|integer|exists:campuses,id`), `name` (`required|string|max:255`), `code` (`required|string|max:64`), `is_active` (`sometimes|boolean`).
  - **Accepted (`201 Created`, Variant A):** `{ "id": "<ULID>", "institution_id", "campus_id", "name", "code", "is_active", "created_at", "updated_at" }`. · **Rejected:** `401`, `422`.
- **`GET /api/v1/faculties/{faculty}` (`200 OK`, Variant A)** · **`DELETE /api/v1/faculties/{faculty}` (`200 OK` `{ "data": { "message": "Faculty deleted successfully." } }`)**. · **Rejected:** `404`.

### 4.2 Departments (`/departments`)
- **`GET /api/v1/departments` (`200 OK`, Variant B):** Query `?page=1` (15/page).
- **`POST /api/v1/departments` (`StoreDepartmentRequest`):**
  ```json
  { "institution_id": 1, "faculty_id": 1, "name": "Computer Science", "code": "CS", "is_active": true }
  ```
  - `institution_id` (`required|integer|exists:institutions,id`), `faculty_id` (`required|integer|exists:faculties,id`), `name` (`required|string|max:255`), `code` (`required|string|max:64`), `is_active` (`sometimes|boolean`).
  - **Accepted (`201 Created`, Variant A):** `{ "id": "<ULID>", "institution_id", "faculty_id", "name", "code", "is_active", "created_at", "updated_at" }`. · **Rejected:** `401`, `422`.
- **`GET /api/v1/departments/{department}` (`200 OK`, Variant A)** · **`DELETE /api/v1/departments/{department}` (`200 OK` `{ "data": { "message": "Department deleted successfully." } }`)**. · **Rejected:** `404`.

### 4.3 Programs (`/programs`)
- **`GET /api/v1/programs` (`200 OK`, Variant B):** Query `?page=1` (15/page).
- **`POST /api/v1/programs` (`StoreProgramRequest`):**
  ```json
  { "institution_id": 1, "department_id": 1, "name": "B.Sc. Computer Science", "code": "BSC-CS", "degree_type": "bachelor", "total_credits": 132.0, "is_active": true }
  ```
  - `institution_id` (`required|integer|exists:institutions,id`), `department_id` (`required|integer|exists:departments,id`), `name` (`required|string|max:255`), `code` (`required|string|max:64`), `degree_type` (`required|string|max:32`), `total_credits` (`required|numeric|min:0`), `is_active` (`sometimes|boolean`).
  - **Accepted (`201 Created`, Variant A):** Returns `ProgramResource`. · **Rejected:** `401`, `422`.
- **`GET /api/v1/programs/{program}` (`200 OK`, Variant A)** · **Rejected:** `404`.

### 4.4 Academic Years (`/academic-years`)
- **`GET /api/v1/academic-years` (`200 OK`, Variant B):** Query `?page=1` (15/page).
- **`POST /api/v1/academic-years` (`StoreAcademicYearRequest`):**
  ```json
  { "institution_id": 1, "name": "2026-2027", "starts_on": "2026-09-01", "ends_on": "2027-06-30", "is_current": true }
  ```
  - `institution_id` (`required|integer|exists:institutions,id`), `name` (`required|string|max:255`), `starts_on` (`required|date`), `ends_on` (`required|date|after:starts_on`), `is_current` (`sometimes|boolean`).
  - **Accepted (`201 Created`, Variant A):** Returns `AcademicYearResource`. · **Rejected:** `401`, `422` (`ends_on` not after `starts_on`).
- **`GET /api/v1/academic-years/{academic_year}` (`200 OK`, Variant A)** · **Rejected:** `404`.

### 4.5 Terms (`/terms`)
- **`GET /api/v1/terms` (`200 OK`, Variant B):** Query `?page=1` (15/page).
- **`POST /api/v1/terms` (`StoreTermRequest`):**
  ```json
  {
    "institution_id": 1,
    "academic_year_id": 1,
    "name": "Fall 2026",
    "code": "FALL26",
    "starts_on": "2026-09-01",
    "ends_on": "2027-01-15",
    "registration_starts_at": "2026-08-15T08:00:00Z",
    "registration_ends_at": "2026-09-10T23:59:59Z",
    "add_drop_ends_at": "2026-09-17T23:59:59Z",
    "is_current": true
  }
  ```
  - `institution_id` (`required|integer|exists:institutions,id`), `academic_year_id` (`required|integer|exists:academic_years,id`), `name` (`required|string|max:255`), `code` (`required|string|max:64`), `starts_on` (`required|date`), `ends_on` (`required|date|after:starts_on`), `registration_starts_at` (`nullable|date`), `registration_ends_at` (`nullable|date|after_or_equal:registration_starts_at`), `add_drop_ends_at` (`nullable|date`), `is_current` (`sometimes|boolean`).
  - **Accepted (`201 Created`, Variant A):** Returns `TermResource`. · **Rejected:** `401`, `422`.
- **`GET /api/v1/terms/{term}` (`200 OK`, Variant A)** · **Rejected:** `404`.

### 4.6 Rooms (`/rooms`)
- **`GET /api/v1/rooms` (`200 OK`, Variant B):** Query `?page=1` (15/page).
- **`POST /api/v1/rooms` (`StoreRoomRequest`):**
  ```json
  { "institution_id": 1, "campus_id": 1, "building": "Main Building", "code": "HALL-101", "capacity": 150, "room_type": "lecture_hall", "is_active": true }
  ```
  - `institution_id` (`required|integer|exists:institutions,id`), `campus_id` (`nullable|integer|exists:campuses,id`), `building` (`required|string|max:64`), `code` (`required|string|max:64`), `capacity` (`required|integer|min:1`), `room_type` (`sometimes|string|max:32`), `is_active` (`sometimes|boolean`).
  - **Accepted (`201 Created`, Variant A):** Returns `RoomResource`. · **Rejected:** `401`, `422`.
- **`GET /api/v1/rooms/{room}` (`200 OK`, Variant A)** · **Rejected:** `404`.

---

## 5. Academic Core: Courses, Offerings, Materials, Enrollments, Timetable & Exams

All routes require `jwt.auth`.

### 5.1 Courses (`/courses`)
- **`GET /api/v1/courses` (`200 OK`, Variant B):** Query `?page=1` (15/page). Returns `CourseResource[]` (`id`, `institution_id`, `department_id`, `code`, `title`, `credits`, `is_active`, `created_at`, `updated_at`).
- **`POST /api/v1/courses` (`StoreCourseRequest`):**
  ```json
  { "institution_id": 1, "department_id": 1, "code": "CS101", "title": "Introduction to Computer Science", "credits": 3.0, "is_active": true }
  ```
  - `institution_id` (`required|integer|exists:institutions,id`), `department_id` (`required|integer|exists:departments,id`), `code` (`required|string|max:64`), `title` (`required|string|max:255`), `credits` (`required|numeric|min:0|max:99.99`), `is_active` (`sometimes|boolean`).
  - **Accepted (`201 Created`, Variant A):** Returns `CourseResource`. · **Rejected:** `403 FORBIDDEN` (`institution_id !== user.institution_id`), `422`.
- **`GET /api/v1/courses/{course}` (`200 OK`, Variant A)** · **`DELETE /api/v1/courses/{course}` (`200 OK`, Variant A `{ "message": "Course deleted successfully." }`)**.

### 5.2 Course Offerings (`/offerings`)
- **`GET /api/v1/offerings` (`200 OK`, Variant B):** Query `?page=1` (15/page). Returns `CourseOfferingResource[]` (`id`, `institution_id`, `course_id`, `term_id`, `capacity`, `enrolled_count`, `status`, `created_at`, `updated_at`).
- **`POST /api/v1/offerings` (`StoreOfferingRequest`):**
  ```json
  { "institution_id": 1, "course_id": 1, "term_id": 1, "capacity": 60, "status": "open" }
  ```
  - `institution_id` (`required|integer|exists:institutions,id`), `course_id` (`required|integer|exists:courses,id`), `term_id` (`required|integer|exists:terms,id`), `capacity` (`required|integer|min:1|max:65535`), `status` (`sometimes|string|max:24`).
  - **Accepted (`201 Created`, Variant A):** Returns `CourseOfferingResource`. · **Rejected:** `422`.
- **`GET /api/v1/offerings/{offering}` (`200 OK`, Variant A)** · **Rejected:** `404`.

### 5.3 Course Materials (`/courses/{course}/materials` & `/offerings/{course}/materials`)
`{course}` path param accepts EITHER a `CourseOffering` (`public_id` or int `id`) OR a `Course` (`public_id` or int `id`).
- **`GET /api/v1/courses/{course}/materials` & `GET /api/v1/offerings/{course}/materials` (`200 OK`, Variant A):**
  - Returns `[{ "id", "course_offering_id", "media_file_id", "title", "is_published", "download_url", "created_at" }]`. · **Rejected:** `404`.
- **`POST /api/v1/courses/{course}/materials` & `POST /api/v1/offerings/{course}/materials` (`StoreCourseMaterialRequest`):**
  ```json
  { "title": "Week 1 Lecture Slides", "course_offering_id": "01J...", "media_file_id": "01J...", "is_published": true }
  ```
  - `title` (`required|string|max:255`), `course_offering_id` (`sometimes|nullable` — ULID or int), `media_file_id` (`sometimes|nullable` — ULID or int), `is_published` (`sometimes|boolean`, default `true`).
  - **Accepted (`201 Created`, Variant A):** Returns created material with `download_url`. · **Rejected:** `422 OFFERING_NOT_FOUND`, `422 VALIDATION_ERROR`.
- **`GET /api/v1/courses/{course}/materials/{material}/download` (`200 OK`, Variant A):**
  - `{material}` accepts ULID or int. Returns `{ "id", "title", "download_url" }`. · **Rejected:** `404 MATERIAL_NOT_FOUND`.
- **`DELETE /api/v1/courses/{course}/materials/{material}` (`200 OK`, Variant A):** Returns `{ "message": "Material deleted successfully." }`.

### 5.4 Enrollments (`/enrollments`)
- **`GET /api/v1/enrollments` (`200 OK`, Variant B):** Query `?page=1` (15/page). Returns `EnrollmentResource[]` (`id`, `institution_id`, `student_id`, `course_offering_id`, `course_section_id`, `status`, `enrolled_at`, `dropped_at`, `created_at`, `updated_at`).
- **`POST /api/v1/enrollments` (`EnrollStudentRequest`, `idempotency` middleware):**
  - **Headers:** `Idempotency-Key: <UUID-v4>`
  - **Request Body:**
    ```json
    { "institution_id": 1, "student_id": 1, "course_offering_id": 1, "course_section_id": null }
    ```
    - `institution_id` (`required|integer|exists:institutions,id`), `student_id` (`required|integer|exists:students,id`), `course_offering_id` (`required|integer|exists:course_offerings,id`), `course_section_id` (`nullable|integer|exists:course_sections,id`).
  - **Accepted (`201 Created`, Variant A):** Locks `CourseOffering` row (`lockForUpdate()`). `enrolled_count < capacity` → `status: "enrolled"`, `enrolled_at: now()`, increments `enrolled_count`, records `enrollment.confirmed` outbox event. Full capacity → `status: "waitlisted"`. Returns `EnrollmentResource`.
  - **Rejected:** `403 FORBIDDEN` (cross-institution), `409 IDEMPOTENCY_CONFLICT`, `422 VALIDATION_ERROR`, `500` (duplicate `(student_id, course_offering_id)`).
- **`DELETE /api/v1/enrollments/{id}` (`200 OK`, Variant A):**
  - `{id}` accepts ULID or int. Decrements `enrolled_count` if previously `'enrolled'`, sets `status = 'dropped'`, records `enrollment.dropped` outbox event. Returns `{ "message": "Enrollment dropped successfully." }`. · **Rejected:** `404`.

### 5.5 Class Sessions & Exam Sessions (`/class-sessions`, `/exam-sessions`)
- **`GET /api/v1/class-sessions` (`200 OK`, Variant B):** Query `?page=1` (15/page). Returns `ClassSessionResource[]` (`id`, `institution_id`, `course_section_id`, `room_id`, `instructor_employee_id`, `day_of_week`, `starts_at`, `ends_at`, `created_at`, `updated_at`).
- **`POST /api/v1/class-sessions` (`StoreClassSessionRequest`):**
  ```json
  { "institution_id": 1, "course_section_id": 1, "room_id": 1, "instructor_employee_id": 1, "day_of_week": 1, "starts_at": "09:00", "ends_at": "10:30" }
  ```
  - `institution_id` (`required|integer|exists:institutions,id`), `course_section_id` (`required|integer|exists:course_sections,id`), `room_id` (`nullable|integer|exists:rooms,id`), `instructor_employee_id` (`nullable|integer|exists:employees,id`), `day_of_week` (`required|integer|min:0|max:6`), `starts_at` (`required|date_format:H:i`), `ends_at` (`required|date_format:H:i|after:starts_at`).
  - **Accepted (`201 Created`, Variant A):** Returns `ClassSessionResource`. · **Rejected:** `422` (`ends_at <= starts_at` or invalid `H:i`).
- **`GET /api/v1/exam-sessions` (`200 OK`, Variant B):** Query `?page=1` (15/page). Returns `ExamSessionResource[]`.
- **`POST /api/v1/exam-sessions` (`StoreExamSessionRequest`):**
  ```json
  { "institution_id": 1, "course_offering_id": 1, "room_id": 1, "exam_type": "final", "starts_at": "2027-01-10T09:00:00Z", "ends_at": "2027-01-10T12:00:00Z" }
  ```
  - `institution_id` (`required|integer|exists:institutions,id`), `course_offering_id` (`required|integer|exists:course_offerings,id`), `room_id` (`nullable|integer|exists:rooms,id`), `exam_type` (`required|string|max:24`), `starts_at` (`required|date`), `ends_at` (`required|date|after:starts_at`).
  - **Accepted (`201 Created`, Variant A):** Returns `ExamSessionResource`. · **Rejected:** `422`.

---

## 6. Academic Operations: Grades, Assignments & Attendance

All routes require `jwt.auth`.

### 6.1 Gradebook (`/grades`)
**`StudentCourseGradeResource`:** `{ "id", "enrollment_id", "course_offering_id", "student_id", "grading_scheme_id", "total_score", "numeric_score", "letter_grade", "grade_points", "status", "published_at", "created_at", "updated_at" }`.
- **`GET /api/v1/grades` (`200 OK`, Variant B):**
  - Query: `?course_offering_id=<ULID|int>&student_id=<ULID|int>&status=published&page=1&per_page=15`.
- **`POST /api/v1/grades` (`RecordGradeRequest`):**
  ```json
  {
    "enrollment_id": 1,
    "course_offering_id": 1,
    "student_id": 1,
    "grading_scheme_id": 1,
    "numeric_score": 92.5,
    "letter_grade": "A",
    "grade_points": 4.0,
    "status": "draft",
    "reason": "Final exam graded"
  }
  ```
  - `enrollment_id` (`required|integer|exists:enrollments,id`), `course_offering_id` (`required|integer|exists:course_offerings,id`), `student_id` (`required|integer|exists:students,id`), `grading_scheme_id` (`nullable|integer|exists:grading_schemes,id`), `numeric_score` (`required|numeric|min:0|max:100`), `letter_grade` (`nullable|string|max:10`), `grade_points` (`nullable|numeric|min:0|max:10`), `status` (`sometimes|string|in:draft,approved`), `reason` (`nullable|string|max:500`).
  - **Accepted (`201 Created`, Variant A):** Returns `StudentCourseGradeResource`. · **Rejected:** `422`, `500` if grade already `'published'`.
- **`PUT /api/v1/grades/{grade}` (`UpdateGradeRequest`):**
  - Path `{grade}`: ULID or int.
  - Body (all `sometimes`):
    ```json
    { "total_score": 94.0, "numeric_score": 94.0, "letter_grade": "A", "grade_points": 4.0, "status": "approved" }
    ```
    - `total_score` / `numeric_score` (`numeric|min:0`), `letter_grade` (`nullable|string|max:5`), `grade_points` (`nullable|numeric|min:0|max:10`), `status` (`in:draft,submitted,approved,published`).
  - **Accepted (`200 OK`, Variant A):** Returns `StudentCourseGradeResource`. · **Rejected:** `404`, `422`.
- **`POST /api/v1/grades/batch` (`BatchGradesRequest`):**
  ```json
  { "course_offering_id": "01J...", "grade_ids": ["01J..."], "status": "published" }
  ```
  - `course_offering_id` (`sometimes`, ULID or int), `grade_ids` (`sometimes|array`), `status` (`sometimes|in:submitted,approved,published`, default `"published"`).
  - **Accepted (`200 OK`, Variant A):** `{ "updated_count": 12, "status": "published", "message": "Batch grades updated to published successfully." }`. · **Rejected:** `422`.
- **`POST /api/v1/grades/{grade}/publish` (`200 OK`, Variant A):** No body. Transitions `draft`/`submitted`/`approved` → `published`, emits `grades.published` outbox event. · **Rejected:** `404`, `500` if already published.
- **`POST /api/v1/grades/{grade}/amendments` (`StoreGradeAmendmentRequest`):**
  ```json
  { "proposed_numeric_score": 95.0, "proposed_letter_grade": "A+", "reason": "Re-grading bonus Q3" }
  ```
  - `proposed_numeric_score` (`required|numeric|min:0|max:100`), `proposed_letter_grade` (`nullable|string|max:10`), `reason` (`required|string|max:1000`).
  - **Accepted (`201 Created`, Variant A):** Returns `GradeAmendmentResource`. · **Rejected:** `404`, `422`.

### 6.2 Assignments & Submissions (`/assignments`)
- **`GET /api/v1/assignments` (`200 OK`, Variant B):** Query `?course_offering_id=<int>&page=1&per_page=15`. Returns `AssignmentResource[]`.
- **`POST /api/v1/assignments` (`StoreAssignmentRequest`):**
  ```json
  {
    "course_offering_id": 1,
    "title": "Lab Report 1",
    "description": "Analyze time complexity",
    "max_score": 100,
    "weight": 15,
    "due_at": "2026-12-05T23:59:59Z",
    "is_published": true
  }
  ```
  - `course_offering_id` (`required|integer|exists:course_offerings,id`), `title` (`required|string|max:200`), `description` (`nullable|string` — validated only), `max_score` (`required|numeric|min:0.01`), `weight` (`required|numeric|min:0|max:100` — required by validation, not stored), `due_at` (`nullable|date`), `is_published` (`sometimes|boolean` — validated only).
  - **Accepted (`201 Created`, Variant A):** Returns `AssignmentResource`. · **Rejected:** `422`.
- **`GET /api/v1/assignments/{assignment}` (`200 OK`, Variant A):** `{assignment}` ULID or int. · **Rejected:** `404`.
- **`GET /api/v1/assignments/{assignment}/submissions` (`200 OK`, Variant B):** Query `?page=1&per_page=20`. Returns `SubmissionResource[]`.
- **`POST /api/v1/assignments/{assignment}/submit` (`SubmitAssignmentRequest`):**
  ```json
  { "student_id": 1, "content": "See attached report.", "attachment_media_id": 10 }
  ```
  - `student_id` (`required|integer|exists:students,id`), `content` (`nullable|string`), `attachment_media_id` (`nullable|integer|exists:media_files,id` — integer PK!).
  - **Accepted (`201 Created`, Variant A):** Returns `SubmissionResource`. · **Rejected:** `404`, `422`.
- **`POST /api/v1/assignments/{assignment}/submissions/{submission}/grade` (`GradeSubmissionRequest`):**
  ```json
  { "score": 95.5, "feedback": "Excellent work." }
  ```
  - `score` (`required|numeric|min:0`), `feedback` (`sometimes|nullable|string|max:1000`).
  - **Accepted (`200 OK`, Variant A):** Returns `SubmissionResource` (`status: "graded"`). · **Rejected:** `404`, `422`.

### 6.3 Attendance & Excuse Requests (`/attendance`)
- **`GET /api/v1/attendance` (`200 OK`, Variant B):** Query `?class_session_id=<int>&student_id=<int>&page=1&per_page=15`. Returns `AttendanceRecordResource[]`.
- **`POST /api/v1/attendance` (`RecordAttendanceRequest`):**
  ```json
  { "class_session_id": 1, "student_id": 1, "status": "present", "remarks": "On time" }
  ```
  - `class_session_id` (`required|integer|exists:class_sessions,id`), `student_id` (`required|integer|exists:students,id`), `status` (`required|string|in:present,absent,late,excused`), `remarks` (`nullable|string|max:500`).
  - **Accepted (`201 Created`, Variant A):** Returns `AttendanceRecordResource`. · **Rejected:** `422`.
- **`POST /api/v1/attendance/sessions` (`SaveAttendanceSessionRequest`):**
  ```json
  {
    "class_session_id": "01J... or 1",
    "records": [
      { "student_id": "01J... or 1", "status": "absent", "remarks": "Illness" }
    ]
  }
  ```
  - `class_session_id` (`required`, ULID or int), `records` (`required|array`), `records.*.student_id` (`required`, ULID or int), `records.*.status` (`required|in:present,absent,late,excused`), `records.*.remarks` (`sometimes|nullable|string|max:255`).
  - **Accepted (`200 OK`, Variant A):** `{ "saved_count": 1, "records": [...] }`. · **Rejected:** `404 SESSION_NOT_FOUND`, `422`.
- **`GET /api/v1/attendance/excuses` (`200 OK`, Variant B):** Query `?page=1&per_page=15`. Student sees own; admins/dept_head/instructor see all institution excuses.
- **`POST /api/v1/attendance/excuses` (`SubmitAttendanceExcuseRequest`):**
  ```json
  { "attendance_record_id": "01J... or 1", "student_id": "01J... or 1", "reason": "Medical certificate attached" }
  ```
  - `attendance_record_id` (`required`, ULID or int), `student_id` (`sometimes`, ULID or int; defaults to record's student), `reason` (`required|string|max:1000`).
  - **Accepted (`201 Created`, Variant A):** `{ "id": "<ULID>", "attendance_record_id": "<ULID>", "status": "pending", "message": "Attendance excuse submitted successfully." }`. · **Rejected:** `404` (`NOT_FOUND` / `STUDENT_NOT_FOUND`), `422`.
- **`POST /api/v1/attendance/excuses/{excuse}/approve` (`200 OK`, Variant A):** No body. Marks excuse `'approved'` and attendance record `'excused'`. Returns `{ "id", "status": "approved" }`.
- **`POST /api/v1/attendance/excuses/{excuse}/reject` (`200 OK`, Variant A):** No body. Marks excuse `'rejected'`. Returns `{ "id", "status": "rejected" }`.

---

## 7. Files & Media Upload/Download Protocol (`/media`)

All `/media` routes **except `DELETE /media/{mediaId}`** allow public or optional Bearer JWT access.

### 7.1 `POST /api/v1/media/upload-init`
- **Request Body (`InitMediaUploadRequest`):**
  ```json
  {
    "filename": "assignment_report.pdf",
    "mime_type": "application/pdf",
    "size_bytes": 1048576,
    "category": "assignment_submission",
    "owner_id": null
  }
  ```
  - `filename` (`required|string|max:255`), `mime_type` (`required|string|max:127`), `size_bytes` (`required|integer|min:1`), `category` (`sometimes|in:users,avatars,profile,courses,assignments,assignment_submission,announcements,events,administrative-documents,community,support,general`), `owner_id` (`sometimes|nullable|string|max:64`).
- **Accepted (`201 Created`, Variant A):** Returns `MediaFileResource` with `upload_url` and `expires_in_seconds: 900`. · **Rejected:** `422`.

### 7.2 `PUT /api/v1/media/{mediaId}/upload`
- **Headers:** `Content-Type: application/octet-stream` (or file MIME) · **Body:** Raw binary bytes.
- **Accepted (`200 OK`, Variant A):** Writes file to disk and sets `scan_status = "clean"`. · **Rejected:** `404 MEDIA_NOT_FOUND`.

### 7.3 `POST /api/v1/media/confirm`
- **Request Body (`ConfirmMediaUploadRequest`):**
  ```json
  { "media_public_id": "01JMEDIA000000000000000001" }
  ```
  - `media_id` (`required_without:media_public_id|string|size:26`) OR `media_public_id` (`required_without:media_id|string|size:26`).
- **Accepted (`200 OK`, Variant A):** Sets `scan_status = "clean"`, returns `MediaFileResource`. · **Rejected:** `422`, `404 MEDIA_NOT_FOUND`.

### 7.4 `GET /api/v1/media/{mediaId}`, `GET .../download`, `POST .../download-url`
- **Path Params:** `mediaId` (`26-char ULID`). No body or query params.
- **`GET /media/{mediaId}` (`200 OK`, Variant A):** Returns `MediaFileResource`. · **Rejected:** `404 MEDIA_NOT_FOUND`.
- **`GET /media/{mediaId}/download` & `POST /media/{mediaId}/download-url` (`200 OK`, Variant A):** `{ "download_url": "https://...", "expires_at": "..." }`. · **Rejected:** `404 MEDIA_NOT_FOUND`, `409 MEDIA_SCAN_PENDING`.

### 7.5 `DELETE /api/v1/media/{mediaId}`
- **Auth:** `jwt.auth` required · **Path Params:** `mediaId` (`26-char ULID`).
- **Accepted (`204 No Content`):** Deletes object & DB record if `uploaded_by === null`, `uploaded_by === user.id`, or `super_admin`/`university_admin`.
- **Rejected:** `401 UNAUTHENTICATED`, `403 PERMISSION_DENIED`, `404 MEDIA_NOT_FOUND`.

---

## 8. Communications: Announcements, Notifications & Events

All routes require `jwt.auth`.
> **Envelope Warning:** `AnnouncementController` (`index`, `show`, `store`, `publish`), `EventController` (`index`, `show`, `store`, `register`), and `NotificationController` (`index`, `markRead`) return **Variant C** (standard Laravel `Resource` / `ResourceCollection`).

### 8.1 Announcements (`/announcements`)
- **`GET /api/v1/announcements` (`200 OK`, Variant C paginated, 20/page):**
  - Query: `?priority=high&page=1` (`priority` optional string filter). Ordered `is_pinned DESC, id DESC`.
- **`POST /api/v1/announcements` (`StoreAnnouncementRequest`):**
  ```json
  {
    "title": "Midterm Exam Schedule Released",
    "body": "Please check your exam timetable under Academic > Exams.",
    "priority": "high"
  }
  ```
  - `title` (`required|string|max:255`), `body` (`required|string`), `priority` (`sometimes|string|in:low,normal,high,urgent`, default `"normal"`).
  - **Accepted (`201 Created`, Variant C):** Creates with `status: "draft"`. · **Rejected:** `422`.
- **`GET /api/v1/announcements/{announcement}` (`200 OK`, Variant C):** `{announcement}` is 26-char ULID. · **Rejected:** `404`.
- **`PUT /api/v1/announcements/{announcement}` (`UpdateAnnouncementRequest`):**
  ```json
  { "title": "Updated Title", "body": "Updated text", "priority": "urgent", "is_pinned": true }
  ```
  - All `sometimes`: `title` (`string|max:255`), `body` (`string`), `priority` (`string|in:low,normal,high,urgent`), `is_pinned` (`boolean`).
  - **Accepted (`200 OK`):** `{ "data": { ...AnnouncementResource } }`. · **Rejected:** `404`, `422`.
- **`DELETE /api/v1/announcements/{announcement}` (`200 OK`):** `{ "data": { "message": "Announcement deleted successfully." } }`.
- **`POST /api/v1/announcements/{announcement}/publish` (`200 OK`, Variant C):** No body. Sets `status = "published"`, `published_at = now()`, emits `announcement.published` outbox event.
- **`POST /api/v1/announcements/{announcement}/read` (`200 OK`):** No body. `{ "data": { "message": "Announcement marked as read." } }`.
- **`POST /api/v1/announcements/{announcement}/pin` (`200 OK`):** No body. Toggles `is_pinned`; returns `{ "data": { "is_pinned": bool, "message": "..." } }`.

### 8.2 Notifications (`/notifications`)
- **`GET /api/v1/notifications` (`200 OK`, Variant C paginated, 20/page):** Query `?page=1`. Returns user's notifications (`id`, `type`, `title`, `body`, `data`, `read_at`, `created_at`).
- **`GET /api/v1/notifications/unread-count` (`200 OK`):** `{ "data": { "unread_count": 4 } }`.
- **`POST /api/v1/notifications/read-all` (`200 OK`):** No body. `{ "data": { "updated_count": 4, "message": "All notifications marked as read." } }`.
- **`POST /api/v1/notifications/{notification}/read` (`200 OK`, Variant C):** No body. `{notification}` is 26-char ULID owned by current user (`404` otherwise).
- **`GET /api/v1/notifications/preferences` (`200 OK`):** `{ "data": [ ...NotificationPreference rows ] }`.
- **`PUT /api/v1/notifications/preferences` (`UpdateNotificationPreferencesRequest`):**
  ```json
  {
    "channel": "push",
    "category": "academic",
    "is_enabled": true,
    "quiet_hours_start": "23:00:00",
    "quiet_hours_end": "07:00:00"
  }
  ```
  - `channel` (`sometimes|string|max:32`, default `"push"`), `category` (`sometimes|string|max:64`, default `"general"`), `is_enabled` (`sometimes|boolean`), `push_enabled` (`sometimes|boolean`, fallback), `email_enabled` (`sometimes|boolean`), `sms_enabled` (`sometimes|boolean`), `quiet_hours_start` (`nullable|string|max:8`), `quiet_hours_end` (`nullable|string|max:8`).
  - **Accepted (`200 OK`):** `{ "data": { ...NotificationPreference } }`. · **Rejected:** `422`.

### 8.3 Events (`/events`)
- **`GET /api/v1/events` (`200 OK`, Variant C paginated, 20/page):** Query `?page=1`. Ordered `starts_at ASC`.
- **`POST /api/v1/events` (`StoreEventRequest`):**
  ```json
  {
    "title": "Annual Tech Summit",
    "description": "Campus-wide engineering & AI showcase.",
    "location": "Main Auditorium",
    "starts_at": "2026-12-10T10:00:00Z",
    "ends_at": "2026-12-10T14:00:00Z",
    "capacity": 200
  }
  ```
  - `title` (`required|string|max:255`), `description` (`nullable|string`), `location` (`nullable|string|max:255`), `starts_at` (`required|date`), `ends_at` (`required|date|after:starts_at`), `capacity` (`nullable|integer|min:1`).
  - **Accepted (`201 Created`, Variant C):** Returns `EventResource`. · **Rejected:** `422`.
- **`GET /api/v1/events/{event}` (`200 OK`, Variant C):** `{event}` is 26-char ULID.
- **`POST /api/v1/events/{event}/register` (`201 Created`, Variant C):** No body. Locks event (`lockForUpdate()`). Returns `EventRegistrationResource` (`status`: `"confirmed"` or `"waitlisted"` with `position`).
- **`DELETE /api/v1/events/{event}/register` (`200 OK`):** `{ "data": { "event_id", "cancelled": bool, "message": "Event registration cancelled." } }`.
- **`POST /api/v1/events/{event}/check-in` (`CheckInEventRequest`):**
  ```json
  { "registration_id": "01J...", "qr_code": null, "user_id": null, "student_id": null }
  ```
  - All fields `sometimes` (omit body to check in current user): `registration_id` (`string`, registration ULID), `qr_code` (`string`, registration ULID), `user_id` (ULID or int), `student_id` (ULID or int).
  - **Accepted (`200 OK`):** `{ "data": { "event_id", "status": "attended", "checked_in_at", "message": "Attendee check-in recorded successfully." } }`.
- **`POST /api/v1/events/{event}/feedback` (`SubmitEventFeedbackRequest`):**
  ```json
  { "rating": 5, "comment": "Brilliant organization!" }
  ```
  - `rating` (`required|integer|min:1|max:5`), `comment` (`sometimes|nullable|string|max:1000`).
  - **Accepted (`200 OK`):** `{ "data": { "id", "event_id", "rating", "comment", "message": "Feedback submitted successfully." } }`. · **Rejected:** `422`.
- **`GET /api/v1/events/{event}/attendees` (`200 OK`):** Query `?page=1` (20/page). `{ "data": [ ...raw event_registrations ], "meta": { "pagination": { ... } } }`.

---

## 9. Services, Complaints, Support Tickets & FAQs

All routes require `jwt.auth`.

### 9.1 Service Catalogue & Requests (`/service-catalogue`, `/service-requests`, `/requests`)
> `/api/v1/requests*` and `/api/v1/service-requests*` are identical aliases.
- **`GET /api/v1/service-catalogue` (`200 OK`, Variant A):** No params. Returns `ServiceCatalogueResource[]` (`id`, `code`, `name`, `fee_amount`, `is_active`, `created_at`).
- **`GET /api/v1/service-requests` & `GET /api/v1/requests` (`200 OK`, Variant B, 20/page):** Query `?page=1`. Lists requester's own requests.
- **`POST /api/v1/service-requests` & `POST /api/v1/requests` (`StoreServiceRequestRequest`):**
  ```json
  {
    "service_catalogue_id": "01JCATALOGUE00000000000001",
    "payload": { "copies": 2, "language": "en", "purpose": "Scholarship" },
    "notes": "Urgent processing requested"
  }
  ```
  - `service_catalogue_id` (`required|string`, 26-char `ServiceCatalogue.public_id`), `payload` (`nullable|array`), `notes` (`nullable|string|max:2000` — validated only).
  - **Accepted (`201 Created`, Variant A):** Creates with `status: "submitted"` + history entry, returns `ServiceRequestResource`. · **Rejected:** `404`, `422`.
- **`GET /api/v1/service-requests/{serviceRequest}` & `GET /api/v1/requests/{serviceRequest}` (`200 OK`, Variant A):** Requester or `super_admin`/`university_admin`/`student_affairs` (`403 PERMISSION_DENIED` otherwise).
- **`PUT|PATCH /api/v1/service-requests/{serviceRequest}` & `PUT|PATCH /api/v1/requests/{serviceRequest}` (`UpdateServiceRequestRequest`):**
  ```json
  { "payload": { "campus": "Main" }, "notes": "Updated campus pickup" }
  ```
  - Requester only (`403 PERMISSION_DENIED` otherwise).
  - `payload` (`sometimes|array`), `payload_json` (`sometimes|array`), `notes` (`sometimes|nullable|string|max:2000`). Merges `payload_json ?? payload` into stored `payload_json`.
  - **Accepted (`200 OK`, Variant A):** Returns updated `ServiceRequestResource`.
- **`POST /api/v1/service-requests/{serviceRequest}/documents` & `POST /api/v1/requests/{serviceRequest}/documents` (`UploadServiceDocumentRequest`):**
  ```json
  { "media_file_id": "01JMEDIA000000000000000001" }
  ```
  - Requester or `super_admin`/`university_admin`/`student_affairs` (`403 PERMISSION_DENIED` otherwise).
  - `media_file_id` (`required`, ULID or int).
  - **Accepted (`201 Created`, Variant A):** `{ "id": <int>, "service_request_id": "<ULID>", "media_file_id": <int>, "created_at": "..." }`. · **Rejected:** `404 MEDIA_NOT_FOUND`, `422`.

### 9.2 Complaints (`/complaints`)
- **`GET /api/v1/complaints` (`200 OK`, Variant B, 20/page):** Query `?page=1`. Lists caller's complaints (`ComplaintResource`).
- **`POST /api/v1/complaints` (`StoreComplaintRequest`):**
  ```json
  {
    "category": "facilities",
    "subject": "Lab 2 Air Conditioning Broken",
    "description": "The AC unit in Lab 2 has not been working for three days.",
    "is_anonymous": false
  }
  ```
  - `category` (`required|string|max:100`), `subject` (`required|string|max:255`), `description` (`required|string|max:5000`), `is_anonymous` (`sometimes|boolean`, default `false`).
  - **Accepted (`201 Created`, Variant A):** Creates with `status: "open"`, returns `ComplaintResource`. · **Rejected:** `422`.

### 9.3 Support Tickets (`/support-tickets`)
- **`GET /api/v1/support-tickets` (`200 OK`, Variant B, 20/page):** Query `?page=1`. Lists caller's tickets (`SupportTicketResource`).
- **`POST /api/v1/support-tickets` (`StoreSupportTicketRequest`):**
  ```json
  {
    "category": "it",
    "subject": "Cannot download transcript PDF",
    "description": "Getting error 409 when downloading my confirmed transcript.",
    "priority": "high"
  }
  ```
  - `category` (`required|string|max:100`), `subject` (`required|string|max:255`), `description` (`required|string|max:5000`), `priority` (`sometimes|string|in:low,normal,high,urgent`, default `"normal"`).
  - **Accepted (`201 Created`, Variant A):** Creates ticket (`status: "open"`) and first message, returns `SupportTicketResource`. · **Rejected:** `422`.
- **`GET /api/v1/support-tickets/{ticket}` (`200 OK`, Variant A):** Owner or `super_admin`/`university_admin`/`support_agent` (`403 PERMISSION_DENIED` otherwise). Returns `{ "ticket": {...}, "messages": [...] }`.
- **`POST /api/v1/support-tickets/{ticket}/reply` (`ReplySupportTicketRequest`):**
  ```json
  { "body": "Here is a screenshot of the error code." }
  ```
  - Owner or `super_admin`/`university_admin`/`support_agent` (`403 PERMISSION_DENIED` otherwise).
  - `body` (`required|string|max:5000`).
  - **Accepted (`201 Created`, Variant A):** `{ "id", "ticket_id": "<ULID>", "user_id", "body", "created_at" }`. · **Rejected:** `422`.

### 9.4 FAQs (`/faqs`)
- **`GET /api/v1/faqs` (`200 OK`, Variant A):** Query `?category=academic` (optional). Returns published FAQs for institution: `[{ "id", "category", "question", "answer", "order" }]`.

---

## 10. Real-Time Chat, WebSockets, Blocking & Content Moderation

All routes require `jwt.auth`.

### 10.1 WebSocket Channel Auth (`GET|POST /api/v1/broadcasting/auth`)
- **Headers:** `Authorization: Bearer <access_token>`, `Content-Type: application/x-www-form-urlencoded` (or JSON)
- **Request Body:**
  ```json
  { "socket_id": "12345.67890", "channel_name": "private-conversation.01JCONVERSATION00000000001" }
  ```
- **Accepted (`200 OK`):** Pusher auth token when caller is an active member (`left_at IS NULL`) of the conversation in the same institution; **Rejected (`403`)** otherwise.

### 10.2 Conversations (`/conversations`)
- **`GET /api/v1/conversations` (`200 OK`, Variant A):** Lists up to 50 active conversations with `unread_count`, `last_message`, `members[]`.
- **`POST /api/v1/conversations` (`CreateConversationRequest`):**
  - **Direct:**
    ```json
    { "type": "direct", "recipient_id": "01JUSERULID000000000000001" }
    ```
  - **Group:**
    ```json
    { "type": "group", "title": "CS101 Study Group", "member_ids": ["01J...", "01J..."] }
    ```
  - Rules: `type` (`required|in:direct,group,department_support`), `recipient_id` (`required_if:type,direct|nullable|string|size:26`), `title` (`required_if:type,group|nullable|string|min:2|max:160`), `member_ids` (`required_if:type,group|nullable|array|min:1|max:200`, `member_ids.*`: `string|size:26`), `department_id` (`required_if:type,department_support|nullable|string|size:26`).
  - **Accepted (`201 Created`, Variant A):** Returns `ConversationResource`.
  - **Rejected:** `422 INVALID_TYPE` (`department_support` not supported in controller), `422` (self-DM), `403 USER_BLOCKED`, `404`.
- **`GET /api/v1/conversations/{conversation}` (`200 OK`, Variant A):** Active members only (`403`, `404`).
- **`POST /api/v1/conversations/{conversation}/read` (`MarkReadRequest`):**
  ```json
  { "last_message_id": "01JMESSAGE0000000000000001" }
  ```
  - `last_message_id` (`nullable|string`). Defaults to `conversation.last_message_id` if omitted.
  - **Accepted (`200 OK`, Variant A):** `{ "read": true }`.
- **`POST /api/v1/conversations/{conversation}/members` (`AddMemberRequest`):**
  ```json
  { "user_id": "01JUSERULID000000000000002" }
  ```
  - `user_id` (`required|string|size:26`).
  - **Accepted (`200 OK`, Variant A):** `{ "added": true }`. · **Rejected:** `422` (non-group), `403` (not owner/admin or `USER_BLOCKED`), `404`.
- **`DELETE /api/v1/conversations/{conversation}/members/{user}` (`200 OK`, Variant A):** `{user}` ULID or int. Self-leave or owner/admin kick (owner cannot be kicked). Returns `{ "removed": true }`.

### 10.3 Messages & Reactions (`/conversations/{conversation}/messages`, `/messages`)
- **`GET /api/v1/conversations/{conversation}/messages` (`200 OK`, Variant D):**
  - Query: `?cursor=<message_public_id_or_int>&before_id=<int>&limit=30` (`limit` clamped `1..100`).
- **`POST /api/v1/conversations/{conversation}/messages` (`SendMessageRequest`):**
  ```json
  {
    "body": "Did you check the midterm date?",
    "client_message_id": "c7a8b9d0-1234-4abc-9def-0123456789ab",
    "message_type": "text",
    "media_ids": ["01JMEDIA000000000000000001"],
    "reply_to_message_id": "01JMESSAGE0000000000000001"
  }
  ```
  - `body` (`nullable|string|max:5000|required_without:media_ids`), `client_message_id` (`nullable|string|max:128`), `message_type` (`nullable|in:text,media,system`), `media_ids` (`nullable|array|max:10` of 26-char ULIDs), `reply_to_message_id` (`nullable|string`), `attachments` (`nullable|array` — ignored by service; always use `media_ids`!).
  - **Accepted (`201 Created`, Variant A):** Returns `MessageResource`, broadcasts `message.sent`. · **Rejected:** `403` (non-member or `USER_BLOCKED`), `422` (`INVALID_REPLY_TARGET` or missing body & media_ids).
- **`PATCH /api/v1/messages/{message}` (`EditMessageRequest`):**
  ```json
  { "body": "Edited message text" }
  ```
  - `{message}` ULID or int. `body` (`required|string|max:5000`).
  - **Accepted (`200 OK`, Variant A):** Author only, non-deleted, within **15 minutes**. · **Rejected:** `403`, `422` (`MESSAGE_EDIT_WINDOW_EXPIRED`).
- **`DELETE /api/v1/messages/{message}` (`200 OK`, Variant A):** Author or conversation `owner`/`admin`. Soft-deletes message.
- **`POST /api/v1/messages/{message}/reactions` (`AddReactionRequest`, `200 OK`, Variant A):**
  ```json
  { "emoji": "👍" }
  ```
  - `emoji` (`required|string|max:32`). Returns `{ "emoji": "👍", "user_id": "<ULID>" }`.
- **`DELETE /api/v1/messages/{message}/reactions/{reactionCode}` (`200 OK`, Variant A):** Returns `{ "removed": true }`.

### 10.4 User Blocks & Content Moderation
- **`GET /api/v1/me/blocks` (`200 OK`, Variant A):** Returns `UserBlockResource[]` (`user_id`, `name`, `email`, `blocked_at`).
- **`POST /api/v1/users/{user}/block` (`200 OK`, Variant A):** `{user}` ULID or int. Returns `{ "blocked": true }`. · **Rejected:** `422 SELF_BLOCK_FORBIDDEN`, `404`.
- **`DELETE /api/v1/users/{user}/block` (`200 OK`, Variant A):** Returns `{ "unblocked": true }`.
- **`POST /api/v1/content-reports` (`StoreContentReportRequest`):**
  ```json
  {
    "target_type": "message",
    "target_id": "01JMESSAGE0000000000000001",
    "reason": "harassment",
    "details": "Inappropriate language in course chat."
  }
  ```
  - `target_type` (`required|string|max:100`), `target_id` (`required|string|max:255`), `reason` (`required|string|max:255`), `details` (`nullable|string|max:2000`).
  - **Accepted (`201 Created`, Variant A):** `{ "id", "target_type", "target_id", "reason", "status": "pending" }`. · **Rejected:** `403`, `404`, `409 REPORT_ALREADY_SUBMITTED`, `422`.

---

## 11. Community Feed, Groups & Clubs (`/community`)

All routes require `jwt.auth` and are scoped to `user.institution_id`.

### 11.1 Posts, Likes, Bookmarks & Comments
- **`GET /api/v1/community/posts` (`200 OK`, Variant B, 20/page):** Query `?group_id=<ULID|int>&page=1`. Returns `SocialPostResource[]` (`id`, `group_id`, `social_group_id`, `author_id`, `content`, `body`, `status`, `visibility`, `likes_count`, `comments_count`, `created_at`).
- **`POST /api/v1/community/posts` (`StorePostRequest`):**
  ```json
  {
    "group_id": "01JGROUP000000000000000001",
    "content": "Anyone studying for CS101 tonight in Main Hall?",
    "visibility": "group"
  }
  ```
  - `group_id` (`sometimes|nullable`, ULID or int), `content` (`required|string|max:5000`), `visibility` (`sometimes|string|in:public,group,followers`).
  - **Accepted (`201 Created`, Variant A):** Returns `SocialPostResource`. · **Rejected:** `422`.
- **`GET /api/v1/community/posts/{post}` (`200 OK`, Variant A):** `{post}` 26-char ULID. · **Rejected:** `404`.
- **`DELETE /api/v1/community/posts/{post}` (`200 OK`, Variant A):** Author or `super_admin`/`university_admin` (`403 PERMISSION_DENIED` otherwise). Returns `{ "message": "Post deleted successfully." }`.
- **`POST /api/v1/community/posts/{post}/like` (`200 OK`, Variant A):** No body. Toggles like; returns `{ "liked": bool, "likes_count": int }`.
- **`POST /api/v1/community/posts/{post}/save` (`200 OK`, Variant A):** No body. Toggles bookmark; returns `{ "saved": bool, "message": "..." }`.
- **`GET /api/v1/community/saved` (`200 OK`, Variant B, 20/page):** Query `?page=1`. Lists saved `SocialPostResource[]`.
- **`GET /api/v1/community/posts/{post}/comments` (`200 OK`, Variant B, 20/page):** Query `?page=1`. Lists `SocialCommentResource[]` (`id`, `author_id`, `body`, `created_at`).
- **`POST /api/v1/community/posts/{post}/comments` (`StoreSocialCommentRequest`):**
  ```json
  { "body": "I'll be there at 7 PM!" }
  ```
  - `body` (`required|string|max:2000`).
  - **Accepted (`201 Created`, Variant A):** `{ "id", "post_id", "author_id", "body", "created_at" }`. · **Rejected:** `404`, `422`.

### 11.2 Groups & Clubs
- **`GET /api/v1/community/groups` & `GET /api/v1/community/clubs` (`200 OK`, Variant B, 20/page):** Query `?page=1`. Returns `SocialGroupResource[]` (`id`, `name`, `slug`, `is_private`, `created_at`).
- **`POST /api/v1/community/groups` (`StoreSocialGroupRequest`):**
  ```json
  { "name": "Mobile Dev Club", "is_private": false }
  ```
  - `name` (`required|string|max:255`), `is_private` (`nullable|boolean`, default `false`).
  - **Accepted (`201 Created`, Variant A):** Creates group with unique slug and adds creator as `admin`. · **Rejected:** `422`.
- **`POST /api/v1/community/groups/{group}/join` (`200 OK`, Variant A):** No body. `{ "group_id", "joined": true, "message": "Joined group successfully." }`.
- **`POST /api/v1/community/groups/{group}/leave` (`200 OK`, Variant A):** No body. `{ "group_id", "joined": false, "message": "Left group successfully." }`.
- **`GET /api/v1/community/groups/{group}/posts` (`200 OK`, Variant B, 20/page):** Query `?page=1`. Lists `SocialPostResource[]` for that group.

---

## 12. Digital Library (`/library`)

All routes require `jwt.auth` and are institution-scoped.
- **`GET /api/v1/library/books` (`200 OK`, Variant B, 20/page):** Query `?search=Clean+Architecture&page=1`. Returns `BookResource[]`.
- **`GET /api/v1/library/books/{book}` (`200 OK`, Variant A):** `{book}` is 26-char ULID. Returns `BookResource`.
- **`POST /api/v1/library/loans` (`BorrowBookRequest`):**
  ```json
  { "book_id": "01JBOOK0000000000000000001", "due_at": "2026-12-11T00:00:00Z" }
  ```
  - `book_id` (`required|string|size:26`), `due_at` (`sometimes|nullable|date` — validated only; server sets `due_at = now()->addDays(14)`).
  - **Accepted (`201 Created`, Variant A):** Locks available `BookCopy`, marks `'borrowed'`, decrements `available_copies`, returns `BookLoanResource`. · **Rejected:** `404` (no available copy / missing book), `422`.
- **`POST /api/v1/library/loans/{id}/return` & `POST /api/v1/library/returns` (`ReturnBookRequest`):**
  ```json
  { "loan_id": "01JLOAN0000000000000000001" }
  ```
  - When using `/loans/{id}/return`, `{id}` is in path (body optional); when using `/returns`, provide `loan_id` or `id` (`sometimes|string`) in body.
  - **Accepted (`200 OK`, Variant A):** Loan owner or `super_admin`/`university_admin`/`librarian`. Returns `{ "message": "Book returned successfully.", "loan": { ...BookLoanResource } }`. · **Rejected:** `403`, `404`, `422` (if neither path `id` nor body `loan_id`/`id` supplied).
- **`GET /api/v1/library/reservations` (`200 OK`, Variant B, 20/page):** Query `?page=1`. Lists user's reservations.
- **`POST /api/v1/library/reservations` (`ReserveBookRequest`):**
  ```json
  { "book_id": "01JBOOK0000000000000000001" }
  ```
  - `book_id` (`required|string`).
  - **Accepted (`201 Created`, Variant A):** Creates 3-day reservation (`status: "reserved"`), returns `{ "reservation_id", "id", "book_id", "book_title", "status", "expires_at", "message" }`. · **Rejected:** `404`, `422`.
- **`DELETE /api/v1/library/reservations/{reservation}` (`200 OK`, Variant A):** `{reservation}` is 26-char ULID owned by caller. Sets `status = "cancelled"`.
- **`GET /api/v1/library/history` (`200 OK`, Variant B, 20/page):** Query `?page=1`. Lists caller's `BookLoanResource[]`.

---

## 13. Finance, Stripe Payments & Webhooks (`/finance`, `/webhooks/payments`)

- **`GET /api/v1/finance/assessments` (`jwt.auth`, `200 OK`, Variant B, 20/page):** Query `?page=1`. Lists caller's `StudentFeeAssessmentResource[]`.
- **`GET /api/v1/finance/transactions` (`jwt.auth`, `200 OK`, Variant B, 20/page):** Query `?page=1`. Lists caller's `PaymentTransaction` rows.
- **`POST /api/v1/finance/payment-intents` (`jwt.auth`, `idempotency` middleware, `CreatePaymentIntentRequest`):**
  - **Headers:** `Idempotency-Key: <UUID-v4>`
  - **Request Body:**
    ```json
    { "assessment_id": "01JASSESSMENT00000000000001", "provider": "stripe" }
    ```
    - `assessment_id` (`required`, ULID or int), `amount_cents` (`sometimes|integer|min:1`, overridden by server), `amount` (`sometimes|numeric|min:0.01`, overridden by server), `currency` (`sometimes|string|size:3`, overridden by server), `provider` (`sometimes|string|max:50`, default `"stripe"`; accepted: `"stripe"`, `"stripe_like"`).
  - **Accepted (`201 Created`, Variant A):** Returns `PaymentIntentResource` with server-computed remaining balance & `client_secret`. · **Rejected:** `404`, `409 IDEMPOTENCY_CONFLICT`, `422`, `500` (already paid / unsupported provider).
- **`POST /api/v1/finance/refunds` (`jwt.auth`, `RequestRefundRequest`):**
  ```json
  { "payment_transaction_id": "01JTX000000000000000000001", "amount": 50.0, "reason": "Duplicate lab fee charge" }
  ```
  - `payment_transaction_id` (`required_without:payment_intent_id`, ULID or int), `payment_intent_id` (`required_without:payment_transaction_id`, ULID or int), `amount` (`sometimes|numeric|min:0.01`), `amount_cents` (`sometimes|integer|min:1`), `reason` (`required|string|max:1000`).
  - **Accepted (`201 Created`, Variant A):** `{ "id", "payment_transaction_id", "amount", "status", "created_at" }`. · **Rejected:** `404 TRANSACTION_NOT_FOUND`, `422`, `500` (`amount <= 0` or `> transaction.amount`).
- **`POST /api/v1/webhooks/payments/{provider}` (Public HMAC Webhook):**
  - **Headers:** `X-Webhook-Signature: <hmac_sha256_hex>` (or `X-Signature`).
  - **Body:**
    ```json
    {
      "id": "evt_12345",
      "type": "payment_intent.succeeded",
      "data": { "provider_intent_id": "pi_...", "provider_transaction_id": "ch_...", "amount": "2500.00" }
    }
    ```
  - **Accepted (`200 OK`, Variant A):** `{ "status": "processed"|"duplicate", "provider", "provider_event_id", "transaction_id" }`. · **Rejected:** `401` invalid signature.

---

## 14. Dashboards, Offline Delta Sync & Admin Observability

All routes require `jwt.auth`.

### 14.1 Role Dashboards (`/me/dashboard`, `/instructor/dashboard`, `/staff/dashboard`, `/admin/dashboard`)
- **Headers:** Optional `If-None-Match: "<etag>"` → returns `304 Not Modified` when unchanged.
- **Accepted (`200 OK`, Variant A + `ETag` header, cached 60s):**
  - `GET /api/v1/me/dashboard` · `GET /api/v1/instructor/dashboard` · `GET /api/v1/staff/dashboard` · `GET /api/v1/admin/dashboard`.

### 14.2 Offline Delta Sync (`GET /api/v1/sync/delta`)
- **Query:** `?since=2026-11-27T12:00:00Z` (optional; defaults to `now()->subDay()`).
- **Headers:** Optional `If-None-Match: "<etag>"` → `304 Not Modified`.
- **Accepted (`200 OK`, Variant A + `ETag` header):** Returns `{ since, server_time, entities: { enrollments, timetable_events, assignments, announcements, notifications } }` (capped at 200 raw rows per entity).

### 14.3 Admin Observability, Analytics & Audit Endpoints
- **`GET /api/v1/analytics` (`200 OK`, Variant A):** No params. Returns institution aggregate counts + `system_timestamp`.
- **`GET /api/v1/metrics` (`200 OK`, `text/plain; version=0.0.4`):** Prometheus metrics text exposition.
- **`GET /api/v1/audit-logs` (`200 OK`, Variant B):** Query `?page=1&per_page=25` (max `100`).
- **`POST /api/v1/audit-logs` (`StoreAuditLogRequest`):**
  ```json
  {
    "action": "mobile.screen_viewed",
    "subject_type": "course",
    "subject_id": "01JCOURSE00000000000000001",
    "metadata": { "device": "Android Galaxy S24", "app_version": "1.2.0" }
  }
  ```
  - `action` (`required|string|max:128`), `subject_type` (`nullable|string|max:128`, default `"client_event"`), `subject_id` (`nullable|string|max:64`), `metadata` (`nullable|array`).
  - **Accepted (`201 Created`, Variant A):** `{ "id": "<ULID>", "action", "created_at" }`. · **Rejected:** `422`.
- **`GET /api/v1/outbox-events/dead-letter` (`200 OK`, Variant B):** Query `?page=1&per_page=25` (max `100`).
- **`POST /api/v1/outbox-events/{eventId}/replay` (`200 OK`, Variant A):** No body. `{eventId}` accepts `event_id` (ULID) or int `id`. Resets failed outbox event for retry (`404` if missing).
- **`GET /api/v1/security/incidents` (`200 OK`, Variant B):** Query `?page=1&per_page=25` (max `100`).
