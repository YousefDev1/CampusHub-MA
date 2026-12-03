# Engineering Standards — SGU Mobile

1. **Architecture & State:**
   - Do not add new feature state or actions to `CampusAppState`. New features must use dedicated, feature-scoped ViewModels.
   - Never embed `*Dto` network classes inside `CampusDataSnapshot` or UI state. Always map DTOs to domain models in `BackendMapper`.
2. **Jetpack Compose & Rendering:**
   - Never allocate `Path`, `Paint`, `Shader`, or `BlurMaskFilter` inside `drawBehind` or `drawWithContent`. Always use `Modifier.drawWithCache`.
   - Use `collectAsStateWithLifecycle()` instead of `collectAsState()` for collecting `StateFlow` in Composables.
   - Avoid applying real-time `hazeBlur` to individual `LazyColumn` items; reserve backdrop blur for persistent chrome (top/bottom bars).
3. **Security & Privacy:**
   - Never fall back to `debug` signing in `release` builds.
   - Never persist academic records, grades, or PII in unencrypted files or unexcluded `SharedPreferences`.
   - Never log auth tokens, challenge tokens, or student PII in `Log.*` or crash reports.
4. **Networking:**
   - All HTTP clients must derive from `SharedHttpClient.baseClient`.
   - Mutating `POST` requests must include `Idempotency-Key` and must not be blindly retried on 5xx/timeouts.
5. **Testing & Validation:**
   - Every new API DTO or endpoint change must include a JSON contract fixture in `app/src/test/resources/contracts/` and a unit test.
   - Run `.\gradlew.bat testDebugUnitTest --no-daemon` before every commit.
