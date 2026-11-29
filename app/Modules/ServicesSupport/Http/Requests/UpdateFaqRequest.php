<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdateFaqRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'category' => ['sometimes', 'string', 'max:64'],
            'question' => ['sometimes', 'string', 'max:500'],
            'answer' => ['sometimes', 'string'],
            'display_order' => ['sometimes', 'integer', 'min:0'],
            'is_published' => ['sometimes', 'boolean'],
        ];
    }
}
