<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdateRoomRequest extends BaseFormRequest
{
    /**
     * @return array<string, string>
     */
    protected function publicIdMap(): array
    {
        return [
            'campus_id' => 'campuses',
        ];
    }

    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'campus_id' => ['sometimes', 'nullable', 'integer', 'exists:campuses,id'],
            'building' => ['sometimes', 'required', 'string', 'max:64'],
            'code' => ['sometimes', 'required', 'string', 'max:64'],
            'capacity' => ['sometimes', 'required', 'integer', 'min:1'],
            'room_type' => ['sometimes', 'string', 'max:32'],
            'is_active' => ['sometimes', 'boolean'],
        ];
    }
}
