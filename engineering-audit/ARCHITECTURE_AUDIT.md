# Architecture & Code Quality Audit

## 1. Clean Architecture & Layering Assessment
The project organizes packages into `model`, `data`, `network`, `state`, `navigation`, and `ui`, but **does not enforce Clean Architecture boundaries**:
- **God ViewModel (`ARCH-001`, P1):** `CampusAppState` (`app/src/main/java/com/sgu/app/state/CampusAppState.kt`, 2,426 lines) acts as a single ViewModel for the entire application, directly holding `CampusRepository`, `RemoteCampusSyncService`, `AppPreferencesStorage`, and `PusherChatClient`.
- **Direct Data/Network Coupling (`ARCH-002`, P2):** `CampusDataSnapshot` (`CampusRepository.kt`) directly embeds network DTOs (`FinanceAssessmentDto`, `ProgramDto`, `TermDto`) instead of pure domain models, leaking network serialization contracts into the UI/state layer.
- **Manual DI in Compose (`ARCH-003`, P2):** `MainComposeHost.kt` constructs `EncryptedTokenStorage`, `CampusApiClient`, `RemoteCampusSyncService`, and `CampusAppState` inside `remember { object : ViewModelProvider.Factory { ... } }`, using a mutable `var appStateRef: CampusAppState? = null` back-reference for `onSessionExpired`.

## 2. SOLID Principles Violations
- **Single Responsibility Principle (SRP):** `CampusAppState` (2,426 lines) and `RemoteCampusSyncService` (2,273 lines) each handle authentication, academic records, finance, library, chat, social, admin, and settings.
- **Dependency Inversion Principle (DIP):** `MainComposeHost` instantiates concrete classes (`CampusRepository`, `RemoteCampusSyncService`, `CampusApiClient`) directly without DI bindings.

## 3. Modularity Assessment
- Single `:app` module is acceptable for current team size, but **feature-level package decoupling** (splitting `CampusAppState` into feature ViewModels: `AuthViewModel`, `AcademicViewModel`, `ChatViewModel`, `AdminViewModel`) is strongly recommended before adding multi-module Gradle overhead.
