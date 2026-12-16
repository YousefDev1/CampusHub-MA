<?php

declare(strict_types=1);

namespace App\Modules\Library\Http\Controllers;

use App\Modules\Library\Application\Services\LibraryLoanService;
use App\Modules\Library\Domain\Models\Author;
use App\Modules\Library\Domain\Models\Book;
use App\Modules\Library\Domain\Models\BookCopy;
use App\Modules\Library\Domain\Models\BookLoan;
use App\Modules\Library\Domain\Models\BookReservation;
use App\Modules\Library\Http\Requests\BorrowBookRequest;
use App\Modules\Library\Http\Requests\ReserveBookRequest;
use App\Modules\Library\Http\Requests\ReturnBookRequest;
use App\Modules\Library\Http\Requests\StoreBookRequest;
use App\Modules\Library\Http\Requests\UpdateBookRequest;
use App\Modules\Library\Http\Resources\BookLoanResource;
use App\Modules\Library\Http\Resources\BookResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Database\QueryException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

class LibraryController extends BaseApiController
{
    public function books(Request $request): JsonResponse
    {
        $user = $request->user();

        $query = Book::query()
            ->with('authors')
            ->where('institution_id', $user->institution_id);

        if ($request->filled('search')) {
            $term = '%' . str_replace(['%', '_'], ['\\%', '\\_'], (string) $request->query('search')) . '%';
            $query->where(fn ($q) => $q->where('title', 'like', $term)->orWhere('isbn', 'like', $term));
        }

        $perPage = min(max((int) $request->integer('per_page', 20), 1), 100);
        $paginator = $query->latest('id')->paginate($perPage);

        return $this->paginated($paginator, BookResource::class);
    }

    public function showBook(Request $request, string $book): JsonResponse
    {
        $user = $request->user();
        $model = Book::query()
            ->with('authors')
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $book)
            ->firstOrFail();

