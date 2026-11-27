# Phase 5: Communications — Overview & Architecture

**Phase:** 5 of 7  
**Modules Owned:** `Announcements`, `Notifications`, `Events`  
**API Base Path:** `/api/v1`  
**Database Engine:** MySQL 8.x (`InnoDB`, `utf8mb4_unicode_ci`)  
**Queue Broker:** RabbitMQ 3.13+ (`QUEUE_CONNECTION=rabbitmq`) · **Shared Cache:** MySQL (`CACHE_STORE=database`)  

---

## 1. Objective

Phase 5 implements the university communications layer for **Campus Hub** across three cohesive domain modules inside the Laravel Modular Monolith:

1. **Announcements (`App\Modules\Announcements`)** — Scoped institutional, campus, faculty, department, program, course-offering, and targeted-user communications with draft/schedule/publish/archive/cancel lifecycle, revision history, media attachments, and scalable read tracking.
2. **Notifications (`App\Modules\Notifications`)** — Multi-channel user notification inbox, category/channel preferences with quiet hours, outbox-driven event consumption, queued and chunked audience fan-out, deduplication, throttling, and per-channel delivery tracking (`in_app`, `push`, `email`).
3. **Events (`App\Modules\Events`)** — Campus and institutional events with visibility scoping, registration windows, transactional capacity enforcement (`SELECT ... FOR UPDATE`), deterministic waitlist promotion, idempotent registration/cancellation, and signed short-lived check-in verification.

---

## 2. Prerequisites (Phases 0–4 Dependencies)

Phase 5 assumes the following foundation and upstream modules are implemented and verified:

| Dependency | Source Phase | Used For |
|---|---|---|
| `HasPublicId` trait (ULID `char(26)`) | Phase 0 | Public opaque IDs (`public_id`) and route model binding |
| `ScopedToInstitution` trait (Global Scope) | Phase 0 | Automatic `institution_id` tenant isolation on all tenant-owned models |
| Standard JSON Envelopes & `RequestIdMiddleware` | Phase 0 | `data` / `meta.request_id` / `meta.timestamp` and `error` envelopes |
| `outbox_events`, `idempotency_keys`, `audit_logs` | Phase 0 | Reliable async event publication, retry-safe mutations, immutable audit trail |
| Stateless JWT (`JwtAuthenticate`, `jwt_revoked_tokens` blacklist) | Phase 1 | Access + refresh token rotation, reuse detection, active role/institution context |
| `institutions`, `campuses`, `users`, `students`, `employees` | Phase 1 | Identity, affiliations, `User::scopeWithRole()`, `User::scopeActive()` |
| `roles`, `permissions`, `user_role_assignments` | Phase 1 | RBAC + hierarchical org scoping (`institution → campus → faculty → department`) |
| `user_devices` | Phase 1 | Active FCM/APNs push tokens for push notification delivery |
| `faculties`, `departments`, `programs`, `academic_levels`, `academic_cohorts`, `terms` | Phase 2 | Announcement & event organizational audience targeting |
| `courses`, `course_offerings`, `enrollments` | Phase 3 | Course-offering audience resolution (`enrolled` students & `course_instructors`) |
| `media_files` & `MediaService` | Phase 4 | Validated private object storage, MIME/size/virus scan checks, signed download URLs |

> **Cross-Module Boundary Rule:** Phase 5 modules MUST NOT directly query or mutate tables owned by `Identity`, `Organization`, `Academic`, `Enrollment`, or `Files` outside documented read contracts / domain services / domain events. Cross-module reactions (e.g., `GradesPublished`, `EnrollmentConfirmed`, `ClassSessionRescheduled`) flow asynchronously via `outbox_events`.

---

## 3. Scope

### 3.1 Database Tables (12 Tables)

