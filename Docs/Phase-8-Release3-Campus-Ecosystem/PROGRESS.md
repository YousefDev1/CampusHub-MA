# Phase 8 — Progress Tracker (Release 3: Campus Ecosystem)

**Phase:** 8 — Release 3 (`Community`, `Library`, `Finance`) & Release 4 Readiness  
**Overall Status:** ⏸️ Deferred Until Release 1 & 2 (Phases 0–7) Verified (`0 / 3` Core Modules Started)

---

## Task Checklist

### Task 01 — Campus Community (`Community` Module)
- [ ] Create `social_groups`, `social_group_members`, `social_posts`, `social_post_media`, `social_comments`, `social_reactions` migrations
- [ ] Enforce separation from official `/announcements`, private profile PII redaction, and `user_blocks`/`content_reports` integration
- [ ] Implement cursor-paginated feeds (`GET /community/feed`, `GET /community/groups/{id}/feed`) + all 16 `/community/*` endpoints
- [ ] Pass privacy, group-membership, blocking, and moderation tests

### Task 02 — Digital Library & Borrowing (`Library` Module)
- [ ] Create `library_books`, `library_authors`, `library_book_authors`, `library_copies`, `library_loans`, `library_reservations` migrations
- [ ] Implement transactional copy issuance, deterministic reservation hold promotions, and renewal restriction checks (`lockForUpdate()`)
- [ ] Wire 10 `/library/*` & `/me/library/*` endpoints + overdue/reservation-expiry scheduled job

### Task 03 — Finance, Statements & Payment Webhooks (`Finance` Module)
- [ ] Create `fee_types`, `student_fee_assessments`, `payment_intents`, `payment_transactions`, `payment_webhook_events`, `refunds` migrations (`DECIMAL(12,2)`, ISO 4217 currency, zero `SoftDeletes`)
- [ ] Verify zero cardholder/CVV storage anywhere in DB/logs
- [ ] Implement HMAC signature-verified, idempotent webhook settlement (`UNIQUE (provider, provider_event_id)`) + `outbox_events` bridge to `service_requests.fee_status`
- [ ] Pass webhook replay, signature forgery (`401`), concurrent settlement, and refund separation-of-duties tests

### Task 04 — Release 4 Readiness Check
- [ ] Review extension seams for multi-institution memberships, analytics projections, and RBAC-grounded AI retrieval

---

## Notes & Decisions Log
- **Execution Gate:** Per Master Spec §3 ("do not build speculative infrastructure"), start Phase 8 only after Phases 0–7 exit criteria are green.

## Blockers
_Waiting on Phases 0–7 completion._
