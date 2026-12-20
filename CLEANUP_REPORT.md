# Campus Hub (SGU-Mobile) — Re-Audit Cleanup Report

> **Audit mode:** Inspection only during this re-audit — **no files, endpoints, models, or tables were deleted or modified** in this pass.
> **Repository scope:** `d:\MA-SGU-Simple\SGU-Mobile` is an **Android / Kotlin Compose frontend only**. No backend server code or SQL migration files exist in this repository; the client calls `https://ro2ya-tech.com/api/v1`.
> **Baseline note:** Earlier in this session (per user approval to remove out-of-scope modules while keeping all Auth parts), the `finance`, `library`, `social`, `services`, and `chat` feature folders, 15 extra screens, `PusherChatClient.kt`, `FinanceApi.kt`, `FinanceApiModels.kt`, `FinanceModels.kt`, `FinanceMapper.kt`, `FinanceSync.kt`, `SocialModels.kt`, `implementation(libs.zxing.core)`, and 16 unit test files were already removed. **This report reflects everything that STILL exists in the current codebase.**

---

## Official Requirements Baseline (Reference)

- **Allowed actors ONLY:** `Student`, `Instructor`, `Admin`
- **Allowed tables ONLY:** `users`, `roles`, `courses`, `enrollments`, `announcements`, `materials`, `timetable_slots`, `grades`, `events`, `event_rsvps`
- **Required modules:**
  1. **Authentication & Profiles:** Splash, Login, Register, Profile/Edit Profile (with validation); `POST /auth/register`, `POST /auth/login`, `GET/PUT /users/me`; role middleware.
  2. **Announcements & Notifications:** Feed, Detail, Create/Edit (instructor/admin), Filter by course; CRUD `/announcements`, `GET /announcements?courseId=`; read status; in-app/push notifications.
  3. **Timetable & Events:** Weekly timetable, Events list, Event details with RSVP; `GET /timetable`, CRUD `/events`, `POST /events/{id}/rsvp`; offline Room caching.
  4. **Courses & Materials:** My courses, Course page, Materials list, Upload (instructor), open/download file; `GET /courses`, `/courses/{id}/materials`, upload endpoint; search/filter.
  5. **Grades & Admin:** Student grades screen, Instructor grade entry, Admin screens (users/courses); `GET/POST /grades`, `/admin/users`, `/admin/courses`; admin stats.

---

## 0. Current Gaps vs Official Requirements (Missing / Mismatched in Client)

These are **not** extras — they are spec items missing or using different production endpoints in the client:

- **Auth/Profile endpoint naming:** Client calls `GET /auth/me` and `PATCH /auth/me` (`AuthAndUserApi.kt`) rather than `GET/PUT /users/me`.
- **Announcements:** Client has `GET /announcements` (filters only by `priority`, **no** `courseId` query param) and `POST /announcements/{id}/read`, but **no** Create/Edit/Delete (`POST/PUT/DELETE /announcements`) endpoints or UI.
- **Timetable offline caching:** Uses `EncryptedSharedPreferences` + JSON snapshot (`SguSnapshotCacheCodec.kt`), **not** AndroidX Room (`androidx.room` is not a dependency). Production endpoint is `GET /class-sessions` rather than `GET /timetable`.
- **Events:** Client has `GET /events`, `POST/DELETE /events/{id}/register` (production RSVP equivalent), **no** Create/Edit/Delete event endpoints or UI.
- **Courses & Materials:** Has `GET /courses`, `GET /courses/{id}/materials`, `GET /courses/{id}/materials/{materialId}/download`, **no** instructor material upload endpoint/UI wired to courses.
- **Grades & Admin:** Has `GET /grades`, `GET /users`, `GET /courses`, `GET /analytics`, **no** `POST /grades` grade-entry endpoint or `/admin/users` / `/admin/courses` CRUD endpoints.
- **Extra actors still defined:** `UserRole` (`app/src/main/java/com/sgu/app/core/model/UserModels.kt`) still defines 9 roles — **6 extra staff roles** beyond Student/Instructor/Admin:
  - `STAFF_STUDENT_AFFAIRS` (`student_affairs_staff`)
  - `STAFF_ACADEMIC_AFFAIRS` (`academic_affairs`)
  - `STAFF_DEPT_HEAD` (`department_head`)
  - `STAFF_SUPPORT` (`support_agent`)
  - `STAFF_FINANCE` (`finance_officer`)
  - `STAFF_GENERAL` (`staff`)
  *(Note: `TEACHING_ASSISTANT` maps to backend slug `"instructor"`.)*

---

