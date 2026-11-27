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
}
