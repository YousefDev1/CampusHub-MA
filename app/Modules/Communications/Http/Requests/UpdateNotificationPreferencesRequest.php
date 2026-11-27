<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

class UpdateNotificationPreferencesRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'channel' => ['sometimes', 'string', 'max:32'],
            'category' => ['sometimes', 'string', 'max:64'],
            'is_enabled' => ['sometimes', 'boolean'],
            'push_enabled' => ['sometimes', 'boolean'],
            'email_enabled' => ['sometimes', 'boolean'],
            'sms_enabled' => ['sometimes', 'boolean'],
            'quiet_hours_start' => ['nullable', 'string', 'max:8'],
            'quiet_hours_end' => ['nullable', 'string', 'max:8'],
        ];
    }
}
