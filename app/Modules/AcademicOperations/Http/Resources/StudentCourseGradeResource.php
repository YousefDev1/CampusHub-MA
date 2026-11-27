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
        return [
            'id' => $this->public_id,
            'enrollment_id' => $this->enrollment_id,
            'course_offering_id' => $this->course_offering_id,
            'student_id' => $this->student_id,
            'grading_scheme_id' => $this->grading_scheme_id,
            'numeric_score' => $this->numeric_score,
            'letter_grade' => $this->letter_grade,
            'grade_points' => $this->grade_points,
            'status' => $this->status,
            'published_at' => $this->formatTimestamp($this->published_at),
            'created_at' => $this->formatTimestamp($this->created_at),
            'updated_at' => $this->formatTimestamp($this->updated_at),
        ];
    }
}
