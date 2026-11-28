<?php

declare(strict_types=1);

namespace App\Modules\Platform\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class StoreAuditLogRequest extends BaseFormRequest
{
    public function rules(): array
    {
        return [
            'action' => ['required', 'string', 'max:128', 'regex:/^(client|app|ui|user)\.[a-z0-9_.-]+$/i'],
            'subject_type' => ['nullable', 'string', 'max:128'],
            'subject_id' => ['nullable', 'string', 'max:64'],
            'metadata' => ['nullable', 'array'],
        ];
    }
}
