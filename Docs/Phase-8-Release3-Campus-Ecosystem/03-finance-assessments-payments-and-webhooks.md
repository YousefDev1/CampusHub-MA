# Task 03: Finance — Fee Assessments, Statements, PCI-Safe Payments & Webhooks

**Module:** `App\Modules\Finance`  
**Tables (6):** `fee_types`, `student_fee_assessments`, `payment_intents`, `payment_transactions`, `payment_webhook_events`, `refunds`  
**Endpoints (9):**  
- `GET /api/v1/me/finance/statement`  
- `GET /api/v1/me/finance/assessments`  
- `POST /api/v1/finance/payment-intents` *(Requires `Idempotency-Key`)*  
- `GET /api/v1/finance/payment-intents/{intentId}`  
- `GET /api/v1/finance/transactions/{transactionId}/receipt`  
- `POST /api/v1/webhooks/payments/{provider}` *(Public, Signature-Verified, Idempotent)*  
- `POST /api/v1/finance/assessments` *(Staff: `finance_officer`)*  
- `POST /api/v1/finance/refunds` *(Staff: `finance_officer`)*  
- `GET /api/v1/finance/reconciliation` *(Staff: `finance_officer`)*

**Dependencies:** Phase 1 (`users`, `students`, `finance_officer` role), Phase 2 (`terms`), Phase 6 (`service_requests.fee_status`)

---

## 1. Non-Negotiable PCI & Financial Integrity Rules (§6.11)

1. **ZERO Cardholder Data Storage:** NEVER store PAN/card numbers, CVV/CVC, expiry dates, bank PINs, or gateway API secrets inside MySQL, logs, or audit snapshots. Only store gateway intent IDs, masked last-4 (optional display only), and status.
2. **Server-Authoritative Payment Confirmation:** A mobile client returning from a payment sheet NEVER marks an assessment or service request as paid (`403`/`422`). Payment transitions to `succeeded`/`paid` **ONLY** after verifying a cryptographically signed provider webhook (or server-to-server gateway verification query).
3. **DECIMAL Precision Only:** All amounts (`amount`, `paid_amount`, `balance_due`, `refund_amount`) use `DECIMAL(12, 2)` paired with ISO 4217 `CHAR(3)` `currency` (`EGP`, `USD`, etc.) and `bcmath` arithmetic.
4. **Immutable Ledger (`No SoftDeletes`):** Financial assessments, transactions, webhook events, and refunds are **never** hard-deleted or soft-deleted. Adjustments use explicit credit memos or `refunds` records.

---

## 2. Database Migrations

1. **`fee_types`**: `id`, `public_id` (ULID `UNIQUE`), `institution_id` (`RESTRICT`), `code`, `name`, `category` (`tuition|registration|service_fee|library_fine|exam_fee|other`), `default_amount` (`DECIMAL(12,2)`), `currency` (`CHAR(3)`), `is_active`, timestamps. `UNIQUE (institution_id, code)`.
2. **`student_fee_assessments`**: `id`, `public_id` (ULID `UNIQUE`), `reference_number` (`INV-2026-000001`), `institution_id` (`RESTRICT`), `student_id` (`RESTRICT`), `term_id` (nullable `RESTRICT`), `service_request_id` (nullable `RESTRICT`), `fee_type_id` (`RESTRICT`), `amount` (`DECIMAL(12,2)`), `paid_amount` (`DECIMAL(12,2) DEFAULT 0.00`), `currency` (`CHAR(3)`), `due_on` (`DATE`), `status` (`pending|partially_paid|paid|waived|cancelled`), `assessed_by` (`RESTRICT`), timestamps. `UNIQUE (institution_id, reference_number)`, `INDEX (student_id, status, due_on)`.
3. **`payment_intents`**: `id`, `public_id` (ULID `UNIQUE`), `institution_id` (`RESTRICT`), `payer_user_id` (`RESTRICT`), `assessment_id` (`RESTRICT`), `provider` (`VARCHAR(32)` e.g., `paymob`, `stripe`, `fawry`), `provider_intent_id` (`VARCHAR(191)` nullable), `amount` (`DECIMAL(12,2)`), `currency` (`CHAR(3)`), `status` (`created|pending_provider|succeeded|failed|cancelled|expired`), `expires_at`, timestamps. `UNIQUE (provider, provider_intent_id)`.
4. **`payment_transactions`**: `id`, `public_id` (ULID `UNIQUE`), `institution_id` (`RESTRICT`), `payment_intent_id` (`RESTRICT`), `assessment_id` (`RESTRICT`), `provider` (`VARCHAR(32)`), `provider_transaction_id` (`VARCHAR(191)`), `amount` (`DECIMAL(12,2)`), `currency` (`CHAR(3)`), `status` (`succeeded|failed|reversed`), `settled_at`, `created_at`. `UNIQUE (provider, provider_transaction_id)`.
5. **`payment_webhook_events`**: `id`, `provider` (`VARCHAR(32)`), `provider_event_id` (`VARCHAR(191)`), `event_type` (`VARCHAR(80)`), `signature_verified` (`BOOLEAN`), `payload_json` (`JSON` redacted), `processing_status` (`received|processed|ignored_duplicate|failed`), `processed_at`, `created_at`. `UNIQUE (provider, provider_event_id)`.
6. **`refunds`**: `id`, `public_id` (ULID `UNIQUE`), `institution_id` (`RESTRICT`), `payment_transaction_id` (`RESTRICT`), `provider_refund_id` (`VARCHAR(191)` nullable), `amount` (`DECIMAL(12,2)`), `currency` (`CHAR(3)`), `reason` (`VARCHAR(500)`), `status` (`requested|processing|succeeded|failed`), `requested_by` (`RESTRICT`), `approved_by` (nullable `RESTRICT`), `processed_at`, timestamps.

---

## 3. Webhook Verification & Idempotent Settlement Workflow

1. **Webhook Signature Guard (`VerifyPaymentWebhookSignature` Middleware):**
   - Computes HMAC-SHA256 using provider webhook secret (`config("finance.providers.{$provider}.webhook_secret")`) against raw HTTP request body; compares via constant-time `hash_equals()`. Invalid signature logs `SecurityIncident(webhook_sig_invalid)` and aborts `401`.
2. **Idempotent Deduplication (`PaymentWebhookService::handle()`):**
   - Inside `DB::transaction()`:
     - Attempt insert into `payment_webhook_events` with `UNIQUE (provider, provider_event_id)`. Duplicate SQL `23000` returns `200 OK` immediately (`"already_processed"`) without double-crediting!
     - Lock `PaymentIntent` and `StudentFeeAssessment` (`lockForUpdate()`).
     - Verify webhook `amount` and `currency` match `$intent->amount` and `$intent->currency` (`bccomp() === 0`).
     - Insert `PaymentTransaction`, increment `$assessment->paid_amount` via `bcadd()`, transition `$assessment->status` (`partially_paid` or `paid`), and if `$assessment->service_request_id` is present, emit `OutboxEvent` (`finance.assessment_paid`) so `StudentAffairs` updates `service_requests.fee_status = 'paid'` cleanly without cross-module table writes!
     - Write `AuditLog` (`finance.payment_settled`).
3. **Refund Separation of Duties:** Refund requester != approver (`finance.refunds.approve`); total refunded across a transaction cannot exceed settled `amount` (`bccomp`).
