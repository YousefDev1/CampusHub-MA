<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdateServiceRequestRequest extends BaseFormRequest
{
    public function rules(): array
    {
        return [
            'payload' => ['sometimes', 'array'],
            'payload_json' => ['sometimes', 'array'],
            'notes' => ['sometimes', 'nullable', 'string', 'max:2000'],
        ];
    }
}
