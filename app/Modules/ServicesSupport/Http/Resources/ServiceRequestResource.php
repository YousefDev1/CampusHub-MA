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
        return [
            'id' => $this->public_id,
            'service_catalogue_id' => $this->catalogue?->public_id,
            'status' => $this->status,
            'payload' => $this->payload,
            'notes' => $this->notes,
            'submitted_at' => $this->formatTimestamp($this->submitted_at),
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
