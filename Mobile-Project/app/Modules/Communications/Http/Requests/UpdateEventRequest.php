<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Requests;

use App\Modules\Communications\Domain\Models\Event;
use App\Shared\Http\Requests\BaseFormRequest;
use Illuminate\Validation\Validator;

final class UpdateEventRequest extends BaseFormRequest
{
    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'title' => ['sometimes', 'required', 'string', 'max:255'],
            'description' => ['sometimes', 'nullable', 'string'],
            'location' => ['sometimes', 'nullable', 'string', 'max:255'],
            'starts_at' => ['sometimes', 'required', 'date'],
            'ends_at' => ['sometimes', 'required', 'date'],
            'capacity' => ['sometimes', 'nullable', 'integer', 'min:0'],
        ];
    }

    public function withValidator(Validator $validator): void
    {
        $validator->after(function (Validator $v): void {
            $eventParam = $this->route('event');
            $existing = null;
            if (is_string($eventParam)) {
                $existing = Event::query()
                    ->where('institution_id', $this->user()?->institution_id)
                    ->where(fn ($q) => $q->where('public_id', $eventParam)->orWhere('id', is_numeric($eventParam) ? (int) $eventParam : 0))
                    ->first();
            }

            $startsAt = $this->input('starts_at') ?? $existing?->starts_at?->toIso8601String();
            $endsAt = $this->input('ends_at') ?? $existing?->ends_at?->toIso8601String();

            if ($startsAt && $endsAt && strtotime((string) $endsAt) <= strtotime((string) $startsAt)) {
                $v->errors()->add('ends_at', 'The ends at field must be a date after starts at.');
            }

            if ($existing && $this->has('capacity') && $this->input('capacity') !== null) {
                $cap = (int) $this->input('capacity');
                if ($cap > 0 && $cap < (int) $existing->registered_count) {
                    $v->errors()->add('capacity', 'Capacity cannot be less than the current registered count.');
                }
            }
        });
    }
}
