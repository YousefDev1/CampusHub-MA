<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

final class ClassSessionResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $section = $this->resource->relationLoaded('courseSection') ? $this->courseSection : null;
        $offering = ($section && $section->relationLoaded('courseOffering')) ? $section->courseOffering : null;
        $course = ($offering && $offering->relationLoaded('course')) ? $offering->course : null;
        $department = ($course && $course->relationLoaded('department')) ? $course->department : null;
        $faculty = ($department && $department->relationLoaded('faculty')) ? $department->faculty : null;
        $room = $this->resource->relationLoaded('room') ? $this->room : null;
        $instructor = $this->resource->relationLoaded('instructor') ? $this->instructor : null;
        $instructorUser = ($instructor && $instructor->relationLoaded('user')) ? $instructor->user : null;

        return [
            'id' => $this->public_id,
            'institution_id' => $this->institution_id,
            'course_section_id' => $section?->public_id ?? $this->course_section_id,
            'section_public_id' => $section?->public_id,
            'section_code' => $section?->section_code,
            'course_offering_id' => $offering?->public_id,
            'course_offering_numeric_id' => $offering?->id,
            'course_id' => $course?->public_id,
            'course_code' => $course?->code,
            'course_title' => $course?->title,
            'course_name' => $course?->title,
            'department_id' => $department?->public_id,
            'department_name' => $department?->name,
            'faculty_id' => $faculty?->public_id,
            'faculty_code' => $faculty?->code,
            'faculty_name' => $faculty?->name,
            'room_id' => $room?->public_id ?? $this->room_id,
            'room' => $room ? trim(($room->building ? "{$room->building} - " : '').$room->code) : null,
            'room_code' => $room?->code,
            'building' => $room?->building,
            'instructor_employee_id' => $this->instructor_employee_id,
            'instructor_user_id' => $instructorUser?->public_id,
            'instructor_name' => $instructorUser?->name,
            'day_of_week' => $this->day_of_week,
            'starts_at' => substr((string) $this->starts_at, 0, 5),
            'ends_at' => substr((string) $this->ends_at, 0, 5),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
