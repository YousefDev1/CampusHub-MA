<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdateAssignmentRequest extends BaseFormRequest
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
            'course_offering_id' => ['sometimes', 'required', 'integer', $this->scopedExists('course_offerings')],
            'title' => ['sometimes', 'required', 'string', 'max:200'],
            'description' => ['sometimes', 'nullable', 'string'],
            'max_score' => ['sometimes', 'required', 'numeric', 'min:0.01'],
            'weight' => ['sometimes', 'numeric', 'min:0', 'max:100'],
            'due_at' => ['sometimes', 'nullable', 'date'],
            'is_published' => ['sometimes', 'boolean'],
        ];
    }
}
