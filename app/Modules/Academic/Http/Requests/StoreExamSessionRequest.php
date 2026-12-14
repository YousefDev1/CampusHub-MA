<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class StoreExamSessionRequest extends BaseFormRequest
{
    /**
     * @return array<string, string>
     */
    protected function publicIdMap(): array
    {
        return [
            'institution_id' => 'institutions',
            'course_offering_id' => 'course_offerings',
            'room_id' => 'rooms',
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
            'course_offering_id' => ['required', 'integer', $this->scopedExists('course_offerings')],
            'room_id' => ['nullable', 'integer', $this->scopedExists('rooms')],
            'exam_type' => ['required', 'string', 'max:24'],
            'starts_at' => ['required', 'date'],
            'ends_at' => ['required', 'date', 'after:starts_at'],
        ];
    }
}
