<?php

declare(strict_types=1);

namespace App\Modules\Library\Application\Services;

use App\Modules\Library\Domain\Models\Book;
use App\Modules\Library\Domain\Models\BookCopy;
use App\Modules\Library\Domain\Models\BookLoan;
use Carbon\Carbon;
use Illuminate\Support\Facades\DB;
use Symfony\Component\HttpKernel\Exception\HttpException;

class LibraryLoanService
{
    public function borrowCopy(int $institutionId, int $bookId, int $userId, ?string $dueAt = null): BookLoan
    {
        return DB::transaction(function () use ($institutionId, $bookId, $userId, $dueAt): BookLoan {
            $book = Book::query()
                ->where('institution_id', $institutionId)
                ->whereKey($bookId)
                ->lockForUpdate()
                ->firstOrFail();

            $copy = BookCopy::withoutGlobalScopes()
                ->where('book_id', $book->id)
                ->where('status', 'available')
                ->lockForUpdate()
                ->first();

            if (! $copy) {
                throw new HttpException(409, 'No available copies of this book.');
            }

            $copy->update(['status' => 'borrowed']);

            if ((int) $book->available_copies > 0) {
                $book->decrement('available_copies');
            }

            $now = now();
            $maxDueAt = $now->copy()->addDays(30);
            $resolvedDueAt = $now->copy()->addDays(14);
            if ($dueAt !== null && trim($dueAt) !== '') {
                $parsed = Carbon::parse($dueAt);
                if ($parsed->greaterThan($now)) {
                    $resolvedDueAt = $parsed->greaterThan($maxDueAt) ? $maxDueAt : $parsed;
                }
            }

            return BookLoan::query()->create([
                'institution_id' => $institutionId,
                'book_copy_id' => $copy->id,
                'user_id' => $userId,
                'borrowed_at' => $now,
                'due_at' => $resolvedDueAt,
                'status' => 'active',
            ]);
        });
    }
}
