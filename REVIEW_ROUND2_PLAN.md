# Campus Hub (SGU-Mobile) — Round 2 Final Cleanup Plan

> **STATUS: DRAFT — NOT EXECUTED.**
> Do NOT execute any deletion, renaming, merging, or restructuring until explicitly approved.

---

## Priority 1 — Zero-Risk Dead Code Removal

1. **Delete orphaned `SguTimeline.kt`**
   - File: `app/src/main/java/com/sgu/app/core/designsystem/components/cards/SguTimeline.kt`
   - *Risk:* Very Low (0 usages outside itself).
2. **Remove `ActiveChatTracker` & stale chat comment**
   - `app/src/main/java/com/sgu/app/core/notifications/SguFirebaseMessagingService.kt` (remove `ActiveChatTracker` object & line 82 check).
   - `app/src/main/java/com/sgu/app/state/SguAppStateRealtimeAndMedia.kt` (remove stale line 56 comment).
   - *Risk:* Very Low.
3. **Remove unused `BackendConfig` constants**
   - `app/src/main/java/com/sgu/app/core/network/BackendConfig.kt`: delete `HTTP_DISK_CACHE_BYTES` and `IS_BETA` (verify no BuildConfig consumers).
   - *Risk:* Very Low.
4. **Remove 44 dead DTOs**
   - `app/src/main/java/com/sgu/app/core/network/CommunicationApiModels.kt`: delete the 24 unreferenced chat/community/library/event-attendee DTOs.
   - `app/src/main/java/com/sgu/app/core/network/ServicesAndAdminApiModels.kt`: delete the 20 unreferenced ticket/complaint/service/faq/search/audit DTOs.
   - `app/src/main/java/com/sgu/app/core/network/AcademicApiModels.kt`: delete `CourseRosterAttendanceSummaryDto`.
   - *Risk:* Low.
5. **Remove 6 unused design-system composables**
   - `SguSectionCard` (`SguCards.kt`), `CourseCard` & `TimetableCard` (`SguDomainCards.kt`), `SguInputDialog` (`SguDialogs.kt`), `SguArcSpinner` (`SguLoaders.kt`), `SuccessStateView` & `SuccessBanner` (`SguUiStates.kt`), `SguDialog` (`SguOverlays.kt`).
   - *Risk:* Low.

## Priority 2 — Snapshot & State Cleanup (Low–Medium Risk)

6. **Remove 6 zero-ref fields from `SguDataSnapshot`** (`app/src/main/java/com/sgu/app/core/data/SguRepository.kt`)
   - `auditLogs`, `systemSettings`, `systemActivities`, `sharedMediaItems`, `rolePermissions`, `instructorFeedbacks`.
   - Update `SguHydrationSync.kt` and `SguSnapshotCacheCodec.kt` where initialized.
   - *Risk:* Low–Medium.
7. **Extract shared `BannerState` data class**
   - Replace duplicated `bannerMessageEn`, `bannerMessageAr`, `isBannerError` in `AcademicUiState.kt`, `AdminUiState.kt`, `AnnouncementsUiState.kt`, `EventsUiState.kt`, `NotificationsUiState.kt`, `ProfileUiState.kt`.
   - *Risk:* Medium (touches 6 ViewModels and their screens).

## Priority 3 — File Naming, Splitting & Package Consistency (Medium Risk)

8. **Rename `SguAppStateRealtimeAndMedia.kt` → `SguAppStateMediaAndPush.kt`**
   - *Risk:* Very Low (extension functions remain in the same package).
9. **Align `core/data` package declarations** *(optional — touches many imports)*
   - Move `core/data/cache/*` → `package com.sgu.app.core.data.cache`
   - Move `core/data/sync/*` → `package com.sgu.app.core.data.sync`
   - Move `core/data/mapper/*` → `package com.sgu.app.core.data.mapper`
   - *Risk:* Medium (mechanical import updates).
10. **Split oversized screen files (> 700 lines)** *(optional)*
    - `CourseDetailScreen.kt` (972 lines) → split tabs into separate files.
    - `PasswordRecoveryScreens.kt` (959 lines) → split into `ForgotPasswordScreen.kt`, `OtpVerificationScreen.kt`, `ResetPasswordScreen.kt`, `AccountPendingScreen.kt`, `RoleSelectionScreen.kt`.
    - *Risk:* Low–Medium.

## Priority 4 — Strict Spec Alignment (High Risk, Requires Explicit Decision)

11. **Remove embedded Assignments / Roster / Exams tabs** (`CourseDetailScreen.kt`, `TimetableScreen.kt`, `StudentDashboardScreen.kt`) and `TimetableImageExporter.kt` if not desired.
    - *Risk:* Medium.
12. **Collapse `UserRole` from 9 roles to 3 (`STUDENT`, `INSTRUCTOR`/`TEACHING_ASSISTANT`, `ADMIN`)** and delete the 6 `STAFF_*ViewOnlyContent` composables.
    - *Risk:* High if the production backend still returns staff role slugs.

## Database / Backend Notes
- No backend or SQL migration files exist in `SGU-Mobile`. Any table drops (`audit_logs`, `user_blocks`, `service_requests`, `support_tickets`, `complaints`, `faqs`, `library_*`, `community_*`, `conversations`, `messages`, `finance_*`, etc.) must be run in the separate backend repository after a backup and FK check.

---

## Final Manual Verification Checklist
- [ ] `.\gradlew.bat compileDebugKotlin` succeeds with 0 errors
- [ ] `.\gradlew.bat assembleDebug` succeeds and installs on emulator/device
- [ ] `.\gradlew.bat testDebugUnitTest -x kspDebugUnitTestKotlin` passes all unit tests
- [ ] Splash → Login / Register / Forgot Password flow works
- [ ] Profile & Edit Profile load and validate correctly
- [ ] Courses list, Course detail, Materials list & download work
- [ ] Weekly Timetable loads online and from offline cache
- [ ] Announcements feed & detail + read status work
- [ ] Events list, detail & RSVP work
- [ ] Notifications center loads and deep-links work
- [ ] Grades screen (student) and Admin dashboard/workspace load without crashes
- [ ] Zero broken navigation routes or unhandled exceptions in logcat
