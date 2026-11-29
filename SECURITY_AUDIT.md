# Security Audit Report — SGU Android & Backend Boundary

**Date:** 2026-11-29 | **Version:** `1.0.0-beta.36`

## 1. Findings & Remediations

| Finding | Severity | Status | Details |
|---|---|---|---|
| **Release HTTP Logcat Exposure (`BUG-03`)** | Medium | **FIXED** | `CampusApiClient.kt` now sets `HttpLoggingInterceptor.Level.NONE` when `!BuildConfig.DEBUG` and always redacts `Authorization`. |
| **FCM Prefs Included in Cloud Backup (`BUG-04`)** | Medium | **FIXED** | Added `<exclude domain="sharedpref" path="sgu_fcm_prefs.xml" />` alongside auth prefs in both `backup_rules.xml` and `data_extraction_rules.xml`. |
| **Internal Exception Leakage to UI (`BUG-05`)** | Medium | **FIXED** | `ApiResult.sanitizeUserMessage` now strips `kotlinx.serialization`, `java.lang/io/net/security`, `okhttp3`, and JSON parser traces in addition to hostnames/URLs. |
| **Token Storage Encryption** | Info | **VERIFIED** | Uses `EncryptedSharedPreferences` (`AES256_GCM` / `AES256_SIV`, Android Keystore MasterKey) with safe fallback and complete `clear()` on logout/expiry. |
| **Transport Security (`network_security_config.xml`)** | Info | **VERIFIED** | `cleartextTrafficPermitted="false"` globally; cleartext restricted strictly to `localhost`, `127.0.0.1`, and `10.0.2.2`. |
| **Exported Components (`AndroidManifest.xml`)** | Info | **VERIFIED** | Only launcher `MainActivity` is `exported="true"`; `SguFirebaseMessagingService` is `exported="false"`. |
| **Frontend RBAC vs Backend Enforcement** | Info | **VERIFIED (Static)** | `CampusRbac` hides admin/staff routes (and never exposes `/students/{id}/documents` to students); backend enforces `jwt.auth` + `role:...` middleware server-side. Live cross-user IDOR testing is **BLOCKED** pending staging test accounts. |
| **Release Keystore** | Low (Beta) | **OPEN (Pre-Store)** | Beta builds sign with debug keystore; switch to production upload keystore before Google Play submission. |
