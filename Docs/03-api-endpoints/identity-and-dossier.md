# Identity & Dossier Endpoints

All paths are relative to `/api/v1`. Unless marked **Public**, all endpoints require `jwt.auth` (`Authorization: Bearer <access_token>`).

## Authentication & Sessions

| Method | Path | Auth / Middleware | Description |
| :--- | :--- | :--- | :--- |
| `POST` | `/auth/login` | Public, `throttle:auth` | Authenticate with email/password; returns JWT pair or `two_factor_required` challenge |
| `POST` | `/auth/2fa/login` | Public, `throttle:auth` | Complete 2FA login using `challenge_token` / `temp_token` and TOTP/recovery code |
| `POST` | `/auth/register` | Public, `throttle:auth` | Register a new user account |
| `POST` | `/auth/refresh` | Public, `throttle:auth` | Exchange a valid `refresh_token` for a new access/refresh token pair |
| `POST` | `/auth/forgot-password` | Public, `throttle:otp` | Request a password-reset OTP |
| `POST` | `/auth/verify-otp` | Public, `throttle:otp` | Verify a password-reset OTP |
| `POST` | `/auth/reset-password` | Public, `throttle:otp` | Reset password using verified OTP/token |
| `POST` | `/auth/logout` | `jwt.auth` | Revoke the current refresh/session token |
| `POST` | `/auth/logout-all` | `jwt.auth` | Revoke all active sessions for the current user |
| `GET` | `/auth/me` | `jwt.auth` | Get the authenticated user's profile and roles |
| `PATCH` | `/auth/me` | `jwt.auth` | Update the authenticated user's profile |
| `POST` | `/auth/change-password` | `jwt.auth` | Change password for the authenticated user |
| `GET` | `/auth/sessions` | `jwt.auth` | List active sessions for the authenticated user |
| `DELETE` | `/auth/sessions/{sessionId}` | `jwt.auth` | Revoke a specific session |
| `PUT` | `/auth/privacy` | `jwt.auth` | Update privacy preferences |
| `POST` | `/auth/export-data` | `jwt.auth` | Request personal data export |
| `POST` | `/auth/deactivate` | `jwt.auth` | Deactivate the authenticated user's account |

## Two-Factor Authentication (2FA)

| Method | Path | Auth | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/auth/2fa` | `jwt.auth` | Get current 2FA status for the authenticated user |
| `POST` | `/auth/2fa` | `jwt.auth` | Initialize 2FA setup (alias of `/auth/2fa/setup`) |
| `POST` | `/auth/2fa/setup` | `jwt.auth` | Generate 2FA secret / QR provisioning URI |
| `POST` | `/auth/2fa/verify` | `jwt.auth` | Verify TOTP code and enable 2FA |
| `POST` | `/auth/2fa/disable` | `jwt.auth` | Disable 2FA for the authenticated user |

## Student Academic Profile

| Method | Path | Auth | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/me/academic-profile` | `jwt.auth` | Get the authenticated student's academic profile |

## Staff-Only Student Personal Dossier & Document Archive

Restricted to `role:super_admin,university_admin,student_affairs_staff` (no student access).

| Method | Path | Middleware | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/students/{studentId}/personal-details` | `jwt.auth`, `role:...` | Get a student's personal dossier details |
| `PUT` | `/students/{studentId}/personal-details` | `jwt.auth`, `role:...` | Create or update a student's personal dossier details |
| `GET` | `/students/{studentId}/documents` | `jwt.auth`, `role:...` | List archived documents for a student |
| `POST` | `/students/{studentId}/documents` | `jwt.auth`, `role:...`, `throttle:uploads` | Upload a document to a student's archive |
| `GET` | `/students/{studentId}/documents/{documentId}/download` | `jwt.auth`, `role:...` | Download an archived student document |
| `PATCH` | `/students/{studentId}/documents/{documentId}/status` | `jwt.auth`, `role:...` | Update verification/review status of a student document |
| `DELETE` | `/students/{studentId}/documents/{documentId}` | `jwt.auth`, `role:...` | Delete an archived student document |

## Users, Roles, Permissions, Devices & Institutions

| Method | Path | Middleware | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/institutions` | `jwt.auth` | List institutions |
| `GET` | `/institutions/{institution}` | `jwt.auth` | Show institution details |
| `POST` | `/institutions` | `jwt.auth`, `role:super_admin` | Create an institution |
| `GET` | `/users` | `jwt.auth` | List users |
| `POST` | `/users` | `jwt.auth` | Create a user |
| `GET` | `/users/{user}` | `jwt.auth` | Show user details |
| `PUT`/`PATCH` | `/users/{user}` | `jwt.auth` | Update a user |
| `DELETE` | `/users/{user}` | `jwt.auth` | Delete a user |
| `POST` | `/users/{user}/roles` | `jwt.auth` | Assign roles to a user |
| `GET` | `/roles` | `jwt.auth` | List roles |
| `GET` | `/roles/matrix` | `jwt.auth` | Get role-permission matrix |
| `PUT` | `/roles/{role}/permissions` | `jwt.auth`, `role:super_admin,university_admin` | Update permissions for a role |
| `GET` | `/permissions` | `jwt.auth` | List available permissions |
| `GET` | `/devices` | `jwt.auth` | List registered push/mobile devices for the user |
| `POST` | `/devices` | `jwt.auth` | Register a device |
| `DELETE` | `/devices/{device}` | `jwt.auth` | Unregister a device |
