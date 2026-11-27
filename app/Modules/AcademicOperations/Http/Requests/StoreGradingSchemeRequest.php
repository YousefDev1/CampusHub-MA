<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

class StoreGradingSchemeRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'institution_id' => ['required', 'integer', 'exists:institutions,id'],
            'name' => ['required', 'string', 'max:120'],
            'description' => ['nullable', 'string', 'max:500'],
            'is_default' => ['sometimes', 'boolean'],
            'scale' => ['required', 'array', 'min:1'],
            'scale.*.letter' => ['required', 'string', 'max:10'],
            'scale.*.min_score' => ['required', 'numeric', 'min:0', 'max:100'],
            'scale.*.max_score' => ['required', 'numeric', 'min:0', 'max:100'],
            'scale.*.grade_points' => ['required', 'numeric', 'min:0', 'max:10'],
        ];
    }
}
