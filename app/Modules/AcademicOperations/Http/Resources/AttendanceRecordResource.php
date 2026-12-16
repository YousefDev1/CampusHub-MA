<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class AttendanceRecordResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $session = $this->resource->relationLoaded('classSession') ? $this->classSession : null;
        $section = ($session && $session->relationLoaded('courseSection')) ? $session->courseSection : null;
        $offering = ($section && $section->relationLoaded('courseOffering')) ? $section->courseOffering : null;
        $course = ($offering && $offering->relationLoaded('course')) ? $offering->course : null;
        $student = $this->resource->relationLoaded('student') ? $this->student : null;
        $studentUser = ($student && $student->relationLoaded('user')) ? $student->user : null;

        return [
            'id' => $this->public_id,
            'class_session_id' => $session?->public_id ?? $this->class_session_id,
            'student_id' => $student?->public_id ?? $this->student_id,
            'student_name' => $studentUser?->name,
            'course_code' => $course?->code,
            'section_code' => $section?->section_code,
            'status' => $this->status,
            'remarks' => $this->remarks,
            'recorded_at' => $this->formatTimestamp($this->recorded_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
