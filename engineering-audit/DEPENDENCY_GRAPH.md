# Dependency Graph — SGU Mobile (Post-Stage D1.4)

```
SguApplication (@HiltAndroidApp)
  └── SingletonComponent (AppModule)
        ├── TokenStorage -> EncryptedTokenStorage (@Singleton)
        ├── AppPreferencesStorage -> SharedPreferencesAppPreferences (@Singleton)
        ├── NetworkMonitor (@Singleton)
        ├── SessionExpiryNotifier (@Singleton)
        ├── UserSessionStore (@Singleton)  <-- Single source of truth for User/Prefs/Privacy/AuthGen
        ├── CampusApiClient (@Singleton)
        ├── RemoteCampusSyncService (@Singleton)
        └── CampusRepository / CampusSnapshotStore (@Singleton, exposes snapshotFlow)

MainActivity (@AndroidEntryPoint)
  ├── CampusAppState (@HiltViewModel) -> App Shell, Nav, Auth/Session, Academic/Finance/Comm/Services
  └── ProfileViewModel (@HiltViewModel) -> Profile, Avatar, Dossier, Password, 2FA, Sessions, Export/Deactivation, Privacy, Notification Prefs
```


## D1.4 Final Validation Closure Update
- Removed ProfileAndSettingsActions.kt and all 5 @Deprecated Profile bridges from CampusAppState (0 callers remain).
- Removed bidirectional _uiState.collect push-back in CampusAppState.init; UserSessionStore owns persistLock, uthSessionGeneration, and generation-stamped SessionLifecycleSignals.
- Device/emulator smoke testing is BLOCKED_EXTERNAL (db devices empty, no emulator installed).
- Stage D2 readiness documented in D2_READINESS_AND_EXECUTION_PLAN.md; Stage D2 has NOT been started.

