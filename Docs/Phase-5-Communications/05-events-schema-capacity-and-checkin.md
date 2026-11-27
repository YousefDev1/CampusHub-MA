# Task 05: Events, Capacity-Safe Registration, Waitlist & Signed Check-In

**Module:** `App\Modules\Events`  
**Tables (3):** `events`, `event_registrations`, `event_waitlist`  
**Endpoints (10):**  
- `GET /api/v1/events`  
- `POST /api/v1/events`  
- `GET /api/v1/events/{eventId}`  
- `PATCH /api/v1/events/{eventId}`  
- `POST /api/v1/events/{eventId}/publish`  
- `POST /api/v1/events/{eventId}/register` *(Supports `Idempotency-Key`)*  
- `DELETE /api/v1/events/{eventId}/registration`  
- `GET /api/v1/me/events`  
- `POST /api/v1/events/{eventId}/check-in`  
- `GET /api/v1/events/{eventId}/registrations`

**Dependencies:** Phase 0 (`IdempotencyService`, `OutboxService`, `AuditLogService`), Phase 1 (`users`, `campuses`)

---

## 1. Database Migrations

### 1.1 `events`
| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`; ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `campus_id` | `BIGINT UNSIGNED` | Yes | `NULL` | FK → `campuses.id` (`ON DELETE RESTRICT`) |
| `organizer_id` | `BIGINT UNSIGNED` | NO | — | FK → `users.id` (`ON DELETE RESTRICT`) |
| `title` | `VARCHAR(255)` | NO | — | Event title |
| `description` | `TEXT` | NO | — | Description |
| `location` | `VARCHAR(255)` | NO | — | Venue name / online link |
| `starts_at` | `DATETIME` | NO | — | UTC |
| `ends_at` | `DATETIME` | NO | — | UTC (`CHECK (ends_at > starts_at)`) |
| `capacity` | `INT UNSIGNED` | Yes | `NULL` | `NULL` = unlimited; `CHECK (capacity IS NULL OR capacity >= 1)` |
| `registered_count` | `INT UNSIGNED` | NO | `0` | Atomically maintained under `SELECT ... FOR UPDATE` (`CHECK (capacity IS NULL OR registered_count <= capacity)`) |
| `waitlist_enabled` | `BOOLEAN` | NO | `true` | Enables deterministic FIFO waitlist when `capacity` reached |
| `registration_opens_at` | `DATETIME` | Yes | `NULL` | UTC |
| `registration_closes_at` | `DATETIME` | Yes | `NULL` | UTC |
| `visibility` | `VARCHAR(24)` | NO | `'institution'` | Enum: `institution`, `campus`, `students_only`, `staff_only` |
| `status` | `VARCHAR(24)` | NO | `'draft'` | Enum: `draft`, `published`, `completed`, `cancelled` |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC |

**Indexes:**
- `UNIQUE uq_events_public_id (public_id)`
- `INDEX idx_events_inst_status_start (institution_id, status, starts_at)`
- `INDEX idx_events_campus_status (campus_id, status, starts_at)`

### 1.2 `event_registrations`
| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`; ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `event_id` | `BIGINT UNSIGNED` | NO | — | FK → `events.id` (`ON DELETE RESTRICT`) |
| `user_id` | `BIGINT UNSIGNED` | NO | — | FK → `users.id` (`ON DELETE RESTRICT`) |
| `status` | `VARCHAR(24)` | NO | `'registered'` | Enum: `registered`, `waitlisted`, `checked_in`, `cancelled`, `no_show` |
| `checkin_code_hash` | `CHAR(64)` | Yes | `NULL` | SHA-256 of active check-in credential nonce |
| `registered_at` | `DATETIME` | No | — | UTC |
| `checked_in_at` | `DATETIME` | Yes | `NULL` | UTC |
| `checked_in_by` | `BIGINT UNSIGNED` | Yes | `NULL` | Staff user ID for manual check-in |
| `cancelled_at` | `DATETIME` | Yes | `NULL` | UTC |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC |

**Constraints:**
- `UNIQUE uq_event_reg_user (event_id, user_id)` *(Note: if user re-registers after cancellation, update the existing row cleanly under `lockForUpdate()` to restore `registered`/`waitlisted` status while resetting timestamps).*
- `INDEX idx_event_reg_user_status (user_id, status, registered_at)`

### 1.3 `event_waitlist`
- `id`, `institution_id` (`RESTRICT`), `event_id` (`CASCADE`), `user_id` (`CASCADE`), `position` (`INT UNSIGNED`), `created_at`.
- `UNIQUE uq_event_wl_user (event_id, user_id)`
- `UNIQUE uq_event_wl_pos (event_id, position)`

---

## 2. Enums & Models

- **`EventStatus: string`**: `Draft`, `Published`, `Completed`, `Cancelled` (`draft -> published | cancelled`, `published -> completed | cancelled`)
- **`EventVisibility: string`**: `Institution`, `Campus`, `StudentsOnly`, `StaffOnly`
- **`EventRegistrationStatus: string`**: `Registered`, `Waitlisted`, `CheckedIn`, `Cancelled`, `NoShow`
- **`Event`, `EventRegistration`, `EventWaitlist`**: Use `HasPublicId`, `ScopedToInstitution`, `scopeActive()`, `scopeForInstitution()`.

