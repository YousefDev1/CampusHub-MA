# Performance Audit — Compose, Rendering, Memory & Storage

## 1. Jetpack Compose & Rendering Performance
- **`PERF-001` (P1 — Confirmed): Per-Frame Allocations in Custom Canvas Modifiers**
  - **File:** `app/src/main/java/com/sgu/app/ui/components/glass/GlassModifiersAndBackdrop.kt` (`innerFrostedGlow` lines 152–185, `outwardAmbientShadow` lines 192–235).
  - **Issue:** Both modifiers allocate `Path()`, call `shape.createOutline(...)`, instantiate `android.graphics.Paint(Paint.ANTI_ALIAS_FLAG)`, and create `BlurMaskFilter(...)` inside `drawWithContent` / `drawBehind` on every draw pass. Furthermore, `clipPath(..., ClipOp.Difference)` forces expensive software/stencil clipping on every card.
  - **Recommendation:** Migrate to `Modifier.drawWithCache` so `Path`, `Outline`, and `Paint` are cached across frames and only rebuilt when `size` or `shape` changes.

- **`PERF-002` (P1 — Probable): Heavy Haze Glassmorphism on Scrolling Lists**
  - **File:** `GlassModifiersAndBackdrop.kt` (`buildSmoothGlassStyle`, lines 112–145).
  - **Issue:** Configures `blurRadius = 22.dp` and `refractionDisplacement = 14.dp` with `SurfaceProfile.Squircle`. On mid/low-end Android devices (e.g., 4GB RAM, Mali/Adreno low-tier GPUs), real-time backdrop blur + refraction inside `LazyColumn` causes frame drops (>16.6ms).
  - **Recommendation:** Provide a device-tier or battery-saver fallback (static translucent surface without real-time blur) and restrict `hazeBlur` to top/bottom chrome bars rather than every list card.

- **`PERF-003` (P2 — Confirmed): Monolithic State Updates**
  - **File:** `CampusRepository.kt` (`CampusDataSnapshot`), `CampusAppState.kt`.
  - **Issue:** All 49+ lists live in one `CampusDataSnapshot` data class. Updating any single item (e.g., a chat message or notification read state) copies the snapshot and emits a new `CampusUiState`, increasing GC pressure and recomposition checks.

## 2. Local Storage & Serialization Performance
- **`PERF-004` (P1 — Confirmed): Full-Snapshot JSON Disk Cache**
  - **File:** `app/src/main/java/com/sgu/app/data/SnapshotDiskCacheCodec.kt` (1,314 lines).
  - **Issue:** Serializes and deserializes the entire university dataset as one JSON blob. As chat messages, notifications, and grades grow, cold-start deserialization and write-through serialization latency will degrade linearly.
  - **Recommendation:** Migrate to Room/SQLite for incremental, indexed reads/writes.

## 3. Startup & Lifecycle
- `MainActivity.kt` preloads `ComposeView` behind an animated logo loader (`ENABLE_LAUNCH_LOGO_LOADER = true`) and waits for `minAnimationCompleted && sessionReady && composeFirstFrameReady`. While smooth, this artificially delays TTID/TTFD if `minAnimationCompleted` exceeds actual session restoration time.
- No `Baseline Profile` or `Macrobenchmark` module exists to optimize ART ahead-of-time compilation.
