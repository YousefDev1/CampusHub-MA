<?php

declare(strict_types=1);

namespace App\Modules\Library\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class StoreBookRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'title' => ['required', 'string', 'max:255'],
            'isbn' => ['sometimes', 'nullable', 'string', 'max:32'],
            'total_copies' => ['sometimes', 'integer', 'min:1', 'max:1000'],
            'available_copies' => ['sometimes', 'integer', 'min:0', 'lte:total_copies'],
            'author_ids' => ['sometimes', 'array'],
            'author_ids.*' => ['string'],
        ];
    }
}
