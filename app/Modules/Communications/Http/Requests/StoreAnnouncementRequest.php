<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

class StoreAnnouncementRequest extends BaseFormRequest
{
    protected function publicIdMap(): array
    {
        return [
            'course_offering_id' => 'course_offerings',
            'faculty_id' => 'faculties',
            'department_id' => 'departments',
        ];
    }

    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'title' => ['required', 'string', 'min:2', 'max:255'],
            'title_ar' => ['sometimes', 'nullable', 'string', 'max:255'],
            'body' => ['required', 'string', 'min:2'],
            'body_ar' => ['sometimes', 'nullable', 'string'],
            'priority' => ['sometimes', 'string', 'in:low,normal,high,urgent'],
            'scope' => ['sometimes', 'nullable', 'string', 'in:institution,university,faculty,department,course'],
            'course_offering_id' => ['sometimes', 'nullable', 'integer', 'exists:course_offerings,id'],
            'faculty_id' => ['sometimes', 'nullable', 'integer', 'exists:faculties,id'],
            'department_id' => ['sometimes', 'nullable', 'integer', 'exists:departments,id'],
        ];
    }
}
