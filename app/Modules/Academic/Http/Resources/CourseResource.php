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
        $faculty = ($department && $department->relationLoaded('faculty')) ? $department->faculty : null;
        $primaryOffering = $this->relationLoaded('offerings')
            ? $this->offerings->sortByDesc('id')->first()
            : null;

        return [
            'id' => $this->public_id,
            'institution_id' => $this->institution_id,
            'department_id' => $department?->public_id ?? $this->department_id,
            'department_name' => $department?->name,
            'faculty_id' => $faculty?->public_id,
            'faculty_code' => $faculty?->code,
            'faculty_name' => $faculty?->name,
            'primary_offering_id' => $primaryOffering?->public_id,
            'code' => $this->code,
            'title' => $this->title,
            'credits' => $this->credits,
            'is_active' => $this->is_active,
            'is_archived' => $this->deleted_at !== null,
            'deleted_at' => $this->formatTimestamp($this->deleted_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
