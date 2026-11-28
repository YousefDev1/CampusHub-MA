<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class ComplaintResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->public_id,
            'category' => $this->category,
            'subject' => $this->subject,
            'description' => $this->description,
            'is_anonymous' => (bool) $this->is_anonymous,
            'status' => $this->status,
            'resolution_note' => $this->resolution_note,
            'resolved_at' => $this->formatTimestamp($this->resolved_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
