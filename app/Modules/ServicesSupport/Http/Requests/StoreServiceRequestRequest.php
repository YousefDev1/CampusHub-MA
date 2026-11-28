<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

class StoreServiceRequestRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'service_catalogue_id' => ['required', 'string'],
            'title' => ['nullable', 'string', 'max:255'],
            'payload' => ['nullable', 'array'],
            'notes' => ['nullable', 'string', 'max:2000'],
            'media_ids' => ['nullable', 'array'],
            'media_ids.*' => ['string'],
        ];
    }
}
