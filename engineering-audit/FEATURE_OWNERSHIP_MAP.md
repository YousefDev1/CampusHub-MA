# Feature Ownership Map — SGU Mobile (Post-Stage D1.4)

| Feature | Authoritative Owner | UI Screens | Notes |
| :--- | :--- | :--- | :--- |
| **Profile, Avatar, Dossier, Password, 2FA, Active Sessions, Data Export, Deactivation, Privacy, Notification Prefs** | `ProfileViewModel` + `UserSessionStore` + `CampusSnapshotStore` | `ProfileScreen`, `EditProfileScreen`, `AcademicProfileScreen` (read-only), `PersonalDossierScreen`, `SecuritySettingsScreen`, `AccountSettingsScreen`, `PrivacySettingsScreen`, `ActiveSessionsScreen`, `NotificationPreferencesScreen` | Zero Profile UI callers on `CampusAppState`. All 5 `@Deprecated` bridges and `ProfileAndSettingsActions.kt` removed; all production UI and test callers migrated to `ProfileViewModel`. |
| **App Shell, Theme/Locale, Nav, Auth/Session, Media Helpers** | `CampusAppState` + `UserSessionStore` | `LanguageAppearanceScreen`, `HelpAboutScreen` (`toggleFaqHelpful`), `SguApp`, Auth screens | Shared app-wide concerns remain in `CampusAppState`. |
| **Academic & Finance** | `CampusAppState` + `AcademicAndFinanceActions.kt` | Academic & Finance screens | Pending Stage D2 approval. |
| **Communication & Community** | `CampusAppState` + `CommunicationAndCommunityActions.kt` | Chat, Announcements, Events, Social screens | Pending Stage D4. |
| **Services & Admin** | `CampusAppState` + `ServicesAndAdminActions.kt` | Services, Support, Library, Admin screens | Pending Stage D3. |


## Stage D2 Completion (eature/finance & eature/academic)
- Created GuardedMutationExecutor (eature/common/GuardedMutationExecutor.kt) + GuardedMutationExecutorTest.kt.
- Extracted FinanceViewModel + FinanceUiState (eature/finance/) + FinanceViewModelTest.kt; removed createPaymentIntent & equestRefund from CampusAppState. 
- Extracted AcademicViewModel + AcademicUiState (eature/academic/) + AcademicViewModelTest.kt; migrated AssignmentDetailScreen, CourseDetailScreen, CourseRegistrationScreen, RoleCrudWorkspaceScreen, and all test callers; deleted AcademicAndFinanceActions.kt and all 14 Academic methods from CampusAppState. 
- Zero remaining Finance or Academic mutation callers on CampusAppState.

