# Test Coverage & Automated Execution Report

**Date:** 2026-11-29 | **Build:** `1.0.0-beta.36`

## 1. Android Unit & MockWebServer Test Suites (`testDebugUnitTest`)

Executed via `gradle testDebugUnitTest --no-daemon`:

| Test Suite | Tests | Passed | Failed | Skipped | Duration |
|---|---:|---:|---:|---:|---:|
| `com.sgu.app.AuthRbacResponsiveE2ETest` | 19 | 19 | 0 | 0 | `0.311s` |
| `com.sgu.app.ComprehensiveQaAndRegressionTest` *(New)* | 11 | 11 | 0 | 0 | `0.512s` |
| `com.sgu.app.FoundationAndDesignAuditTest` | 14 | 14 | 0 | 0 | `0.343s` |
| `com.sgu.app.FullBackendIntegrationTest` | 8 | 8 | 0 | 0 | `0.893s` |
| `com.sgu.app.NetworkAndApiClientTest` | 21 | 21 | 0 | 0 | `0.124s` |
| `com.sgu.app.WorkflowAndLocalizationTest` | 4 | 4 | 0 | 0 | `0.185s` |
| **TOTAL** | **77** | **77** | **0** | **0** | **`2.368s`** |

## 2. Line/Branch Coverage Status
- **JaCoCo / Kover:** Not currently configured in `app/build.gradle.kts` -> **NOT TESTED** (no fabricated percentage reported).

## 3. Laravel Backend Test Inventory (`campus-hub-backend/tests/`)
- **30 PHPUnit test files** inspected (covering Phase 0–8, `MobileParity/*`, `StudentDossierTest`, `ChatSecurityAndIsolationTest`, `ComprehensiveUserAndAuthSecurityTest`, `FullUniversityLifecycleE2ETest`, `OutboxReliabilityTest`, `ControllerRulesTest`).
- **Execution Status:** **BLOCKED** in this Cloud VM (`php` binary not installed). Run `php artisan test` and `./vendor/bin/pint --test` on the backend CI/host environment.
