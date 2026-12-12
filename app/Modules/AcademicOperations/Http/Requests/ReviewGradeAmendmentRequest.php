<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class ReviewGradeAmendmentRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'note' => ['sometimes', 'nullable', 'string', 'max:1000'],
        ];
    }
}