## 1. Remaining Extra Screens, Pages & Widgets (By Name and Path)

### 1.1 Auth & Profile Extras *(kept per prior instruction to keep all Auth parts)*
- `ForgotPasswordScreen`, `OtpVerificationScreen`, `ResetPasswordScreen`, `AccountPendingScreen`, `RoleSelectionScreen` — `app/src/main/java/com/sgu/app/features/auth/PasswordRecoveryScreens.kt`
- `SecuritySettingsScreen` (+ `SecurityViewModel.kt`) — `app/src/main/java/com/sgu/app/features/profile/SecuritySettingsScreen.kt`
- `ActiveSessionsScreen` — `app/src/main/java/com/sgu/app/features/profile/ActiveSessionsScreen.kt`
- `AccountSettingsScreen`, `LanguageAppearanceScreen`, `PrivacySettingsScreen` — `app/src/main/java/com/sgu/app/features/profile/AccountAndPreferencesScreens.kt`

### 1.2 Extra Composables / Tabs / Helpers Embedded Inside Required Screens
- `CourseAssignmentsScreen` composable (lines 413–418) + Assignments tab (tab index 4) + Roster tab (tab index 2) + `CourseAssignmentRowCard` — `app/src/main/java/com/sgu/app/features/academic/CourseDetailScreen.kt`
- `ScheduleTab.EXAMS` tab + Exams view/modal — `app/src/main/java/com/sgu/app/features/schedule/TimetableScreen.kt`
- `TimetableImageExporter` utility (export timetable/exams to gallery & share) — `app/src/main/java/com/sgu/app/features/schedule/TimetableImageExporter.kt`
- Extra role views in `RoleCrudWorkspaceScreen.kt` (`app/src/main/java/com/sgu/app/features/admin/RoleCrudWorkspaceScreen.kt`) and `RoleCrudComponents.kt` (`app/src/main/java/com/sgu/app/features/admin/RoleCrudComponents.kt`):
  - `StudentAffairsViewOnlyContent`
  - `AcademicAffairsViewOnlyContent`
  - `DeptHeadViewOnlyContent`
  - `SupportViewOnlyContent`
  - `FinanceStaffViewOnlyContent`
  - `GeneralStaffViewOnlyContent`
- `RoleDashboardScreen.kt` (`app/src/main/java/com/sgu/app/features/admin/RoleDashboardScreen.kt`) — still handles `STAFF_*` KPI cards alongside Admin/Instructor.
- `StudentDashboardScreen.kt` (`app/src/main/java/com/sgu/app/features/dashboard/StudentDashboardScreen.kt`) — still computes/renders `pendingAssignments` (line 309+).
- `SguTimeline.kt` — `app/src/main/java/com/sgu/app/core/designsystem/components/cards/SguTimeline.kt` (used mainly by service request timelines; verify before deleting).

### 1.3 Broken / Obsolete Test File Still in Repo
- `app/src/androidTest/java/com/sgu/app/SguP0ComposeUiTest.kt` — **BROKEN**: imports deleted `com.sgu.app.features.academic.InstructorAttendanceScreen` and `AttendanceExcuse`.
- **25+ obsolete contract JSON fixtures** in `app/src/test/resources/contracts/`:
  - `academic_profile.json`, `admin_audit_logs.json`, `admin_roles.json`, `admin_system_settings.json`, `assignments.json`, `attendance.json`, `attendance_excuses.json`, `community_posts.json`, `complaints.json`, `conversations.json`, `departments.json`, `dept_contacts.json`, `exam_sessions.json`, `faculties.json`, `faqs.json`, `finance_assessments.json`, `finance_transactions.json`, `library_books.json`, `library_history.json`, `library_reservations.json`, `notif_prefs.json`, `personal_details.json`, `platform_settings.json`, `rooms.json`, `service_catalogue.json`, `service_requests.json`, `support_tickets.json`.

---

## 2. Remaining Extra API Endpoints (Method, Path, File)

### `app/src/main/java/com/sgu/app/core/network/AuthAndUserApi.kt` *(Auth extras kept per prior instruction)*
- `POST /auth/2fa/login` (line 56)
- `POST /auth/forgot-password` (line 104)
- `POST /auth/verify-otp` (line 111)
- `POST /auth/reset-password` (line 119)
- `POST /auth/change-password` (line 133)
- `GET /auth/sessions` (line 139), `DELETE /auth/sessions/{sessionId}` (line 145)
- `GET /auth/2fa` (line 150), `POST /auth/2fa/setup` (line 156), `POST /auth/2fa/verify` (line 163), `POST /auth/2fa/disable` (line 170)
- `PUT /auth/privacy` (line 177)
- `POST /auth/export-data` (line 183)
- `POST /auth/deactivate` (line 189)
- `GET /me/academic-profile` (line 201)
- `GET /institutions` (line 207)
- `GET /devices` (line 250), `POST /devices` (line 266), `DELETE /devices/{devicePublicId}` (line 275) *(needed only for FCM push)*

