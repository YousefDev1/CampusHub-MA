<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

final class RoleResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->public_id ?? $this->id,
            'slug' => $this->slug,
            'name' => $this->name,
            'scope_level' => $this->scope_level,
            'is_system' => (bool) $this->is_system,
        ];
    }
}
