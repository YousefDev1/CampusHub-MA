<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class StoreCourseMaterialRequest extends BaseFormRequest
{
    public function rules(): array
    {
        return [
            'title' => ['required', 'string', 'min:2', 'max:255'],
            'course_offering_id' => ['sometimes', 'nullable'],
            'media_file_id' => ['nullable', 'required_without:external_url'],
            'external_url' => ['nullable', 'url', 'max:2048', 'required_without:media_file_id'],
            'is_published' => ['sometimes', 'boolean'],
        ];
    }
}
