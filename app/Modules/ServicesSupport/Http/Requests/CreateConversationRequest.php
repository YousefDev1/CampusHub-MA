<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

class CreateConversationRequest extends BaseFormRequest
{
    protected function prepareForValidation(): void
    {
        $merge = [];
        if (! $this->has('recipient_id') && $this->has('recipient_user_code')) {
            $merge['recipient_id'] = (string) $this->input('recipient_user_code');
        } elseif ($this->has('recipient_id') && $this->input('recipient_id') !== null) {
            $merge['recipient_id'] = (string) $this->input('recipient_id');
        }

        $rawMembers = $this->input('member_ids') ?? $this->input('member_user_codes');
        if (is_array($rawMembers)) {
            $merge['member_ids'] = array_values(array_map(static fn ($m): string => trim((string) $m), $rawMembers));
        }

        if ($merge !== []) {
            $this->merge($merge);
        }

        parent::prepareForValidation();
    }

    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'type' => ['required', 'string', 'in:direct,group,department_support'],
            'recipient_id' => ['required_if:type,direct', 'nullable', 'string', 'min:1', 'max:255'],
            'title' => ['required_if:type,group', 'nullable', 'string', 'min:2', 'max:160'],
            'member_ids' => ['required_if:type,group', 'nullable', 'array', 'min:1', 'max:200'],
            'member_ids.*' => ['string', 'min:1', 'max:255'],
            'department_id' => ['required_if:type,department_support', 'nullable', 'string', 'min:1', 'max:64'],
        ];
    }
}
