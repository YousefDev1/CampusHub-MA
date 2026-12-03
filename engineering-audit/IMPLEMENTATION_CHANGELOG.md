# Implementation Changelog — SGU Mobile

## Phase Two Stabilization
- **Modified:** `app/src/main/java/com/sgu/app/state/CampusAppState.kt` — Added `snapshotPersistLock` in `persistCachedSnapshot` to synchronize the `authSessionGeneration` check + `setCachedSnapshotJson(encoded)` write with `setCachedSnapshotJson(null)` on logout, eliminating a race condition with `Dispatchers.IO`.

## Phase Two (P1 Performance & Release Guard)
- **Modified:** `app/build.gradle.kts` — Added explicit `GradleException` guard on `assembleRelease` / `bundleRelease` / `packageRelease` when `RELEASE_KEYSTORE_*` environment variables are missing.
- **Modified:** `app/src/main/java/com/sgu/app/ui/components/glass/GlassModifiersAndBackdrop.kt` —
  - Migrated `innerFrostedGlow` and `outwardAmbientShadow` from `drawWithContent`/`drawBehind` to `Modifier.drawWithCache`.
  - Added `reducedEffects` adaptive quality parameter to `buildSmoothGlassStyle`.
