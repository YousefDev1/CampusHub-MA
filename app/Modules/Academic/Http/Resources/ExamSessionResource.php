<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

final class ExamSessionResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $offering = $this->resource->relationLoaded('courseOffering') ? $this->courseOffering : null;
        $course = ($offering && $offering->relationLoaded('course')) ? $offering->course : null;
        $room = $this->resource->relationLoaded('room') ? $this->room : null;

        return [
            'id' => $this->public_id,
            'institution_id' => $this->institution_id,
            'course_offering_id' => $offering?->public_id ?? $this->course_offering_id,
            'course_offering_public_id' => $offering?->public_id,
            'course_code' => $course?->code,
            'course_title' => $course?->title,
            'room_id' => $room?->public_id ?? $this->room_id,
            'room' => $room ? trim(($room->building ? "{$room->building} - " : '').$room->code) : null,
            'room_code' => $room?->code,
            'building' => $room?->building,
            'exam_type' => $this->exam_type,
            'starts_at' => $this->formatTimestamp($this->starts_at),
            'ends_at' => $this->formatTimestamp($this->ends_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
