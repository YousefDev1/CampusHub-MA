<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class StoreInstitutionRequest extends BaseFormRequest
{
    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'name' => ['required', 'string', 'max:255'],
            'code' => ['required', 'string', 'max:64', 'unique:institutions,code'],
            'timezone' => ['nullable', 'string', 'max:64'],
            'default_locale' => ['nullable', 'string', 'max:16'],
            'settings_json' => ['nullable', 'array'],
        ];
    }
}
