# API & Laravel Backend Integration Audit

## 1. Networking Architecture
- **Client:** `CampusApiClient` (`app/src/main/java/com/sgu/app/network/CampusApiClient.kt`, 1,022 lines) built on `OkHttp 4.12.1` + `kotlinx.serialization 1.9.0`, deriving from `SharedHttpClient.baseClient`.
- **Base URL:** `https://ro2ya-tech.com/api/v1` (`BackendConfig.BASE_URL`).
- **Timeouts:** Connect 15s, Read 30s, Write 30s, Call 90s.
- **Connection Pooling:** Shared `ConnectionPool(6, 5, TimeUnit.MINUTES)` and `Dispatcher(maxRequests = 16, maxRequestsPerHost = 6)`.
- **Caching:** 10 MB OkHttp disk cache + 30s in-memory GET cache (`GET_MEMORY_CACHE_MAX_ENTRIES = 96`) + `If-None-Match` ETag delta sync on `/sync/delta`.

## 2. Strengths
- **Single-Flight 401 Token Refresh:** Uses a `Mutex` to prevent concurrent 401 responses from replaying the same refresh token and triggering Laravel token-family revocation.
- **Idempotency:** Sends `Idempotency-Key` on transactional POST requests.
- **In-Flight GET Deduplication:** `inFlightGetLocks` (`ConcurrentHashMap<String, RefCountedGetLock>`) prevents duplicate simultaneous GET requests for the same URL.

## 3. Issues & Risks
- **`API-001` (P2 — Confirmed): DTO Leakage into Repository/UI Snapshot**
  - `CampusDataSnapshot` directly holds `FinanceAssessmentDto`, `ProgramDto`, and `TermDto` instead of mapped domain models.
- **`API-002` (P2 — Probable): Monolithic Sync Hydration**
  - `RemoteCampusSyncService` (2,273 lines) coordinates parallel initial hydration across dozens of endpoints. If a single non-critical endpoint fails or times out during peak registration/exam-result spikes, partial failure handling relies on `syncWarnings` rather than per-feature independent refresh.
- **`API-003` (P2 — Confirmed): No Certificate Pinning / Dynamic Config**
  - `BASE_URL` is hardcoded in `BuildConfig` / `BackendConfig`. `network_security_config.xml` trusts system CAs (acceptable for standard TLS, but no backup pin or staging flavor separation).
