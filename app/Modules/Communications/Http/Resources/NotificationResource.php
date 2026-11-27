<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class NotificationResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->public_id,
            'type' => $this->type,
            'title' => $this->title,
            'body' => $this->body,
            'data' => $this->data_json,
            'read_at' => $this->formatTimestamp($this->read_at),
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
