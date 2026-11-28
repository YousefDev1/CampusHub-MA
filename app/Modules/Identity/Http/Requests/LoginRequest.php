<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;
use Illuminate\Validation\Validator;

final class LoginRequest extends BaseFormRequest
{
    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'identifier' => ['sometimes', 'nullable', 'string', 'max:255'],
            'user_code' => ['sometimes', 'nullable', 'string', 'max:255'],
            'email' => ['sometimes', 'nullable', 'string', 'email', 'max:255'],
            'password' => ['required', 'string'],
            'device_name' => ['nullable', 'string', 'max:128'],
            'device_id' => ['nullable', 'string', 'max:128'],
            'totp_code' => ['sometimes', 'nullable', 'string', 'max:12'],
            'code' => ['sometimes', 'nullable', 'string', 'max:12'],
        ];
    }

    public function withValidator(Validator $validator): void
    {
        $validator->after(function (Validator $v): void {
            if (
                empty(trim((string) $this->input('identifier', '')))
                && empty(trim((string) $this->input('user_code', '')))
                && empty(trim((string) $this->input('email', '')))
            ) {
                $v->errors()->add('identifier', 'The user_code, email, or identifier field is required.');
            }
        });
    }
}
