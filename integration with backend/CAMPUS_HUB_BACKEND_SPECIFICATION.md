# Campus Hub Backend: Complete Architecture & Mobile Compatibility Specification

This specification serves as the comprehensive engineering handbook for mobile frontend engineers, fullstack architects, and integration teams building applications against the **Campus Hub Platform**.

---

## 1. System Philosophy & Core Design Principles

Campus Hub is a multi-tenant, high-throughput university management platform engineered under domain-driven, event-driven, and enterprise-grade resilience principles.

```mermaid
flowchart TD
    Client["Mobile Client (Flutter / React Native)"]
    Gateway["Nginx / Cloudflare Edge (ro2ya-tech.com)"]
    Auth["Stateless RS256 JWT Middleware"]
    Context["Fail-Closed Institution Context (Multi-Tenancy)"]
    Modules["12 Domain Modules (Hexagonal / Clean Architecture)"]
    Outbox["Transactional Outbox Pattern (outbox_events)"]
    Queue["Queue Workers (default, notifications, outbox)"]
    R2["Cloudflare R2 Object Storage (Presigned S3 API)"]
    Stripe["Stripe Payments Gateway"]
    SMTP["Brevo SMTP Mail Service"]

    Client -->|HTTPS /api/v1| Gateway
    Gateway --> Auth
    Auth --> Context
    Context --> Modules
    Modules --> Outbox
    Outbox --> Queue
    Client -.->|Direct Binary PUT/GET| R2
    Modules --> Stripe
    Queue --> SMTP
```

### Key Pillars:
1. **Multi-Tenancy by Default (`ScopedToInstitution`):**
   Every database query (except global platform admins) automatically applies a fail-closed scope `WHERE institution_id = ?` based on the caller's JWT token claim. Cross-institution data leakage is mathematically prevented at the ORM layer.
2. **Public Identifier Obfuscation (`HasPublicId`):**
   Zero sequential database IDs (`1, 2, 3...`) are exposed across network boundaries. All routes bind on 26-character time-sortable **ULIDs** (`01ARZ3NDEKTSV4RRFFQ69G5FAV`).
3. **Optimistic & Concurrency Locking:**
   Capacity-sensitive operations (course registration, seat booking, library loans) run inside strict database transactions using pessimistic row locking (`lockForUpdate()`) to guarantee zero race conditions or overbooking.
4. **Transactional Outbox Engine:**
   Domain events are written synchronously to `outbox_events` within the same atomic MySQL transaction as the domain state change, guaranteeing at-least-once message delivery even during sudden server restarts.

---

## 2. Security Architecture & Mobile Client Guidelines

### 2.1 RS256 Asymmetric Cryptography
Unlike legacy HMAC SHA-256 setups sharing a secret string, Campus Hub issues asymmetric RS256 tokens:
- **Private Key (PEM):** Lives exclusively on the backend in secure storage.
- **Public Key (PEM):** Can be verified offline by edge nodes or mobile clients if needed.
- **Short-Lived Access Tokens:** Expire in 15 minutes (`900` seconds).
- **Single-Use Refresh Token Rotation:**
  - Refresh tokens are single-use cryptographic hashes (`sha256`).
  - Upon calling `POST /api/v1/auth/refresh`, the presented token is immediately revoked, and a brand-new token pair is issued under the same `family_id`.
  - **Token Reuse Detection:** If an intercepted or expired refresh token is re-submitted, the backend detects replay attack behavior, immediately invalidates all tokens under that user's `family_id`, logs a `security_incident`, and forces re-authentication.

### 2.2 Mobile Token Storage Best Practices
Mobile frontends must store tokens in platform-specific hardware-backed secure storage:
- **iOS:** Keychain Services (`kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`)
- **Android:** Android Keystore with EncryptedSharedPreferences (AES-256 GCM)
- **Do not** store tokens in standard `AsyncStorage` or unencrypted SQLite databases.

### 2.3 Automatic Silent Token Refresh Interceptor
Mobile HTTP clients (Axios, Dio, Ktor) must implement a 401 retry interceptor:
```typescript
// Conceptual Axios / Dio Interceptor Flow
apiClient.interceptors.response.use(
  (response) => response,
  async (error) => {
    const originalRequest = error.config;
    if (error.response?.status === 401 && !originalRequest._retry) {
      originalRequest._retry = true;
      try {
        const newTokens = await refreshSession(getStoredRefreshToken());
        saveTokens(newTokens.access_token, newTokens.refresh_token);
        originalRequest.headers['Authorization'] = `Bearer ${newTokens.access_token}`;
        return apiClient(originalRequest);
      } catch (refreshError) {
        clearTokensAndRedirectToLogin();
        return Promise.reject(refreshError);
      }
    }
    return Promise.reject(error);
  }
);
```

---

## 3. Comprehensive Domain Capabilities & Feature Matrix

The backend encapsulates 12 core functional domains designed for seamless mobile UI translation:

### 3.1 Organization & Structure
- **Hierarchical Tree:** `Institution` $\rightarrow$ `Campus` $\rightarrow$ `Faculty` $\rightarrow$ `Department` $\rightarrow$ `Program` $\rightarrow$ `AcademicCohort`.
- **Academic Calendar:** Multi-semester tracking (`Fall`, `Spring`, `Summer`), registration open/close deadlines, Add/Drop deadlines, and exam periods.
- **Physical Facilities:** Buildings, lecture halls, and laboratories with seat capacity tracking.

### 3.2 Academic Operations & Timetable
- **Prerequisite Validation Engine:** Courses validate prerequisite dependencies and minimum credit-hour completion before enrollment is permitted.
- **Interactive Timetable:** Returns daily/weekly slots with lecture start/end times, room codes, instructor names, and section labels.
- **Concurrency-Safe Enrollment:** When a student registers for a class section, the backend locks the section row (`lockForUpdate()`), validates that `enrolled_count < capacity`, increments the count, and generates the enrollment record in a single atomic commit.
- **Automated Waitlist:** If a section is full, students join a waitlist and receive automatic notification when a seat opens up.

