# Phase 8 — Release 3 Campus Ecosystem & Release 4 Expansion Readiness

**Modules Owned:** `App\Modules\Community`, `App\Modules\Library`, `App\Modules\Finance`  
**Release Alignment:** Release 3 (Campus Ecosystem) & Release 4 Architectural Hooks  
**Base API Prefix:** `/api/v1`  
**Stack:** Laravel 13 (PHP 8.3+) · MySQL 8.x (`InnoDB`, `utf8mb4`) · RabbitMQ 3.13+ (`AMQP 0-9-1`) · Stateless JWT (`RS256`)

> **Incremental Execution Rule (Master Spec §3):** Do **not** implement Phase 8 ahead of Phases 0–7 (Release 1 & Release 2). Execute Phase 8 **only after** Phases 0–7 are implemented, security-audited, and verified — keeping every release strictly incremental without premature speculative code.

---

## 1. Objective

Phase 8 completes the remaining Release 3 university ecosystem domains and locks the expansion seams for Release 4:
1. **Campus Community (`Community`):** Social feeds, groups/clubs, posts, nested comments, reactions, moderator controls, and separation from official university announcements (integrating directly with Phase 6 `user_blocks` and `content_reports`).
2. **Digital Library & Borrowing (`Library`):** Normalized catalog (`library_books`, `library_authors`), physical campus copy tracking (`library_copies`), transactional circulation (`library_loans` with renewal limits), and deterministic reservation queues (`library_reservations`).
3. **Finance & Payment Integration (`Finance`):** Student fee assessments, account statements, payment intents, PCI-compliant external provider integration (zero raw card/CVV data), HMAC signature-verified & idempotent payment webhooks, receipts, and auditable refunds.
4. **Release 4 Readiness:** Multi-campus / multi-institution configuration extensions, analytics read-models, and RBAC-grounded AI assistant boundaries.

---

## 2. Database Scope (18 Tables)

| # | Table | Module | Key `ON DELETE` & Precision Rules | Task Doc |
|---|---|---|---|---|
| 1 | `social_posts` | `Community` | `RESTRICT` on `institution_id`, `author_id` | [01](./01-community-feed-groups-and-moderation.md) |
| 2 | `social_post_media` | `Community` | `CASCADE` on `social_post_id`, `RESTRICT` on `media_id` | [01](./01-community-feed-groups-and-moderation.md) |
| 3 | `social_comments` | `Community` | `CASCADE` on `social_post_id`, `RESTRICT` on `author_id` | [01](./01-community-feed-groups-and-moderation.md) |
| 4 | `social_reactions` | `Community` | `CASCADE` on `social_post_id`, `user_id` | [01](./01-community-feed-groups-and-moderation.md) |
| 5 | `social_groups` | `Community` | `RESTRICT` on `institution_id`, `created_by` | [01](./01-community-feed-groups-and-moderation.md) |
| 6 | `social_group_members` | `Community` | `CASCADE` on `social_group_id`, `RESTRICT` on `user_id` | [01](./01-community-feed-groups-and-moderation.md) |
| 7 | `library_books` | `Library` | `RESTRICT` on `institution_id` | [02](./02-digital-library-and-borrowing.md) |
| 8 | `library_authors` | `Library` | `RESTRICT` on `institution_id` | [02](./02-digital-library-and-borrowing.md) |
| 9 | `library_book_authors` | `Library` | `CASCADE` on `book_id`, `RESTRICT` on `author_id` | [02](./02-digital-library-and-borrowing.md) |
| 10 | `library_copies` | `Library` | `RESTRICT` on `book_id`, `campus_id` | [02](./02-digital-library-and-borrowing.md) |
| 11 | `library_loans` | `Library` | `RESTRICT` on `copy_id`, `borrower_id` (history preserved) | [02](./02-digital-library-and-borrowing.md) |
| 12 | `library_reservations` | `Library` | `RESTRICT` on `book_id`, `user_id` | [02](./02-digital-library-and-borrowing.md) |
| 13 | `fee_types` | `Finance` | `RESTRICT` on `institution_id`; `DECIMAL(12,2)` | [03](./03-finance-assessments-payments-and-webhooks.md) |
| 14 | `student_fee_assessments` | `Finance` | `RESTRICT` on `student_id`, `fee_type_id`; **No soft delete** | [03](./03-finance-assessments-payments-and-webhooks.md) |
| 15 | `payment_intents` | `Finance` | `RESTRICT` on `institution_id`, `payer_user_id`; **No soft delete** | [03](./03-finance-assessments-payments-and-webhooks.md) |
| 16 | `payment_transactions` | `Finance` | `RESTRICT` on `payment_intent_id`; **No soft delete** | [03](./03-finance-assessments-payments-and-webhooks.md) |
| 17 | `payment_webhook_events` | `Finance` | `UNIQUE (provider, provider_event_id)` idempotency ledger | [03](./03-finance-assessments-payments-and-webhooks.md) |
| 18 | `refunds` | `Finance` | `RESTRICT` on `payment_transaction_id`; **No soft delete** | [03](./03-finance-assessments-payments-and-webhooks.md) |

---

## 3. Task Breakdown

| File | Scope | Endpoints |
|---|---|---|
| [01-community-feed-groups-and-moderation.md](./01-community-feed-groups-and-moderation.md) | Social feed, posts, comments, reactions, clubs/groups, moderators | 16 `/community/*` endpoints |
| [02-digital-library-and-borrowing.md](./02-digital-library-and-borrowing.md) | Library catalog, availability, reservations, loans, staff circulation | 10 `/library/*` & `/me/library/*` endpoints |
| [03-finance-assessments-payments-and-webhooks.md](./03-finance-assessments-payments-and-webhooks.md) | Fee assessments, account statements, payment intents, PCI-safe webhooks, refunds | 9 `/me/finance/*`, `/finance/*`, `/webhooks/payments/*` endpoints |
| [04-release4-expansion-readiness.md](./04-release4-expansion-readiness.md) | Multi-campus/institution federation, analytics warehouse, RBAC-grounded AI assistant | Architecture hooks |
| [PROGRESS.md](./PROGRESS.md) | Release 3 progress tracker & checklists | — |
