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
        $faculty = $this->relationLoaded('faculty') ? $this->faculty : null;

        return [
            'id' => $this->public_id,
            'institution_id' => $this->institution_id,
            'faculty_id' => $faculty?->public_id ?? $this->faculty_id,
            'faculty_name' => $faculty?->name,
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
