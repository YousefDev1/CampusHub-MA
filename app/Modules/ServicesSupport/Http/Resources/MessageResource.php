<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class MessageResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->public_id,
            'cursor_id' => $this->id,
            'sender_id' => $this->sender_id,
            'body' => $this->body,
            'attachments' => $this->attachments,
            'sent_at' => $this->formatTimestamp($this->sent_at),
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
