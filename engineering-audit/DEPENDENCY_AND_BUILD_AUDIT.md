# Dependency & Build System Audit

## 1. Build Configuration
- **Gradle:** 9.3.1 (wrapper), **AGP:** 9.1.0, **Kotlin:** 2.3.20
- **SDKs:** `compileSdk = 37`, `targetSdk = 36`, `minSdk = 24`
- **Java/JVM Target:** Java 17 (`VERSION_17`, `JvmTarget.JVM_17`)
- **Gradle Flags (`gradle.properties`):** `org.gradle.caching=true`, `org.gradle.configuration-cache=true`, `android.nonTransitiveRClass=true`, `org.gradle.jvmargs=-Xmx2048m`.

## 2. Key Dependencies (`gradle/libs.versions.toml`)
- **Compose BOM:** `2026.03.01`
- **Navigation:** `androidx.navigation3:navigation3-runtime:1.0.1`, `navigation3-ui:1.0.1`
- **Networking:** `okhttp:4.12.1`, `kotlinx-serialization-json:1.9.0`
- **Security:** `androidx.security:security-crypto:1.1.0`
- **UI Effects:** `dev.chrisbanes.haze:haze:2.1.0` (`haze-blur`, `haze-glass`)
- **Firebase:** `firebase-bom:33.12.0` (`firebase-messaging`, `firebase-analytics`)

## 3. Build & Dependency Findings
- **`BUILD-001` (P0 — Confirmed):** `release` build type falls back to `debug` signing config when `RELEASE_KEYSTORE_*` env vars are missing (`app/build.gradle.kts:55-59`).
- **`BUILD-002` (P1 — Confirmed):** `androidx.security:security-crypto:1.1.0` is deprecated by Google; plan migration to DataStore + Tink/Keystore.
- **`BUILD-003` (P1 — Confirmed):** No `Baseline Profile` (`androidx.profileinstaller`) or `Macrobenchmark` module configured.
- **`BUILD-004` (P2 — Confirmed):** `local.properties` is absent in the workspace, requiring `ANDROID_HOME` to be set in the environment for CLI builds.
