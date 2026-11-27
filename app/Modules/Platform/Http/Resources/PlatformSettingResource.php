<?php

namespace App\Modules\Platform\Http\Resources;

use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

class PlatformSettingResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        $publicId = is_array($this->resource) ? ($this->resource['public_id'] ?? null) : ($this->resource->public_id ?? null);
        $key = is_array($this->resource) ? ($this->resource['key'] ?? null) : ($this->resource->key ?? null);
        $rawJson = is_array($this->resource) ? ($this->resource['value_json'] ?? null) : ($this->resource->value_json ?? null);
        $decodedValue = is_string($rawJson) ? (json_decode($rawJson, true) ?? $rawJson) : $rawJson;
        $isPublic = is_array($this->resource) ? ($this->resource['is_public'] ?? false) : ($this->resource->is_public ?? false);
        $updatedAt = is_array($this->resource) ? ($this->resource['updated_at'] ?? null) : ($this->resource->updated_at ?? null);

        return [
            'id' => $publicId,
            'key' => $key,
            'value' => $decodedValue,
            'value_json' => $decodedValue,
            'is_public' => (bool) $isPublic,
            'updated_at' => $updatedAt,
        ];
    }
}
