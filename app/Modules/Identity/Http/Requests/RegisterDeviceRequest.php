<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class RegisterDeviceRequest extends BaseFormRequest
{
    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'device_token' => ['required_without:device_uuid', 'string', 'max:512'],
            'device_uuid' => ['required_without:device_token', 'string', 'max:128'],
            'push_token' => ['sometimes', 'nullable', 'string', 'max:512'],
            'platform' => ['required', 'string', 'in:ios,android,web'],
            'device_name' => ['nullable', 'string', 'max:128'],
        ];
    }
}
