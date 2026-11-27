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
        return [
            'id' => $this->public_id,
            'event_id' => $this->event_id,
            'user_id' => $this->user_id,
            'status' => $this->status,
            'registered_at' => $this->formatTimestamp($this->registered_at),
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
