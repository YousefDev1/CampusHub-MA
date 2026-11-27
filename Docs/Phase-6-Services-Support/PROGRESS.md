# Phase 6 — Progress Tracker

**Phase:** 6 — Services & Support (`StudentAffairs`, `Support`, `Messaging`)  
**Overall Status:** 🔴 Not Started (`0 / 5` Tasks Completed)

---

## Task Checklist

### Task 01 — Service Catalogue & Versioned Workflows
- [ ] Create `service_catalogue` (`DECIMAL(10,2)` fee, JSON form schema, eligibility rules) and `service_workflows` migrations
- [ ] Implement eligibility evaluator & dynamic form schema validator
- [ ] Wire 5 `/service-catalogue*` & `/admin/service-catalogue*` endpoints

### Task 02 — Administrative Service Requests & Lifecycle State Machine
- [ ] Create `service_requests`, `service_request_documents`, `request_status_history`, `request_comments` migrations
- [ ] Implement `ServiceRequestTransitionService` (`draft -> submitted -> under_review <-> waiting_for_user -> approved -> completed` | `rejected` | `cancelled`, zero generic status PATCH)
- [ ] Enforce conflict-of-interest (`officer != requester`), organizational scoping, fee payment check, and SLA reminder jobs
- [ ] Wire 13 `/service-requests*` & `/me/service-requests` endpoints

### Task 03 — Complaints & Support Tickets
- [ ] Create `complaints`, `support_tickets`, `support_ticket_messages` migrations
- [ ] Enforce `anonymous` / `confidential` / `identified` PII redaction on complaints
- [ ] Implement `SupportTicketService` (SLA due dates, agent assignment, internal notes hidden from requester, reopen window, `1..5` satisfaction rating)
- [ ] Wire 15 endpoints (`/complaints*`, `/support/tickets*`)

### Task 04 — Conversations & Real-Time Cursor-Paginated Messaging
- [ ] Create `conversations` (`direct_pair_hash`), `conversation_members` (`active_member_flag`, `last_read_message_id`), `messages` (`client_message_id`, cursor index), `message_attachments`, `message_receipts`, `message_reactions` migrations
- [ ] Implement `ConversationService` & `MessagingService` (keyset cursor pagination, idempotency, bounded edit window, tombstone delete, `GREATEST()` read pointer)
- [ ] Configure WebSocket private channel auth (`private-conversation.{conversationPublicId}`) + offline queued push notifications
- [ ] Wire 12 `/conversations*` & `/messages*` endpoints

### Task 05 — User Blocking, Content Moderation & Phase 6 Test Matrix
- [ ] Create `user_blocks` (self-block `CHECK` constraint) and `content_reports` (frozen `target_snapshot_json`) migrations
- [ ] Implement `UserBlockService` & `ContentModerationService`
- [ ] Wire 6 endpoints (`/me/blocks`, `/users/{id}/block`, `/content-reports`, `/moderation/content-reports*`)
- [ ] Pass full Phase 6 test matrix (state machine transitions, anonymity PII test, non-member chat isolation, DM race deduplication, cursor pagination, blocking, moderation snapshot preservation)

---

## Notes & Decisions Log
- **Table Naming:** `service_catalogue` implements Master Spec §9.9 `service_catalogue_items` cleanly with `ServiceCatalogueItem` model.
- **Receipt Scaling:** Per-message `message_receipts` rows are created only for `direct` and groups `<= 25` active members; larger groups use `conversation_members.last_read_message_id` exclusively.

## Blockers
_None._
