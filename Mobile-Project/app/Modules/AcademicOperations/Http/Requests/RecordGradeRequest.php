<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

class RecordGradeRequest extends BaseFormRequest
{
    /**
     * @return array<string, string>
     */
    protected function publicIdMap(): array
    {
        return [
            'enrollment_id' => 'enrollments',
            'course_offering_id' => 'course_offerings',
            'student_id' => 'students',
            'grading_scheme_id' => 'grading_schemes',
        ];
    }

    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'enrollment_id' => ['required', 'integer', 'exists:enrollments,id'],
            'course_offering_id' => ['required', 'integer', 'exists:course_offerings,id'],
            'student_id' => ['required', 'integer', 'exists:students,id'],
            'grading_scheme_id' => ['nullable', 'integer', 'exists:grading_schemes,id'],
            'coursework_score' => ['nullable', 'numeric', 'min:0', 'max:40'],
            'final_score' => ['nullable', 'numeric', 'min:0', 'max:60'],
            'numeric_score' => ['required_without_all:coursework_score,final_score', 'nullable', 'numeric', 'min:0', 'max:100'],
            'letter_grade' => ['nullable', 'string', 'max:10'],
            'grade_points' => ['nullable', 'numeric', 'min:0', 'max:10'],
            'status' => ['sometimes', 'string', 'in:draft,submitted,approved,published'],
            'reason' => ['nullable', 'string', 'max:500'],
        ];
    }
}
