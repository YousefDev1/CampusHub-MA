# Campus Hub: Mobile Client API Integration Reference

This document provides complete, exhaustive integration specifications for the **Campus Hub REST API (v1)** designed specifically for the Flutter / React Native / Native Mobile development team.

- **Base URL (Production):** `https://ro2ya-tech.com/api/v1`
- **Protocol:** HTTPS only (TLS 1.3/1.2)
- **Data Exchange Format:** `application/json`
- **Identifier Strategy:** Public identifiers use 26-character Crockford Base32 **ULIDs** (`01ARZ3NDEKTSV4RRFFQ69G5FAV`). Internal auto-increment IDs are strictly internal and never exposed.
- **Time Standard:** ISO-8601 UTC with explicit timezone offsets (`YYYY-MM-DDTHH:mm:ssZ`).

---

## 1. Global Network, Headers & Error Formats

### 1.1 Request Headers
Every mobile client request should send:
```http
Accept: application/json
Content-Type: application/json
X-Request-ID: <UUID-v4-or-ULID>
Authorization: Bearer <RS256-JWT-Access-Token>
X-Idempotency-Key: <UUID-v4> # Required on financial and transactional POST requests
```

### 1.2 Unified Success Response
All endpoints returning single or list resources encapsulate payloads inside a root `data` object:
```json
{
  "data": {
    "public_id": "01J0A1B2C3D4E5F6G7H8J9K0LM",
    "name": "Computer Science"
  }
}
```

For paginated resources:
```json
{
  "data": [ ... ],
  "links": {
    "first": "https://ro2ya-tech.com/api/v1/courses?page=1",
    "last": "https://ro2ya-tech.com/api/v1/courses?page=5",
    "prev": null,
    "next": "https://ro2ya-tech.com/api/v1/courses?page=2"
  },
  "meta": {
    "current_page": 1,
    "from": 1,
    "last_page": 5,
    "per_page": 20,
    "total": 95
  }
}
```

### 1.3 Unified Error Response
Whenever HTTP status is non-2xx (`400`, `401`, `403`, `404`, `409`, `422`, `500`), the payload format is always identical:
```json
{
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "The given data was invalid.",
    "details": {
      "email": [
        "The email field is required."
      ]
    },
    "request_id": "01M8ES1SMTZ9J36147MC3PX06T"
  }
}
```
Standard Error Codes:
- `VALIDATION_ERROR` (422)
- `AUTHENTICATION_REQUIRED` (401)
- `TOKEN_REVOKED` / `TOKEN_EXPIRED` (401)
- `PERMISSION_DENIED` (403)
- `RESOURCE_NOT_FOUND` (404)
- `IDEMPOTENT_CONFLICT` (409)
- `INTERNAL_SERVER_ERROR` (500)

---

## 2. Authentication & Session Security (`/auth`)

The system implements Stateless RS256 JWT with rotating Single-Use Refresh Tokens and Token Reuse Detection.

### `POST /auth/login`
- **Public access**
- Authenticates credentials and registers device fingerprint.
- **Request Body:**
```json
{
  "email": "student@cu.edu.eg",
  "password": "SecretPassword123!",
  "device_id": "android-uuid-9921",
  "device_name": "Samsung Galaxy S24"
}
```
- **Response (200 OK):**
```json
{
  "data": {
    "token_type": "Bearer",
    "access_token": "eyJhbGciOiJSUzI1NiIsInR5cCI6IkpXVCJ9...",
    "expires_in": 900,
    "refresh_token": "rt_01M8EV27...",
    "user": {
      "public_id": "01M8EV27...",
      "name": "Ahmed Ali",
      "email": "student@cu.edu.eg",
      "status": "active",
      "institution_id": 1,
      "roles": ["student"]
    }
  }
}
```

### `POST /auth/refresh`
- **Rotates refresh token upon every invocation.**
- If a refresh token is reused, the security system invalidates the entire refresh token family and marks the user session as compromised.
- **Request Body:**
```json
{
  "refresh_token": "rt_01M8EV27..."
}
```
- **Response (200 OK):** Returns fresh `access_token` and a **new** `refresh_token`.

### `GET /auth/me`
- **Requires:** `Authorization: Bearer <token>`
- Returns current authenticated user profile, permissions, active institution context, and assigned roles.

### `POST /auth/logout`
- Revokes the current access token (`jti` added to database blacklist) and revokes the active refresh token.
- **Request Body:**
```json
{
  "refresh_token": "rt_01M8EV27..."
}
```

### `POST /auth/logout-all`
- Invalidates all active refresh token families for this user across all mobile devices.

---

## 3. Mobile Device Push Registration (`/devices`)

### `GET /devices`
Lists active mobile devices registered for the authenticated account.

### `POST /devices`
Registers the mobile FCM / APNs push token. Must be called immediately after login and on FCM token refresh.
- **Request Body:**
```json
{
  "device_uuid": "e5b8e90e-128a-4f51-93bf-474d284f1b8a",
  "platform": "android", 
  "push_token": "fcm_token_string_here_..."
}
```
*Note: platform must be `android` or `ios`.*

### `DELETE /devices/{device_public_id}`
Unregisters device upon logout.

---

## 4. Notifications & Communication (`/notifications`, `/announcements`, `/events`)

### `GET /notifications`
Paginated in-app notifications.
- Query Parameters: `?page=1&per_page=20`
- Response item includes: `public_id`, `type`, `title`, `body`, `read_at`, `created_at`, `data_json`.

### `POST /notifications/{notification_public_id}/read`
Marks single notification as read.

