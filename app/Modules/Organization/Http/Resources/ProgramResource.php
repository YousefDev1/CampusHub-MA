<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

final class ProgramResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->public_id,
            'institution_id' => $this->institution_id,
            'department_id' => $this->department_id,
            'name' => $this->name,
            'code' => $this->code,
            'degree_type' => $this->degree_type,
            'total_credits' => $this->total_credits,
            'is_active' => $this->is_active,
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
