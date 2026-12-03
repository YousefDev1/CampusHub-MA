# Feature Extraction Plan — SGU Mobile (Post-Stage D1.4)

1. **Stage D1 (`feature/profile`):** **COMPLETE** — `ProfileViewModel` owns Profile, Avatar, Dossier, Password/Re-auth, 2FA, Active Sessions, Export/Deactivation, Privacy, and Notification Preferences via `@Singleton UserSessionStore` + `CampusSnapshotStore`.
2. **Stage D2 (`feature/finance` & `feature/academic`):** **PENDING EXPLICIT USER APPROVAL** — Extract separately after introducing a lightweight guarded-mutation helper.
3. **Stage D3 (`feature/services` & `feature/admin`):** Planned after D2.
4. **Stage D4 (`feature/communication`):** Planned after D3.
5. **Stage D5 (`feature/auth`):** Planned last with full session-generation guards.


## D1.4 Final Validation Closure Update
- Removed ProfileAndSettingsActions.kt and all 5 @Deprecated Profile bridges from CampusAppState (0 callers remain).
- Removed bidirectional _uiState.collect push-back in CampusAppState.init; UserSessionStore owns persistLock, uthSessionGeneration, and generation-stamped SessionLifecycleSignals.
- Device/emulator smoke testing is BLOCKED_EXTERNAL (db devices empty, no emulator installed).
- Stage D2 readiness documented in D2_READINESS_AND_EXECUTION_PLAN.md; Stage D2 has NOT been started.



## Stage D2 Completion (eature/finance & eature/academic)
- Created GuardedMutationExecutor (eature/common/GuardedMutationExecutor.kt) + GuardedMutationExecutorTest.kt.
- Extracted FinanceViewModel + FinanceUiState (eature/finance/) + FinanceViewModelTest.kt; removed createPaymentIntent & equestRefund from CampusAppState. 
- Extracted AcademicViewModel + AcademicUiState (eature/academic/) + AcademicViewModelTest.kt; migrated AssignmentDetailScreen, CourseDetailScreen, CourseRegistrationScreen, RoleCrudWorkspaceScreen, and all test callers; deleted AcademicAndFinanceActions.kt and all 14 Academic methods from CampusAppState. 
- Zero remaining Finance or Academic mutation callers on CampusAppState.

