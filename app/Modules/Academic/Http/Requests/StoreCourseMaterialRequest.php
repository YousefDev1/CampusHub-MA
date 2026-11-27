<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class StoreCourseMaterialRequest extends BaseFormRequest
{
    public function rules(): array
    {
        return [
            'title' => ['required', 'string', 'max:255'],
            'course_offering_id' => ['sometimes', 'nullable'],
            'media_file_id' => ['sometimes', 'nullable'],
            'is_published' => ['sometimes', 'boolean'],
        ];
    }
}
