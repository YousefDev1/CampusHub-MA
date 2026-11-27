<?php

namespace App\Modules\Files\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;

class InitMediaUploadRequest extends FormRequest
{
    public function authorize(): bool
    {
        return true;
    }

    public function rules(): array
    {
        return [
            'filename' => ['required', 'string', 'max:255'],
            'mime_type' => ['required', 'string', 'max:127'],
            'size_bytes' => ['required', 'integer', 'min:1'],
            'category' => ['sometimes', 'string', 'in:users,avatars,profile,courses,assignments,assignment_submission,announcements,events,administrative-documents,community,support,general'],
            'owner_id' => ['sometimes', 'nullable', 'string', 'max:64'],
        ];
    }
}
