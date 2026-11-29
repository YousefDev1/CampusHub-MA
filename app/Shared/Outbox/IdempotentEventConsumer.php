<?php

declare(strict_types=1);

namespace App\Shared\Outbox;

use Illuminate\Database\QueryException;
use Illuminate\Support\Facades\DB;

/**
 * Provides consumer-side idempotency for at-least-once event delivery.
 */
final class IdempotentEventConsumer
{
    /**
     * Execute the callback only if (eventId, consumer) has not been processed yet.
     */
    public function runOnce(string $eventId, string $consumer, callable $callback): bool
    {
        return DB::transaction(function () use ($eventId, $consumer, $callback): bool {
            try {
                DB::table('processed_events')->insert([
                    'event_id' => $eventId,
                    'consumer' => $consumer,
                    'processed_at' => now(),
                ]);
            } catch (QueryException) {
                return false;
            }

            $callback();

            return true;
        });
    }
}
