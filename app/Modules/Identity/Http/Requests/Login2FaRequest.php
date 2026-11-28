<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;
use Illuminate\Validation\Validator;

final class Login2FaRequest extends BaseFormRequest
{
    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'challenge_token' => ['sometimes', 'nullable', 'string', 'max:128'],
            'temp_token' => ['sometimes', 'nullable', 'string', 'max:128'],
            'code' => ['required', 'string', 'max:12'],
            'device_id' => ['nullable', 'string', 'max:128'],
            'device_name' => ['nullable', 'string', 'max:128'],
        ];
    }

    public function withValidator(Validator $validator): void
    {
        $validator->after(function (Validator $v): void {
            if (empty($this->input('challenge_token')) && empty($this->input('temp_token'))) {
                $v->errors()->add('challenge_token', 'The challenge_token field is required.');
            }
        });
    }
}
