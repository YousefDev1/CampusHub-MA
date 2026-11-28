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
        $catalogue = $this->resource->relationLoaded('serviceCatalogue')
            ? $this->serviceCatalogue
            : $this->serviceCatalogue()->first();

        $payload = $this->payload_json ?? [];
        $title = $this->title ?? ($payload['title'] ?? $catalogue?->name);
        $notes = $this->notes ?? ($payload['notes'] ?? null);

        $data = [
            'id' => $this->public_id,
            'service_catalogue_id' => $catalogue?->public_id,
            'service_name' => $catalogue?->name,
            'title' => $title,
            'notes' => $notes,
            'staff_note' => $this->staff_note,
            'status' => $this->status,
            'payload' => $payload,
            'submitted_at' => $this->formatTimestamp($this->created_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];

        if ($this->resource->relationLoaded('documents')) {
            $data['documents'] = $this->documents->map(fn ($doc): array => [
                'id' => $doc->id,
                'media_file_id' => $doc->media_file_id,
                'created_at' => $this->formatTimestamp($doc->created_at),
            ])->values()->all();
        }

        return $data;
    }
}