---

## 3. Application Services

### 3.1 `EventRegistrationService`
1. **`register(User $actor, Event $event): EventRegistration`** (Idempotency-key supported):
   - Verify `$event->status === Published`, visibility allows `$actor`, and `now('UTC')` is within `[registration_opens_at, registration_closes_at]` (`422 EVENT_REGISTRATION_CLOSED`).
   - Inside `DB::transaction()`:
     - Lock `$event` row: `Event::whereKey($event->id)->lockForUpdate()->firstOrFail()`.
     - Check existing active registration (`status IN ('registered', 'waitlisted', 'checked_in')` → `409 ALREADY_REGISTERED`).
     - If `$lockedEvent->capacity === null || $lockedEvent->registered_count < $lockedEvent->capacity`:
       - Increment `$lockedEvent->registered_count` atomically.
       - Upsert `EventRegistration(status = registered)`, generate unique `checkin_nonce` & store SHA-256 hash.
       - Emit `OutboxEvent` (`event.registration_confirmed`).
     - Else if `$lockedEvent->waitlist_enabled`:
       - Compute `$nextPos = EventWaitlist::where('event_id', $lockedEvent->id)->max('position') + 1`.
       - Insert `EventWaitlist` + upsert `EventRegistration(status = waitlisted)`.
       - Emit `OutboxEvent` (`event.waitlisted`).
     - Else: throw `ConcurrencyConflictException('EVENT_CAPACITY_REACHED', 409)`.
2. **`cancel(User $actor, Event $event): void`**:
   - Inside `DB::transaction()`:
     - Lock `$event`, `EventRegistration`, and `EventWaitlist`.
     - If was `registered` (cannot cancel after `checked_in` or event started unless permitted):
       - Mark `status = cancelled`, `cancelled_at = now('UTC')`, decrement `$lockedEvent->registered_count`.
       - **Deterministic Promotion:** Fetch lowest `position` from `EventWaitlist` (`ORDER BY position ASC LIMIT 1 FOR UPDATE`). If found, delete waitlist row, update their `EventRegistration` to `status = registered`, increment `registered_count`, emit `OutboxEvent` (`event.waitlist_promoted`).
     - If was `waitlisted`: mark `cancelled` and delete row from `event_waitlist`.

### 3.2 `EventCheckInService`
1. **Short-Lived Signed Ticket Generation:** Generates HMAC-SHA256 token `base64({eventPublicId, registrationPublicId, nonce, exp})` where `exp = now + 300s` (or event window), storing `hash('sha256', $nonce)` in `checkin_code_hash`.
2. **`checkIn(User $actor, Event $event, ?string $signedCredential, ?string $userPublicId)`**:
   - Verifies `$actor` is organizer/coordinator (`EventPolicy::checkIn`) OR self-check-in if enabled.
   - Verifies HMAC signature with `hash_equals()`, verifies `$exp` not expired (`422 CHECKIN_TOKEN_EXPIRED`), and inside `DB::transaction()` locks `EventRegistration`:
     - Verifies `status === Registered` and `checked_in_at === null` (`409 ALREADY_CHECKED_IN` — blocks replay!).
     - Compares `hash('sha256', $nonce)` against `checkin_code_hash` (`422 CHECKIN_TOKEN_INVALID`).
     - Updates `status = checked_in`, `checked_in_at = now('UTC')`, `checked_in_by = $actor->id`, clears `checkin_code_hash` (strictly one-time).

---

## 4. Form Requests, Resources & Policies

- **`StoreEventRequest` / `UpdateEventRequest`**: validates `title`, `description`, `location`, `starts_at`, `ends_at`, `capacity`, `waitlist_enabled`, `registration_opens_at`, `registration_closes_at`, `visibility`. Updating `capacity` rejects values `< registered_count` (`422 CAPACITY_BELOW_REGISTERED`).
- **`CheckInEventRequest`**: `credential` (`required_without:user_id|string|max:1024`), `user_id` (`required_without:credential|string|size:26`).
- **`EventResource` & `EventRegistrationResource`**: ULID `id`, UTC ISO 8601 timestamps, `remaining_seats`, `caller_registration_status`, `waitlist_position`.
- **`EventPolicy`**: `create`/`update`/`publish`/`viewRegistrations`/`checkIn` → `event_coordinator` or `university_admin` scoped to institution/campus; `register` → eligible authenticated institution user.

---

## 5. Error Codes

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `409` | `EVENT_CAPACITY_REACHED` | Seats full and `waitlist_enabled = false` |
| `409` | `ALREADY_REGISTERED` | Duplicate registration attempt |
| `409` | `ALREADY_CHECKED_IN` | Replay of check-in QR credential |
| `422` | `EVENT_REGISTRATION_CLOSED` | Outside registration window or event not `published` |
| `422` | `CHECKIN_TOKEN_EXPIRED` / `CHECKIN_TOKEN_INVALID` | Expired or tampered HMAC check-in payload |
