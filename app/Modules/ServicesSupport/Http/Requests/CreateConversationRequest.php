<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

class CreateConversationRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'type' => ['required', 'string', 'in:direct,group,department_support'],
            'recipient_id' => ['required_if:type,direct', 'nullable', 'string', 'size:26'],
            'title' => ['required_if:type,group', 'nullable', 'string', 'min:2', 'max:160'],
            'member_ids' => ['required_if:type,group', 'nullable', 'array', 'min:1', 'max:200'],
            'member_ids.*' => ['string', 'size:26'],
            'department_id' => ['required_if:type,department_support', 'nullable', 'string', 'size:26'],
        ];
    }
}