        return $this->success(new BookResource($model));
    }

    public function storeBook(StoreBookRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();
        $totalCopies = (int) ($data['total_copies'] ?? 1);
        $availableCopies = array_key_exists('available_copies', $data)
            ? (int) $data['available_copies']
            : $totalCopies;

        $book = DB::transaction(function () use ($user, $data, $totalCopies, $availableCopies): Book {
            $book = Book::query()->create([
                'institution_id' => $user->institution_id,
                'title' => $data['title'],
                'isbn' => $data['isbn'] ?? null,
                'total_copies' => $totalCopies,
                'available_copies' => $availableCopies,
            ]);

            if (! empty($data['author_ids'])) {
                $authorIdsInput = $data['author_ids'];
                $numericAuthorIds = array_values(array_filter(
                    $authorIdsInput,
                    static fn ($id): bool => is_int($id) || (is_string($id) && ctype_digit($id))
                ));
                $authorIds = Author::query()
                    ->where(function ($q) use ($authorIdsInput, $numericAuthorIds): void {
                        $q->whereIn('public_id', $authorIdsInput);
                        if ($numericAuthorIds !== []) {
                            $q->orWhereIn('id', array_map('intval', $numericAuthorIds));
                        }
                    })
                    ->pluck('id')
                    ->all();
                $book->authors()->sync($authorIds);
            }

            for ($i = 1; $i <= $totalCopies; $i++) {
                BookCopy::query()->create([
                    'book_id' => $book->id,
                    'barcode' => 'BC-'.strtoupper(Str::random(10))."-{$i}",
                    'status' => $i <= $availableCopies ? 'available' : 'borrowed',
                ]);
            }

            return $book->load('authors');
        });

        return $this->created(new BookResource($book));
    }

    public function updateBook(UpdateBookRequest $request, string $book): JsonResponse
    {
        $user = $request->user();
        $model = Book::query()
            ->where('institution_id', $user->institution_id)
            ->where(fn ($q) => $q->where('public_id', $book)->orWhere('id', is_numeric($book) ? (int) $book : 0))
            ->firstOrFail();

        $data = $request->validated();
        $authorIdsInput = $data['author_ids'] ?? null;
        unset($data['author_ids']);

        DB::transaction(function () use ($model, $data, $authorIdsInput): void {
            $model->fill($data)->save();

            if (array_key_exists('total_copies', $data)) {
                $targetTotal = max(0, (int) $data['total_copies']);
                $existingCount = BookCopy::withoutGlobalScopes()->where('book_id', $model->id)->count();

                if ($targetTotal > $existingCount) {
                    $toAdd = $targetTotal - $existingCount;
                    for ($i = 1; $i <= $toAdd; $i++) {
                        BookCopy::query()->create([
                            'book_id' => $model->id,
                            'barcode' => 'BC-'.strtoupper(Str::random(10)).'-'.($existingCount + $i),
                            'status' => 'available',
                        ]);
                    }
                } elseif ($targetTotal < $existingCount) {
                    $toRemove = $existingCount - $targetTotal;
                    $referencedCopyIds = BookLoan::withoutGlobalScopes()
                        ->whereIn('book_copy_id', BookCopy::withoutGlobalScopes()->where('book_id', $model->id)->select('id'))
                        ->pluck('book_copy_id')
                        ->all();

                    $removableIds = BookCopy::withoutGlobalScopes()
                        ->where('book_id', $model->id)
                        ->where('status', 'available')
                        ->when($referencedCopyIds !== [], fn ($q) => $q->whereNotIn('id', $referencedCopyIds))
                        ->latest('id')
                        ->limit($toRemove)
                        ->pluck('id')
                        ->all();

                    if ($removableIds !== []) {
                        BookCopy::withoutGlobalScopes()->whereIn('id', $removableIds)->delete();
                    }
                }

                $actualTotal = BookCopy::withoutGlobalScopes()->where('book_id', $model->id)->count();
                $actualAvailable = BookCopy::withoutGlobalScopes()->where('book_id', $model->id)->where('status', 'available')->count();
                $model->forceFill([
                    'total_copies' => $actualTotal,
                    'available_copies' => $actualAvailable,
                ])->save();
            }

            if (is_array($authorIdsInput)) {
                $numericAuthorIds = array_values(array_filter(
                    $authorIdsInput,
                    static fn ($id): bool => is_int($id) || (is_string($id) && ctype_digit($id))
                ));
                $authorIds = Author::query()
                    ->where(function ($q) use ($authorIdsInput, $numericAuthorIds): void {
                        $q->whereIn('public_id', $authorIdsInput);
                        if ($numericAuthorIds !== []) {
                            $q->orWhereIn('id', array_map('intval', $numericAuthorIds));
                        }
                    })
                    ->pluck('id')
                    ->all();
                $model->authors()->sync($authorIds);
            }
        });

        return $this->success(new BookResource($model->fresh(['authors'])));
    }

    public function destroyBook(Request $request, string $book): JsonResponse
    {
        $user = $request->user();
        $model = Book::query()
            ->where('institution_id', $user->institution_id)
            ->where(fn ($q) => $q->where('public_id', $book)->orWhere('id', is_numeric($book) ? (int) $book : 0))
            ->firstOrFail();

        $hasActiveLoans = BookLoan::query()
            ->where('institution_id', $user->institution_id)
            ->where('status', 'active')
            ->whereHas('bookCopy', fn ($q) => $q->where('book_id', $model->id))
            ->exists();

        if ($hasActiveLoans) {
            return $this->error('Cannot delete a book that has active loans.', 409, 'RESOURCE_IN_USE');
        }

        try {
            $model->delete();
        } catch (QueryException) {
            return $this->error('Cannot delete book because it is referenced by other records.', 409, 'RESOURCE_IN_USE');
        }

        return $this->success(['message' => 'Book deleted successfully.']);
    }

    public function borrow(BorrowBookRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();

        $book = Book::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $data['book_id'])
            ->firstOrFail();

        $loan = app(LibraryLoanService::class)->borrowCopy(
            institutionId: (int) $user->institution_id,
            bookId: (int) $book->id,
            userId: (int) $user->id,
            dueAt: isset($data['due_at']) ? (string) $data['due_at'] : null,
        );

        return $this->created(new BookLoanResource($loan->load('bookCopy.book')));
    }

    public function returnBook(ReturnBookRequest $request, ?string $id = null): JsonResponse
    {
        $user = $request->user();
        $validated = $request->validated();
        $loanIdentifier = $id ?? ($validated['loan_id'] ?? $validated['id'] ?? null);

        if (! $loanIdentifier) {
            return $this->error('Loan identifier is required.', 422, 'VALIDATION_ERROR', ['loan_id' => ['The loan_id field is required.']]);
        }

        $loan = DB::transaction(function () use ($user, $loanIdentifier): BookLoan {
            $loan = BookLoan::query()
                ->where('institution_id', $user->institution_id)
                ->where(fn ($q) => $q->where('public_id', (string) $loanIdentifier)->orWhere('id', is_numeric($loanIdentifier) ? (int) $loanIdentifier : 0))
                ->lockForUpdate()
                ->firstOrFail();

            if ((int) $loan->user_id !== (int) $user->id && ! $user->hasRole('super_admin', 'university_admin', 'librarian')) {
                abort(403, 'You do not have permission to return this loan.');
            }

            if ($loan->status === 'returned') {
                return $loan->load('bookCopy.book');
            }

            $loan->forceFill([
                'returned_at' => now(),
                'status' => 'returned',
            ])->save();

            if ($loan->book_copy_id) {
                $copy = BookCopy::withoutGlobalScopes()->whereKey($loan->book_copy_id)->lockForUpdate()->first();
                if ($copy) {
                    $copy->update(['status' => 'available']);
                    $book = Book::query()
                        ->where('institution_id', $loan->institution_id)
                        ->whereKey($copy->book_id)
                        ->lockForUpdate()
                        ->first();
                    if ($book !== null && (int) $book->available_copies < (int) $book->total_copies) {
                        $book->increment('available_copies');
                    }
                }
            }

            return $loan->fresh(['bookCopy.book']);
        });

        return $this->success([
            'message' => 'Book returned successfully.',
            'loan' => new BookLoanResource($loan),
        ]);
    }

    public function reservations(Request $request): JsonResponse
    {
        $user = $request->user();

        $perPage = min(max((int) $request->integer('per_page', 20), 1), 100);

        $paginator = BookReservation::query()
            ->with('book')
            ->where('institution_id', $user->institution_id)
            ->where('user_id', $user->id)
            ->latest('id')
            ->paginate($perPage);

        $items = collect($paginator->items())->map(fn (BookReservation $r) => [
            'id' => $r->public_id,
            'book_id' => $r->book?->public_id,
            'book_title' => $r->book?->title,
            'status' => $r->status,
            'expires_at' => $r->expires_at?->toIso8601ZuluString(),
            'created_at' => $r->created_at?->toIso8601ZuluString(),
        ])->all();

        return $this->success($items, 200, [
            'pagination' => [
                'current_page' => $paginator->currentPage(),
                'per_page' => $paginator->perPage(),
                'total' => $paginator->total(),
                'last_page' => $paginator->lastPage(),
            ],
        ]);
    }

    public function reserve(ReserveBookRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $user = $request->user();

        $book = Book::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $validated['book_id'])
            ->firstOrFail();

        $existingActive = BookReservation::query()
            ->where('institution_id', $user->institution_id)
            ->where('book_id', $book->id)
            ->where('user_id', $user->id)
            ->where('status', 'reserved')
            ->where(function ($q): void {
                $q->whereNull('expires_at')->orWhere('expires_at', '>', now());
            })
            ->exists();

        if ($existingActive) {
            return $this->error('You already have an active reservation for this book.', 409, 'ALREADY_RESERVED');
        }

        $reservation = BookReservation::query()->create([
            'institution_id' => $user->institution_id,
            'book_id' => $book->id,
            'user_id' => $user->id,
            'status' => 'reserved',
            'expires_at' => now()->addDays(3),
        ]);

        return $this->created([
            'reservation_id' => $reservation->public_id,
            'id' => $reservation->public_id,
            'book_id' => $book->public_id,
            'book_title' => $book->title,
            'status' => $reservation->status,
            'expires_at' => $reservation->expires_at->toIso8601ZuluString(),
            'message' => 'Book reserved successfully.',
        ]);
    }

    public function cancelReservation(Request $request, string $reservation): JsonResponse
    {
        $user = $request->user();

        $model = BookReservation::query()
            ->where('institution_id', $user->institution_id)
            ->where('user_id', $user->id)
            ->where('public_id', $reservation)
            ->firstOrFail();

        $model->forceFill(['status' => 'cancelled'])->save();

        return $this->success(['message' => 'Reservation cancelled successfully.']);
    }

    public function history(Request $request): JsonResponse
    {
        $user = $request->user();

        $perPage = min(max((int) $request->integer('per_page', 20), 1), 100);

        $loans = BookLoan::query()
            ->with('bookCopy.book')
            ->where('institution_id', $user->institution_id)
            ->where('user_id', $user->id)
            ->latest('id')
            ->paginate($perPage);

        return $this->paginated($loans, BookLoanResource::class);
    }
}
