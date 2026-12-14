<?php

declare(strict_types=1);

namespace App\Modules\Platform\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class AuditLogResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $actor = $this->resource->relationLoaded('actor') ? $this->actor : null;
        $actorName = $actor?->name ?? 'System';

        return [
            'id' => $this->public_id,
            'institution_id' => $this->institution_id,
            'actor_id' => $this->actor_id,
            'actor_name' => $actorName,
            'actor_user_code' => $actor?->user_code,
            'action' => $this->action,
            'subject_type' => $this->subject_type,
            'subject_id' => $this->subject_id,
            'summary' => "{$actorName} performed {$this->action} on {$this->subject_type}",
            'metadata_json' => $this->metadata_json,
            'ip_address' => $this->ip_address,
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
