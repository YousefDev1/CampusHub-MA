<?php

declare(strict_types=1);

namespace App\Shared\Outbox;

use App\Shared\Infrastructure\Models\OutboxEvent;
use Carbon\CarbonInterface;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

class OutboxPublisher
{
    public function record(
        string $aggregateType,
        string $aggregateId,
        string $eventType,
        array $payload,
        ?CarbonInterface $availableAt = null,
    ): OutboxEvent {
        return DB::transaction(function () use ($aggregateType, $aggregateId, $eventType, $payload, $availableAt): OutboxEvent {
            return OutboxEvent::query()->create([
                'event_id' => (string) Str::ulid(),
                'aggregate_type' => $aggregateType,
                'aggregate_id' => $aggregateId,
                'event_type' => $eventType,
                'payload' => $payload,
                'available_at' => $availableAt ?? now(),
            ]);
        });
    }
}
