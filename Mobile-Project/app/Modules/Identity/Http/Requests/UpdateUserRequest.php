<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdateUserRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'name' => ['sometimes', 'string', 'max:255'],
            'name_ar' => ['sometimes', 'nullable', 'string', 'max:120'],
            'phone' => ['sometimes', 'nullable', 'string', 'max:32'],
            'avatar_media_id' => ['sometimes', 'nullable', 'string', 'max:26'],
            'status' => ['sometimes', 'string', 'in:active,inactive,suspended,deactivated'],
        ];
    }
}
