# Feature Dependency Analysis — SGU Mobile (Post-Stage D1.4)

| Feature | Dependencies | Cross-Feature Coupling | Migration Status |
| :--- | :--- | :--- | :--- |
| **Profile & Settings (`feature/profile`)** | `RemoteCampusSyncService`, `CampusSnapshotStore`, `AppPreferencesStorage`, `UserSessionStore` | Cleanly decoupled via `@Singleton UserSessionStore` & `CampusSnapshotStore.snapshotFlow` | **EXTRACTED (Stage D1.4 Complete)** |
| **Academic & Finance** | `RemoteCampusSyncService`, `CampusSnapshotStore`, `AcademicGradingRules` | Shares `CampusAppState` guarded mutation helpers | Ready for Stage D2 (pending approval) |
| **Services & Admin** | `RemoteCampusSyncService`, `CampusSnapshotStore` | Medium | Planned Stage D3 |
| **Communication & Community** | `RemoteCampusSyncService`, `PusherChatClient`, `CampusSnapshotStore` | High | Planned Stage D4 |
| **Auth & Session** | `RemoteCampusSyncService`, `TokenStorage`, `AppPreferencesStorage`, `SessionExpiryNotifier`, `UserSessionStore` | Critical (`authSessionGeneration`, `snapshotPersistLock`) | Protected / Last |


## D1.4 Final Validation Closure Update
- Removed ProfileAndSettingsActions.kt and all 5 @Deprecated Profile bridges from CampusAppState (0 callers remain).
- Removed bidirectional _uiState.collect push-back in CampusAppState.init; UserSessionStore owns persistLock, uthSessionGeneration, and generation-stamped SessionLifecycleSignals.
- Device/emulator smoke testing is BLOCKED_EXTERNAL (db devices empty, no emulator installed).
- Stage D2 readiness documented in D2_READINESS_AND_EXECUTION_PLAN.md; Stage D2 has NOT been started.

