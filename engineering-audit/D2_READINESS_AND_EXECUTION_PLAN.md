# D2 Readiness and Execution Plan (PREPARATION ONLY)

> **Stage D2 implementation was NOT started. Explicit user authorization is still required.**

## 1. Documented objective
`FEATURE_EXTRACTION_PLAN.md` line 4: *Stage D2 (`feature/finance` & `feature/academic`): PENDING EXPLICIT USER APPROVAL — extract separately after introducing a lightweight guarded-mutation helper.* D3 (`feature/services` & `feature/admin`) follows D2.

## 2. Scope
Finance and Academic responsibilities currently in `CampusAppState` and its `*Actions.kt` extension files. The exact member list must be taken from `FEATURE_OWNERSHIP_MAP.md` and `FEATURE_DEPENDENCY_ANALYSIS.md`; this plan does not invent additional scope.

## 3. Pattern to reuse (proven in D1)
- Feature `ViewModel` + immutable `UiState` under `feature/<name>/`.
- Shared `UserSessionStore` (generation, `persistLock`, session snapshot) and `CampusSnapshotStore`.
- Every async op captures `opGeneration` before dispatch and passes it to persistence/signals; stale results are dropped.
- Per-action in-flight key guard (`inFlightActionKeys`), which is the "guarded-mutation helper" D2 is meant to extract into a shared utility first.

## 4. Prerequisites
1. Explicit user approval for D2.
2. Extract the guarded-mutation helper (shared, with tests) before moving any feature.
3. Confirm D1.4 validation green (see `D1_4_FINAL_VALIDATION_PROGRESS.md`).
4. Device/emulator smoke test of D1.4 screens (currently BLOCKED_EXTERNAL).

## 5. Suggested order
1. Guarded-mutation helper + tests.
2. `feature/finance` (smaller, payments/assessment) — separate stage.
3. `feature/academic` (grades/courses/registration, uses `AcademicGradingRules`) — separate stage.
Each stage: move state + mutations to the ViewModel, migrate screens, migrate tests, then remove the `CampusAppState` members only after zero callers remain.

## 6. Must stay in `CampusAppState`
Navigation/back stack, auth/session lifecycle (login, logout, restore, 2FA challenge), theme/locale, network status, shared banners, sync orchestration (`runDeltaSync`, `refreshCurrentScreen`).

## 7. Risks
- Cross-feature snapshot writes (`updateDataSnapshot`) racing with persistence: keep generation-aware persistence.
- Screens reading `appState.uiState.data.*` for finance/academic data need migration in lock step.
- Tests currently construct `CampusAppState` directly; budget for migration like D1.4 (`profileVm(...)` helper pattern).

## 8. Required tests
Stale-generation rejection per feature, rapid repeated actions, offline behavior, backend failure/rollback, account switching, and ownership test proving no remaining finance/academic mutation on `CampusAppState`.

## 9. Rollback
One feature per commit/stage; keep old `CampusAppState` members until all callers are migrated; revert by stage.

## 10. Do not change
Gradle config, dependencies, Profile feature, unrelated features (services/admin = D3).

## 11. Documentation conflict
None found between `FEATURE_EXTRACTION_PLAN.md` and this plan; the D2 member list should be re-verified against `FEATURE_OWNERSHIP_MAP.md` at kickoff.
