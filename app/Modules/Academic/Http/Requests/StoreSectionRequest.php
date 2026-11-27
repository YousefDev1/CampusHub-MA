<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class StoreSectionRequest extends BaseFormRequest
{
    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'institution_id' => ['required', 'integer', 'exists:institutions,id'],
            'course_offering_id' => ['required', 'integer', 'exists:course_offerings,id'],
            'section_code' => ['required', 'string', 'max:16'],
            'capacity' => ['required', 'integer', 'min:1', 'max:65535'],
        ];
    }
}