| # | Table | Module | Purpose |
|---|---|---|---|
| 1 | `announcements` | Announcements | Core announcement entity with lifecycle state, priority, schedule/expiry timestamps |
| 2 | `announcement_audiences` | Announcements | Normalized audience targeting rules (`institution`, `campus`, `faculty`, `department`, `program`, `course_offering`, `role`, `user`) |
| 3 | `announcement_attachments` | Announcements | Ordered link between announcements and `media_files` |
| 4 | `announcement_revisions` | Announcements | Immutable edit history snapshots created on post-publish edits or status changes |
| 5 | `announcement_reads` | Announcements | Scalable per-user read receipts (created lazily on read, never pre-fanned out) |
| 6 | `announcement_delivery_batches` | Announcements | Tracks queued/chunked fan-out execution per announcement publication for idempotency & observability |
| 7 | `notifications` | Notifications | User notification inbox items with category, payload JSON, read & delivery timestamps |
| 8 | `notification_preferences` | Notifications | Per-user `(category, channel)` opt-in/out and `quiet_hours_json` settings |
| 9 | `notification_deliveries` | Notifications | Per-channel delivery attempts, provider message IDs, status, and error diagnostics |
| 10 | `events` | Events | Institutional/campus events with location, capacity, registration window, visibility, lifecycle |
| 11 | `event_registrations` | Events | User event registrations, transactional seat reservations, signed check-in code hash & check-in timestamp |
| 12 | `event_waitlist` | Events | Deterministic FIFO waitlist queue (`position`) with unique constraints |

### 3.2 REST API Endpoints (25 Endpoints under `/api/v1`)

#### Announcements Module (9 Endpoints)
| # | Method & Path | Controller Action | Purpose |
|---|---|---|---|
| 1 | `GET /api/v1/announcements` | `AnnouncementController@index` | List published announcements matching user's audience (or drafts for authorized staff) |
| 2 | `POST /api/v1/announcements` | `AnnouncementController@store` | Create a draft announcement with validated audience targets & optional attachments |
| 3 | `GET /api/v1/announcements/{announcementId}` | `AnnouncementController@show` | Retrieve single announcement details, attachments, and caller read state |
| 4 | `PATCH /api/v1/announcements/{announcementId}` | `AnnouncementController@update` | Update announcement content/audience; records revision if already published |
| 5 | `POST /api/v1/announcements/{announcementId}/publish` | `AnnouncementController@publish` | Publish draft/scheduled announcement immediately & enqueue outbox/fan-out |
| 6 | `POST /api/v1/announcements/{announcementId}/schedule` | `AnnouncementController@schedule` | Schedule draft announcement for future UTC `publish_at` |
| 7 | `POST /api/v1/announcements/{announcementId}/archive` | `AnnouncementController@archive` | Archive a published or expired announcement |
| 8 | `POST /api/v1/announcements/{announcementId}/cancel` | `AnnouncementController@cancel` | Cancel a draft, scheduled, or published announcement |
| 9 | `POST /api/v1/announcements/{announcementId}/read` | `AnnouncementController@markRead` | Idempotently record read receipt for current user |

#### Notifications Module (6 Endpoints)
| # | Method & Path | Controller Action | Purpose |
|---|---|---|---|
| 10 | `GET /api/v1/me/notifications` | `NotificationController@index` | Paginated (cursor-ready) notification inbox for authenticated user |
| 11 | `GET /api/v1/me/notifications/unread-count` | `NotificationController@unreadCount` | Fast indexed unread notification count (with short-TTL shared cache) |
| 12 | `POST /api/v1/me/notifications/{notificationId}/read` | `NotificationController@markRead` | Mark a single notification as read (ownership enforced) |
| 13 | `POST /api/v1/me/notifications/read-all` | `NotificationController@markAllRead` | Mark all unread notifications (optionally filtered by category) as read |
| 14 | `GET /api/v1/me/notification-preferences` | `NotificationPreferenceController@show` | Return effective notification preferences across all categories & channels |
| 15 | `PUT /api/v1/me/notification-preferences` | `NotificationPreferenceController@update` | Upsert category/channel preferences and quiet hours |