### `PUT /notifications/preferences`
Updates user preferences for quiet hours and notification channels.
- **Request Body:**
```json
{
  "channel": "push",
  "category": "academic",
  "is_enabled": true,
  "quiet_hours_start": "23:00:00",
  "quiet_hours_end": "07:00:00"
}
```

### `GET /announcements`
Lists broadcasted institutional announcements.
- Supports query filters: `?priority=high&page=1`

### `GET /events` & `POST /events/{event_public_id}/register`
Retrieves university campus events and allows one-tap student registration with capacity tracking and waitlists.

---

## 5. Academic Core (`/courses`, `/offerings`, `/enrollments`, `/class-sessions`, `/exam-sessions`)

### `GET /courses`
- Lists university catalogue courses with prerequisite graphs.

### `GET /offerings`
- Lists open semester course offerings and sections with available capacity.

### `GET /enrollments` & `POST /enrollments`
- Student course registration.
- Uses strict concurrency locks (`lockForUpdate()`) against seat capacity.
- **POST Body:**
```json
{
  "course_offering_id": "01M8EX8Y...",
  "course_section_id": "01M8EX9Z..."
}
```

### `GET /class-sessions`
- Weekly timetable and class schedule.
- Response includes `day_of_week` (1-7), `starts_at`, `ends_at`, `room` (building & code), and `instructor`.

### `GET /exam-sessions`
- Student scheduled midterms, finals, room assignments, and seat distributions.

---

## 6. Academic Operations (`/attendance`, `/grades`, `/assignments`)

### `GET /attendance`
- Retrieves student attendance records, present count, absent sessions, and absence rate.

### `POST /attendance/excuses`
- Submits medical/official excuse for an absence.

### `GET /grades`
- Immutable published gradebook records.
- Fields: `letter_grade` (e.g. `A+`, `B`), `total_score`, `grade_points`, `gpa`.

### `GET /assignments` & `POST /assignments/{assignment_public_id}/submit`
- View coursework tasks, submission deadlines, and submit student files.

---

## 7. Cloudflare R2 Upload & Download Protocol (`/media`)

Direct client-to-storage presigned upload pattern: Mobile never uploads binary bytes to Laravel backend; it uploads directly to Cloudflare R2 via secure presigned S3 URLs.

```mermaid
sequenceDiagram
    autonumber
    Mobile Client->>Backend: POST /media/upload-init (filename, mime, size)
    Backend-->>Mobile Client: Presigned PUT URL + media_public_id
    Mobile Client->>Cloudflare R2: PUT Binary Data to Presigned URL
    Mobile Client->>Backend: POST /media/confirm (media_public_id)
    Backend-->>Mobile Client: Confirmed (status: clean)
```

### 1. `POST /media/upload-init`
```json
{
  "filename": "assignment_report.pdf",
  "mime_type": "application/pdf",
  "size_bytes": 1048576,
  "category": "assignment_submission"
}
```
**Response:**
```json
{
  "data": {
    "media_public_id": "01M8EY11...",
    "upload_url": "https://7e4ab36553588070ad4aa69279d227a5.r2.cloudflarestorage.com/...",
    "expires_in_seconds": 900
  }
}
```

### 2. Client Direct Upload:
HTTP `PUT` with binary payload directly to `upload_url`.

### 3. `POST /media/confirm`
```json
{
  "media_public_id": "01M8EY11..."
}
```

---

## 8. Finance, Fee Assessments & Stripe Payments (`/finance`)

### `GET /finance/assessments`
Lists student semester tuition and fee assessments.
- Status values: `unpaid`, `partial`, `paid`, `overdue`.

### `POST /finance/payment-intents`
Creates a Stripe PaymentIntent with server-side validation.
- Requires `X-Idempotency-Key` header.
- **Request Body:**
```json
{
  "assessment_id": "01M8EZ55...",
  "amount": 2500.00,
  "currency": "EGP"
}
```
- **Response:**
```json
{
  "data": {
    "payment_intent_public_id": "01M8EZ88...",
    "client_secret": "pi_3Mtwx2_secret_...",
    "amount": 2500.00,
    "currency": "EGP",
    "status": "requires_payment_method"
  }
}
```
*The mobile client uses `@stripe/stripe-react-native` or `flutter_stripe` to present the native PaymentSheet using `client_secret`.*

---

## 9. Library Circulation (`/library`)

### `GET /library/books`
Search library catalogue with availability indicators.
- Query parameters: `?search=Clean+Architecture&page=1`
- Includes: `total_copies`, `available_copies`, `isbn`, `authors`.

### `POST /library/loans`
Borrows an available physical copy.
```json
{
  "book_copy_id": "01M8F123..."
}
```

---

## 10. Community & Chat (`/community`, `/conversations`)

### `GET /community/posts` & `POST /community/posts`
Campus social feed, faculty clubs, student posts, comments, and reactions.

### `GET /conversations/{conversation}/messages`
Cursor-paginated real-time messaging between students, advisors, and support.
- Query parameters: `?cursor=01M8...&limit=30`
- Supports read receipts and reactions.

---

## 11. Delta Synchronization Protocol (`/sync/delta`)

Enables high-performance offline mobile caching without re-downloading entire datasets.

### `GET /sync/delta`
- **Query Parameter:** `?since=2026-11-27T12:00:00Z`
- **Response:**
```json
{
  "data": {
    "sync_timestamp": "2026-11-27T17:35:00Z",
    "changes": {
      "notifications": [ ... ],
      "grades": [ ... ],
      "timetable": [ ... ],
      "assessments": [ ... ]
    },
    "deletions": {
      "notifications": ["01M8..."]
    }
  }
}
```
*Mobile clients store `sync_timestamp` locally in SQLite / WatermelonDB / Isar and pass it on subsequent sync requests.*
