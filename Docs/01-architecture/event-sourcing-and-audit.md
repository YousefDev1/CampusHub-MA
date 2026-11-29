# Event Sourcing & Audit Logging

Campus Hub Backend maintains an append-only, immutable event store (`domain_events`) alongside structured logging and audit retention.

## Immutable Event Store (`domain_events`)

- **Model**: `App\Shared\EventSourcing\DomainEvent`
- **Table**: `domain_events` (`$timestamps = false`)
- **Immutability**: Model hooks in `DomainEvent::booted()` throw `LogicException` on any `updating` or `deleting` attempt.
- **Fields**: `event_id` (ULID), `stream_name`, `stream_id`, `event_type`, `version` (monotonically incremented per stream), `institution_id`, `actor_id`, `actor_type` (`user`, `console`, or `system`), `request_id`, `message`, `payload` (array), `metadata` (array), `occurred_at`.

## `EventRecorder`

`App\Shared\EventSourcing\EventRecorder::record(...)` is the central entry point for writing domain events:
- Resolves `actor_id`, `actor_type`, `institution_id`, and `request_id` from the current HTTP request (or falls back to `console`/`system`).
- Enriches `metadata` with `ip`, `method`, `path`, and `user_agent`.
- Generates a ULID `event_id` and computes `version = max(version) + 1` for `(stream_name, stream_id)`.
- Persists the `DomainEvent` row and emits a synchronized `Log::info()` entry.
- Catches `Throwable` on persistence failure and logs `Log::error('Failed to record domain event', ...)` without crashing the caller.

## `RecordsDomainEvents` Trait

Models using `App\Shared\EventSourcing\RecordsDomainEvents` automatically record lifecycle events:
- `created` → `{stream_name}.created` with `attributes`
- `updated` → `{stream_name}.updated` with `old` and `new` diffs (ignoring `updated_at` and no-op updates)
- `deleted` → `{stream_name}.deleted` with `attributes`
- `restored` → `{stream_name}.restored` (if soft-deletable)

Sensitive fields (`password`, `remember_token`, `two_factor_secret`, `two_factor_recovery_codes`) are stripped before recording.

## `DomainEventAuditMiddleware`

Appended to the `api` middleware group in `bootstrap/app.php`:
- Captures all mutating HTTP methods (`POST`, `PUT`, `PATCH`, `DELETE`) and any response with HTTP status `>= 400`.
- Records `http.{method}.succeeded` or `http.{method}.failed` on stream `http_request` with `status_code`, `duration_ms`, and sanitized input.
- Redacts sensitive keys (`password`, `password_confirmation`, `current_password`, `new_password`, `token`, `refresh_token`, `access_token`, `secret`, `otp`, `code`, `pin`) as `[REDACTED]` and caps input keys at 50 (`Arr::take($data, 50)`).

## `audit_logs` & Retention

- `audit:prune` runs weekly via `routes/console.php` to enforce audit log retention.
- `system:prune-logs --days=180` runs weekly on Sunday at `03:00` to prune older system logs.
