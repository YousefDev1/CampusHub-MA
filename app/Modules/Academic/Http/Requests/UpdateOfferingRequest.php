<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UpdateOfferingRequest extends BaseFormRequest
{
    /**
     * @return array<string, string>
     */
    protected function publicIdMap(): array
    {
        return [
            'course_id' => 'courses',
            'term_id' => 'terms',
        ];
    }

    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'course_id' => ['sometimes', 'required', 'integer', 'exists:courses,id'],
            'term_id' => ['sometimes', 'required', 'integer', 'exists:terms,id'],
            'capacity' => ['sometimes', 'required', 'integer', 'min:1', 'max:65535'],
            'status' => ['sometimes', 'string', 'max:24'],
        ];
    }
}
