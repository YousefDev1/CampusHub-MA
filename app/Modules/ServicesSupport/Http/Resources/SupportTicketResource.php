<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class SupportTicketResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $assignee = $this->resource->relationLoaded('assignee')
            ? $this->assignee
            : ($this->assigned_to ? $this->assignee()->first() : null);

        return [
            'id' => $this->public_id,
            'category' => $this->category,
            'subject' => $this->subject,
            'description' => $this->description,
            'priority' => $this->priority,
            'status' => $this->status,
            'assigned_to' => $assignee?->public_id,
            'assigned_to_name' => $assignee?->name,
            'rating' => $this->rating !== null ? (int) $this->rating : null,
            'feedback' => $this->feedback,
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
