# Executive Summary — SGU Mobile Android Engineering Audit

## 1. Overall Application Health
SGU Mobile (`com.sgu.app`, `versionName = 1.0.0-beta.57`, `versionCode = 57`) is a feature-rich, single-module (`:app`) Jetpack Compose university application targeting `compileSdk = 37`, `targetSdk = 36`, `minSdk = 24`. It communicates with a production Laravel REST API (`https://ro2ya-tech.com/api/v1`) and integrates Firebase Cloud Messaging, Firebase Analytics, Pusher real-time chat, and Haze 2.1.0 glassmorphism.

**Overall Assessment:** The networking layer (`CampusApiClient`, `SharedHttpClient`, `EncryptedTokenStorage`) is thoughtfully engineered with single-flight 401 token refresh, ETag delta sync, and idempotency keys. However, the **presentation, state management, local persistence, and rendering layers** carry significant technical debt and production-readiness risks that will impact stability, frame rate, and maintainability at university scale (thousands of concurrent students).

## 2. Main Architectural Strengths
- **Shared HTTP Pool:** `SharedHttpClient` centralizes `OkHttpClient` (`ConnectionPool(6, 5, MINUTES)`, `Dispatcher` limits) across REST, image loading, and Pusher.
- **Resilient Auth Token Handling:** `EncryptedTokenStorage` uses `EncryptedSharedPreferences` (AES-256 GCM) with generation-counter-guarded `clearIfGeneration` to prevent stale logout races. `CampusApiClient` implements a single-flight `Mutex` for 401 refresh-token rotation.
- **Network Security:** `network_security_config.xml` enforces HTTPS (`cleartextTrafficPermitted="false"`), allowing cleartext only for `localhost`, `127.0.0.1`, and `10.0.2.2`.
- **Contract Test Suite:** 12 JVM unit test files backed by 39 JSON contract fixtures in `app/src/test/resources/contracts/`.

## 3. Critical Weaknesses & Production Blockers
- **P0 — Unencrypted Snapshot Disk Cache & Backup Exposure:** `SnapshotDiskCacheCodec` serializes the entire `CampusDataSnapshot` (grades, transcripts, financial assessments, chat messages) to plaintext JSON on disk, and `backup_rules.xml` / `data_extraction_rules.xml` only exclude auth/FCM prefs—not the snapshot cache file.
- **P0 — Release Signing Fallback to Debug Keystore:** `app/build.gradle.kts` falls back to `signingConfigs.getByName("debug")` for `release` builds when `RELEASE_KEYSTORE_*` environment variables are absent.
- **P0 — Missing Crash & Performance Observability:** No Firebase Crashlytics or ANR/performance monitoring SDK is configured, leaving production crashes and ANRs invisible.

## 4. Performance Risks
- **God ViewModel (`CampusAppState`, 2,426 lines):** Holds the entire app's state in a single `StateFlow<CampusUiState>` backed by `CampusDataSnapshot` (49+ collections). Any single mutation copies the entire snapshot and can trigger broad recompositions.
- **Expensive Custom Canvas & Haze Blur:** `GlassModifiersAndBackdrop.kt` allocates `Path()`, `Outline`, and `Paint` with `BlurMaskFilter` inside `drawWithContent` (`innerFrostedGlow`) and `drawBehind` (`outwardAmbientShadow`) on every draw frame, alongside `Haze` (`blurRadius = 22.dp`, `refractionDisplacement = 14.dp`).
- **Monolithic JSON Disk Cache (`SnapshotDiskCacheCodec`, 1,314 lines):** Full-snapshot JSON serialization/deserialization on disk instead of Room/SQLite prevents partial queries, pagination, and indexed lookups.

## 5. Top Recommended Actions
1. **Immediate (Pre-Production):** Fail release builds if `RELEASE_KEYSTORE_*` is missing; exclude snapshot cache from Android backup/device-transfer; integrate Firebase Crashlytics.
2. **Short-Term (Stage 1–3):** Cache `Path`/`Paint` in `GlassModifiersAndBackdrop.kt` using `drawWithCache`; split `CampusAppState` into feature-scoped ViewModels or state holders; add `Baseline Profile` & `Macrobenchmark`.
3. **Medium-Term (Stage 2):** Migrate `SnapshotDiskCacheCodec` to Room/SQLite with SQLCipher or per-user encrypted storage for academic records and chat history.
