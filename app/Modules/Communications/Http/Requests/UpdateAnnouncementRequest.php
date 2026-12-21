<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdateAnnouncementRequest extends BaseFormRequest
{
    protected function publicIdMap(): array
    {
        return [
            'course_offering_id' => 'course_offerings',
        ];
    }

    public function rules(): array
    {
        return [
            'title' => ['sometimes', 'string', 'min:2', 'max:255'],
            'title_ar' => ['sometimes', 'nullable', 'string', 'max:255'],
            'body' => ['sometimes', 'string', 'min:2'],
            'body_ar' => ['sometimes', 'nullable', 'string'],
            'priority' => ['sometimes', 'string', 'in:low,normal,high,urgent'],
            'scope' => ['sometimes', 'nullable', 'string', 'in:institution,university,faculty,department,course'],
            'course_offering_id' => ['sometimes', 'nullable', 'integer', 'exists:course_offerings,id'],
            'is_pinned' => ['sometimes', 'boolean'],
        ];
    }
}
