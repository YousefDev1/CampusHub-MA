<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdateCourseRequest extends BaseFormRequest
{
    /**
     * @return array<string, string>
     */
    protected function publicIdMap(): array
    {
        return [
            'department_id' => 'departments',
        ];
    }

    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'department_id' => ['sometimes', 'required', 'integer', 'exists:departments,id'],
            'code' => ['sometimes', 'required', 'string', 'max:64'],
            'title' => ['sometimes', 'required', 'string', 'max:255'],
            'credits' => ['sometimes', 'required', 'numeric', 'min:0', 'max:99.99'],
            'is_active' => ['sometimes', 'boolean'],
        ];
    }
}
