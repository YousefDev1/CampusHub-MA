<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

class SubmitAssignmentRequest extends BaseFormRequest
{
    /**
     * @return array<string, string>
     */
    protected function publicIdMap(): array
    {
        return [
            'student_id' => 'students',
            'attachment_media_id' => 'media_files',
        ];
    }

    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'student_id' => ['required', 'integer', 'exists:students,id'],
            'content' => ['nullable', 'string'],
            'attachment_media_id' => ['nullable', 'integer', 'exists:media_files,id'],
        ];
    }
}
