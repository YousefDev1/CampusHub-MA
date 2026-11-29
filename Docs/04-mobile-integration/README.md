# Mobile Integration Guide

This directory contains the mobile integration documentation for **Campus Hub** (`api/v1`), verified against `routes/api.php` and the backend controllers.

## Base URLs

- **Production:** `https://ro2ya-tech.com/api/v1`
- **Local Development:**
  - Android Emulator: `http://10.0.2.2:8000/api/v1`
  - iOS Simulator / Web: `http://localhost:8000/api/v1`

## Required & Standard Headers

Include these headers on API requests:

```http
Accept: application/json
Content-Type: application/json
Authorization: Bearer <RS256-JWT-Access-Token>
X-Request-Id: <UUID-v4-or-26-char-ULID>
```

| Header | Requirement | Notes |
| --- | --- | --- |
| `Accept` | **Required** | Must be `application/json` so validation and auth errors return JSON instead of redirects. |
| `Content-Type` | **Required** (for JSON bodies) | `application/json` (use `multipart/form-data` only for direct file uploads). |
| `Authorization` | **Required** on `jwt.auth` routes | `Bearer <access_token>`. Omit on public endpoints (`/health`, `/auth/login`, `/auth/register`, `/auth/refresh`, `/auth/forgot-password`, `/auth/verify-otp`, `/auth/reset-password`, `/platform/settings`). |
| `X-Request-Id` | Recommended | Client-generated UUID v4 or 26-char ULID. Echoed in response headers and `meta.request_id` / `error.request_id` for tracing. |
| `Idempotency-Key` | Recommended on mutating endpoints | UUID v4 or ULID. Enforced by `idempotency` middleware on `POST /enrollments` and `POST /finance/payment-intents`. |

## Time & Formatting Standards

- **Timestamps:** UTC ISO-8601 (`YYYY-MM-DDTHH:mm:ssZ`).
- **Response Envelopes:**
  - Standard success: `{ "data": ..., "meta": { "request_id": "...", "timestamp": "..." } }`
  - Standard error: `{ "error": { "code": "...", "message": "...", "details": {...}, "request_id": "..." } }`

## Documents in This Section

1. [auth-jwt-and-refresh.md](./auth-jwt-and-refresh.md) — Login, 2FA flow, token refresh interceptor, logout, and session management.
2. [pagination-idempotency-errors.md](./pagination-idempotency-errors.md) — Pagination, `Idempotency-Key`, and `401`/`403`/`422`/`429` error handling.
3. [realtime-pusher-and-fcm.md](./realtime-pusher-and-fcm.md) — Pusher WebSocket channels, FCM device registration, and notification handling.
4. [student-dossier-and-uploads.md](./student-dossier-and-uploads.md) — Staff-only personal details (`/students/{studentId}/personal-details`), military education fields, media upload flow, and staff-only document archive note.
