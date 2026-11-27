<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

class StoreGradeAmendmentRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'proposed_numeric_score' => ['required', 'numeric', 'min:0', 'max:100'],
            'proposed_letter_grade' => ['nullable', 'string', 'max:10'],
            'reason' => ['required', 'string', 'max:1000'],
        ];
    }
}
