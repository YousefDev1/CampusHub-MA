<?php

declare(strict_types=1);

namespace App\Shared\Outbox;

use App\Shared\Infrastructure\Models\EventDelivery;
use App\Shared\Infrastructure\Models\OutboxEvent;
use Illuminate\Support\Facades\DB;
use Throwable;

/**
 * Provides atomic Outbox-to-Delivery handoff and independent per-consumer retries.
 */
final class EventDeliveryDispatcher
{
    /**
     * Atomically mark an OutboxEvent as published and enqueue durable delivery rows
     * for each required consumer in the same database transaction.
     *
     * @param  array<int, string>  $consumers
     */
    public function handoff(OutboxEvent $event, array $consumers): void
    {
        DB::transaction(function () use ($event, $consumers): void {
            $locked = OutboxEvent::query()
                ->whereKey($event->id)
                ->whereNull('published_at')
                ->lockForUpdate()
                ->first();

            if ($locked === null) {
                return;
            }

            foreach ($consumers as $consumer) {
                EventDelivery::query()->firstOrCreate(
                    [
                        'event_id' => $locked->event_id,
                        'consumer' => $consumer,
                    ],
                    [
                        'status' => 'pending',
                        'attempts' => 0,
                        'available_at' => now(),
                    ],
                );
            }

            $locked->update([
                'published_at' => now(),
            ]);
        });
    }

    /**
     * Process a single pending delivery independently with retry/backoff isolation.
     */
    public function processDelivery(int $deliveryId, callable $handler, int $maxAttempts = 5): void
    {
        DB::transaction(function () use ($deliveryId, $handler, $maxAttempts): void {
            $delivery = EventDelivery::query()
                ->whereKey($deliveryId)
                ->where('status', 'pending')
                ->where('available_at', '<=', now())
                ->lockForUpdate()
                ->first();

            if ($delivery === null) {
                return;
            }

            try {
                $handler($delivery);

                $delivery->update([
                    'status' => 'processed',
                    'processed_at' => now(),
                ]);
            } catch (Throwable $e) {
                $attempts = $delivery->attempts + 1;
                $exhausted = $attempts >= $maxAttempts;
                $backoffSeconds = min(300, (int) (2 ** $attempts) * 5);

                $delivery->update([
                    'attempts' => $attempts,
                    'last_error' => $e->getMessage(),
                    'status' => $exhausted ? 'failed' : 'pending',
                    'available_at' => $exhausted ? $delivery->available_at : now()->addSeconds($backoffSeconds),
                ]);
            }
        });
    }
}
