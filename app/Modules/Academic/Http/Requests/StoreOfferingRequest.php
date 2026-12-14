<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class StoreOfferingRequest extends BaseFormRequest
{
    /**
     * @return array<string, string>
     */
    protected function publicIdMap(): array
    {
        return [
            'institution_id' => 'institutions',
            'course_id' => 'courses',
            'term_id' => 'terms',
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
            'course_id' => ['required', 'integer', $this->scopedExists('courses')],
            'term_id' => ['required', 'integer', $this->scopedExists('terms')],
            'capacity' => ['required', 'integer', 'min:1', 'max:65535'],
            'status' => ['sometimes', 'string', 'max:24'],
        ];
    }
}
