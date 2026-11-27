<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdatePrivacyRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'privacy_settings' => ['sometimes', 'array'],
        ];
    }
}
