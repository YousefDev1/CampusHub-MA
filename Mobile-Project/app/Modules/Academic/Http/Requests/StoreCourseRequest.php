<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;
use Illuminate\Validation\Rule;

final class StoreCourseRequest extends BaseFormRequest
{
    /**
     * @return array<string, string>
     */
    protected function publicIdMap(): array
    {
        return [
            'institution_id' => 'institutions',
            'department_id' => 'departments',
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
     * @return array<string, array<int, mixed>>
     */
    public function rules(): array
    {
        return [
            'institution_id' => ['required', 'integer', 'exists:institutions,id'],
            'department_id' => ['required', 'integer', $this->scopedExists('departments')],
            'code' => [
                'required',
                'string',
                'min:2',
                'max:64',
                Rule::unique('courses', 'code')->where('institution_id', $this->input('institution_id')),
            ],
            'title' => ['required', 'string', 'min:2', 'max:255'],
            'credits' => ['required', 'numeric', 'min:1', 'max:12'],
            'is_active' => ['sometimes', 'boolean'],
        ];
    }
}
