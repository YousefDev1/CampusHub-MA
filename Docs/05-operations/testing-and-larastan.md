# Testing & Larastan

This guide covers running the PHPUnit test suite, database seeders, and static analysis with Larastan.

---

## 1. PHPUnit Test Suite

Run the full test suite:

```bash
php artisan test
```

Or invoke PHPUnit directly:

```bash
./vendor/bin/phpunit
```

### Test Organization (`tests/`)

- **`tests/Architecture/`**
  - `ControllerRulesTest.php` — Enforces architectural rules on controllers.
- **`tests/Feature/`**
  - `Phase0/` through `Phase8/` — Phase-by-phase feature tests (`HealthAndEnvelopeTest`, `JwtAuthAndRbacTest`, `ComprehensiveUserAndAuthSecurityTest`, `OrganizationStructureTest`, `EnrollmentAndWaitlistTest`, `GradebookAndOperationsTest`, `CommunicationsAndEventsTest`, `ChatSecurityAndIsolationTest`, `ComprehensiveChatTest`, `ServicesAndMessagingTest`, `HardeningAndDashboardsTest`, `Release3EcosystemTest`).
  - `E2E/FullUniversityLifecycleE2ETest.php` — End-to-end university lifecycle test.
  - `MobileParity/` — Mobile API parity tests (`AcademicParityTest`, `CommsAndLibraryParityTest`, `CommunityServicesAndAdminParityTest`, `FullRouteAuditParityTest`, `MobileReportFixesTest`, `ProfileAndAuthParityTest`).
  - Core system tests: `AuditFixesVerificationTest.php`, `ComprehensiveSeedersTest.php`, `EventSourcingTest.php`, `ExecutiveCommandsTest.php`, `OutboxReliabilityTest.php`, `ReadWriteDatabaseConfigTest.php`, `ScheduledCommandsTest.php`, `StudentDossierTest.php`, `SystemHardeningTest.php`.
- **`tests/Unit/`**
  - `ExampleTest.php`

### Filtering Tests

```bash
php artisan test --filter=ScheduledCommandsTest
php artisan test tests/Feature/Phase1
php artisan test tests/Architecture/ControllerRulesTest.php
```

### MySQL Reliability Suite (`phpunit.mysql.xml`)

The default `phpunit.xml` runs against SQLite `:memory:` with `QUEUE_CONNECTION=sync` and `CACHE_STORE=array`. To verify database-backed queue and outbox reliability against MySQL (`campus_hub_test` on `127.0.0.1:3306` with `QUEUE_CONNECTION=database` and `DB_QUEUE_AFTER_COMMIT=true`), run:

```bash
./vendor/bin/phpunit -c phpunit.mysql.xml
```

This executes the `MySQL-Reliability` testsuite (`tests/Feature/OutboxReliabilityTest.php`).

---

## 2. Database Seeders

Run the default database seeder:

```bash
php artisan db:seed
```

To reset the database and re-run all migrations and seeders:

```bash
php artisan migrate:fresh --seed
```

Seeder behavior is also verified automatically by `tests/Feature/ComprehensiveSeedersTest.php`.

---

## 3. Larastan (Static Analysis)

Static analysis is configured in `phpstan.neon`:

- **Paths:** `app/`, `routes/`
- **Level:** `5`
- **Excluded paths:** `vendor/`
- **Ignored errors:** `#PHPDoc tag @var#`

Run Larastan:

```bash
./vendor/bin/phpstan analyse
```

To clear the PHPStan result cache if needed:

```bash
./vendor/bin/phpstan clear-result-cache
```
