<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Requests;

use App\Shared\Http\Requests\BaseFormRequest;

final class UploadServiceDocumentRequest extends BaseFormRequest
{
    public function rules(): array
    {
        return [
            'media_file_id' => ['required'],
        ];
    }
}