#### Events Module (10 Endpoints)
| # | Method & Path | Controller Action | Purpose |
|---|---|---|---|
| 16 | `GET /api/v1/events` | `EventController@index` | List visible events with allowlisted filtering (`status`, `campus_id`, date range) |
| 17 | `POST /api/v1/events` | `EventController@store` | Create a new draft event |
| 18 | `GET /api/v1/events/{eventId}` | `EventController@show` | Retrieve event details, remaining seats, and caller registration status |
| 19 | `PATCH /api/v1/events/{eventId}` | `EventController@update` | Update event metadata, capacity (cannot drop below active registrations), or cancel |
| 20 | `POST /api/v1/events/{eventId}/publish` | `EventController@publish` | Publish draft event and open visibility |
| 21 | `POST /api/v1/events/{eventId}/register` | `EventRegistrationController@register` | Idempotent, `FOR UPDATE`-locked registration or deterministic waitlist placement |
| 22 | `DELETE /api/v1/events/{eventId}/registration` | `EventRegistrationController@cancel` | Cancel registration/waitlist and atomically promote next waitlisted user |
| 23 | `GET /api/v1/me/events` | `EventRegistrationController@myEvents` | List authenticated user's active, waitlisted, and past event registrations |
| 24 | `POST /api/v1/events/{eventId}/check-in` | `EventCheckInController@checkIn` | Verify signed short-lived check-in credential or staff manual check-in |
| 25 | `GET /api/v1/events/{eventId}/registrations` | `EventRegistrationController@index` | Staff/organizer view of event registrations & waitlist |

---

## 4. Module Directory Structure

```text
app/
  Modules/
    Announcements/
      Domain/
        Enums/
          AnnouncementPriority.php
          AnnouncementStatus.php
          AudienceType.php
          DeliveryBatchStatus.php
        Events/
          AnnouncementPublished.php
          AnnouncementUpdated.php
          AnnouncementCancelled.php
        Models/
          Announcement.php
          AnnouncementAudience.php
          AnnouncementAttachment.php
          AnnouncementRevision.php
          AnnouncementRead.php
          AnnouncementDeliveryBatch.php
      Application/
        Services/
          AnnouncementService.php
          AudienceTargetingService.php
        Jobs/
          PublishScheduledAnnouncementsJob.php
          ArchiveExpiredAnnouncementsJob.php
      Http/
        Controllers/
          AnnouncementController.php
        Requests/
          ListAnnouncementsRequest.php
          StoreAnnouncementRequest.php
          UpdateAnnouncementRequest.php
          ScheduleAnnouncementRequest.php
        Resources/
          AnnouncementResource.php
          AnnouncementAttachmentResource.php
          AnnouncementAudienceResource.php
      Policies/
        AnnouncementPolicy.php
      Console/
        Commands/
          ProcessScheduledAnnouncementsCommand.php
      routes.php
    Notifications/
      Domain/
        Enums/
          NotificationCategory.php
          NotificationChannel.php
          DeliveryStatus.php
        Models/
          Notification.php
          NotificationPreference.php
          NotificationDelivery.php
      Application/
        Services/
          NotificationFanOutService.php
          NotificationDispatchService.php
          NotificationInboxService.php
          NotificationPreferenceService.php
        Jobs/
          FanOutAnnouncementNotificationsJob.php
          ProcessNotificationChunkJob.php
          DeliverNotificationChannelJob.php
          PublishOutboxEventsJob.php
      Infrastructure/
        Channels/
          InAppChannelDriver.php
          PushChannelDriver.php
          EmailChannelDriver.php
      Http/
        Controllers/
          NotificationController.php
          NotificationPreferenceController.php
        Requests/
          ListNotificationsRequest.php
          MarkAllNotificationsReadRequest.php
          UpdateNotificationPreferencesRequest.php
        Resources/
          NotificationResource.php
          NotificationPreferenceResource.php
      Policies/
        NotificationPolicy.php
      routes.php
    Events/
      Domain/
        Enums/
          EventStatus.php
          EventVisibility.php
          EventRegistrationStatus.php
        Events/
          EventPublished.php
          EventRegistrationConfirmed.php
          EventWaitlistPromoted.php
        Models/
          Event.php
          EventRegistration.php
          EventWaitlist.php
      Application/
        Services/
          EventService.php
          EventRegistrationService.php
          EventCheckInService.php
      Http/
        Controllers/
          EventController.php
          EventRegistrationController.php
          EventCheckInController.php
        Requests/
          ListEventsRequest.php
          StoreEventRequest.php
          UpdateEventRequest.php
          RegisterEventRequest.php
          CheckInEventRequest.php
          ListEventRegistrationsRequest.php
        Resources/
          EventResource.php
          EventRegistrationResource.php
      Policies/
        EventPolicy.php
      routes.php
```

