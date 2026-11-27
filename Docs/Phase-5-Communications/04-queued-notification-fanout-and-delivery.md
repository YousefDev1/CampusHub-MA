# Task 04: Queued Notification Fan-Out, Throttling & Multi-Channel Delivery

**Module:** `App\Modules\Notifications`  
**Dependencies:** Task 02 (`Announcement`), Task 03 (`Notification`, `NotificationPreference`, `NotificationDelivery`), Phase 0 (`outbox_events`), Phase 1 (`user_devices`)

---

## 1. Objective

Implement the asynchronous, horizontally scalable event-to-notification delivery pipeline consuming `outbox_events` and dispatching chunked background jobs (`chunkById(500)`) across `in_app`, `push` (FCM/APNs), and `email` channels — honoring user preferences, quiet hours, urgent blast rate limits, bounded retries, stale push token cleanup, and graceful degradation.

---

## 2. Architecture & Pipeline Flow

```text
[Originating Transaction] (e.g., AnnouncementPublished, GradesPublished, WaitlistPromoted)
   └── Writes `outbox_events` row + commits
         └── `PublishOutboxEventsJob` (afterCommit + cron fallback)
               └── `FanOutAnnouncementNotificationsJob` / Event Listener
                     └── Streams `user_id`s via `chunkById(500)`
                           └── Dispatches `ProcessNotificationChunkJob` (per 500 users via RabbitMQ `notifications` queue)
                                 ├── Bulk inserts `notifications` (`INSERT IGNORE` on `(user_id, source_event_id)`)
                                 ├── Invalidates `unread_count` cache keys in batch
                                 └── Dispatches `DeliverNotificationChannelJob` (push/email via RabbitMQ)
                                       ├── Evaluates `NotificationPreference` & `quiet_hours_json`
                                       ├── Calls `PushChannelDriver` / `EmailChannelDriver`
                                       └── Updates `notification_deliveries` + disables stale tokens
```

---

## 3. Service Methods & Queue Job Design

### 3.1 `NotificationFanOutService`
1. **`fanOutAnnouncement(string $outboxEventId, Announcement $announcement): void`**:
   - Checks/creates `AnnouncementDeliveryBatch` keyed by `outbox_event_id` (prevents double fan-out if job retries).
   - **Urgent Throttling Guard:** If `$announcement->priority === Urgent`, evaluates `RateLimiter` / shared cache sliding-window counter (`notif:urgent:inst:{$institutionId}`, max e.g. 5 urgent blasts per hour per institution, or downgrades push priority if exceeded while always preserving `in_app`).
   - Queries deduplicated target user IDs via `AudienceTargetingService::buildChunkedRecipientQuery($announcement)->select('users.id')->chunkById(500, ...)`.
   - For each 500-user chunk, dispatches `ProcessNotificationChunkJob` onto dedicated `notifications` RabbitMQ queue (`$tries = 3`, `backoff = [30, 120, 600]`).

### 3.2 `ProcessNotificationChunkJob` (`ShouldQueue`)
1. Receives `array $userIds`, `NotificationPayloadDTO $payload`, `string $sourceEventId`.
2. Loads `NotificationPreference` rows for those 500 users in a single `WHERE user_id IN (...) AND category = ?` query (zero N+1!).
3. Inserts `notifications` rows with deterministic `public_id` (ULID) and `source_event_id` using `upsert` / `insertOrIgnore` (skipping duplicates on retry).
4. Bulk-clears cached `notif:user:{$id}:unread_count` keys via batched `Cache::deleteMultiple(...)` (`DELETE FROM cache WHERE key IN (...)`).
5. For users with `push` enabled (or `urgent` mandatory), creates `notification_deliveries(channel = push, status = pending)` and dispatches `DeliverNotificationChannelJob` in batches of 100.
6. Same for `email` when notification triggers email channel.

### 3.3 `DeliverNotificationChannelJob` (`ShouldQueue`)
- `$tries = 4`, `$backoff = [60, 300, 900, 1800]`, `$timeout = 30`.
1. **Quiet Hours Evaluation:**
   - Converts `now('UTC')` into user's `quiet_hours_json['timezone']` (falling back to institution timezone).
   - If inside `[start, end)` window (handling overnight ranges like `22:00` → `07:00`) AND `$priority !== Urgent`:
     - Updates delivery status to `deferred_quiet_hours` and releases job back to queue with `delay()` until quiet hours end!
2. **Push Delivery (`PushChannelDriver`):**
   - Queries active `UserDevice::where('user_id', $userId)->active()->whereNotNull('push_token')`.
   - Never logs raw `push_token` or sensitive message body in logs.
   - Sends via FCM/APNs adapter with bounded 5-second HTTP timeout.
   - **Stale Token Auto-Cleanup:** When FCM responds `UNREGISTERED` / `INVALID_ARGUMENT`, disables that `UserDevice` (`enabled = false`, `push_token = null`) automatically.
3. **Graceful Degradation:**
   - If external push/email provider is unreachable after `4` attempts, delivery row records `status = failed` with sanitized `last_error`; core `in_app` notification and upstream academic records (`enrollments`, `grades`) remain completely unaffected.

---

## 4. RabbitMQ Queue Topology, Supervisor & Observability

- Separate durable RabbitMQ queues (bound to `campus_hub.events` topic exchange with `campus_hub.dlx` dead-letter exchange) so bulk announcement push jobs never starve critical real-time auth emails (`password_reset`) or `outbox` relays:
  - `critical` queue: password reset emails, outbox relay (`5` workers)
  - `notifications` queue: `ProcessNotificationChunkJob`, `DeliverNotificationChannelJob` (`3–5` workers)
  - `default` queue: exports, scheduled tasks (`2` workers)
- Metrics emitted: `notifications_dispatched_total`, `notification_delivery_failures_total`, `notification_quiet_hours_deferred_total`.

---

## 5. Error Codes & Edge Cases

- **Duplicate User Across Overlapping Audiences:** Deduplicated at SQL `chunkById` query + `UNIQUE (user_id, source_event_id)` database guarantee.
- **Retry Mid-Chunk:** `insertOrIgnore` skips already-created `notifications` rows, and delivery checks skip `status IN ('sent', 'delivered')`.
- **Deactivated User Before Chunk Executes:** `ProcessNotificationChunkJob` filters `status = active` before inserting notifications.
