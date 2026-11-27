<?php

namespace App\Modules\Platform\Http\Resources;

use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;

class PlatformSettingResource extends JsonResource
{
    public function toArray(Request $request): array
    {
        $key = is_array($this->resource) ? ($this->resource['key'] ?? null) : ($this->resource->key ?? null);
        $value = is_array($this->resource) ? ($this->resource['value'] ?? null) : ($this->resource->value ?? null);
        $description = is_array($this->resource) ? ($this->resource['description'] ?? null) : ($this->resource->description ?? null);
        $isPublic = is_array($this->resource) ? ($this->resource['is_public'] ?? false) : ($this->resource->is_public ?? false);
        $updatedAt = is_array($this->resource) ? ($this->resource['updated_at'] ?? null) : ($this->resource->updated_at ?? null);

        return [
            'key' => $key,
            'value' => $value,
            'description' => $description,
            'is_public' => (bool) $isPublic,
            'updated_at' => $updatedAt,
        ];
    }
}
