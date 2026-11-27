<?php

declare(strict_types=1);

namespace App\Modules\Library\Application\Services;

use App\Modules\Library\Domain\Models\Book;
use App\Modules\Library\Domain\Models\BookCopy;
use App\Modules\Library\Domain\Models\BookLoan;
use Illuminate\Support\Facades\DB;
use InvalidArgumentException;

class LibraryLoanService
{
    public function borrowCopy(int $institutionId, int $bookCopyId, int $userId): BookLoan
    {
        return DB::transaction(function () use ($institutionId, $bookCopyId, $userId): BookLoan {
            $copy = BookCopy::query()
                ->whereKey($bookCopyId)
                ->lockForUpdate()
                ->firstOrFail();

            if ($copy->status !== 'available') {
                throw new InvalidArgumentException('Book copy is not available for borrowing.');
            }

            $copy->update(['status' => 'borrowed']);

            Book::query()
                ->where('institution_id', $institutionId)
                ->whereKey($copy->book_id)
                ->lockForUpdate()
                ->decrement('available_copies');

            return BookLoan::query()->create([
                'institution_id' => $institutionId,
                'book_copy_id' => $copy->id,
                'book_id' => $copy->book_id,
                'user_id' => $userId,
                'borrowed_at' => now(),
                'due_at' => now()->addDays(14),
                'status' => 'active',
            ]);
        });
    }
}
