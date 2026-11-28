<?php

namespace App\Modules\Files\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;
use Illuminate\Validation\Rule;

class InitMediaUploadRequest extends FormRequest
{
    /** Allowed file extensions (executables/scripts are never accepted). */
    public const ALLOWED_EXTENSIONS = [
        'pdf', 'doc', 'docx', 'ppt', 'pptx', 'xls', 'xlsx', 'txt', 'csv', 'rtf', 'odt',
        'png', 'jpg', 'jpeg', 'gif', 'webp', 'heic', 'zip', 'mp4', 'mov', 'mp3', 'm4a', 'wav',
    ];

    /** Maximum upload size: 50 MB. */
    public const MAX_BYTES = 52428800;

    public function authorize(): bool
    {
        return $this->user() !== null;
    }

    public function rules(): array
    {
        return [
            'filename' => [
                'required', 'string', 'max:255',
                function (string $attribute, mixed $value, \Closure $fail): void {
                    $ext = strtolower(pathinfo((string) $value, PATHINFO_EXTENSION));
                    if ($ext === '' || ! in_array($ext, self::ALLOWED_EXTENSIONS, true)) {
                        $fail('The file type is not allowed.');
                    }
                    if (preg_match('/[\\\\\/\x00]|\.\./', (string) $value)) {
                        $fail('The filename is invalid.');
                    }
                },
            ],
            'mime_type' => ['required', 'string', 'max:127', 'regex:/^[a-z0-9.+-]+\/[a-z0-9.+-]+$/i'],
            'size_bytes' => ['required', 'integer', 'min:1', 'max:'.self::MAX_BYTES],
            'category' => ['sometimes', 'string', Rule::in(['users', 'avatars', 'profile', 'courses', 'assignments', 'assignment_submission', 'announcements', 'events', 'administrative-documents', 'community', 'support', 'general'])],
            'owner_id' => ['sometimes', 'nullable', 'string', 'max:64', 'regex:/^[A-Za-z0-9_-]+$/'],
        ];
    }
}
