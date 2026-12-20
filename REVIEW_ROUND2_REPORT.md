# Campus Hub (SGU-Mobile) — Round 2 Review Report

> **Audit mode:** Inspection only — **no files were deleted, renamed, split, merged, or modified** in this round.
> **Scope:** Android / Kotlin Compose frontend at `d:\MA-SGU-Simple\SGU-Mobile` (backend repo & SQL migrations are not in this workspace).
> **Current build status:** `assembleDebug` and `testDebugUnitTest -x kspDebugUnitTestKotlin` passed after Round 1.

---

## 1. Leftovers from Round 1 Cleanup

### 1.1 Out-of-scope UI / Tabs / Tracking Still Present
- **`ActiveChatTracker` object** — `app/src/main/java/com/sgu/app/core/notifications/SguFirebaseMessagingService.kt` (lines 82, 266): suppresses incoming FCM notifications for open chat conversations, even though the entire Chat feature was deleted in Round 1.
- **Extra `UserRole` enum values** — `app/src/main/java/com/sgu/app/core/model/UserModels.kt`: 6 `STAFF_*` roles still exist beyond Student/Instructor/Admin (`STAFF_STUDENT_AFFAIRS`, `STAFF_ACADEMIC_AFFAIRS`, `STAFF_DEPT_HEAD`, `STAFF_SUPPORT`, `STAFF_FINANCE`, `STAFF_GENERAL`).
- **Extra role views** — `app/src/main/java/com/sgu/app/features/admin/RoleCrudWorkspaceScreen.kt` & `RoleCrudComponents.kt`: `StudentAffairsViewOnlyContent`, `AcademicAffairsViewOnlyContent`, `DeptHeadViewOnlyContent`, `SupportViewOnlyContent`, `FinanceStaffViewOnlyContent`, `GeneralStaffViewOnlyContent`.
- **Embedded Assignments & Roster tabs** — `app/src/main/java/com/sgu/app/features/academic/CourseDetailScreen.kt` (lines 172, 236, 310–333): still renders Assignments tab (index 4) and Roster tab (index 2).
- **Embedded Exams tab** — `app/src/main/java/com/sgu/app/features/schedule/TimetableScreen.kt` (`ScheduleTab.EXAMS`, lines 82–84, 103–133, 233–234).
- **`pending_deadlines` (Assignments) section** — `app/src/main/java/com/sgu/app/features/dashboard/StudentDashboardScreen.kt` (line 275+).

### 1.2 Stale Comments / Legacy Bridges
- `app/src/main/java/com/sgu/app/state/SguAppStateRealtimeAndMedia.kt:56`: `// Compatibility bridges for legacy integration tests (UI callers migrated to ProfileViewModel)` — misleading comment; `Realtime` part of the filename is also stale because Pusher chat was removed.
- `app/src/main/java/com/sgu/app/core/network/AppPreferencesStorage.kt` & `SnapshotCrypto.kt`: one-time migration code from legacy plaintext files (`sgu_user_profile_v1.json`, `sgu_snapshot_cache_v1.json`). Safe to keep if upgrading existing installs, otherwise removable.

---

## 2. New Dead Code Emerged After Round 1

### 2.1 Dead / Unreferenced DTOs (`core/network/*Models.kt`)
With only 1–2 references (self-definition + maybe one nested DTO), these DTOs are completely orphaned after Round 1's API pruning:

- **`CommunicationApiModels.kt` (24 dead DTOs):**
  - `SendMessageRequest`, `EditMessageRequest`, `SavePostResponse`, `ChatMessageDto`, `AddReactionRequest`, `CreateConversationRequest`, `StoreContentReportRequest`, `MarkReadRequest`, `ConversationDto`, `CreateCommunityPostRequest`, `SocialCommentDto`, `ReserveBookRequest`, `EventAttendeeDto`, `CreateLibraryLoanRequest`, `CreatePostCommentRequest`, `LikeToggleResponse`, `MessageAttachmentDto`, `MessageReactionDto`, `MessageReplyPreviewDto`, `UserBlockDto`, `LibraryReservationDto`, `MessageSenderDto`, `ConversationMemberDto`, `LibraryLoanDto`.
