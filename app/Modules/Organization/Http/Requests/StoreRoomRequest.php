<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class StoreRoomRequest extends BaseFormRequest
{
    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'institution_id' => ['required', 'integer', 'exists:institutions,id'],
            'campus_id' => ['nullable', 'integer', 'exists:campuses,id'],
            'building' => ['required', 'string', 'max:64'],
            'code' => ['required', 'string', 'max:64'],
            'capacity' => ['required', 'integer', 'min:1'],
            'room_type' => ['sometimes', 'string', 'max:32'],
            'is_active' => ['sometimes', 'boolean'],
        ];
    }
}
