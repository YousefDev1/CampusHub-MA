<?php

declare(strict_types=1);

namespace App\Modules\Community\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

class StorePostRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'group_id' => ['sometimes', 'nullable'],
            'content' => ['required', 'string', 'max:5000'],
            'visibility' => ['sometimes', 'nullable', 'string', 'in:public,group,followers'],
            'media_ids' => ['sometimes', 'nullable', 'array', 'max:10'],
            'media_ids.*' => ['string', 'max:64'],
        ];
    }
}
