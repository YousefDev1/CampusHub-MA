# Campus Hub Backend API Reference

All API routes are prefixed with `/api/v1` (configured in `bootstrap/app.php`).

## Base URL

```
/api/v1
```

## Authentication & Headers

Protected endpoints require an RS256-signed JWT access token via the `Authorization` header:

| Header | Required | Description |
| :--- | :--- | :--- |
| `Authorization` | Protected routes | `Bearer <access_token>` |
| `Accept` | Recommended | `application/json` |
| `Content-Type` | `POST`/`PUT`/`PATCH` | `application/json` (or `multipart/form-data` for file uploads) |
| `Idempotency-Key` | Idempotent routes | Unique key for `POST /enrollments` and `POST /finance/payment-intents` |

## Standard Response Envelope

All `BaseApiController` responses use a consistent JSON envelope:

### Success (`200 OK`, `201 Created`)

```json
{
  "data": {},
  "meta": {
    "request_id": "uuid-or-null",
    "timestamp": "2026-11-29T04:48:52Z"
  }
}
```

### Paginated List (`200 OK`)

```json
{
  "data": [],
  "meta": {
    "request_id": "uuid-or-null",
    "timestamp": "2026-11-29T04:48:52Z",
    "pagination": {
      "current_page": 1,
      "per_page": 15,
      "total": 42,
      "last_page": 3
    }
  }
}
```

### Error (`4xx` / `5xx`)

```json
{
  "error": {
    "code": "ERROR",
    "message": "Human-readable error message",
    "details": null,
    "request_id": "uuid-or-null"
  }
}
```

> **Note:** `GET /health` and `GET /health/ready` return raw `{ "status": "ok" }` / `{ "status": "ok"|"degraded", "checks": { ... } }` without the `data`/`meta` envelope.

## HTTP Status Codes

| Code | Meaning |
| :--- | :--- |
| `200` | OK — Request succeeded |
| `201` | Created — Resource created |
| `204` | No Content — Deletion or action succeeded with empty body |
| `400` | Bad Request — Malformed request or business rule violation |
| `401` | Unauthorized — Missing, invalid, or expired JWT |
| `403` | Forbidden — Authenticated user lacks required role or ownership |
| `404` | Not Found — Resource does not exist or is outside tenant scope |
| `409` | Conflict — Duplicate resource or idempotency conflict |
| `422` | Unprocessable Entity — Validation failed |
| `429` | Too Many Requests — Rate limit exceeded (`throttle:auth`, `throttle:otp`, `throttle:uploads`) |
| `503` | Service Unavailable — Readiness check failed (`database` or `cache` degraded) |

## Endpoint Documentation Index

1. [Identity & Dossier](./identity-and-dossier.md) — Auth, 2FA, sessions, users, roles, permissions, devices, institutions, staff-only `/students/{studentId}/personal-details` & `/students/{studentId}/documents`
2. [Academic & Operations](./academic-and-operations.md) — Faculties, departments, programs, academic years, terms, rooms, courses, offerings, sections, enrollments, timetable, exams, assignments, attendance, gradebook, transcripts
3. [Communications & Community](./communications-and-community.md) — Announcements, events, notifications, community posts/comments/groups/clubs, conversations & messaging, blocking & moderation, service requests, support tickets, complaints
4. [Finance, Library & Support](./finance-library-and-support.md) — Assessments, transactions, payment intents, webhooks, refunds, library books/loans/reservations/history, FAQs (including admin CRUD)
5. [Platform & Search](./platform-and-search.md) — Health, platform/system settings, dashboards, observability (analytics, metrics, audit logs, outbox, security incidents), delta sync, global search, media uploads
