<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class StudentCourseGradeResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $enrollment = $this->resource->relationLoaded('enrollment') ? $this->enrollment : null;
        $offering = ($enrollment && $enrollment->relationLoaded('courseOffering')) ? $enrollment->courseOffering : null;
        $course = ($offering && $offering->relationLoaded('course')) ? $offering->course : null;
        $term = ($offering && $offering->relationLoaded('term')) ? $offering->term : null;
        $student = ($enrollment && $enrollment->relationLoaded('student')) ? $enrollment->student : null;
        $studentUser = ($student && $student->relationLoaded('user')) ? $student->user : null;

        return [
            'id' => $this->public_id,
            'enrollment_id' => $enrollment?->public_id ?? $this->enrollment_id,
            'course_offering_id' => $offering?->public_id ?? $enrollment?->course_offering_id,
            'student_id' => $student?->public_id ?? $enrollment?->student_id,
            'course_code' => $course?->code,
            'course_name' => $course?->title,
            'student_name' => $studentUser?->name,
            'student_name_ar' => $studentUser?->name_ar,
            'student_number' => $student?->student_number,
            'term_name' => $term?->name,
            'grading_scheme_id' => $this->grading_scheme_id,
            'coursework_score' => $this->coursework_score !== null ? (float) $this->coursework_score : 0.0,
            'final_score' => $this->final_score !== null ? (float) $this->final_score : 0.0,
            'total_score' => $this->total_score !== null ? (float) $this->total_score : null,
            'numeric_score' => $this->total_score !== null ? (float) $this->total_score : null,
            'letter_grade' => $this->letter_grade,
            'grade_points' => $this->grade_points !== null ? (float) $this->grade_points : null,
            'status' => $this->status,
            'published_at' => $this->formatTimestamp($this->published_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
