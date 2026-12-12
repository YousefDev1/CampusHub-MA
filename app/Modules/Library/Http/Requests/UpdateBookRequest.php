<?php

declare(strict_types=1);

namespace App\Modules\Library\Http\Requests;

use App\Modules\Library\Domain\Models\Book;
use App\Shared\Http\Requests\BaseFormRequest;
use Illuminate\Validation\Validator;

final class UpdateBookRequest extends BaseFormRequest
{
    protected function prepareForValidation(): void
    {
        if (is_array($this->input('author_ids'))) {
            $this->merge([
                'author_ids' => array_map(static fn ($id): string => (string) $id, $this->input('author_ids')),
            ]);
        }
        parent::prepareForValidation();
    }

    /**
     * @return array<string, mixed>
     */
    public function rules(): array
    {
        return [
            'title' => ['sometimes', 'required', 'string', 'max:255'],
            'isbn' => ['sometimes', 'nullable', 'string', 'max:32'],
            'total_copies' => ['sometimes', 'required', 'integer', 'min:0', 'max:1000'],
            'available_copies' => ['sometimes', 'required', 'integer', 'min:0', 'max:1000'],
            'author_ids' => ['sometimes', 'array'],
            'author_ids.*' => ['string'],
        ];
    }

    public function withValidator(Validator $validator): void
    {
        $validator->after(function (Validator $v): void {
            $bookParam = $this->route('book');
            $existing = null;
            if (is_string($bookParam)) {
                $existing = Book::query()
                    ->where('institution_id', $this->user()?->institution_id)
                    ->where(fn ($q) => $q->where('public_id', $bookParam)->orWhere('id', is_numeric($bookParam) ? (int) $bookParam : 0))
                    ->first();
            }

            $total = $this->has('total_copies') ? (int) $this->input('total_copies') : ($existing?->total_copies ?? null);
            $available = $this->has('available_copies') ? (int) $this->input('available_copies') : ($existing?->available_copies ?? null);

            if ($total !== null && $available !== null && $available > $total) {
                $v->errors()->add('available_copies', 'Available copies cannot exceed total copies.');
            }
        });
    }
}
