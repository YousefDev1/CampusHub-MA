<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdateGradeRequest extends BaseFormRequest
{
    public function rules(): array
    {
        return [
            'total_score' => ['sometimes', 'numeric', 'min:0'],
            'numeric_score' => ['sometimes', 'numeric', 'min:0'],
            'letter_grade' => ['sometimes', 'nullable', 'string', 'max:5'],
            'grade_points' => ['sometimes', 'nullable', 'numeric', 'min:0', 'max:10'],
            'status' => ['sometimes', 'string', 'in:draft,submitted,approved,published'],
        ];
    }
}
