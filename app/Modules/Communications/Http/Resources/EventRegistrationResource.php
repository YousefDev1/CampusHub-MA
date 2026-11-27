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
        $isWaitlist = $this->resource instanceof \App\Modules\Communications\Domain\Models\EventWaitlist;

        return [
            'id' => $isWaitlist ? $this->id : $this->public_id,
            'event_id' => $this->event_id,
            'user_id' => $this->user_id,
            'status' => $isWaitlist ? 'waitlisted' : $this->status,
            'position' => $isWaitlist ? $this->position : null,
            'checked_in_at' => $isWaitlist ? null : $this->formatTimestamp($this->checked_in_at),
            'registered_at' => $this->formatTimestamp($this->created_at),
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
