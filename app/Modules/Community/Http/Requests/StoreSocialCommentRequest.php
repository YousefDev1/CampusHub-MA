<?php

declare(strict_types=1);

namespace App\Modules\Community\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class StoreSocialCommentRequest extends BaseFormRequest
{
    public function rules(): array
    {
        return [
            'body' => ['required', 'string', 'max:2000'],
        ];
    }
}