---

## 5. Core Business Rules & State Machines

### 5.1 Announcement Lifecycle
- **States:** `draft` → `scheduled` → `published` → `archived` | `cancelled` (plus `draft` → `published`, `draft` → `cancelled`, `scheduled` → `published`, `scheduled` → `cancelled`).
- **Audience Authorization:** An author can only target audiences within their active organizational scope (e.g., a `department_head` cannot target `institution` or another department; an `instructor` can only target `course_offering` sections they teach; only `university_admin` / `super_admin` may target `institution`).
- **Lazy Read Receipts:** `announcement_reads` rows are **never** pre-created on publish. Rows are inserted lazily via `INSERT IGNORE` / `firstOrCreate` when a user marks an announcement read.
- **Revisions:** Any edit to `title`, `body`, or `priority` while `status === published` inserts an immutable snapshot in `announcement_revisions` and records an `audit_logs` entry.
- **Duplicate Prevention:** A user belonging to multiple overlapping audience scopes (e.g., both `faculty` and `course_offering`) sees the announcement once and receives at most **one** notification per announcement publish event.

### 5.2 Notification Fan-Out & Delivery
- **Outbox-Backed:** Critical domain events (`AnnouncementPublished`, `EventPublished`, `EventWaitlistPromoted`, plus Phase 3/4 `GradesPublished`, `EnrollmentConfirmed`) are written to `outbox_events` inside the originating DB transaction and dispatched asynchronously after commit.
- **Chunked Processing:** Audience user IDs are resolved deterministically in ascending `user_id` chunks (`chunkById(500)`) and dispatched as independent `ProcessNotificationChunkJob` batches onto RabbitMQ queues (`campus_hub.events` -> `notifications`).
- **Preferences & Quiet Hours:** Respects `notification_preferences` per `(user_id, category, channel)` and `quiet_hours_json` in the user's or institution's IANA timezone, except mandatory `urgent` / security-critical overrides configured by institution policy.
- **Urgent Throttling:** High-priority (`urgent`) push/email blasts enforce per-institution and per-author sliding-window rate limits via shared `RateLimiter` (`CACHE_STORE=database`) to prevent notification storms.
- **Cursor-Friendly Inbox:** `GET /api/v1/me/notifications` supports cursor pagination (`cursor`, `per_page`) ordered by `(created_at DESC, id DESC)` alongside `next_cursor` and `has_more`.

### 5.3 Event Capacity, Waitlist & Check-In
- **States:** `draft` → `published` → `completed` | `cancelled` (plus `draft` → `cancelled`).
- **Registration States:** `registered`, `waitlisted`, `cancelled`, `checked_in`, `no_show`.
- **Transactional Locking:** Registration and cancellation acquire `SELECT ... FOR UPDATE` on the `events` row (and `event_waitlist` rows on promotion) inside a DB transaction to eliminate race-condition overbooking.
- **Idempotency:** `POST /events/{eventId}/register` requires/supports `Idempotency-Key` header backed by `idempotency_keys` (`user_id + key`) to safely handle mobile network retries.
- **Deterministic Waitlist Promotion:** Waitlist seats are assigned monotonically (`MAX(position) + 1` under event row lock). Cancellation of a `registered` seat promotes the lowest `position` waitlisted user atomically and emits `EventWaitlistPromoted` via `outbox_events`.
- **Signed Check-In:** Check-in QR tokens use HMAC-SHA256 signed payloads (`event_public_id`, `registration_public_id`, `nonce`, `exp`) stored as SHA-256 hash in `checkin_code_hash`. Verification checks signature, expiry, event status, and `checked_in_at IS NULL` to block replay and duplicate check-in.

