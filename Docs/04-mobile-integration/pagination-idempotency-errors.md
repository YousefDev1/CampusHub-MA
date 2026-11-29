# Pagination, Idempotency & Error Handling

## 1. Pagination

List endpoints return paginated collections with standard pagination query parameters:
- `page` (integer, 1-indexed)
- `per_page` (integer, page size)

Paginated responses from `BaseApiController::paginated()` return `data` (array of items) along with `meta.pagination`:

```json
{
  "data": [...],
  "meta": {
    "request_id": "01J...",
    "timestamp": "2026-11-29T05:00:00Z",
    "pagination": {
      "current_page": 1,
      "per_page": 15,
      "total": 42,
      "last_page": 3
    }
  }
}
```

## 2. Idempotency (`Idempotency-Key`)

Mutating endpoints protected by the `idempotency` middleware (such as `POST /api/v1/enrollments` and `POST /api/v1/finance/payment-intents`) accept an `Idempotency-Key` header:

```http
Idempotency-Key: <UUID-v4-or-ULID>
```

- Generate a fresh UUID v4 or ULID per logical user action (e.g., tapping "Confirm Enrollment" or "Pay").
- If the network times out or the request is retried, **reuse the same `Idempotency-Key`** so the backend replays the original response instead of creating duplicate enrollments or payment intents (keys are scoped per user/institution and cached for 24 hours for responses with status `< 400`).
- Never reuse an `Idempotency-Key` across different payloads, methods, or paths — doing so returns **`409 Conflict`** with `error.code = "IDEMPOTENCY_CONFLICT"`.

## 3. Standard Error Envelope

All non-2xx responses (unless explicitly noted, such as `/health` or `/health/ready`) return:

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

## 4. HTTP Status Codes & Mobile Handling

| Status | Meaning | Mobile Client Action |
| --- | --- | --- |
| `401` | `UNAUTHENTICATED` — Missing/malformed/expired RS256 JWT, revoked `jti`, `iat <= tokens_invalid_before`, or inactive user. | Trigger single-flight `POST /api/v1/auth/refresh`. If refresh fails, clear tokens and redirect to login. |
| `403` | `FORBIDDEN` — Authenticated user lacks the required role or permission (e.g., student calling a staff-only endpoint). | Do not retry. Show an access-denied message or hide the restricted UI action. |
| `422` | `VALIDATION_ERROR` — `FormRequest` validation failed. | Parse `error.details` (`{ field: [messages] }`) and display field-level errors inline. |
| `429` | `TOO_MANY_REQUESTS` — Rate limit exceeded (e.g., `throttle:auth`, `throttle:otp`, `throttle:uploads`). | Respect the `Retry-After` response header (if present), disable the submit button temporarily, and show a cooldown message. |
