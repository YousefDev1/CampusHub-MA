<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class EventRegistrationResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $event = $this->resource->relationLoaded('event')
            ? $this->event
            : ($this->event_id ? $this->event()->first() : null);
        $user = $this->resource->relationLoaded('user')
            ? $this->user
            : ($this->user_id ? $this->user()->first() : null);

        return [
            'id' => $this->public_id,
            'event_id' => $event?->public_id ?? $this->event_id,
            'user_id' => $user?->public_id ?? $this->user_id,
            'status' => $this->status,
            'registered_at' => $this->formatTimestamp($this->created_at),
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
