# Repository Inventory — SGU Mobile

## 1. Project Overview
- **Root Project:** `SGU` (`settings.gradle.kts`)
- **Modules:** Single Android application module (`:app`)
- **Package Root:** `com.sgu.app`
- **Build System:** Gradle 9.3.1 (via wrapper), AGP `9.1.0`, Kotlin `2.3.20`, Compose BOM `2026.03.01`

## 2. Module & Package Inventory
| Package / Directory | Responsibility | Key Files |
| :--- | :--- | :--- |
| `com.sgu.app` | Activity entry point & Compose bridge | `MainActivity.kt` (250 lines), `MainComposeHost.kt` (93 lines) |
| `com.sgu.app.state` | Monolithic ViewModel & action extensions | `CampusAppState.kt` (2,426 lines), `CampusUiState.kt`, `AcademicAndFinanceActions.kt`, `CommunicationAndCommunityActions.kt`, `ProfileAndSettingsActions.kt`, `ServicesAndAdminActions.kt` |
| `com.sgu.app.data` | Repository, sync, mapping, disk cache | `CampusRepository.kt` (158 lines), `RemoteCampusSyncService.kt` (2,273 lines), `BackendMapper.kt`, `SnapshotDiskCacheCodec.kt` (1,314 lines), `mapper/MapperUtils.kt` |
| `com.sgu.app.network` | OkHttp client, API models, token/prefs storage | `CampusApiClient.kt` (1,022 lines), `SharedHttpClient.kt`, `BackendConfig.kt`, `TokenStorage.kt` (316 lines), `AppPreferencesStorage.kt`, `NetworkMonitor.kt`, `PusherChatClient.kt`, `AcademicApi.kt`, `AuthAndUserApi.kt`, `CampusServicesApi.kt` |
| `com.sgu.app.navigation` | Navigation 3 routing & RBAC | `SguApp.kt` (835 lines), `CampusRoute.kt` |
| `com.sgu.app.notifications` | FCM service & deep-link routing | `SguFirebaseMessagingService.kt` |
| `com.sgu.app.model` | Domain models | `AcademicModels.kt`, `AdminModels.kt`, `CampusModels.kt`, `CommunicationModels.kt`, `SocialModels.kt`, `UserModels.kt` |
| `com.sgu.app.ui.components` | Reusable UI, glassmorphism, feedback | `glass/GlassModifiersAndBackdrop.kt` (299 lines), `glass/GlassComponents.kt`, `cards/`, `buttons/`, `chat/`, `feedback/`, `inputs/`, `media/`, `navigation/` |
| `com.sgu.app.ui.screens` | Feature screens | `academic/`, `announcements/`, `auth/`, `chat/`, `events/`, `library/`, `notifications/`, `roles/`, `services/`, `social/`, `student/` |
| `app/src/test` | JVM unit & contract tests | 12 Kotlin test files + 39 JSON fixtures in `resources/contracts/` |
| `app/src/main/res/xml` | Security, backup, file provider | `network_security_config.xml`, `backup_rules.xml`, `data_extraction_rules.xml`, `file_paths.xml` |

## 3. Inspection Coverage
- **Inspected Directly:** `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `gradle.properties`, `AndroidManifest.xml`, `network_security_config.xml`, `backup_rules.xml`, `data_extraction_rules.xml`, `proguard-rules.pro`, `MainActivity.kt`, `MainComposeHost.kt`, `CampusAppState.kt` (partial), `CampusRepository.kt`, `RemoteCampusSyncService.kt` (partial), `SnapshotDiskCacheCodec.kt` (partial), `SguApp.kt` (partial), `GlassModifiersAndBackdrop.kt`, `BackendConfig.kt`, `SharedHttpClient.kt`, `TokenStorage.kt`, `CampusApiClient.kt` (partial).
- **Not Individually Inspected (Scoped by Pattern/Directory):** Individual screen files under `ui/screens/*`, `BackendMapper.kt`, `AcademicApiModels.kt`, `AuthApiModels.kt`, `PusherChatClient.kt`, `SguFirebaseMessagingService.kt`, and individual test files.