### `app/src/main/java/com/sgu/app/core/network/AcademicApi.kt`
- `GET /offerings` (line 25)
- `GET /exam-sessions` (line 84)
- `GET /attendance` (line 98), `POST /attendance/sessions` (line 107)
- `GET /attendance/excuses` (line 124), `POST /attendance/excuses` (line 135), `POST /attendance/excuses/{excuseId}/approve` (line 142), `POST /attendance/excuses/{excuseId}/reject` (line 148)
- `GET /assignments` (line 179), `GET /assignments/{assignmentId}/submissions` (line 190), `POST /assignments/{assignmentPublicId}/submit` (line 201)
- `GET /offerings/{offeringId}/roster` (line 211)
- `GET /course-sections` (line 227)

### `app/src/main/java/com/sgu/app/core/network/SguCommunicationApi.kt` *(all still declared — dead code for deleted modules!)*
- `GET /notifications/preferences` (line 39), `PUT /notifications/preferences` (line 47)
- `POST /events/{eventId}/feedback` (line 101), `GET /events/{eventId}/attendees` (line 110)
- `GET /library/books` (line 132), `POST /library/loans` (line 143), `POST /library/loans/{loanId}/return` (line 151), `GET /library/reservations` (line 160), `POST /library/reservations` (line 167), `DELETE /library/reservations/{reservationId}` (line 174), `GET /library/history` (line 182)
- `GET /community/posts` (line 196), `POST /community/posts` (line 206), `DELETE /community/posts/{postId}` (line 213), `POST /community/posts/{postId}/like` (line 217), `POST /community/posts/{postId}/save` (line 224), `GET /community/saved` (line 234), `GET /community/posts/{postId}/comments` (line 245), `POST /community/posts/{postId}/comments` (line 252)
- `GET /conversations` (line 266), `POST /conversations` (line 286), `POST /conversations/{conversationId}/read` (line 298), `GET /conversations/{conversationId}/messages` (line 315), `POST /conversations/{conversationId}/messages` (line 342)
- `PATCH /messages/{messageId}` (line 351), `DELETE /messages/{messageId}` (line 358), `POST /messages/{messageId}/reactions` (line 363), `DELETE /messages/{messageId}/reactions/{reactionCode}` (line 369)
- `GET /me/blocks` (line 374), `POST /users/{userId}/block` (line 380), `DELETE /users/{userId}/block` (line 386)
- `POST /content-reports` (line 391)
- `POST /media/upload-init` (line 404), `POST /media/confirm` (line 416), `GET /media/{mediaId}/download` (line 424) *(note: generic media upload/download may be reused for avatar/course material uploads)*

### `app/src/main/java/com/sgu/app/core/network/SguServicesAndAdminApi.kt` *(all still declared — dead code for deleted modules!)*
- `GET /support-tickets` (line 18), `GET /support-tickets/{ticketId}` (line 25), `POST /support-tickets` (line 34), `POST /support-tickets/{ticketId}/reply` (line 42), `POST /support-tickets/{ticketId}/rate` (line 237)
- `GET /complaints` (line 52), `POST /complaints` (line 62)
- `GET /service-catalogue` (line 70)
- `GET /service-requests` (line 79), `POST /service-requests` (line 89), `PATCH /service-requests/{requestId}` (line 100), `POST /service-requests/{requestId}/documents` (line 110)
- `GET /faqs` (line 118), `POST /faqs/{faqId}/helpful` (line 250)
- `GET /faculties` (line 129), `GET /departments` (line 139), `GET /departments/contacts` (line 146)
- `GET /rooms` (line 155) *(used to resolve room names for timetable display)*
- `GET /programs` (line 165), `GET /terms` (line 175)
- `GET /platform/settings` (line 182)
- `GET /search` (line 193)
- `GET /health` (line 216)
- `DELETE /notifications/{notificationId}` (line 227)
- `GET /me/events` (line 260)
- `GET /me/personal-details` (line 271), `PUT /me/personal-details` (line 279)
- `POST /media/{mediaId}/download-url` (line 286)

> Note: `GET /analytics` (line 204) and `GET /me/dashboard` (line 210) align with the admin statistical queries requirement.

