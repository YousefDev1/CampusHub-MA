<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class ConversationResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->public_id,
            'subject' => $this->subject,
            'type' => $this->type,
            'last_message_at' => $this->formatTimestamp($this->last_message_at),
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
