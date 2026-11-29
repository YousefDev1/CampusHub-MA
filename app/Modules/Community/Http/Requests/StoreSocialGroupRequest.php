<?php

declare(strict_types=1);

namespace App\Modules\Community\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class StoreSocialGroupRequest extends BaseFormRequest
{
    public function rules(): array
    {
        return [
            'name' => ['required', 'string', 'max:255'],
            'type' => ['sometimes', 'string', 'in:group,club'],
            'is_private' => ['nullable', 'boolean'],
        ];
    }
}
