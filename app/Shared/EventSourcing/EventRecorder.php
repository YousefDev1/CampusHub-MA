<?php

declare(strict_types=1);

namespace App\Shared\EventSourcing;

use Illuminate\Support\Facades\Log;
use Illuminate\Support\Str;
use Throwable;

/**
 * Central append-only Event Sourcing recorder.
 * Persists structured domain events and emits synchronized structured logs.
 */
final class EventRecorder
{
    /**
     * Record a domain event into the immutable event store and structured log.
     *
     * @param  array<string, mixed>  $payload
     * @param  array<string, mixed>  $metadata
     */
    public function record(
        string $streamName,
        string|int $streamId,
        string $eventType,
        string $message,
        array $payload = [],
        array $metadata = [],
        ?int $institutionId = null,
        ?int $actorId = null,
        ?string $actorType = null,
    ): ?DomainEvent {
        $request = app()->bound('request') ? request() : null;
        $user = $request?->user();

        $resolvedActorId = $actorId ?? ($user?->getAuthIdentifier() ? (int) $user->getAuthIdentifier() : null);
        $resolvedActorType = $actorType ?? ($resolvedActorId !== null ? 'user' : (app()->runningInConsole() ? 'console' : 'system'));
        $resolvedInstitutionId = $institutionId ?? ($user?->institution_id ?? null);
        $requestId = $request?->attributes->get('request_id') ?? $request?->header('X-Request-Id');

        $enrichedMetadata = array_merge([
            'ip' => $request?->ip(),
            'method' => $request?->method(),
            'path' => $request?->path(),
            'user_agent' => $request?->userAgent(),
        ], $metadata);

        $eventId = (string) Str::ulid();

        try {
            $lastVersion = (int) DomainEvent::query()
                ->where('stream_name', $streamName)
                ->where('stream_id', (string) $streamId)
                ->max('version');

            $event = DomainEvent::query()->create([
                'event_id' => $eventId,
                'stream_name' => $streamName,
                'stream_id' => (string) $streamId,
                'event_type' => $eventType,
                'version' => $lastVersion + 1,
                'institution_id' => $resolvedInstitutionId,
                'actor_id' => $resolvedActorId,
                'actor_type' => $resolvedActorType,
                'request_id' => is_string($requestId) ? $requestId : null,
                'message' => Str::limit($message, 497),
                'payload' => $payload,
                'metadata' => array_filter($enrichedMetadata, fn ($v) => $v !== null),
                'occurred_at' => now(),
            ]);

            Log::info($message, [
                'event_id' => $eventId,
                'stream' => "{$streamName}:{$streamId}",
                'event_type' => $eventType,
                'version' => $event->version,
                'actor_id' => $resolvedActorId,
                'institution_id' => $resolvedInstitutionId,
                'request_id' => $requestId,
            ]);

            return $event;
        } catch (Throwable $e) {
            Log::error('Failed to record domain event', [
                'event_type' => $eventType,
                'stream' => "{$streamName}:{$streamId}",
                'error' => $e->getMessage(),
            ]);

            return null;
        }
    }
}
