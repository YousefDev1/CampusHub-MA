<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;
use Illuminate\Validation\Validator;

final class UpdateExamSessionRequest extends BaseFormRequest
{
    /**
     * @return array<string, string>
     */
    protected function publicIdMap(): array
    {
        return [
            'course_offering_id' => 'course_offerings',
            'room_id' => 'rooms',
        ];
    }

    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'course_offering_id' => ['sometimes', 'required', 'integer', 'exists:course_offerings,id'],
            'room_id' => ['sometimes', 'nullable', 'integer', 'exists:rooms,id'],
            'exam_type' => ['sometimes', 'required', 'string', 'max:24'],
            'starts_at' => ['sometimes', 'required', 'date'],
            'ends_at' => ['sometimes', 'required', 'date'],
        ];
    }

    public function withValidator(Validator $validator): void
    {
        $validator->after(function (Validator $v): void {
            $exam = $this->route('examSession') ?? $this->route('exam_session');
            $startsAt = $this->input('starts_at') ?? $exam?->starts_at?->toIso8601String();
            $endsAt = $this->input('ends_at') ?? $exam?->ends_at?->toIso8601String();

            if ($startsAt && $endsAt && strtotime((string) $endsAt) <= strtotime((string) $startsAt)) {
                $v->errors()->add('ends_at', 'The ends at field must be a date after starts at.');
            }
        });
    }
}
