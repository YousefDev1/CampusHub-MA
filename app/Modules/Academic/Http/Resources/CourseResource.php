<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

final class CourseResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $department = $this->relationLoaded('department') ? $this->department : null;

        return [
            'id' => $this->public_id,
            'institution_id' => $this->institution_id,
            'department_id' => $department?->public_id ?? $this->department_id,
            'department_name' => $department?->name,
            'code' => $this->code,
            'title' => $this->title,
            'credits' => $this->credits,
            'is_active' => $this->is_active,
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
