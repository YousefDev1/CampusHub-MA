# Security Remediation — SGU Mobile

## SEC-001: Sensitive Data Stored as Plaintext
- **Root Cause:** `SharedPreferencesAppPreferences` wrote `CampusDataSnapshot` as plaintext JSON (`sgu_snapshot_cache_v1.json`) and did not exclude it or `sgu_app_preferences.xml` from Android backup/device-transfer.
- **Fix:** Implemented `AndroidKeystoreSnapshotCipher` (AES-256-GCM, 12-byte random IV, `AndroidKeyStore`) and `EncryptedSnapshotStore` with verified migration from `sgu_snapshot_cache_v1.json` to `sgu_snapshot_cache_v1.enc` and graceful recovery on corruption/key invalidation. Updated `backup_rules.xml` and `data_extraction_rules.xml`.
- **Remaining Risk:** `KEY_CACHED_USER` in `sgu_app_preferences.xml` is excluded from backup, but still stored in standard `SharedPreferences` (low-risk profile summary; full tokens are in `EncryptedTokenStorage`). Device-level runtime verification of `AndroidKeyStore` pending physical device/emulator.

## SEC-002 / BUILD-001: Release Signing Falls Back to Debug Keystore
- **Root Cause:** `app/build.gradle.kts` assigned `signingConfigs.getByName("debug")` to `release.signingConfig` when `RELEASE_KEYSTORE_*` env vars were absent.
- **Fix:** Set `signingConfig = null` when `hasReleaseSigning` is false, preventing accidental debug-signed release artifacts.
- **CI Requirement:** Production CI must supply `RELEASE_KEYSTORE_PATH`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, and `RELEASE_KEY_PASSWORD`.

## OBS-001: Crash & ANR Observability
- **Root Cause:** No crash/ANR reporting SDK was configured.
- **Fix:** Added `com.google.firebase.crashlytics` (`3.0.3`) and `firebase-crashlytics` (`firebase-bom:33.12.0`). No PII or tokens are logged to Crashlytics.
