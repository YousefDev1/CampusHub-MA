<?php

declare(strict_types=1);

namespace App\Modules\Communications\Application\Services;

use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Communications\Domain\Models\EventRegistration;
use Illuminate\Support\Facades\DB;

class EventRegistrationService
{
    /**
     * Register a user (RSVP going) for an event.
     */
    public function register(int $institutionId, int $eventId, int $userId): EventRegistration
    {
        return DB::transaction(function () use ($institutionId, $eventId, $userId): EventRegistration {
            /** @var Event $event */
            $event = Event::query()
                ->where('institution_id', $institutionId)
                ->whereKey($eventId)
                ->lockForUpdate()
                ->firstOrFail();

            $existing = EventRegistration::query()
                ->where('event_id', $event->id)
                ->where('user_id', $userId)
                ->first();

            if ($existing !== null) {
                return $existing;
            }

            if ($event->capacity !== null && $event->capacity > 0 && $event->registered_count >= $event->capacity) {
                abort(409, 'Event has reached maximum capacity.');
            }

            $event->increment('registered_count');

            return EventRegistration::query()->create([
                'institution_id' => $institutionId,
                'event_id' => $event->id,
                'user_id' => $userId,
                'status' => 'confirmed',
            ]);
        });
    }
}
