# D1.4 Final Validation Execution Progress

| Task ID | Description | Status | Notes |
| :--- | :--- | :--- | :--- |
| VAL-01 | Inspect Git status & ADB/emulator availability | IN_PROGRESS | Running check |
| VAL-02 | Agent 1: Security, Session Integrity & Backend Verification | IN_PROGRESS | Launched read-only |
| VAL-03 | Agent 2: Runtime UI, Lifecycle & Architecture Validation | IN_PROGRESS | Launched read-only |
| VAL-04 | Reconcile audits & write `D1_4_FINAL_VALIDATION_PLAN.md` | NOT_STARTED | Waiting for agents |
| VAL-05 | Fix confirmed D1.4 defects & add regression tests | NOT_STARTED | — |
| VAL-06 | Run `clean`, `testDebugUnitTest`, `assembleDebug`, `lintDebug` | NOT_STARTED | — |
| VAL-07 | Emulator / Device Smoke Verification | NOT_STARTED | Pending AVD check |
| VAL-08 | Prepare `D2_READINESS_AND_EXECUTION_PLAN.md` & update docs | NOT_STARTED | — |


## Final validation update (D1.4 closure pass)

| Task | Status | Evidence |
|---|---|---|
| DEF-01 split-brain push-back removed (only isOffline synced; explicit store updates; logout/expiry/2FA/401 reset prefs, privacy, pending 2FA) | VERIFIED | CampusAppState.kt; unit tests green |
| DEF-02 uthGeneration on all SessionLifecycleSignal; stale signals dropped; shared persistLock; expectedGeneration on cached-user writes; 2FA challenge clears tokens | VERIFIED | UserSessionStore.kt, ProfileViewModel.kt; new UserSessionStoreGenerationTest (3 tests) |
| DEF-03 banners on Security/Privacy/Sessions, 2FA dialog bound to ProfileUiState, offline banners for 2FA/sessions/export/deactivation | PASSED (compile + JVM; no UI/device test) | SettingsSecurityScreens.kt, ProfileViewModel.kt |
| DEF-04 dossier load error + Retry, form reset on user change, callbacks always invoked | PASSED (compile + JVM; no UI test) | PersonalDossierScreen.kt, ProfileViewModel.kt |
| DEF-05 notification mapping (messages/social, email channel) | PASSED | BackendMapper.kt (no dedicated new test added) |
| DEF-06 avatar banner, picker disabled while uploading, sessions count from ProfileUiState, lifecycle collection, avatarUrl/avatarLocalPath preserved | PASSED | ProfileHubScreens.kt, NotificationsCenterScreen.kt, ProfileViewModel.kt, CampusAppState.restoreSession |
| DEF-07 5 deprecated bridges and ProfileAndSettingsActions.kt removed; 7 test callers migrated to ProfileViewModel | VERIFIED | 0 remaining callers (repo grep) |
| Build: `gradlew clean testDebugUnitTest assembleDebug lintDebug` | VERIFIED | exit code 0 |
| Device/emulator smoke test | BLOCKED_EXTERNAL | db devices empty; no emulator installed |
| D2 readiness plan | VERIFIED | D2_READINESS_AND_EXECUTION_PLAN.md (D2 not started) |

Known gaps: no new tests for per-screen UI, avatar/notification partial failure matrix, or cross-account signal rejection at CampusAppState level; loginWithCredentials does not bump generation at start; no real backend run.
