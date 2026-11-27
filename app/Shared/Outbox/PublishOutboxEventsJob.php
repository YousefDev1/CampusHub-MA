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

    public function __construct(
        public readonly int $batchSize = 100,
        public readonly int $maxAttempts = 5,
    ) {}

    public function handle(): void
    {
        DB::transaction(function (): void {
            $events = OutboxEvent::query()
                ->whereNull('published_at')
                ->whereNull('failed_at')
                ->where('available_at', '<=', now())
                ->orderBy('id')
                ->limit($this->batchSize)
                ->lockForUpdate()
                ->skipLocked()
                ->get();

            foreach ($events as $event) {
                try {
                    event($event->event_type, [$event->payload]);

                    $event->update([
                        'published_at' => now(),
                    ]);
                } catch (Throwable $e) {
                    $attempts = $event->attempts + 1;

                    $event->update([
                        'attempts' => $attempts,
                        'last_error' => $e->getMessage(),
                        'failed_at' => $attempts >= $this->maxAttempts ? now() : null,
                    ]);
                }
            }
        });
    }
}