- **`ServicesAndAdminApiModels.kt` (20 dead DTOs):**
  - `UploadServiceDocumentBody`, `FaqDto`, `CreateServiceRequestBody`, `UpdateServiceRequestBody`, `FaqHelpfulBody`, `FaqHelpfulResponseDto`, `SearchResponseData`, `RateSupportTicketBody`, `SupportTicketDetailData`, `CreateSupportTicketRequest`, `UpsertStudentPersonalDetailsRequest`, `ComplaintDto`, `ReplySupportTicketRequest`, `CreateComplaintRequest`, `SupportTicketMessageDto`, `PermissionDto`, `SupportTicketDto`, `ServiceRequestDto`, `ServiceCatalogueDto`, `SearchResultItemDto`, `AuditLogDto`.
- **`AcademicApiModels.kt`:** `CourseRosterAttendanceSummaryDto` (2 refs).

### 2.2 Always-Empty / Unused `SguDataSnapshot` Fields (`core/data/SguRepository.kt`)
- **0 dot-references anywhere:** `auditLogs`, `systemSettings`, `systemActivities`, `sharedMediaItems`, `rolePermissions`, `instructorFeedbacks`
- **1–4 dot-references (only in mapper/hydration/cache boilerplate):** `examNotifications` (1), `blockedUsers` (2), `eventFeedbacks` (3), `departmentContacts` (4), `adminRequests` (11 — used only by `StudentAffairsViewOnlyContent` / `RoleDashboardScreen`).

### 2.3 Unused Design System Composables (`core/designsystem/components/`)
Zero usages in `features/` or `navigation/`:
- `SguCards.kt`: `SguSectionCard`
- `SguDomainCards.kt`: `CourseCard`, `TimetableCard`
- `SguTimeline.kt`: `SguTimeline`, `SguTimelineItem` (entire file is orphaned — only 3 self-refs)
- `SguDialogs.kt`: `SguInputDialog`
- `SguLoaders.kt`: `SguArcSpinner`
- `SguUiStates.kt`: `SuccessStateView`, `SuccessBanner`
- `SguOverlays.kt`: `SguDialog`

### 2.4 Unused Config Flags (`core/network/BackendConfig.kt`)
- `HTTP_DISK_CACHE_BYTES` — **1 ref** (only its own declaration).
- `IS_BETA` — **1 ref** (only its own declaration).

### 2.5 Assets Check (`app/src/main/res/`)
- **All drawable, font, and raw assets are referenced** at least once (`ic_launcher_*`, `salheya_logo.png`, `salheya_loader_anim.webp`, `salheya_loader.mp4`, `sgu_login_graduate*.png`, `thmanyahsans_*.otf`). No orphaned media assets found.

---

## 3. Further Simplification Opportunities

### 3.1 Oversized Files (> 600 lines)
- `features/academic/CourseDetailScreen.kt` — **972 lines** (Overview + Instructor + Roster + Materials + Assignments tabs + Material bottom sheet)
- `features/auth/PasswordRecoveryScreens.kt` — **959 lines** (5 screens in one file)
- `features/auth/WelcomeLoginScreen.kt` — **928 lines**
- `features/schedule/TimetableScreen.kt` — **888 lines** (Timetable + Exams)
- `core/network/SguApiClient.kt` — **862 lines**
- `state/SguAppState.kt` — **857 lines**
- `features/notifications/NotificationsCenterScreen.kt` — **855 lines**
- `features/dashboard/StudentDashboardScreen.kt` — **791 lines**
- `features/auth/AuthSharedComponents.kt` — **770 lines**
- `features/schedule/TimetableImageExporter.kt` — **768 lines** (optional export utility)
- `features/events/EventsListScreen.kt` — **761 lines**
- `features/academic/GradesOverviewScreen.kt` — **758 lines**
- `features/auth/AuthViewModel.kt` — **721 lines**
- `navigation/SguApp.kt` — **720 lines**
- `core/designsystem/components/feedback/SguUiStates.kt` — **707 lines**
- `features/profile/SecurityViewModel.kt` — **652 lines**
- `features/announcements/AnnouncementsFeedScreen.kt` — **621 lines**

