<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;
use Illuminate\Validation\Validator;

final class UpdateAcademicYearRequest extends BaseFormRequest
{
    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'name' => ['sometimes', 'required', 'string', 'max:255'],
            'starts_on' => ['sometimes', 'required', 'date'],
            'ends_on' => ['sometimes', 'required', 'date'],
            'is_current' => ['sometimes', 'boolean'],
        ];
    }

    public function withValidator(Validator $validator): void
    {
        $validator->after(function (Validator $v): void {
            $academicYear = $this->route('academic_year');
            $startsOn = $this->input('starts_on') ?? $academicYear?->starts_on?->toDateString();
            $endsOn = $this->input('ends_on') ?? $academicYear?->ends_on?->toDateString();

            if ($startsOn && $endsOn && strtotime((string) $endsOn) <= strtotime((string) $startsOn)) {
                $v->errors()->add('ends_on', 'The ends on field must be a date after starts on.');
            }
        });
    }
}
