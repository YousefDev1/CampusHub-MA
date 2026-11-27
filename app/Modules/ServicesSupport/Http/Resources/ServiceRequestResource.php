<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class ServiceRequestResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $catalogue = $this->resource->relationLoaded('serviceCatalogue') ? $this->serviceCatalogue : null;

        return [
            'id' => $this->public_id,
            'service_catalogue_id' => $catalogue?->public_id,
            'status' => $this->status,
            'payload' => $this->payload_json ?? [],
            'submitted_at' => $this->formatTimestamp($this->created_at),
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
