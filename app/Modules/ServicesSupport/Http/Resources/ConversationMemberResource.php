<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class ConversationMemberResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->user?->public_id,
            'user_id' => $this->user?->public_id,
            'user_code' => $this->user?->user_code,
            'name' => $this->user?->name,
            'email' => $this->user?->email,
            'role' => $this->role,
            'joined_at' => $this->formatTimestamp($this->joined_at),
        ];
    }
}
