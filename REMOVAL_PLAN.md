# Campus Hub (SGU-Mobile) — Remaining Removal Plan

> **STATUS: DRAFT — NOT EXECUTED.**
> Do NOT delete any more files, classes, endpoints, or tables until explicitly approved.
> Earlier phases (deleting `finance`, `library`, `social`, `services`, `chat` UI folders, 15 extra screens, `PusherChatClient`, `Finance*`, `SocialModels`, `zxing-core`, and 16 unit test files) were already executed and verified (`assembleDebug` passes). This plan covers **the remaining leftovers** documented in [CLEANUP_REPORT.md](CLEANUP_REPORT.md).

---

## Phase 1 — Dead Test Fixtures & Broken AndroidTest (Safest / Lowest Risk)

1. **Fix or remove `app/src/androidTest/java/com/sgu/app/SguP0ComposeUiTest.kt`**
   - Currently fails to compile because it imports the deleted `InstructorAttendanceScreen`.
   - *Impact:* Zero runtime impact; restores `connectedDebugAndroidTest` compilation.
2. **Delete the 25+ obsolete JSON fixtures in `app/src/test/resources/contracts/`**
   - Remove `community_posts.json`, `complaints.json`, `conversations.json`, `faqs.json`, `finance_*.json`, `library_*.json`, `service_*.json`, `support_tickets.json`, `assignments.json`, `attendance*.json`, `exam_sessions.json`, `personal_details.json`, `notif_prefs.json`, etc.
   - *Impact:* Zero runtime impact; keeps repository clean.
3. **Remove unused `zxingCore` / `zxing-core` from `gradle/libs.versions.toml`**
   - *Impact:* Zero runtime impact.

## Phase 2 — Dead API Methods, Sync Extensions, Mappers & Cache Payloads (Low Risk)

4. **Prune dead endpoints in `SguCommunicationApi.kt` & `SguServicesAndAdminApi.kt`**
   - Remove library, community, conversations, messages, blocks, content-reports, support-tickets, complaints, service-catalogue, service-requests, faqs, search, personal-details, notification-preferences, event feedback/attendees.
   - **Keep:** `/announcements`, `/announcements/{id}/read`, `/events`, `/events/{id}/register`, `/notifications`, `/notifications/{id}/read`, `/notifications/read-all`, `/analytics`, `/me/dashboard`, and `/media/*` (if reused for material/avatar uploads).
   - *Impact:* Low — UI callers for these are already deleted.
5. **Prune matching dead functions in `SguCommunicationSync.kt`, `SguServicesAdminSync.kt`, `SguCommunicationMapper.kt`, `SguServicesAdminMapper.kt`**
   - *Impact:* Low — remove unused methods in lockstep with step 4.
6. **Prune unused `Cached*` classes from `SguCachePayloads.kt` & `SguSnapshotCacheCodec.kt`**
   - Remove the 24 dead `Cached*` classes (`CachedConversation`, `CachedChatMessage`, `CachedLibraryBook`, `CachedFinanceAssessment`, `CachedSupportTicket`, `CachedComplaint`, `CachedFaq`, `CachedSocialPost`, etc.).
   - **Keep:** `CachedTimetable`, `CachedCourse`, `CachedCourseMaterial`, `CachedGrade`, `CachedAnnouncement`, `CachedEvent`, `CachedNotification`, `CachedRoom` (for offline timetable room labels).
   - *Impact:* Low–medium — cached snapshots on existing devices deserialize safely since `kotlinx.serialization` ignores unknown keys.
7. **Prune unused API path guards & intent keys**
   - Clean `SguApiClient.kt` line 600 (`/conversations`, `/messages` cache exclusions) and `SguFirebaseMessagingService.kt` intent key list.
   - *Impact:* Low.

## Phase 3 — Dead Domain Models & Academic/Schedule Extras (Medium Risk)

8. **Remove unused models in `core/model/`**
   - Prune `Chat*`, `Library*`, `UniversityService`, `DepartmentContact`, `EventFeedback`, `SupportTicket`, `ComplaintItem`, `FaqItem`, `AdminRequest`, `TimelineStep`, `AuditLogEntry`, `BlockedUserItem`, `Assignment*`, `Attendance*`, `Exam*`, `TranscriptEntry`, `InstructorFeedback`.
   - *Impact:* Medium — update `SguDataSnapshot` in `SguRepository.kt` and `SguHydrationSync.kt` (`AcademicRawBundle`, `CommunityRawBundle`, `ServicesOrgRawBundle`, `RoleFetchPlan`).
