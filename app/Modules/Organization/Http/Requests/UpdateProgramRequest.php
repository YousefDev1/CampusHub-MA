<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdateProgramRequest extends BaseFormRequest
{
    /**
     * @return array<string, string>
     */
    protected function publicIdMap(): array
    {
        return [
            'department_id' => 'departments',
        ];
    }

    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'department_id' => ['sometimes', 'required', 'integer', 'exists:departments,id'],
            'name' => ['sometimes', 'required', 'string', 'max:255'],
            'code' => ['sometimes', 'required', 'string', 'max:64'],
            'degree_type' => ['sometimes', 'required', 'string', 'max:32'],
            'total_credits' => ['sometimes', 'required', 'numeric', 'min:0'],
            'is_active' => ['sometimes', 'boolean'],
        ];
    }
}
