# Architecture Migration Progress — SGU Mobile

- **Stage A (Domain Layer Extraction):** Complete (`AcademicGradingRules`).
- **Stage B (Data Layer Abstraction & DTO Decoupling):** Complete & Stabilized (`FinanceAssessment`, `AcademicProgram`, `AcademicTerm`, `DomainMappers`, `CampusSnapshotStore`).
- **Stage C (Dependency Injection & Ownership):** Complete (Hilt `2.59.2` + KSP `2.3.6`).
- **Stage D1.4 (`feature/profile` Complete Extraction):** Complete.
  - Shared `@Singleton UserSessionStore` and `CampusSnapshotStore.snapshotFlow` eliminate split-brain state between `CampusAppState` and `ProfileViewModel`.
  - All 11 Module C & Notification Preference routes use `collectAsStateWithLifecycle()`; all 8 mutating Profile/Settings/Security/2FA/Sessions/Dossier/Privacy/Notification screens call `ProfileViewModel`.
  - Removed 9 obsolete Profile/2FA/Sessions/Dossier methods from `CampusAppState` and `ProfileAndSettingsActions.kt`; zero Profile UI callers remain on `CampusAppState`.
- **Stage D2 (Academic & Finance):** Pending explicit user approval.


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

