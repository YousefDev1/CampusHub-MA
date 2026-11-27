<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class UserBlockResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'user_id' => $this->blocked?->public_id,
            'name' => $this->blocked?->name,
            'email' => $this->blocked?->email,
            'blocked_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
