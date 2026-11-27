# Task 04: Release 4 Expansion Readiness & Architectural Hooks

**Release Alignment:** Release 4 — Advanced Capabilities (Master Spec §3 & §32)  
**Purpose:** Document how the Modular Monolith accommodates Release 4 capabilities cleanly when business need arises, **without** building speculative unused code ahead of time.

---

## 1. Multi-Campus & Multi-Institution Federation
- Already foundational since Phase 1 (`institutions`, `campuses`, `ScopedToInstitution` fail-closed isolation).
- **Cross-Institution Affiliation Hook (if explicitly enabled later):** Introduce `institution_memberships` join table `(user_id, institution_id, status, joined_at)` and switch `JwtClaims.inst` + `X-Institution-Id` selector header validation against verified active memberships — preserving `users` unique credentials without duplicating user records.

## 2. Advanced Analytics & Read Replicas
- **Read-Model Separation:** Create async analytical projections/summary tables fed by `outbox_events` (`enrollment_daily_snapshots`, `grade_distribution_summaries`, `sla_compliance_metrics`) instead of running heavy `GROUP BY` OLAP scans on live MySQL 8 OLTP tables.
- **Read Replicas:** Only introduce MySQL read replicas after measured primary CPU/IOPS pressure (§7.4), explicitly pinning sticky reads (`write` -> `read` session window or critical enrollment/grade endpoints pinned to primary DB connection) to eliminate replication-lag anomalies.

## 3. RBAC-Grounded AI Assistant
- Any future AI assistant endpoint (`POST /api/v1/assistant/query`) MUST:
  - Authenticate via stateless JWT (`JwtAuthenticate`) and pass the caller's exact `User` & `OrganizationalScopeService` filter into vector/document retrieval.
  - Strictly exclude unpublished grades, other students' records, private chat messages, and confidential complaints from retrieval context.
  - Redact PII before external LLM API calls and audit all tool/data queries.

## 4. Service Extraction Threshold (§7)
- Extract a module out of the Modular Monolith into an independent service **only** when measured load, independent deployment cadence, or regulatory isolation (e.g., strict PCI card vaulting if moving beyond hosted provider redirects) justifies distributed network complexity. Because modules already communicate via `Contracts/*` and `outbox_events`, extraction requires swapping the contract adapter rather than rewriting domain logic.
