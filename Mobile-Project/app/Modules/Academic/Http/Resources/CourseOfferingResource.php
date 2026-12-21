<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

final class CourseOfferingResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $course = $this->resource->relationLoaded('course') ? $this->course : null;
        $term = $this->resource->relationLoaded('term') ? $this->term : null;

        return [
            'id' => $this->public_id,
            'institution_id' => $this->institution_id,
            'course_id' => $course?->public_id ?? $this->course_id,
            'course_code' => $course?->code,
            'course_name' => $course?->title,
            'term_id' => $term?->public_id ?? $this->term_id,
            'term_name' => $term?->name,
            'capacity' => $this->capacity,
            'enrolled_count' => $this->enrolled_count,
            'status' => $this->status,
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
