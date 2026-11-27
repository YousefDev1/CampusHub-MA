<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

class SendMessageRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'body' => ['nullable', 'string', 'max:5000', 'required_without:media_ids'],
            'client_message_id' => ['nullable', 'string', 'max:128'],
            'message_type' => ['nullable', 'string', 'in:text,media,system'],
            'media_ids' => ['nullable', 'array', 'max:10'],
            'media_ids.*' => ['string', 'size:26'],
            'reply_to_message_id' => ['nullable', 'string'],
            'attachments' => ['nullable', 'array'],
        ];
    }
}
