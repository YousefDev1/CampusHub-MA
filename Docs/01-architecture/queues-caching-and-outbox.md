# Queues, Caching & Outbox Pattern

## Database Queue & Cron Scheduling

Campus Hub Backend defaults to the `database` queue connection (`config/queue.php`: `after_commit = true`, `retry_after = 90`s; a `rabbitmq` connection is also configured). A single server cron entry (`php artisan schedule:run` every minute) defined in `routes/console.php` drives both scheduled tasks and queue processing:

- **Queue Worker**: `queue:work --queue=default,notifications,outbox --stop-when-empty --max-time=50 --tries=3` runs every minute with `withoutOverlapping(2)`.
- **Outbox Relay**: `outbox:relay` runs every minute with `withoutOverlapping()`.
- **Housekeeping**:
  - `tokens:prune-blacklist` (hourly)
  - `tokens:prune-refresh` (daily)
  - `idempotency:prune` (every two hours)
  - `audit:prune` (weekly)
  - `system:prune-logs --days=180` (weekly, Sunday 03:00)
  - `db:backup` (daily at 03:00)

## Transactional Outbox Pattern (`app/Shared/Outbox/`)

The Outbox pattern guarantees reliable, at-least-once event publishing without dual-write inconsistencies:

1. **`OutboxPublisher::record(...)`**:
   - Inside `DB::transaction()`, writes an `OutboxEvent` row (`event_id` ULID, `aggregate_type`, `aggregate_id`, `event_type`, `payload`, `available_at`).
2. **`PublishOutboxEventsJob`** (`$tries = 3`, `$timeout = 60`):
   - Queries unpublished, unfailed `OutboxEvent` rows where `available_at <= now()` (default `batchSize = 100`, `maxAttempts = 5`).
   - Locks each row with `lockForUpdate()`, dispatches `event($event->event_type, [$event->payload])`, and sets `published_at = now()`.
   - On failure, increments `attempts`, records `last_error`, applies exponential backoff `min(300, (2 ** $attempts) * 5)` seconds to `available_at`, and marks `failed_at = now()` once `maxAttempts` is reached.
3. **`EventDeliveryDispatcher`**:
   - `handoff(OutboxEvent $event, array $consumers)`: Atomically marks the `OutboxEvent` as `published_at = now()` and creates `EventDelivery` rows (`status = 'pending'`) for each consumer in the same transaction.
   - `processDelivery(int $deliveryId, callable $handler, int $maxAttempts = 5)`: Processes each consumer delivery independently with `lockForUpdate()`, marking `processed` or retrying with the same exponential backoff (`min(300, (2 ** $attempts) * 5)`s).
4. **`IdempotentEventConsumer::runOnce(string $eventId, string $consumer, callable $callback)`**:
   - Inserts `(event_id, consumer, processed_at)` into `processed_events` inside `DB::transaction()`.
   - Catches `QueryException` on duplicate key to skip already-processed deliveries, ensuring consumer-side idempotency.

## Caching & Rate-Limit Strategy

- Rate limiters (`api`, `auth`, `otp`, `uploads`) in `AppServiceProvider` rely on Laravel's cache-backed `RateLimiter` to enforce per-user, per-IP, and per-email quotas.
- `IdempotencyMiddleware` and `idempotency:prune` (every 2 hours) manage request deduplication state.
