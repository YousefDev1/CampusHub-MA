<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdateServiceCatalogueRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'name' => ['sometimes', 'required', 'string', 'max:255'],
            'code' => ['sometimes', 'required', 'string', 'max:64'],
            'fee_amount' => ['sometimes', 'numeric', 'min:0'],
            'is_active' => ['sometimes', 'boolean'],
        ];
    }
}
