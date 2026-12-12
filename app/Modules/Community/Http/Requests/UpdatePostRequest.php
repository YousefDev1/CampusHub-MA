<?php

declare(strict_types=1);

namespace App\Modules\Community\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdatePostRequest extends BaseFormRequest
{
    protected function prepareForValidation(): void
    {
        if (! $this->has('content') && $this->has('body')) {
            $this->merge(['content' => $this->input('body')]);
        }
        parent::prepareForValidation();
    }

    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'content' => ['sometimes', 'required', 'string', 'max:5000'],
            'status' => ['sometimes', 'string', 'in:published,hidden,archived'],
        ];
    }
}
