<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class AssignRoleRequest extends BaseFormRequest
{
    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'role_slug' => ['required', 'string', 'exists:roles,slug'],
            'institution_id' => ['nullable', 'integer', 'exists:institutions,id'],
            'campus_id' => ['nullable', 'integer', 'exists:campuses,id'],
        ];
    }
}
