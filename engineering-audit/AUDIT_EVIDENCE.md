# Audit Evidence Index

| Finding ID | Category | Severity | Confidence | File Path & Reference | Summary |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `SEC-001` | Security | P0 | Confirmed | `SnapshotDiskCacheCodec.kt`, `backup_rules.xml`, `data_extraction_rules.xml` | Plaintext academic snapshot cache not excluded from backup/device-transfer. |
| `SEC-002` / `BUILD-001` | Security / Build | P0 | Confirmed | `app/build.gradle.kts:55-59` | `release` build falls back to `debug` signing config if env vars are absent. |
| `OBS-001` | Observability | P0 | Confirmed | `app/build.gradle.kts:137-139` | Only `firebase-messaging` and `firebase-analytics` configured; no Crashlytics. |
| `ARCH-001` | Architecture | P1 | Confirmed | `CampusAppState.kt` (2,426 lines) | Monolithic God ViewModel managing all app features. |
| `PERF-001` | Performance | P1 | Confirmed | `GlassModifiersAndBackdrop.kt:152-235` | Per-frame `Path`, `Paint`, `BlurMaskFilter` allocations in `drawWithContent`/`drawBehind`. |
| `PERF-002` | Performance | P1 | Probable | `GlassModifiersAndBackdrop.kt:112-145` | Heavy Haze `blurRadius = 22.dp` + `refractionDisplacement = 14.dp` on cards. |
| `PERF-004` | Performance | P1 | Confirmed | `SnapshotDiskCacheCodec.kt` (1,314 lines) | Full-snapshot JSON disk serialization instead of Room/SQLite. |
| `TEST-001` | Testing | P1 | Confirmed | `app/src/androidTest/` | No Compose UI instrumentation tests. |
| `TEST-002` / `BUILD-003` | Testing / Build | P1 | Confirmed | `settings.gradle.kts`, `app/build.gradle.kts` | No Macrobenchmark module or Baseline Profile configured. |
| `BUILD-002` | Dependencies | P1 | Confirmed | `gradle/libs.versions.toml:19` | `androidx.security:security-crypto:1.1.0` is deprecated. |
| `ARCH-002` | Architecture | P2 | Confirmed | `CampusRepository.kt:60-63` | `CampusDataSnapshot` embeds `FinanceAssessmentDto`, `ProgramDto`, `TermDto`. |
| `ARCH-003` | Architecture | P2 | Confirmed | `MainComposeHost.kt:41-64` | Manual DI in Compose `remember` with mutable `appStateRef`. |
| `PERF-003` | Performance | P2 | Confirmed | `CampusRepository.kt:16-69` | Single 49+ collection snapshot copied on any state mutation. |
| `SEC-003` | Security | P2 | Confirmed | `AndroidManifest.xml:25-31` | Broad `READ_MEDIA_IMAGES` permission instead of Photo Picker. |
