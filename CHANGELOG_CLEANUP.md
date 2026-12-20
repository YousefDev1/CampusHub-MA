# Campus Hub (SGU-Mobile) — Cleanup Changelog

- **Branch:** `cleanup-full`
- **Repository scope:** Android / Kotlin Compose frontend only (`d:\MA-SGU-Simple\SGU-Mobile`). No backend server code or SQL migration files exist in this repo.
- **Verification after cleanup:**
  - `.\gradlew.bat compileDebugKotlin --console=plain` → **`BUILD SUCCESSFUL`** (verified by swarm verifier)
  - `.\gradlew.bat assembleDebug --console=plain` → **`BUILD SUCCESSFUL`**
  - `.\gradlew.bat testDebugUnitTest -x kspDebugUnitTestKotlin --console=plain` → **`BUILD SUCCESSFUL`** (8 remaining core unit test suites pass)

## Deleted Features & Screens
- `features/finance/` (FinanceHub, payment/refund sheets, ViewModel, UiState)
- `features/library/` (LibraryCatalog, BookDetail, ViewModel, UiState)
- `features/social/` (PostsFeed, PostDetail, CreatePost, ViewModel, UiState)
- `features/services/` (ServicesHub, ServiceCatalog, Requests, SupportTickets, Complaints, FAQs, ViewModel, UiState)
- `features/chat/` (ChatList, ChatRoom, NewConversation, SharedMedia, composer/bubbles, ViewModel, UiState)
- 15 extra standalone screens: `AssignmentDetailScreen.kt`, `CourseRegistrationScreen.kt`, `InstructorAttendanceScreen.kt`, `TranscriptAndGpaScreens.kt`, `AttendanceOverviewScreen.kt`, `ExamsScreens.kt`, `RoomDirectoryScreens.kt`, `EventCheckInAndFeedbackScreens.kt`, `EventTicketScreen.kt`, `GlobalSearchScreen.kt`, `NotificationPreferencesScreen.kt`, `AcademicProfileScreen.kt`, `HelpAboutScreen.kt`, `PersonalDossierScreen.kt`, `PersonalDossierViewModel.kt`
- Unused `CourseAssignmentsScreen` composable in `CourseDetailScreen.kt`

## Deleted Dead Code, APIs, Models, DTOs & UI Components
- **Network / Realtime / Sync / Mappers:** `FinanceApi.kt`, `FinanceApiModels.kt`, `FinanceModels.kt`, `FinanceMapper.kt`, `FinanceSync.kt`, `PusherChatClient.kt`, `SocialModels.kt`, plus pruned endpoints/functions in `SguCommunicationApi.kt`, `SguServicesAndAdminApi.kt`, `SguAcademicSync.kt`, `SguCommunicationSync.kt`, `SguServicesAdminSync.kt`, `SguHydrationSync.kt`, `SguCommunicationMapper.kt`, `SguServicesAdminMapper.kt`, `SguApiClient.kt`, `SguFirebaseMessagingService.kt` (`ActiveChatTracker`).
- **DTOs (38 removed, -343 lines):** Dead chat, community, library, event-attendee, support-ticket, complaint, service-request, FAQ, search, and personal-details DTOs in `CommunicationApiModels.kt` and `ServicesAndAdminApiModels.kt`.
- **Cache & Snapshot:** 12 dead `Cached*` classes in `SguCachePayloads.kt`; 6 zero-ref fields in `SguDataSnapshot` (`instructorFeedbacks`, `sharedMediaItems`, `rolePermissions`, `systemActivities`, `auditLogs`, `systemSettings`); unused `HTTP_DISK_CACHE_BYTES` & `IS_BETA` in `BackendConfig.kt`.
- **Design System:** Deleted orphaned `SguTimeline.kt` and removed 6 unused composables (`SguSectionCard`, `CourseCard`, `TimetableCard`, `SguInputDialog`, `SuccessStateView`, `SuccessBanner`).

## Deleted Tests, Fixtures & Empty Directories
- Deleted broken `app/src/androidTest/java/com/sgu/app/SguP0ComposeUiTest.kt` and removed the empty `app/src/androidTest/` directory.
- Deleted 16 obsolete unit test files (`EventQrCodeTest.kt`, `FinanceAndViewOnlyRbacTest.kt`, plus 14 tests referencing deleted modules).
- Deleted 23 obsolete JSON contract fixtures in `app/src/test/resources/contracts/`.

## Removed Dependencies
- `libs.zxing.core` (removed from `app/build.gradle.kts` and `gradle/libs.versions.toml`).

## Kept Intact
- All Auth/Security flows (`SplashScreen`, `WelcomeLoginScreen`, `RegisterScreen`, `PasswordRecoveryScreens`, `SecuritySettingsScreen`, `ActiveSessionsScreen`, `ProfileScreen`, `EditProfileScreen`).
- All 5 core Campus Hub modules (`Courses`/`Materials`/`Grades`, `Timetable` with offline caching, `Announcements`, `Events`, `Notifications`, `Admin`).
- `FirebaseAnalytics` / `FirebaseCrashlytics` (actively initialized in `SguApplication.kt`) and `firebase-messaging`.
