<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

class StoreAnnouncementRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'title' => ['required', 'string', 'max:255'],
            'body' => ['required', 'string'],
            'priority' => ['sometimes', 'string', 'in:low,normal,high,urgent'],
        ];
    }
}
