# Authentication, JWT & Token Refresh

Campus Hub uses **RS256 JWT** access tokens paired with rotating refresh tokens. Auth endpoints are rate-limited (`throttle:auth` for login/register/refresh, `throttle:otp` for password reset).

## 1. Login (`POST /api/v1/auth/login`)

- **Auth:** Public (`throttle:auth`)
- **Request Body:**
  ```json
  {
    "email": "student@cu.edu.eg",
    "password": "secret-password",
    "device_id": "optional-device-uuid"
  }
  ```
- **Standard Response (`200 OK`):**
  ```json
  {
    "data": {
      "user": { "id": "01J...", "name": "Omar Ahmed", "email": "student@cu.edu.eg", "...": "..." },
      "access_token": "eyJhbGciOiJSUzI1NiIs...",
      "refresh_token": "def50200...",
      "token_type": "Bearer",
      "expires_in": 900
    },
    "meta": { "request_id": "...", "timestamp": "..." }
  }
  ```

## 2. Two-Factor Authentication (2FA) Flow

If the user has 2FA enabled, `POST /api/v1/auth/login` returns `200 OK` with `two_factor_required: true` instead of tokens:

```json
{
  "data": {
    "two_factor_required": true,
    "challenge_token": "01J...",
    "temp_token": "01J...",
    "user_id": "01J...",
    "message": "Two-factor authentication code required."
  }
}
```

Complete login by calling `POST /api/v1/auth/2fa/login`:
- **Request Body:**
  ```json
  {
    "challenge_token": "01J...",
    "code": "123456",
    "device_id": "optional-device-uuid"
  }
  ```
- **Response (`200 OK`):** Same `{ user, access_token, refresh_token, token_type, expires_in }` payload as standard login.

### 2FA Management (Authenticated)
- `GET /api/v1/auth/2fa` — Check `two_factor_enabled` and `has_secret`.
- `POST /api/v1/auth/2fa` or `POST /api/v1/auth/2fa/setup` — Generate TOTP secret & provisioning URI.
- `POST /api/v1/auth/2fa/verify` — Verify TOTP code to enable 2FA.
- `POST /api/v1/auth/2fa/disable` — Disable 2FA.

## 3. Token Refresh (`POST /api/v1/auth/refresh`)

- **Auth:** Public (`throttle:auth`)
- **Request Body:**
  ```json
  {
    "refresh_token": "def50200..."
  }
  ```
- **Response (`200 OK`):**
  ```json
  {
    "data": {
      "access_token": "eyJhbGciOiJSUzI1NiIs...",
      "refresh_token": "new_refresh_token...",
      "token_type": "Bearer",
      "expires_in": 900
    }
  }
  ```

### Mobile Refresh Interceptor Pattern (Single-Flight Mutex)
Because refresh tokens rotate, concurrent `401` responses must **not** trigger multiple simultaneous `/auth/refresh` calls:
1. Intercept any `401 UNAUTHENTICATED` response (excluding `/auth/login` and `/auth/refresh`).
2. Acquire a single-flight mutex/lock so only one refresh request is in flight at a time.
3. Other concurrent failed requests await the same refresh promise/future.
4. Store the new `access_token` and `refresh_token` securely (Keychain / EncryptedSharedPreferences), then retry the original request once with the new `Authorization: Bearer <access_token>` header.
5. If `/auth/refresh` itself fails (`401`/`422`), clear local tokens and navigate to the login screen.

## 4. Logout & Session Management

All session endpoints require `jwt.auth`:

- **Logout current session:** `POST /api/v1/auth/logout` — Revokes the current access token's `jti` and returns `204 No Content`.
- **Logout all sessions:** `POST /api/v1/auth/logout-all` — Revokes all active tokens/sessions for the user and returns `204 No Content`.
- **List active sessions:** `GET /api/v1/auth/sessions` — Returns active refresh token sessions.
- **Revoke a specific session:** `DELETE /api/v1/auth/sessions/{sessionId}` — Revokes a single session by ID.
