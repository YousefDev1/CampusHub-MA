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
            'media_id' => ['required_without:media_public_id', 'string', 'size:26'],
            'media_public_id' => ['required_without:media_id', 'string', 'size:26'],
        ];
    }
}
