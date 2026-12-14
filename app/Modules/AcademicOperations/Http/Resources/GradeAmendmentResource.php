<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class GradeAmendmentResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $grade = $this->resource->relationLoaded('studentCourseGrade') ? $this->studentCourseGrade : null;
        $enrollment = ($grade && $grade->relationLoaded('enrollment')) ? $grade->enrollment : null;
        $student = ($enrollment && $enrollment->relationLoaded('student')) ? $enrollment->student : null;
        $studentUser = ($student && $student->relationLoaded('user')) ? $student->user : null;
        $offering = ($enrollment && $enrollment->relationLoaded('courseOffering')) ? $enrollment->courseOffering : null;
        $course = ($offering && $offering->relationLoaded('course')) ? $offering->course : null;

        return [
            'id' => $this->public_id,
            'student_course_grade_id' => $this->student_course_grade_id,
            'student_name' => $studentUser?->name,
            'student_number' => $student?->student_number,
            'course_code' => $course?->code,
            'course_name' => $course?->title,
            'previous_score' => $this->previous_score,
            'new_score' => $this->new_score,
            'reason' => $this->reason,
            'status' => $this->status,
            'requested_by' => $this->requested_by,
            'approved_by' => $this->approved_by,
            'approved_at' => $this->formatTimestamp($this->approved_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
