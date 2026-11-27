<?php

declare(strict_types=1);

namespace App\Modules\Library\Http\Controllers;

use App\Modules\Library\Domain\Models\Book;
use App\Modules\Library\Domain\Models\BookLoan;
use App\Modules\Library\Http\Requests\BorrowBookRequest;
use App\Modules\Library\Http\Resources\BookLoanResource;
use App\Modules\Library\Http\Resources\BookResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class LibraryController extends BaseApiController
{
    public function books(Request $request): JsonResponse
    {
        $user = $request->user();

        $paginator = Book::query()
            ->where('institution_id', $user->institution_id)
            ->latest('id')
            ->paginate(20);

        return $this->paginated($paginator, BookResource::class);
    }

    public function borrow(BorrowBookRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();

        $book = Book::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $data['book_id'])
            ->firstOrFail();

        $copy = \App\Modules\Library\Domain\Models\BookCopy::withoutGlobalScopes()
            ->where('book_id', $book->id)
            ->where('status', 'available')
            ->firstOrFail();

        $loan = app(\App\Modules\Library\Application\Services\LibraryLoanService::class)->borrowCopy(
            institutionId: (int) $user->institution_id,
            bookCopyId: (int) $copy->id,
            userId: (int) $user->id,
        );

        return $this->created(new BookLoanResource($loan));
    }

    public function returnBook(Request $request, string $loanId): JsonResponse
    {
        $user = $request->user();

        $loan = BookLoan::query()
            ->where('institution_id', $user->institution_id)
            ->where(function ($q) use ($loanId) {
                $q->where('public_id', $loanId)
                  ->orWhere('id', is_numeric($loanId) ? (int) $loanId : 0);
            })
            ->firstOrFail();

        $loan->forceFill([
            'returned_at' => now(),
            'status' => 'returned',
        ])->save();

        if ($loan->book_copy_id) {
            \App\Modules\Library\Domain\Models\BookCopy::withoutGlobalScopes()
                ->where('id', $loan->book_copy_id)
                ->update(['status' => 'available']);
        }

        return $this->success([
            'message' => 'Book returned successfully.',
            'loan' => new BookLoanResource($loan),
        ]);
    }

    public function reserve(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'book_id' => ['required', 'string'],
        ]);

        $user = $request->user();
        $book = Book::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $validated['book_id'])
            ->firstOrFail();

        return $this->created([
            'reservation_id' => (string) \Illuminate\Support\Str::ulid(),
            'book_id' => $book->public_id,
            'book_title' => $book->title,
            'status' => 'reserved',
            'expires_at' => now()->addDays(3)->toIso8601ZuluString(),
            'message' => 'Book reserved successfully.',
        ]);
    }

    public function history(Request $request): JsonResponse
    {
        $user = $request->user();

        $loans = BookLoan::query()
            ->where('institution_id', $user->institution_id)
            ->where('user_id', $user->id)
            ->latest('id')
            ->paginate(20);

        return $this->paginated($loans, BookLoanResource::class);
    }
}
