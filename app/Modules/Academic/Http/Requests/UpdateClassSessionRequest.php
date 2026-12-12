<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;
use Illuminate\Validation\Validator;

final class UpdateClassSessionRequest extends BaseFormRequest
{
    /**
     * @return array<string, string>
     */
    protected function publicIdMap(): array
    {
        return [
            'course_section_id' => 'course_sections',
            'room_id' => 'rooms',
            'instructor_employee_id' => 'employees',
        ];
    }

    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'course_section_id' => ['sometimes', 'required', 'integer', 'exists:course_sections,id'],
            'room_id' => ['sometimes', 'nullable', 'integer', 'exists:rooms,id'],
            'instructor_employee_id' => ['sometimes', 'nullable', 'integer', 'exists:employees,id'],
            'day_of_week' => ['sometimes', 'required', 'integer', 'min:0', 'max:6'],
            'starts_at' => ['sometimes', 'required', 'date_format:H:i'],
            'ends_at' => ['sometimes', 'required', 'date_format:H:i'],
        ];
    }

    public function withValidator(Validator $validator): void
    {
        $validator->after(function (Validator $v): void {
            $session = $this->route('classSession') ?? $this->route('class_session');
            $startsAt = $this->input('starts_at') ?? ($session?->starts_at ? substr((string) $session->starts_at, 0, 5) : null);
            $endsAt = $this->input('ends_at') ?? ($session?->ends_at ? substr((string) $session->ends_at, 0, 5) : null);

            if ($startsAt && $endsAt && strcmp((string) $endsAt, (string) $startsAt) <= 0) {
                $v->errors()->add('ends_at', 'The ends at field must be a time after starts at.');
            }
        });
    }
}
