<?php

declare(strict_types=1);

namespace App\Modules\Community\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;
use Illuminate\Validation\Validator;

final class StoreGroupPostRequest extends BaseFormRequest
{
    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'content' => ['sometimes', 'nullable', 'string', 'max:10000'],
            'body' => ['sometimes', 'nullable', 'string', 'max:10000'],
            'visibility' => ['sometimes', 'nullable', 'string', 'in:public,group,followers'],
            'media_ids' => ['sometimes', 'nullable', 'array', 'max:10'],
            'media_ids.*' => ['string', 'max:64'],
        ];
    }

    public function withValidator(Validator $validator): void
    {
        $validator->after(function (Validator $v): void {
            if (trim((string) ($this->input('content') ?? $this->input('body') ?? '')) === '') {
                $v->errors()->add('content', 'The content field is required.');
            }
        });
    }
}
