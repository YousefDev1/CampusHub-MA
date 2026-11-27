<?php

namespace App\Modules\Search\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;

class SearchRequest extends FormRequest
{
    public function authorize(): bool
    {
        return true;
    }

    public function rules(): array
    {
        return [
            'q' => ['required', 'string', 'min:1', 'max:200'],
            'type' => ['sometimes', 'string', 'max:50'],
            'limit' => ['sometimes', 'integer', 'min:1', 'max:50'],
        ];
    }
}
