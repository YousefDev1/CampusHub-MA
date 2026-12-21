<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Resources;

use App\Modules\Communications\Domain\Models\EventRegistration;
use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class EventResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $userId = auth()->id();
        $registration = null;

        if ($userId !== null) {
            if ($this->resource->relationLoaded('registrations')) {
                $registration = $this->registrations
                    ->first(fn (EventRegistration $r): bool => (int) $r->user_id === (int) $userId);
            } else {
                $registration = EventRegistration::query()
                    ->where('event_id', $this->id)
                    ->where('user_id', $userId)
                    ->first();
            }
        }

        return [
            'id' => $this->public_id,
            'title' => $this->title,
            'description' => $this->description,
            'location' => $this->location,
            'starts_at' => $this->formatTimestamp($this->starts_at),
            'ends_at' => $this->formatTimestamp($this->ends_at),
            'capacity' => $this->capacity,
            'registered_count' => $this->registered_count,
            'is_registered' => $registration !== null,
            'rsvp_status' => $registration !== null ? 'going' : 'not_going',
            'my_registration_id' => $registration?->public_id,
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
