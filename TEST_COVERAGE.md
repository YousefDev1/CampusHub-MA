# Test Coverage & Automated Execution Report (Real JaCoCo Measurements)

**Date:** 2026-11-29 | **Build:** `1.0.0-beta.36`

## 1. Android Unit & MockWebServer Test Suites (`testDebugUnitTest`)

| Test Suite | Tests | Passed | Failed | Skipped | Duration |
|---|---:|---:|---:|---:|---:|
| `com.sgu.app.AuthRbacResponsiveE2ETest` | 19 | 19 | 0 | 0 | `1.473s` |
| `com.sgu.app.ComprehensiveQaAndRegressionTest` | 16 | 16 | 0 | 0 | `0.443s` |
| `com.sgu.app.FoundationAndDesignAuditTest` | 14 | 14 | 0 | 0 | `0.527s` |
| `com.sgu.app.FullBackendIntegrationTest` | 8 | 8 | 0 | 0 | `0.987s` |
| `com.sgu.app.NetworkAndApiClientTest` | 21 | 21 | 0 | 0 | `0.186s` |
| `com.sgu.app.WorkflowAndLocalizationTest` | 4 | 4 | 0 | 0 | `0.206s` |
| **TOTAL** | **82** | **82** | **0** | **0** | **`3.822s`** |

## 2. Actual JaCoCo Code Coverage by Package (`createDebugUnitTestCoverageReport`)

| Package / Module | Line Coverage | Branch Coverage | Notes |
|---|---:|---:|---|
| `com.sgu.app.ui.theme` | `498 / 602` (**82.7%**) | `11 / 47` (**23.4%**) | Theme tokens & responsive helpers |
| `com.sgu.app.data.mapper` | `58 / 113` (**51.3%**) | `56 / 199` (**28.1%**) | Includes API-24 duration fix |
| `com.sgu.app.model` | `420 / 855` (**49.1%**) | `24 / 38` (**63.2%**) | Domain models |
| `com.sgu.app.network` | `1,455 / 3,662` (**39.7%**) | `312 / 852` (**36.6%**) | OkHttp client, DTOs, APIs |
| `com.sgu.app.data` | `1,200 / 4,128` (**29.1%**) | `928 / 2,803` (**33.1%**) | Repository, mappers, sync service |
| `com.sgu.app.navigation` | `158 / 719` (**22.0%**) | `147 / 665` (**22.1%**) | Routes & RBAC |
| `com.sgu.app.state` | `635 / 3,059` (**20.8%**) | `172 / 1,608` (**10.7%**) | `CampusAppState` & action extensions |
| `com.sgu.app.notifications` | `18 / 155` (**11.6%**) | `47 / 154` (**30.5%**) | Deep link router & active chat tracker |
| `com.sgu.app.ui.screens.*` & `ui.components.*` | `0.0%` (JVM unit) | `0.0%` (JVM unit) | Requires Compose instrumented tests (`BLOCKED` in VM) |
| **Non-UI Core Logic Subtotal** | **`3,944 / 12,791` (30.8%)** | **`1,686 / 6,319` (26.7%)** | Real JVM unit coverage |
| **Total Project (incl. 70 Compose screens)** | **`4,442 / 49,624` (9.0%)** | **`1,697 / 16,291` (10.4%)** | Measured from `report.xml` |

## 3. Laravel Backend Test Suite (`campus-hub-backend/tests/`)
- **30 PHPUnit test files** audited; execution **BLOCKED** (`php` runtime not installed in VM).