---

## 3. Remaining Extra Models / Cached Payloads / Inferred Tables

No SQL migration files exist in `SGU-Mobile`. The following extra domain classes remain in `app/src/main/java/com/sgu/app/core/model/`:

- **`CommunicationModels.kt`:** `ChatAttachment`, `SharedMediaItem`, `ChatConversation`, `ChatMessage` (only `NotificationItem` is in scope)
- **`SguDomainModels.kt`:** `EventFeedback`, `LibraryBook`, `LibraryLoanHistoryItem`, `DepartmentContact`, `UniversityService` (only `Announcement`, `AnnouncementScope`, `SguEvent` are in scope)
- **`AdminModels.kt`:** `RequestStatus`, `TimelineStep`, `AdminRequest`, `TicketStatus`, `TicketPriority`, `SupportMessage`, `SupportTicket`, `ComplaintItem`, `FaqItem`, `FacultyItem`, `DepartmentItem`, `RolePermissionItem`, `SystemActivityItem`, `AuditLogEntry`, `SystemSettingItem`, `BlockedUserItem`, `PlatformPolicyConfig` (only `AnalyticsSummary` is clearly in scope)
- **`AcademicModels.kt`:** `AssignmentStatus`, `AttendanceStatus`, `ExcuseStatus`, `AttendanceExcuse`, `Assignment`, `TranscriptEntry`, `InstructorFeedback`, `RoomBuildingInfo`, `ExamItem`, `ExamNotification`, `AttendanceRecord`
- **`ProgramAndTermModels.kt`:** `AcademicProgram`, `AcademicTerm`
- **`UserModels.kt`:** 6 extra `UserRole` entries, `UiSimulationMode`, `ActiveSession` (Auth extra), `NotificationPreferences`, `PrivacySettings`

**Dead `Cached*` classes still in `app/src/main/java/com/sgu/app/core/data/cache/SguCachePayloads.kt`:**
- `CachedAssignment`, `CachedTranscriptEntry`, `CachedConversation`, `CachedChatMessage`, `CachedFaculty`, `CachedDepartment`, `CachedExam`, `CachedAttendance`, `CachedLibraryBook`, `CachedLoanHistory`, `CachedUniversityService`, `CachedTimelineStep`, `CachedAdminRequest`, `CachedSupportMessage`, `CachedSupportTicket`, `CachedComplaint`, `CachedFaq`, `CachedSocialPost`, `CachedBlockedUser`, `CachedDepartmentContact`, `CachedAttendanceExcuse`, `CachedFinanceAssessment`, `CachedPaymentTransaction`, `CachedPlatformPolicy`

**Dead sync/mapper functions still remaining:**
- `SguAcademicSync.kt`: `saveAttendanceSession`, `submitAttendanceExcuse`, `getAttendanceExcuses`, `approveAttendanceExcuse`, `rejectAttendanceExcuse`, `getAssignmentSubmissions`, `submitAssignment`, `getOfferingRoster`, `getCourseSections`, `fetchExamsOnly`, `fetchAttendanceOnly`, `fetchInstructorAttendanceBundle`
- `SguCommunicationSync.kt`: `submitEventFeedback`, `getEventAttendees`, `updateNotificationPreferences`, `borrowBook`, `returnBook`, `reserveBook`, `cancelReservation`, `getPersonalDetails`, `upsertPersonalDetails`, `getConversations`, `getConversationMessages`, `sendConversationMessage`, `createDirectConversation`, `createGroupConversation`, `editMessage`, `deleteMessage`, `addMessageReaction`, `removeMessageReaction`, `markConversationRead`, `blockUser`, `unblockUser`, `reportContent`, `fetchLibraryBooksOnly`
- `SguServicesAdminSync.kt`: `getSupportTicketDetail`, `createSupportTicket`, `replySupportTicket`, `createComplaint`, `createServiceRequest`, `updateServiceRequest`, `uploadServiceRequestDocument`, `search`, `rateSupportTicket`, `voteFaqHelpful`, `fetchServicesOnly`, `fetchSupportOnly`
- `SguCommunicationMapper.kt`: `mapLibraryBook`, `mapLibraryLoanHistory`, `mapChatMessage`, `mapConversation`, `mapBlockedUser`
- `SguServicesAdminMapper.kt`: `mapAuditLog`, `mapServiceCatalogue`, `mapFaq`, `mapSupportTicket`, `mapSupportTicketDetail`, `mapComplaint`, `mapServiceRequest`, `mapFaculty`, `mapDepartment`, `mapRoom`, `mapRoleMatrix`, `mapSystemSetting`, `mapDepartmentContact`, `parsePlatformPolicy`
- `SguAcademicMapper.kt`: `mapAssignment`, `mapAttendance`, `mapAttendanceExcuse`, `mapTranscriptEntry`, `mapExamItem`

