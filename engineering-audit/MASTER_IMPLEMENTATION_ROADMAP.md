# Master Implementation Roadmap — SGU Mobile

## Stage 0 — Critical Production Blockers (Sequential, Pre-Release)
| Task ID | Priority | Finding IDs | Objective | Files Affected | Complexity | Acceptance Criteria |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **TASK-001** | P0 | `SEC-002`, `BUILD-001` | Fail `release` builds if `RELEASE_KEYSTORE_*` env vars are missing instead of signing with debug key. | `app/build.gradle.kts` | Low | `./gradlew assembleRelease` fails without release keystore env vars; succeeds with valid keystore. |
| **TASK-002** | P0 | `SEC-001` | Exclude snapshot cache file from Android backup & device transfer, and encrypt cached academic data. | `app/src/main/res/xml/backup_rules.xml`, `data_extraction_rules.xml`, `SnapshotDiskCacheCodec.kt` | Medium | Academic snapshot is encrypted on disk and excluded from `adb backup` / cloud backup. |
| **TASK-003** | P0 | `OBS-001` | Integrate Firebase Crashlytics for crash/ANR visibility with PII scrubbing. | `app/build.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml` | Low | Non-fatal and fatal test crashes appear in Crashlytics without student PII. |

## Stage 1 — Architecture Foundation (Can run in parallel with Stage 3 after Stage 0)
| Task ID | Priority | Finding IDs | Objective | Files Affected | Complexity | Acceptance Criteria |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **TASK-101** | P1 | `ARCH-001` | Decompose `CampusAppState` (2,426 lines) into feature-scoped ViewModels (`AuthViewModel`, `AcademicViewModel`, `ChatViewModel`, `AdminViewModel`). | `app/src/main/java/com/sgu/app/state/CampusAppState.kt`, `MainComposeHost.kt`, `SguApp.kt` | High | Each feature ViewModel < 400 lines; existing 12 unit test suites pass. |
| **TASK-102** | P2 | `ARCH-002` | Map `FinanceAssessmentDto`, `ProgramDto`, `TermDto` to pure domain models before storing in `CampusDataSnapshot`. | `CampusRepository.kt`, `BackendMapper.kt` | Low | Zero `com.sgu.app.network.*Dto` imports in `CampusRepository.kt`. |

## Stage 2 — Data & Networking
| Task ID | Priority | Finding IDs | Objective | Files Affected | Complexity | Acceptance Criteria |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **TASK-201** | P1 | `PERF-004` | Replace monolithic `SnapshotDiskCacheCodec` JSON blob with Room/SQLite for incremental, indexed persistence. | `SnapshotDiskCacheCodec.kt`, `CampusRepository.kt`, `app/build.gradle.kts` | High | Cold-start cache load < 50ms for 1,000+ messages/grades; partial updates do not rewrite entire DB. |

## Stage 3 — UI & Rendering Performance
| Task ID | Priority | Finding IDs | Objective | Files Affected | Complexity | Acceptance Criteria |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **TASK-301** | P1 | `PERF-001` | Replace per-frame `Path`/`Paint`/`BlurMaskFilter` allocations in `innerFrostedGlow` and `outwardAmbientShadow` with `Modifier.drawWithCache`. | `app/src/main/java/com/sgu/app/ui/components/glass/GlassModifiersAndBackdrop.kt` | Medium | Zero `Path()`/`Paint()` allocations during `drawWithContent`/`drawBehind` in Layout Inspector/Profiler. |
| **TASK-302** | P1 | `PERF-002` | Add low-tier device / battery-saver fallback for Haze `blurRadius = 22.dp` on scrolling `LazyColumn` cards. | `GlassModifiersAndBackdrop.kt`, `GlassComponents.kt` | Medium | Janky frames < 5% on mid/low-tier physical device during fast scroll. |

## Stage 6 & 7 — Automated Testing & Performance Engineering
| Task ID | Priority | Finding IDs | Objective | Files Affected | Complexity | Acceptance Criteria |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **TASK-601** | P1 | `TEST-001` | Add Compose UI instrumentation tests for login, RTL/Arabic layout, and navigation. | `app/src/androidTest/` | Medium | CI runs Compose UI tests on emulator. |
| **TASK-701** | P1 | `TEST-002`, `BUILD-003` | Add `:benchmark` Macrobenchmark module + Baseline Profile (`androidx.profileinstaller`). | `settings.gradle.kts`, `app/build.gradle.kts`, `benchmark/` | Medium | Baseline Profile generated and bundled in release APK/AAB; TTID/TTFD & `FrameTimingMetric` recorded. |