9. **Remove extra tabs/utilities inside kept screens (if strict spec compliance is desired)**
   - `CourseDetailScreen.kt`: remove `CourseAssignmentsScreen`, Assignments tab, and Roster tab.
   - `TimetableScreen.kt`: remove `ScheduleTab.EXAMS` tab and `TimetableImageExporter.kt`.
   - `StudentDashboardScreen.kt`: remove `pendingAssignments` section.
   - `AcademicApi.kt` / `SguAcademicSync.kt` / `SguAcademicMapper.kt`: remove `/exam-sessions`, `/attendance*`, `/assignments*`, `/offerings/{id}/roster`.
   - *Impact:* Medium — test Courses, Materials, and Timetable screens after removal.

## Phase 4 — Extra Roles & Gradle Observability Cleanup (Medium–High Risk)

10. **Collapse `UserRole` enum to only `STUDENT`, `INSTRUCTOR` (or `TEACHING_ASSISTANT`), `ADMIN`**
    - Update exhaustive `when (role)` blocks in: `SguRoute.kt`, `SguAppState.kt`, `SguAppStateSync.kt`, `RoleDashboardScreen.kt`, `RoleCrudWorkspaceScreen.kt`, `RoleCrudComponents.kt`, `AdminManageSections.kt`, `ProfileScreen.kt`.
    - Delete `StudentAffairsViewOnlyContent`, `AcademicAffairsViewOnlyContent`, `DeptHeadViewOnlyContent`, `SupportViewOnlyContent`, `FinanceStaffViewOnlyContent`, `GeneralStaffViewOnlyContent`.
    - *Impact:* High if backend still returns staff role slugs — ensure mapper defaults/rejects unknown slugs cleanly before deploying.
11. **Optional: remove `firebase-analytics` and `firebase-crashlytics`** from `app/build.gradle.kts` (keep `firebase-messaging` for push notifications).
    - *Impact:* Low — verify Google Services plugin builds cleanly.

## Phase 5 — Close Spec Gaps (Separate Feature Work, Not Deletion)

To match the official spec 100%, the client will also need (using your production endpoint names):
- Create/Edit/Delete announcement UI + API + `courseId` filter parameter.
- Instructor material upload UI + API.
- Event Create/Edit/Delete UI + API (if managed from mobile).
- Instructor grade entry (`POST /grades`) + Admin user/course CRUD endpoints.
- Decide whether `EncryptedSharedPreferences` JSON caching satisfies offline timetable caching or whether to migrate to AndroidX Room.

---

## Backend / Database Migration Notes (Separate Backend Repo)

Because the backend codebase is **not** inside `SGU-Mobile`, execute a backup + foreign-key check + drop migration in the backend repo for any non-allowed tables:
- **Allowed (KEEP):** `users`, `roles`, `courses`, `enrollments`, `announcements`, `materials`, `timetable_slots`, `grades`, `events`, `event_rsvps`
- **Drop candidates (after verifying FKs & keeping Auth):** `finance_assessments`, `finance_transactions`, `payment_intents`, `refunds`, `community_posts`, `community_comments`, `community_likes`, `community_saved_posts`, `content_reports`, `user_blocks`, `conversations`, `conversation_participants`, `messages`, `message_reactions`, `library_books`, `library_loans`, `library_reservations`, `support_tickets`, `ticket_replies`, `complaints`, `service_catalogue`, `service_requests`, `service_request_documents`, `faqs`, `assignments`, `assignment_submissions`, `attendance_sessions`, `attendance_records`, `attendance_excuses`, `exam_sessions`, `event_feedback`, `notification_preferences`, `platform_settings`, `audit_logs`, `personal_details` (plus evaluate `course_offerings`, `course_sections`, `faculties`, `departments`, `rooms`, `programs`, `terms`, `institutions`, `user_sessions`, `two_factor_settings`, `otp_codes`, `devices`).

---

## Verification After Each Phase

- Run `.\gradlew.bat compileDebugKotlin`
- Run `.\gradlew.bat assembleDebug`
- Run `.\gradlew.bat testDebugUnitTest -x kspDebugUnitTestKotlin`
- *(Run `.\gradlew.bat compileDebugAndroidTestKotlin` after fixing `SguP0ComposeUiTest.kt`.)*
