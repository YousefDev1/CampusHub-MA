<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

final class DeviceResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->public_id ?? $this->id,
            'device_uuid' => $this->device_uuid,
            'platform' => $this->platform,
            'device_name' => $this->device_name ?? $this->platform,
            'is_active' => (bool) $this->is_active,
            'last_seen_at' => $this->formatTimestamp($this->last_seen_at),
            'last_used_at' => $this->formatTimestamp($this->last_seen_at ?? $this->last_used_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