---

## 6. Critical Technical Standards Checklist

- [x] **Stateless JWT:** All 25 routes use `auth:api` JWT middleware, refresh rotation, reuse detection, and MySQL `jti` blacklist checks (`jwt_revoked_tokens`).
- [x] **Form Requests Only:** Zero inline `$request->validate()` in controllers; allowlisted filters/sorts enforced in Form Requests.
- [x] **API Resources Only:** No raw Eloquent models serialized; all timestamps ISO 8601 UTC (`YYYY-MM-DDTHH:mm:ssZ`); all external IDs are ULID `public_id`.
- [x] **Organizational Scoping:** `ScopedToInstitution` global scope + `AnnouncementPolicy` / `EventPolicy` / `NotificationPolicy` verifying `institution → campus → faculty → department`.
- [x] **Traits & Standard Scopes:** `HasPublicId` (ULID) and `ScopedToInstitution` applied; `scopeActive()`, `scopeForInstitution()`, and `User::scopeWithRole()` documented and enforced.
- [x] **DB Integrity:** MySQL InnoDB `utf8mb4`, `RESTRICT` FK deletes for historical/audit records, `CASCADE` for owned child rows, composite indexes on every query path, `DECIMAL` where numeric precision is needed.

---

## 7. Task Breakdown

| Task File | Title | Focus |
|---|---|---|
| [01-announcements-schema-and-models.md](./01-announcements-schema-and-models.md) | Announcements Schema & Models | 6 migrations, 4 enums, 6 Eloquent models, traits, scopes, indexes |
| [02-announcements-workflow-and-targeting.md](./02-announcements-workflow-and-targeting.md) | Announcements Workflow & Targeting | Audience targeting resolver, state machine, revisions, scheduler, 9 endpoints |
| [03-notifications-schema-and-preferences.md](./03-notifications-schema-and-preferences.md) | Notifications Schema & Preferences | 3 migrations, 3 enums, 3 models, inbox & preference services, 6 endpoints |
| [04-queued-notification-fanout-and-delivery.md](./04-queued-notification-fanout-and-delivery.md) | Queued Notification Fan-Out & Delivery | Outbox consumer, chunked jobs, quiet hours, throttling, retries, drivers |
| [05-events-schema-capacity-and-checkin.md](./05-events-schema-capacity-and-checkin.md) | Events Schema, Capacity & Check-In | 3 migrations, 3 enums, 3 models, `FOR UPDATE` locking, waitlist, QR check-in, 10 endpoints |
| [PROGRESS.md](./PROGRESS.md) | Phase 5 Progress Tracker | Granular deliverable checkboxes, notes, assumptions, blockers |

---

## 8. Phase 5 Definition of Done

Phase 5 is complete **only** when every item below is verified:
1. All 12 migrations execute cleanly forward (`php artisan migrate`) and backward (`php artisan migrate:rollback`) on MySQL 8.x.
2. All 12 Eloquent models implement `HasPublicId` (where exposed externally), `ScopedToInstitution` (where tenant-owned), strict `$fillable`, PHP 8.3 backed-enum `$casts`, and documented query scopes.
3. All 25 `/api/v1` endpoints use Form Requests, Policies, Application Services, and API Resources matching the standard JSON envelopes.
4. Audience targeting strictly blocks cross-institution, cross-campus, cross-faculty, cross-department, and unauthorized course targeting (proven by authorization matrix tests).
5. Queued notification fan-out handles 10,000+ target users via `chunkById` batches without duplicate notifications, respecting user preferences, quiet hours, and urgent throttling.
6. Event registration passes concurrent seat-reservation tests (`SELECT ... FOR UPDATE`), idempotency replay tests, deterministic waitlist promotion tests, and QR check-in anti-replay tests.
7. `PROGRESS.md` has all checkboxes completed with PHPUnit/Feature/Concurrency/Policy test runs recorded without skipped assertions.