### 3.3 Gradebook & Assessments
- **Weighted Grading Schemes:** Midterm, coursework, quizzes, lab assessments, and final exams.
- **Immutable Published Grades:** Once grades are reviewed and published by the registrar, they become read-only.
- **Audited Grade Amendments:** Post-publication corrections require an official `grade_amendment` record with an administrative approval trail.
- **GPA & Standing Calculation:** Automated calculation of Term GPA and Cumulative GPA (scale of 4.00) with academic standing categorization (`good_standing`, `warning`, `probation`, `dismissed`).

### 3.4 Attendance & Excuse Workflow
- **Session Attendance Tracking:** `present`, `late`, `absent`, `excused`.
- **Automated Deprivation Warning:** Cron jobs analyze absence percentages against institutional thresholds (15% / 25%) and alert both students and faculty deans.
- **Medical Excuse Submission:** Students upload medical proof (PDF/image) directly through the mobile app; department heads receive structured queues to approve or reject.

### 3.5 Financial Ledger & Mobile Stripe Checkout
- **Fee Assessment Engine:** Semester tuition fees, lab fees, and transportation assessments.
- **Native Stripe Integration:** Generates `PaymentIntent` records with server-validated amounts and returns client secrets for native iOS/Android PaymentSheet display.
- **Idempotent Webhook Processing:** Stripe payment events (`payment_intent.succeeded`) are processed with HMAC-SHA256 signature verification and recorded in `payment_webhook_events` to ensure no duplicate crediting.
- **Automatic Financial Holds:** Students with unpaid overdue balances receive automatic `financial_holds` restricting final exam registration or certificate requests.

### 3.6 Library Circulation
- **Catalogue & Inventory:** Search books by title, author, or ISBN; real-time `available_copies` counts.
- **Physical Copy Barcodes:** Mobile apps can scan copy barcodes to borrow.
- **Overdue Tracking & Reminders:** Automated daily cron jobs flag active loans exceeding their due date and trigger immediate push notifications to prevent penalty escalation.

### 3.7 Campus Social & Community Feed
- **Group Feeds:** Students join faculty clubs, study groups, and extracurricular communities.
- **Posts, Comments & Reactions:** Rich-text posts with image attachments, nested comments, and multi-reaction tracking (`like`, `heart`, `insightful`).
- **Safety & Moderation:** User-to-user blocking and content reporting with automated daily digests dispatched to student affairs administrators.

### 3.8 Support, Inquiries & Complaints
- **Formal Complaints System:** Transparent or anonymous student complaint submission with categorization (academic, facilities, administration).
- **Support Tickets & Service Catalogue:** Document requests (proof of enrollment, official transcripts) with step-by-step progress tracking (`submitted`, `in_review`, `approved`, `completed`).

### 3.9 Real-Time Chat & Messaging
- **1-on-1 & Group Conversations:** Dedicated chat channels between students and faculty advisors.
- **Cursor-Based Message Pagination:** Ultra-fast timeline scrolling without page offset drift.
- **Read Receipts:** Track delivered and seen status per member.

---

## 4. Mobile Offline & Synchronization Engine

To deliver a snappy mobile experience under unstable campus Wi-Fi or cellular connections:

### 4.1 Delta Sync Protocol (`/api/v1/sync/delta`)
Instead of issuing dozens of sequential API calls upon app launch, mobile clients perform an initial baseline fetch and subsequently request only modified records:
1. Mobile app stores `last_synced_at` in local persistence.
2. App opens: calls `GET /api/v1/sync/delta?since={last_synced_at}`.
3. The server queries audited records across notifications, timetable, grades, and assessments modified since that timestamp.
4. Mobile updates local SQLite/Isar database within a single local transaction.

### 4.2 Idempotency on Unstable Networks
Network timeouts can lead users to tap "Pay" or "Register" multiple times.
- Mobile clients **must** generate a UUID v4 for the `X-Idempotency-Key` header on all critical POST operations.
- If a network dropped request is retried with the same key within 24 hours, the backend returns the cached original HTTP response without re-executing the database transaction.

---

## 5. Push Notifications & Background Jobs

Campus Hub features a two-tiered notification pipeline:

1. **In-App Notification Ledger:**
   Every event writes a row to `notifications` with unread flags and JSON metadata.
2. **Push Delivery (FCM / APNs):**
   When the mobile app registers its `push_token` via `POST /api/v1/devices`, push notifications are triggered automatically upon:
   - Grade publication
   - Attendance warnings & overdue library alerts
   - Scheduled institutional announcements
   - Event start reminders (24h before event)
   - Chat messages and service request status updates
   - Financial hold applications

---

## 6. Development & Production Environments

| Environment | Base URL | Storage Bucket | Database |
| :--- | :--- | :--- | :--- |
| **Production** | `https://ro2ya-tech.com/api/v1` | Cloudflare R2 (`campus-hub-backend-sgu`) | MySQL 8 / Hostinger Cloud |
| **Local Development** | `http://10.0.2.2:8000/api/v1` *(Android Emulator)*<br>`http://localhost:8000/api/v1` *(iOS Simulator)* | Cloudflare R2 / Local Disk | Local MySQL (`campus_hub`) |

### Demo Credentials for Mobile Testing:
- **Student Account:** `ahmed@cu.edu.eg` / `Secret123!`
- **Instructor Account:** `instructor@cu.edu.eg` / `Secret123!`
- **Administrator Account:** `admin@cu.edu.eg` / `Secret123!`
