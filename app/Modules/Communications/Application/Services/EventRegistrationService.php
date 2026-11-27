<?php

declare(strict_types=1);

namespace App\Modules\Communications\Application\Services;

use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Communications\Domain\Models\EventRegistration;
use App\Modules\Communications\Domain\Models\EventWaitlist;
use Illuminate\Support\Facades\DB;

class EventRegistrationService
{
    /**
     * Register a user for an event, or place them on the waitlist when full.
     */
    public function register(int $institutionId, int $eventId, int $userId): EventRegistration|EventWaitlist
    {
        return DB::transaction(function () use ($institutionId, $eventId, $userId): EventRegistration|EventWaitlist {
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

            if ($event->capacity !== null && $event->registered_count >= $event->capacity) {
                $nextPosition = ((int) EventWaitlist::query()->where('event_id', $event->id)->max('position')) + 1;

                return EventWaitlist::query()->firstOrCreate(
                    [
                        'event_id' => $event->id,
                        'user_id' => $userId,
                    ],
                    [
                        'position' => $nextPosition,
                        'created_at' => now(),
                    ],
                );
            }

            $event->increment('registered_count');

            return EventRegistration::query()->create([
                'institution_id' => $institutionId,
                'event_id' => $event->id,
                'user_id' => $userId,
                'status' => 'confirmed',
                'registered_at' => now(),
            ]);
        });
    }
}
