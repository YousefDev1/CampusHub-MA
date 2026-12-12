<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;
use Illuminate\Validation\Validator;

final class UpdateCourseSectionRequest extends BaseFormRequest
{
    /**
     * @return array<string, string>
     */
    protected function publicIdMap(): array
    {
        return [
            'course_offering_id' => 'course_offerings',
        ];
    }

    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'course_offering_id' => ['sometimes', 'required', 'integer', 'exists:course_offerings,id'],
            'section_code' => ['sometimes', 'required', 'string', 'max:32'],
            'capacity' => ['sometimes', 'required', 'integer', 'min:1', 'max:65535'],
        ];
    }

    public function withValidator(Validator $validator): void
    {
        $validator->after(function (Validator $v): void {
            $section = $this->route('courseSection') ?? $this->route('course_section');
            if ($section && $this->has('capacity') && (int) $this->input('capacity') < (int) $section->enrolled_count) {
                $v->errors()->add('capacity', 'Capacity cannot be less than the current enrolled count.');
            }
        });
    }
}
