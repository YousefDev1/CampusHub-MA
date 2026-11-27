<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class AnnouncementResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->public_id,
            'title' => $this->title,
            'body' => $this->body,
            'priority' => $this->priority,
            'status' => $this->status,
            'is_pinned' => (bool) ($this->is_pinned ?? false),
            'published_at' => $this->formatTimestamp($this->published_at),
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
