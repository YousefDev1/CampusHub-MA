# Phase 5 — Progress Tracker

**Phase:** 5 — Communications (`Announcements`, `Notifications`, `Events`)  
**Overall Status:** 🔴 Not Started (`0 / 5` Tasks Completed)

---

## Task Checklist

### Task 01 — Announcements Schema, Enums & Models
- [ ] Create `announcements`, `announcement_audiences`, `announcement_attachments`, `announcement_revisions`, `announcement_reads`, `announcement_delivery_batches` migrations
- [ ] Implement enums (`AnnouncementStatus`, `AnnouncementPriority`, `AudienceType`, `DeliveryBatchStatus`) & models (`HasPublicId`, `ScopedToInstitution`, `scopeActive`, `scopeVisibleToUser`)

### Task 02 — Announcements Workflow, Audience Targeting & Endpoints
- [ ] Implement `AudienceTargetingService` (server-side authorization per scope + SQL `EXISTS` deduplicated feed/recipient query)
- [ ] Implement `AnnouncementService` (`draft -> scheduled -> published -> archived | cancelled` state machine, post-publish revisions, lazy read receipts)
- [ ] Implement `PublishScheduledAnnouncementsJob` (`skipLocked()` + permission recheck) & `ArchiveExpiredAnnouncementsJob`
- [ ] Wire 9 `/announcements*` endpoints with Form Requests, `AnnouncementPolicy`, `AnnouncementResource`

### Task 03 — Notifications Schema, Inbox & Preference Management
- [ ] Create `notifications` (unique `(user_id, source_event_id)` deduplication + cursor index), `notification_preferences`, `notification_deliveries` migrations
- [ ] Implement `NotificationCategory`, `NotificationChannel`, `DeliveryStatus` enums & models
- [ ] Implement `NotificationInboxService` (keyset cursor pagination, cached `unread_count` via `CACHE_STORE=database`) & `NotificationPreferenceService` (quiet hours + IANA timezone)
- [ ] Wire 6 `/me/notifications*` & `/me/notification-preferences` endpoints

### Task 04 — Queued Notification Fan-Out & Multi-Channel Delivery
- [ ] Implement `NotificationFanOutService` (`chunkById(500)` + urgent blast throttling)
- [ ] Implement `ProcessNotificationChunkJob` & `DeliverNotificationChannelJob` (quiet-hour deferral, retries `[60, 300, 900, 1800]`, RabbitMQ DLX)
- [ ] Implement `PushChannelDriver` (auto-disables stale `UNREGISTERED` tokens on `user_devices`) & `EmailChannelDriver`
- [ ] Verify 10,000+ user fan-out executes cleanly on RabbitMQ queues with zero duplicate notifications

### Task 05 — Events, Capacity-Safe Registration, Waitlist & Check-In
- [ ] Create `events`, `event_registrations`, `event_waitlist` migrations (`CHECK` constraints + unique waitlist position)
- [ ] Implement `EventService`, `EventRegistrationService` (`SELECT ... FOR UPDATE`, `Idempotency-Key`, deterministic FIFO promotion), `EventCheckInService` (HMAC-SHA256 anti-replay QR check-in)
- [ ] Wire 10 `/events*` & `/me/events` endpoints with Form Requests, `EventPolicy`, Resources

### Phase 5 Verification Gate
- [ ] Authorization matrix tests (cross-department/course audience targeting blocked; private announcement drafts blocked)
- [ ] Concurrency tests (simultaneous event registrations for last seat + cancellation promotion race)
- [ ] Notification chunking & deduplication tests (user in overlapping `faculty` + `course_offering` gets 1 notification)

---

## Notes & Decisions Log
- **Lazy Read Receipts:** `announcement_reads` rows are created only on read (`firstOrCreate`), preventing massive write spikes when publishing to an entire university.
- **Channel Queues:** Separate RabbitMQ durable queues (`critical`, `notifications`, `default`) isolate bulk blasts from transactional auth emails.

## Blockers
_None._
