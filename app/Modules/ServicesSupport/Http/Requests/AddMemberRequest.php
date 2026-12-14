<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

class AddMemberRequest extends BaseFormRequest
{
    protected function prepareForValidation(): void
    {
        if (! $this->has('user_id') && $this->has('user_code')) {
            $this->merge(['user_id' => trim((string) $this->input('user_code'))]);
        } elseif ($this->has('user_id') && $this->input('user_id') !== null) {
            $this->merge(['user_id' => trim((string) $this->input('user_id'))]);
        }

        parent::prepareForValidation();
    }

    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'user_id' => ['required', 'string', 'min:1', 'max:255'],
        ];
    }
}
