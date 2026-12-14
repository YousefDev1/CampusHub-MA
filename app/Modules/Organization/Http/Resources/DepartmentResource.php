<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

final class DepartmentResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        return [
            'id' => $this->public_id,
            'institution_id' => $this->institution_id,
            'faculty_id' => $this->faculty_id,
            'faculty_name' => $this->relationLoaded('faculty') ? $this->faculty?->name : null,
            'name' => $this->name,
            'code' => $this->code,
            'phone' => $this->phone,
            'email' => $this->email,
            'office_location' => $this->office_location,
            'head_name' => $this->head_name,
            'is_active' => $this->is_active,
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
