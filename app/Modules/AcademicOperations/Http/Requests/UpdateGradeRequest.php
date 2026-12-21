<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdateGradeRequest extends BaseFormRequest
{
    public function rules(): array
    {
        return [
            'coursework_score' => ['sometimes', 'nullable', 'numeric', 'min:0', 'max:40'],
            'final_score' => ['sometimes', 'nullable', 'numeric', 'min:0', 'max:60'],
            'total_score' => ['sometimes', 'numeric', 'min:0', 'max:100'],
            'numeric_score' => ['sometimes', 'numeric', 'min:0', 'max:100'],
            'letter_grade' => ['sometimes', 'nullable', 'string', 'max:5'],
            'grade_points' => ['sometimes', 'nullable', 'numeric', 'min:0', 'max:10'],
            'status' => ['sometimes', 'string', 'in:draft,submitted,approved,published'],
        ];
    }
}
