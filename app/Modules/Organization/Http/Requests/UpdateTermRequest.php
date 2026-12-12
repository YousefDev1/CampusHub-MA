<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;
use Illuminate\Validation\Validator;

final class UpdateTermRequest extends BaseFormRequest
{
    /**
     * @return array<string, string>
     */
    protected function publicIdMap(): array
    {
        return [
            'academic_year_id' => 'academic_years',
        ];
    }

    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'academic_year_id' => ['sometimes', 'required', 'integer', 'exists:academic_years,id'],
            'name' => ['sometimes', 'required', 'string', 'max:255'],
            'code' => ['sometimes', 'required', 'string', 'max:64'],
            'starts_on' => ['sometimes', 'required', 'date'],
            'ends_on' => ['sometimes', 'required', 'date'],
            'registration_starts_at' => ['sometimes', 'nullable', 'date'],
            'registration_ends_at' => ['sometimes', 'nullable', 'date'],
            'add_drop_ends_at' => ['sometimes', 'nullable', 'date'],
            'is_current' => ['sometimes', 'boolean'],
        ];
    }

    public function withValidator(Validator $validator): void
    {
        $validator->after(function (Validator $v): void {
            $term = $this->route('term');
            $startsOn = $this->input('starts_on') ?? $term?->starts_on?->toDateString();
            $endsOn = $this->input('ends_on') ?? $term?->ends_on?->toDateString();

            if ($startsOn && $endsOn && strtotime((string) $endsOn) <= strtotime((string) $startsOn)) {
                $v->errors()->add('ends_on', 'The ends on field must be a date after starts on.');
            }

            $regStart = $this->has('registration_starts_at') ? $this->input('registration_starts_at') : $term?->registration_starts_at?->toIso8601String();
            $regEnd = $this->has('registration_ends_at') ? $this->input('registration_ends_at') : $term?->registration_ends_at?->toIso8601String();

            if ($regStart && $regEnd && strtotime((string) $regEnd) < strtotime((string) $regStart)) {
                $v->errors()->add('registration_ends_at', 'The registration ends at field must be after or equal to registration starts at.');
            }
        });
    }
}
