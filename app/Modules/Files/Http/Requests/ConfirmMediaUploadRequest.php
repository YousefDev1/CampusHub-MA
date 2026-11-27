<?php

namespace App\Modules\Files\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;

class ConfirmMediaUploadRequest extends FormRequest
{
    public function authorize(): bool
    {
        return true;
    }

    public function rules(): array
    {
        return [
            'media_id' => ['required', 'string', 'size:26'],
        ];
    }
}
