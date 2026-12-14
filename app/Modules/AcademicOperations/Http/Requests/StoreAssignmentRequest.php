<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

class StoreAssignmentRequest extends BaseFormRequest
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
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'course_offering_id' => ['required', 'integer', $this->scopedExists('course_offerings')],
            'title' => ['required', 'string', 'max:200'],
            'description' => ['nullable', 'string'],
            'max_score' => ['required', 'numeric', 'min:0.01'],
            'weight' => ['sometimes', 'nullable', 'numeric', 'min:0', 'max:100'],
            'due_at' => ['nullable', 'date'],
            'is_published' => ['sometimes', 'boolean'],
        ];
    }
}
