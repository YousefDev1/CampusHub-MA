<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class BatchGradesRequest extends BaseFormRequest
{
    public function rules(): array
    {
        return [
            'course_offering_id' => ['sometimes'],
            'grade_ids' => ['sometimes', 'array'],
            'status' => ['sometimes', 'string', 'in:submitted,approved,published'],
        ];
    }
}
