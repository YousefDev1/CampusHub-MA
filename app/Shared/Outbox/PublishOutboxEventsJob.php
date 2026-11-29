<?php

declare(strict_types=1);

namespace App\Shared\Outbox;

use App\Shared\Infrastructure\Models\OutboxEvent;
use Illuminate\Bus\Queueable;
use Illuminate\Contracts\Queue\ShouldQueue;
use Illuminate\Foundation\Bus\Dispatchable;
use Illuminate\Queue\InteractsWithQueue;
use Illuminate\Queue\SerializesModels;
use Illuminate\Support\Facades\DB;
use Throwable;

class PublishOutboxEventsJob implements ShouldQueue
{
    use Dispatchable;
    use InteractsWithQueue;
    use Queueable;
    use SerializesModels;

    public int $tries = 3;

    public int $timeout = 60;

    public function __construct(
        public readonly int $batchSize = 100,
        public readonly int $maxAttempts = 5,
    ) {}

    public function failed(Throwable $exception): void
    {
        \Illuminate\Support\Facades\Log::error('PublishOutboxEventsJob failed', [
            'error' => $exception->getMessage(),
        ]);
    }

    public function handle(): void
    {
        $eventIds = OutboxEvent::query()
            ->whereNull('published_at')
            ->whereNull('failed_at')
            ->where('available_at', '<=', now())
            ->orderBy('id')
            ->limit($this->batchSize)
            ->pluck('id');

        foreach ($eventIds as $eventId) {
            DB::transaction(function () use ($eventId): void {
                $event = OutboxEvent::query()
                    ->whereKey($eventId)
                    ->whereNull('published_at')
                    ->whereNull('failed_at')
                    ->lockForUpdate()
                    ->first();

                if ($event === null) {
                    return;
                }

                try {
                    event($event->event_type, [$event->payload]);

                    $event->update([
                        'published_at' => now(),
                    ]);
                } catch (Throwable $e) {
                    $attempts = $event->attempts + 1;
                    $exhausted = $attempts >= $this->maxAttempts;
                    $backoffSeconds = min(300, (int) (2 ** $attempts) * 5);

                    $event->update([
                        'attempts' => $attempts,
                        'last_error' => $e->getMessage(),
                        'failed_at' => $exhausted ? now() : null,
                        'available_at' => $exhausted ? $event->available_at : now()->addSeconds($backoffSeconds),
                    ]);
                }
            });
        }
    }
}
