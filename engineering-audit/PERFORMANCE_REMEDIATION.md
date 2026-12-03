# Performance Remediation — SGU Mobile

## PERF-001: Per-Frame Canvas Allocations
- **Root Cause:** `innerFrostedGlow` and `outwardAmbientShadow` in `GlassModifiersAndBackdrop.kt` allocated `Path()`, `Outline`, `android.graphics.Paint`, and `BlurMaskFilter` inside `drawWithContent` / `drawBehind` on every draw frame.
- **Fix:** Migrated both modifiers to `Modifier.drawWithCache`, caching `basePath`, `androidPaint`, `androidShadowPath`, and fallback `Stroke` / `Size` across frames until `size`, `layoutDirection`, `shape`, or parameters change.
- **Verification:** Compiled and verified via `assembleDebug` + `testDebugUnitTest`. Runtime GPU/frame-timing profiling requires a physical device/emulator.

## PERF-002: Heavy Haze Blur & Refraction on Constrained Devices
- **Root Cause:** `buildSmoothGlassStyle` unconditionally applied `blurRadius = 22.dp` and `refractionDisplacement = 14.dp`.
- **Fix:** Added `reducedEffects: Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.S` to `buildSmoothGlassStyle`, capping `blurRadius` at `10.dp` and disabling `refractionDisplacement` (`0.dp`) / `refractionStrength` (`0f`) on pre-Android 12 or constrained devices while preserving the glassmorphism aesthetic.

## PERF-004: Monolithic JSON Disk Cache Evaluation
- **Evaluation:** `SnapshotDiskCacheCodec` + `EncryptedSnapshotStore` performs full-snapshot AES-256-GCM encryption/decryption. While acceptable for small payloads, Room/SQLite (with SQLCipher) is recommended in Phase Three/Four once `CampusAppState` is decomposed, enabling incremental, indexed queries for growing chat/grade histories without rewriting the entire snapshot.
