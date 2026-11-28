<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class StoreFacultyRequest extends BaseFormRequest
{
    /**
     * @return array<string, string>
     */
    protected function publicIdMap(): array
    {
        return [
            'institution_id' => 'institutions',
            'campus_id' => 'campuses',
        ];
    }

    protected function prepareForValidation(): void
    {
        if (! $this->has('institution_id') && $this->user()?->institution_id) {
            $this->merge(['institution_id' => (int) $this->user()->institution_id]);
        }
        parent::prepareForValidation();
    }

    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'institution_id' => ['required', 'integer', 'exists:institutions,id'],
            'campus_id' => ['nullable', 'integer', 'exists:campuses,id'],
            'name' => ['required', 'string', 'max:255'],
            'code' => ['required', 'string', 'max:64'],
            'is_active' => ['sometimes', 'boolean'],
        ];
    }
}
