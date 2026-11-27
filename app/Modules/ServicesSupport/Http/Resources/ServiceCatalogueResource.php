<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class ServiceCatalogueResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->public_id,
            'code' => $this->code,
            'name' => $this->name,
            'fee_amount' => (float) ($this->fee_amount ?? 0),
            'is_active' => (bool) $this->is_active,
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
