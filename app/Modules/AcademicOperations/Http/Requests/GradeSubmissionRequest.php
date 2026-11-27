<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class GradeSubmissionRequest extends BaseFormRequest
{
    public function rules(): array
    {
        return [
            'score' => ['required', 'numeric', 'min:0'],
            'feedback' => ['sometimes', 'nullable', 'string', 'max:1000'],
        ];
    }
}
