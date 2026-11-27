<?php

declare(strict_types=1);

namespace App\Shared\Http\Requests;

use Illuminate\Foundation\Http\FormRequest;

/**
 * Base form request for API endpoints.
 */
abstract class BaseFormRequest extends FormRequest
{
    public function authorize(): bool
    {
        return true;
    }
}
