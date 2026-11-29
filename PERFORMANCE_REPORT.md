# Performance & Stability Report

**Date:** 2026-11-29 | **Version:** `1.0.0-beta.36`

## 1. Measured Build, Binary & Network Metrics (ACTUAL MEASUREMENTS)

| Metric | Measured Value | Environment / Notes |
|---|---|---|
| Debug APK Size (`app-debug.apk`) | `31 MB` (`~30.5 MB`) | Unminified debug build |
| Release APK Size (`app-release.apk`) | **`7.0 MB`** (`6.67 MB` zipped) | R8 code shrinking + resource shrinking (`-77%` reduction) |
| Live API `GET /health` | `0.829s` | Cloud VM -> `https://ro2ya-tech.com/api/v1` |
| Live API `GET /health/ready` | `1.180s` | Includes DB + cache readiness probes |
| Live API `GET /auth/me` (401) | `0.354s` | Fast auth rejection |
| Live API `POST /auth/login` (422) | `0.317s` | Fast validation rejection |
| Unit Test Suite Runtime (77 tests) | `2.368s` | JVM JUnit 4 + MockWebServer |

## 2. Code-Level Performance Architecture Verified
- **Image Memory Safety:** `RemoteImageLoader.kt` enforces power-of-2 downsampling (`MAX_DECODE_DIMENSION_PX = 512`, `RGB_565`), bounded LRU memory cache (`4–24 MB`), and disk caching.
- **Upload Offloading:** `ChatRoomScreen.kt` executes file reading and `prepareMediaBytesForUpload` (max `1600px` JPEG 82%) on `Dispatchers.IO` (preventing main-thread ANRs on large camera photos).
- **HTTP Connection Reuse:** `CampusApiClient.kt` uses a shared OkHttp `ConnectionPool(5, 5m)` and dedicated `r2UploadClient` for external presigned uploads.

## 3. Runtime Profiling Metrics (BLOCKED)
- **Cold/Warm Startup, Frame Timing (JankStats), Compose Recomposition Counts, Heap/Memory Leaks (LeakCanary), Battery/CPU Profiler, Macrobenchmark:** **BLOCKED** — requires a physical Android device or Emulator with `adb` (not available in this Cloud VM). No runtime numbers have been fabricated.
