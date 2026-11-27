# Task 03: Notifications Schema, Inbox & Preference Management

**Module:** `App\Modules\Notifications`  
**Tables (3):** `notifications`, `notification_preferences`, `notification_deliveries`  
**Endpoints (6):**  
- `GET /api/v1/me/notifications`  
- `GET /api/v1/me/notifications/unread-count`  
- `POST /api/v1/me/notifications/{notificationId}/read`  
- `POST /api/v1/me/notifications/read-all`  
- `GET /api/v1/me/notification-preferences`  
- `PUT /api/v1/me/notification-preferences`

**Dependencies:** Phase 0 (`outbox_events`), Phase 1 (`users`, `user_devices`)

---

## 1. Objective

Implement the user-facing notification inbox (supporting cursor pagination and fast cached unread badge counts via `CACHE_STORE=database`), per-category/per-channel notification preferences with IANA timezone quiet hours, and per-channel delivery status tracking (`in_app`, `push`, `email`).

---

## 2. Database Migrations

### 2.1 `notifications`
| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key (monotonic cursor key) |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE` (`uq_notifications_public_id`); ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `user_id` | `BIGINT UNSIGNED` | NO | — | FK → `users.id` (`ON DELETE CASCADE`) |
| `category` | `VARCHAR(48)` | NO | — | Enum: `academic`, `enrollment`, `grades`, `announcements`, `events`, `requests`, `support`, `messages`, `system` |
| `type` | `VARCHAR(80)` | NO | — | Specific event type e.g. `grades.published`, `enrollment.waitlist_promoted` |
| `source_event_id` | `CHAR(26)` | Yes | `NULL` | Originating `outbox_events.event_id` for strict consumer deduplication |
| `title` | `VARCHAR(255)` | NO | — | Notification title |
| `body` | `TEXT` | NO | — | Short display body |
| `data_json` | `JSON` | Yes | `NULL` | Deep-link payload for Android Compose navigation (`{"route": "course_grades", "offering_id": "01J..."}`) |
| `priority` | `VARCHAR(16)` | NO | `'normal'` | `normal`, `high`, `urgent` |
| `read_at` | `DATETIME` | Yes | `NULL` | UTC |
| `delivered_at` | `DATETIME` | Yes | `NULL` | UTC timestamp of first successful delivery |
| `created_at` | `DATETIME` | NO | — | UTC |

**Indexes & Constraints:**
- `UNIQUE uq_notifications_public_id (public_id)`
- `UNIQUE uq_notifications_dedup (user_id, source_event_id)` *(prevents duplicate in-app notifications if an outbox job retries!)*
- `INDEX idx_notif_user_cursor (user_id, id DESC)` (powers keyset cursor pagination)
- `INDEX idx_notif_user_unread (user_id, read_at, created_at)` (powers unread count & unread filter)
- `INDEX idx_notif_user_cat_unread (user_id, category, read_at)`

### 2.2 `notification_preferences`
| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `user_id` | `BIGINT UNSIGNED` | NO | — | FK → `users.id` (`ON DELETE CASCADE`) |
| `category` | `VARCHAR(48)` | NO | — | `NotificationCategory` enum |
| `channel` | `VARCHAR(24)` | NO | — | `NotificationChannel` enum (`in_app`, `push`, `email`) |
| `enabled` | `BOOLEAN` | NO | `true` | Opt-in/out flag |
| `quiet_hours_json` | `JSON` | Yes | `NULL` | `{"enabled": true, "start": "22:00", "end": "07:00", "timezone": "Africa/Cairo"}` |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC |

**Constraints:**
- `UNIQUE uq_notif_pref_user_cat_chan (user_id, category, channel)`

### 2.3 `notification_deliveries`
| Column | Type | Null | Default | Constraints / Notes |
|---|---|---|---|---|
| `id` | `BIGINT UNSIGNED` | NO | `AUTO_INCREMENT` | Primary Key |
| `public_id` | `CHAR(26)` | NO | — | `UNIQUE`; ULID |
| `institution_id` | `BIGINT UNSIGNED` | NO | — | FK → `institutions.id` (`ON DELETE RESTRICT`) |
| `notification_id` | `BIGINT UNSIGNED` | NO | — | FK → `notifications.id` (`ON DELETE CASCADE`) |
| `channel` | `VARCHAR(24)` | NO | — | `in_app`, `push`, `email` |
| `provider` | `VARCHAR(32)` | NO | — | `database`, `fcm`, `apns`, `smtp`, `ses` |
| `status` | `VARCHAR(24)` | NO | `'pending'` | Enum: `pending`, `deferred_quiet_hours`, `sent`, `delivered`, `failed`, `suppressed` |
| `attempts` | `SMALLINT UNSIGNED` | NO | `0` | Retry count |
| `provider_message_id` | `VARCHAR(191)` | Yes | `NULL` | External provider message receipt |
| `last_error` | `TEXT` | Yes | `NULL` | Sanitized error diagnostic (no tokens/PII) |
| `sent_at` | `DATETIME` | Yes | `NULL` | UTC |
| `created_at`, `updated_at` | `DATETIME` | NO | — | UTC |

**Indexes:**
- `INDEX idx_notif_deliv_notif_chan (notification_id, channel)`
- `INDEX idx_notif_deliv_status_time (status, created_at)`

---

## 3. Enums & Models

- **`NotificationCategory: string`**: `Academic`, `Enrollment`, `Grades`, `Announcements`, `Events`, `Requests`, `Support`, `Messages`, `System`
- **`NotificationChannel: string`**: `InApp = 'in_app'`, `Push = 'push'`, `Email = 'email'`
- **`DeliveryStatus: string`**: `Pending`, `DeferredQuietHours`, `Sent`, `Delivered`, `Failed`, `Suppressed`
- **`Notification`**: Traits `HasFactory`, `HasPublicId`, `ScopedToInstitution`. Scopes: `scopeUnread(Builder $q)` (`whereNull('read_at')`), `scopeForUser(Builder $q, int $userId)`, `scopeForInstitution()`.

---

## 4. Application Services (`NotificationInboxService` & `NotificationPreferenceService`)

1. **`listInbox(User $user, array $filters): CursorPaginator`** (or offset optional):
   - Keyset cursor query ordered by `id DESC` (`WHERE user_id = ? AND id < ?`), optional filter by `unread_only`, `category`, `per_page` (`1..100`, default `30`).
2. **`getUnreadCount(User $user): int`**:
   - Cache-aside in shared database cache (`CACHE_STORE=database`) under key `notif:user:{$user->id}:unread_count` (TTL 300s), computed via indexed `COUNT(*)` over `idx_notif_user_unread`. Invalidated atomically whenever notifications are inserted, read, or read-all executed.
3. **`markRead(User $actor, Notification $notification): Notification`**:
   - Policy check (`$notification->user_id === $actor->id`). Sets `read_at = now('UTC')` if null, busts `notif:user:{$actor->id}:unread_count` cache.
4. **`markAllRead(User $actor, ?NotificationCategory $category): int`**:
   - Updates `where('user_id', $actor->id)->whereNull('read_at')` (filtered optionally by `$category`), busts unread-count cache, returns updated count.
5. **`getPreferences` / `updatePreferences(User $actor, array $items, ?array $quietHours)`**:
   - Returns full matrix merging stored rows with institution defaults for all `(category, channel)` pairs; upserts validated settings inside `DB::transaction()`.

---

## 5. Form Requests, API Resources & Policies

- **`ListNotificationsRequest`**: `cursor` (`nullable|string|max:255`), `per_page` (`sometimes|integer|min:1|max:100`), `unread_only` (`sometimes|boolean`), `category` (`sometimes|in:academic,enrollment,grades,announcements,events,requests,support,messages,system`).
- **`MarkAllNotificationsReadRequest`**: `category` (`nullable|in:...`).
- **`UpdateNotificationPreferencesRequest`**: `preferences` (`required|array|min:1|max:30`), `preferences.*.category` (`required|in:...`), `preferences.*.channel` (`required|in:in_app,push,email`), `preferences.*.enabled` (`required|boolean`), `quiet_hours` (`sometimes|nullable|array`), `quiet_hours.enabled` (`required_with:quiet_hours|boolean`), `quiet_hours.start` (`required_with:quiet_hours|date_format:H:i`), `quiet_hours.end` (`required_with:quiet_hours|date_format:H:i`), `quiet_hours.timezone` (`required_with:quiet_hours|timezone`).
- **`NotificationResource` & `NotificationPreferenceResource`**: ULID `id`, ISO 8601 UTC `read_at`, `created_at`, deep-link `data` object.
- **`NotificationPolicy`**: strictly owner-only (`$actor->id === $notification->user_id && $actor->institution_id === $notification->institution_id`).

---

## 6. Error Codes & Edge Cases

| HTTP | Error Code | Trigger |
| :--- | :--- | :--- |
| `404` | `RESOURCE_NOT_FOUND` | Cross-user or cross-institution notification ID accessed |
| `422` | `VALIDATION_ERROR` | Invalid category, channel, or quiet hours timezone |

**Edge Cases:**
- Marking an already-read notification as read is idempotent (`200 OK`, keeps original `read_at` timestamp).
- `urgent` institutional safety notifications bypass optional `push` opt-outs only when configured by institution emergency policy (explicitly surfaced in `data.is_mandatory = true`).
