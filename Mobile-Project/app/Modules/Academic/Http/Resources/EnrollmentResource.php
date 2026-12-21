<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

final class EnrollmentResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $offering = $this->resource->relationLoaded('courseOffering') ? $this->courseOffering : null;
        $course = ($offering && $offering->relationLoaded('course')) ? $offering->course : null;
        $section = $this->resource->relationLoaded('courseSection') ? $this->courseSection : null;
        $student = $this->resource->relationLoaded('student') ? $this->student : null;
        $studentUser = ($student && $student->relationLoaded('user')) ? $student->user : null;

        $hasGrades = DB::table('student_course_grades')
            ->where('enrollment_id', $this->id)
            ->whereNull('deleted_at')
            ->exists();

        return [
            'id' => $this->public_id,
            'institution_id' => $this->institution_id,
            'student_id' => $student?->public_id ?? $this->student_id,
            'student_name' => $studentUser?->name,
            'student_name_ar' => $studentUser?->name_ar,
            'student_number' => $student?->student_number,
            'course_offering_id' => $offering?->public_id ?? $this->course_offering_id,
            'course_id' => $course?->public_id,
            'course_code' => $course?->code,
            'course_name' => $course?->title,
            'course_section_id' => $section?->public_id ?? $this->course_section_id,
            'section_name' => $section?->section_code,
            'status' => $this->status,
            'has_grades' => $hasGrades,
            'enrolled_at' => $this->formatTimestamp($this->enrolled_at),
            'dropped_at' => $this->formatTimestamp($this->dropped_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