### 3.2 Duplicated Logic
- **Banner state duplicated across 6 UiState classes:** `val bannerMessageEn: String? = null` (plus `bannerMessageAr`, `isBannerError`, `clearBanner()`) is repeated identically in `AcademicUiState.kt`, `AdminUiState.kt`, `AnnouncementsUiState.kt`, `EventsUiState.kt`, `NotificationsUiState.kt`, and `ProfileUiState.kt`. Can be extracted into a shared `BannerState` data class.

### 3.3 Naming & Package Inconsistencies
- **Subfolder vs package mismatch in `core/data/`:**
  - `core/data/cache/*`, `core/data/sync/*`, and 5 of 7 files in `core/data/mapper/*` all declare `package com.sgu.app.core.data` instead of matching their directory names.
  - Meanwhile, `DomainMappers.kt` and `MapperUtils.kt` declare `package com.sgu.app.core.data.mapper`.
- **Stale filename:** `SguAppStateRealtimeAndMedia.kt` no longer contains any realtime code (only `resolveMediaUrl`, `uploadMedia`, `registerPushToken`).
- **Multiple `@Suppress("UNUSED_PARAMETER")` / `@Suppress("UNUSED_EXPRESSION")`** in `SguCards.kt`, `SguUiStates.kt`, `SguBackdrop.kt`, `SguSurfaces.kt`, `AuthSharedComponents.kt`, `StudentDashboardScreen.kt`.

---

## 4. Consistency Check & Round 1 Comparison

| Area | Round 1 Plan Status | Current State |
|---|---|---|
| Extra feature folders (`finance`, `library`, `social`, `services`, `chat`) | Planned & Deleted | ✅ Gone |
| Extra standalone screens (15 screens) | Planned & Deleted | ✅ Gone |
| Broken `SguP0ComposeUiTest.kt` & 23 contract fixtures | Planned & Deleted | ✅ Gone |
| Dead APIs, sync functions, mappers, 12 `Cached*` classes | Planned & Deleted | ✅ Gone |
| `zxing-core` dependency | Planned & Deleted | ✅ Gone (from both `app/build.gradle.kts` and `libs.versions.toml`) |
| Dead DTOs in `CommunicationApiModels.kt` & `ServicesAndAdminApiModels.kt` | Not pruned in Round 1 | ⚠️ **44 dead DTOs remain** |
| Unused `SguDataSnapshot` fields | Not pruned in Round 1 | ⚠️ **6 zero-ref + 5 near-zero-ref fields remain** |
| Unused design-system composables (`SguTimeline.kt`, etc.) | Not pruned in Round 1 | ⚠️ **1 orphaned file + 6 unused composables** |
| `UserRole` 6 extra `STAFF_*` roles | Deferred in Round 1 | ⚠️ Still present |
| Embedded Assignments/Roster/Exams tabs | Deferred in Round 1 | ⚠️ Still present |

### Health Summary
- **Overall Cleanliness:** **~75% clean** — all major out-of-scope modules, APIs, sync helpers, mappers, and tests are gone, and the app builds & passes unit tests cleanly.
- **Remaining Scope (~25%):** Mostly low-risk dead code (44 dead DTOs, 6 zero-ref snapshot fields, `ActiveChatTracker`, `SguTimeline.kt`, 2 unused `BackendConfig` constants), plus optional structural simplification (extracting `BannerState`, splitting `CourseDetailScreen.kt` / `PasswordRecoveryScreens.kt`, fixing `core/data` package declarations) and the deferred strict-spec items (`STAFF_*` roles, Assignments/Exams/Roster tabs).
