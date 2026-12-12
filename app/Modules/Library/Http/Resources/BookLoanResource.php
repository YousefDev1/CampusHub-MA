<?php

declare(strict_types=1);

namespace App\Modules\Library\Http\Resources;

use App\Shared\Http\Resources\BaseResource;
use Illuminate\Http\Request;

class BookLoanResource extends BaseResource
{
    /**
     * @return array<string, mixed>
     */
    public function toArray(Request $request): array
    {
        $copy = $this->resource->relationLoaded('bookCopy') ? $this->bookCopy : null;
        $book = ($copy && $copy->relationLoaded('book')) ? $copy->book : null;

        return [
            'id' => $this->public_id,
            'book_id' => $book?->public_id,
            'book_title' => $book?->title,
            'book_isbn' => $book?->isbn,
            'book_copy_id' => $this->book_copy_id,
            'borrower_id' => $this->user_id,
            'user_id' => $this->user_id,
            'status' => $this->status,
            'borrowed_at' => $this->formatTimestamp($this->borrowed_at),
            'due_at' => $this->formatTimestamp($this->due_at),
            'returned_at' => $this->formatTimestamp($this->returned_at),
            'created_at' => $this->formatTimestamp($this->created_at),
        ];
    }
}
