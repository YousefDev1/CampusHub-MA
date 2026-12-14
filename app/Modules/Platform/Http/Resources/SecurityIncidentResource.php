<?php

declare(strict_types=1);

namespace App\Modules\Platform\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class SecurityIncidentResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $metadata = is_array($this->metadata_json) ? $this->metadata_json : [];

        return [
            'id' => $this->public_id,
            'type' => $this->incident_type,
            'incident_type' => $this->incident_type,
            'severity' => $this->severity,
            'description' => $metadata['description'] ?? $metadata['reason'] ?? null,
            'status' => $metadata['status'] ?? 'open',
            'ip_address' => $this->ip_address,
            'metadata_json' => $this->metadata_json,
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
