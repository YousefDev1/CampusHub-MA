<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class StoreDepartmentRequest extends BaseFormRequest
{
    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'institution_id' => ['required', 'integer', 'exists:institutions,id'],
            'faculty_id' => ['required', 'integer', 'exists:faculties,id'],
            'name' => ['required', 'string', 'max:255'],
            'code' => ['required', 'string', 'max:64'],
            'is_active' => ['sometimes', 'boolean'],
        ];
    }
}
