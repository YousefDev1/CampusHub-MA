# Security Audit — SGU Mobile

## 1. Authentication & Token Storage
- **Positive:** `EncryptedTokenStorage` (`TokenStorage.kt`) uses `EncryptedSharedPreferences` (AES-256 GCM) backed by `MasterKey` and a monotonic generation counter (`clearIfGeneration`) to prevent stale logout races.
- **Positive:** `backup_rules.xml` and `data_extraction_rules.xml` exclude `sgu_secure_auth_prefs.xml`, `sgu_fallback_auth_prefs.xml`, and `sgu_fcm_prefs.xml` from cloud backup and device transfer.

## 2. Critical & High Security Findings
- **`SEC-001` (P0 — Confirmed): Unencrypted Academic Snapshot Cache & Backup Exposure**
  - **Files:** `SnapshotDiskCacheCodec.kt`, `AndroidManifest.xml` (`android:allowBackup="true"`), `backup_rules.xml`, `data_extraction_rules.xml`.
  - **Issue:** `SnapshotDiskCacheCodec` persists sensitive student academic records (grades, transcripts, financial assessments, chat messages) as plaintext JSON on disk, and the backup/extraction XMLs do not exclude this cache file.
  - **Remediation:** Encrypt the local cache (e.g., SQLCipher / EncryptedFile) and exclude it from `backup_rules.xml` and `data_extraction_rules.xml` (or set `android:allowBackup="false"`).

- **`SEC-002` (P0 — Confirmed): Release Build Signing Fallback to Debug Keystore**
  - **File:** `app/build.gradle.kts` (lines 55–59).
  - **Issue:** If `RELEASE_KEYSTORE_*` environment variables are missing, `release` silently signs with `signingConfigs.getByName("debug")`.
  - **Remediation:** Fail the Gradle `release` build if release signing credentials are absent.

- **`SEC-003` (P2 — Confirmed): Broad Media Permissions**
  - **File:** `AndroidManifest.xml` (lines 25–31).
  - **Issue:** Declares `READ_MEDIA_IMAGES` and legacy storage permissions. On Android 13+, the system Photo Picker (`PickVisualMedia`) should be used without requesting `READ_MEDIA_IMAGES` unless building a gallery app.