**Inferred extra backend tables (beyond the 10 allowed tables):**
- Finance: `finance_assessments`, `finance_transactions`, `payment_intents`, `refunds`
- Social: `community_posts`, `community_comments`, `community_likes`, `community_saved_posts`, `content_reports`, `user_blocks`
- Chat: `conversations`, `conversation_participants`, `messages`, `message_reactions`
- Library: `library_books`, `library_loans`, `library_reservations`
- Services/Support: `support_tickets`, `ticket_replies`, `complaints`, `service_catalogue`, `service_requests`, `service_request_documents`, `faqs`
- Academic/Event extras: `assignments`, `assignment_submissions`, `attendance_sessions`, `attendance_records`, `attendance_excuses`, `exam_sessions`, `event_feedback`, `course_offerings`, `course_sections`
- Org/Auth extras: `faculties`, `departments`, `rooms`, `programs`, `terms`, `institutions`, `user_sessions`, `two_factor_settings`, `otp_codes`, `devices`, `personal_details`, `notification_preferences`, `platform_settings`, `audit_logs`

---

## 4. Packages / Dependencies Only Used by Extra Parts

- `gradle/libs.versions.toml`: `zxingCore = "3.5.3"` / `zxing-core` is **unused** (already removed from `app/build.gradle.kts`, still declared in version catalog).
- `app/build.gradle.kts`:
  - `com.google.firebase:firebase-analytics` — analytics extra (not required).
  - `com.google.firebase:firebase-crashlytics` + plugin `id("com.google.firebase.crashlytics")` — crash reporting extra (not required).
  - *(Keep `com.google.firebase:firebase-messaging` if push notifications are used.)*

---

## 5. Shared Code Affected by Removing the Remaining Extras

1. `app/src/main/java/com/sgu/app/core/model/UserModels.kt` — pruning the 6 `STAFF_*` roles requires updating `when (role)` exhaustiveness in `SguRoute.kt`, `SguAppState.kt`, `SguAppStateSync.kt`, `RoleDashboardScreen.kt`, `RoleCrudWorkspaceScreen.kt`, `ProfileScreen.kt`, `AdminManageSections.kt`.
2. `app/src/main/java/com/sgu/app/core/data/SguRepository.kt` — `SguDataSnapshot` still holds `exams`, `examNotifications`, `attendanceRecords`, `attendanceExcuses`, `assignments`, `adminRequests`, `blockedUsers`, `sharedMediaItems`, `departmentContacts`, `faculties`, `departments`, `rolePermissions`, `systemActivities`, `auditLogs`, `systemSettings`, `roomsAndBuildings`, `programs`, `terms`.
3. `app/src/main/java/com/sgu/app/core/data/sync/SguHydrationSync.kt` — `fetchServicesOrgRaw`, `fetchCommunityRaw`, `fetchAcademicRaw`, `RoleFetchPlan`, and `cachedLookups` still reference extra DTOs (`rooms`, `terms`, `programs`, `faculties`, `departments`, `serviceRequests`, `blockedUsers`, `examSessions`, `attendance`, `assignments`).
4. `app/src/main/java/com/sgu/app/core/data/cache/SguCachePayloads.kt` & `SguSnapshotCacheCodec.kt` — keep `timetable`, `courses`, `courseMaterials`, `grades`, `announcements`, `events`, `notifications`, and `roomsAndBuildings` (if used for offline timetable room display).
5. `app/src/main/java/com/sgu/app/core/network/SguApiClient.kt` — line 600 still checks `!path.startsWith("/conversations") && !path.startsWith("/messages")`.
6. `app/src/main/java/com/sgu/app/features/academic/CourseDetailScreen.kt`, `app/src/main/java/com/sgu/app/features/schedule/TimetableScreen.kt`, `app/src/main/java/com/sgu/app/features/dashboard/StudentDashboardScreen.kt` — remove embedded Assignments/Exams/Roster tabs and `TimetableImageExporter` references carefully.
7. `app/src/main/java/com/sgu/app/core/notifications/SguFirebaseMessagingService.kt` — verify intent extra keys list (line 258+) still references old keys like `"conversation_id"`, `"ticket_id"`, `"service_request_id"`.
8. `app/src/main/java/com/sgu/app/core/di/AppModule.kt` — verify no remaining bindings reference removed modules.
