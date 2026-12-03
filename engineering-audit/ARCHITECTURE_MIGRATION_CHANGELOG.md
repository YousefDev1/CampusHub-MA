# Architecture Migration Changelog — SGU Mobile

## Stage D1.4 — Complete Profile Feature Extraction
- **Created:** `app/src/main/java/com/sgu/app/data/UserSessionStore.kt` — `@Singleton` authoritative store for `currentUser`, `notificationPreferences`, `privacySettings`, `pendingTwoFactorSetup`, `authSessionGeneration`, `sessionDeviceId`, and `SessionLifecycleSignal`.
- **Modified:** `app/src/main/java/com/sgu/app/di/AppModule.kt` — Bound `@Singleton UserSessionStore`.
- **Modified:** `app/src/main/java/com/sgu/app/data/CampusRepository.kt` — Added `snapshotFlow: StateFlow<CampusDataSnapshot>` to `CampusSnapshotStore` & `CampusRepository`.
- **Modified:** `app/src/main/java/com/sgu/app/feature/profile/ProfileUiState.kt` & `ProfileViewModel.kt` — Full parity for Profile, Avatar, Password/Re-login/2FA, Notification Prefs (committed partial-failure tracking), Privacy Settings, 2FA Setup/Disable, Active Sessions, Data Export, Account Deactivation, and Personal Dossier, with `inFlightActionKeys`, offline pre-flight, `authSessionGeneration` checks, and `AppPreferencesStorage` user cache persistence.
- **Modified:** `ProfileHubScreens.kt`, `PersonalDossierScreen.kt`, `SettingsSecurityScreens.kt`, `NotificationPreferencesScreen.kt` — Migrated all Profile/Settings/Security/Dossier/Notification UI callers to `ProfileViewModel` with `collectAsStateWithLifecycle()`.
- **Modified:** `CampusAppState.kt` & `ProfileAndSettingsActions.kt` — Wired `UserSessionStore` & `snapshotFlow`, removed 9 obsolete delegates/implementations, and `@Deprecated` the 5 legacy test-only compatibility bridges.
- **Modified:** `app/src/test/java/com/sgu/app/ProfileViewModelTest.kt` — Expanded to cover all Profile, Avatar, Password/2FA, Notification partial-failure, Privacy, Sessions, Dossier, and stale-generation paths.

- D1.4 closure: removed deprecated Profile bridges and ProfileAndSettingsActions.kt; Profile mutations now exclusively in ProfileViewModel; session signals carry authGeneration; UserSessionStore owns cached-user persistence lock.



## Stage D2 Completion (eature/finance & eature/academic)
- Created GuardedMutationExecutor (eature/common/GuardedMutationExecutor.kt) + GuardedMutationExecutorTest.kt.
- Extracted FinanceViewModel + FinanceUiState (eature/finance/) + FinanceViewModelTest.kt; removed createPaymentIntent & equestRefund from CampusAppState. 
- Extracted AcademicViewModel + AcademicUiState (eature/academic/) + AcademicViewModelTest.kt; migrated AssignmentDetailScreen, CourseDetailScreen, CourseRegistrationScreen, RoleCrudWorkspaceScreen, and all test callers; deleted AcademicAndFinanceActions.kt and all 14 Academic methods from CampusAppState. 
- Zero remaining Finance or Academic mutation callers on CampusAppState.

