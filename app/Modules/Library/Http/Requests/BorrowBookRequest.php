<?php

declare(strict_types=1);

namespace App\Modules\Library\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

class BorrowBookRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'book_id' => ['required', 'string', 'size:26'],
            'due_at' => ['sometimes', 'nullable', 'date'],
        ];
    }
}
