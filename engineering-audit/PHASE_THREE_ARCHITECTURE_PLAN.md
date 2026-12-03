# Phase Three — Incremental Architecture Refactoring Plan

## 1. Current State Summary
- **Monolithic State Holder:** `CampusAppState` (`2,426` lines) + 4 extension files (`AcademicAndFinanceActions`, `CommunicationAndCommunityActions`, `ProfileAndSettingsActions`, `ServicesAndAdminActions`) own all UI state, navigation, sync orchestration, and mutations.
- **DTO Leakage:** `CampusDataSnapshot` embeds `FinanceAssessmentDto`, `ProgramDto`, and `TermDto`.
- **Manual DI:** `MainComposeHost.kt` wires `EncryptedTokenStorage`, `CampusApiClient`, `RemoteCampusSyncService`, and `CampusAppState` inside Compose `remember`.

## 2. Target Logical Package Structure (`com.sgu.app.*`)
- `domain/academic`, `domain/auth`, `domain/finance`, `domain/communication` — Pure-Kotlin business rules and use cases (zero Android/Compose dependencies).
- `data/` — Repository interfaces, `RemoteCampusSyncService`, `BackendMapper`, `EncryptedSnapshotStore`.
- `feature/auth`, `feature/academic`, `feature/finance`, `feature/communication`, `feature/profile`, `feature/services`, `feature/admin` — Feature-scoped ViewModels & UI state.
- **Gradle Modules:** Stay single-module (`:app`) for now; package-level boundaries first to avoid premature multi-module build complexity.

## 3. Incremental Migration Stages
- **Stage A (Current):** Extract pure-Kotlin domain rules (e.g., `AcademicGradingRules` / `CalculateGpaUseCase`) from `CampusRepository` into `com.sgu.app.domain.academic`, keeping `CampusRepository.Companion` delegating for 100% backward compatibility.
- **Stage B:** Introduce data interfaces (`CampusSyncGateway`, `SnapshotRepository`) and eliminate `FinanceAssessmentDto`/`ProgramDto`/`TermDto` leakage from `CampusDataSnapshot`.
- **Stage C:** Introduce Hilt DI (`@HiltAndroidApp`, `@HiltViewModel`) replacing manual `MainComposeHost` wiring.
- **Stage D:** Extract feature ViewModels one at a time (starting with `ProfileViewModel` / `FinanceViewModel`, leaving `Auth`/`Session` for last with full regression guards).
- **Stage E & F:** Reduce `CampusAppState` to session/app-shell coordination and remove obsolete delegates.
