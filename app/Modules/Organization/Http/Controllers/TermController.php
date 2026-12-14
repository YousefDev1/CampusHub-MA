<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Controllers;

use App\Modules\Organization\Domain\Models\Term;
use App\Modules\Organization\Http\Requests\StoreTermRequest;
use App\Modules\Organization\Http\Requests\UpdateTermRequest;
use App\Modules\Organization\Http\Resources\TermResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Database\QueryException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class TermController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $perPage = max(1, min($request->integer('per_page', 15), 100));
        $terms = Term::query()->paginate($perPage);

        return $this->paginated($terms, TermResource::class);
    }

    public function store(StoreTermRequest $request): JsonResponse
    {
        $term = Term::query()->create($request->validated());

        return $this->created(TermResource::make($term));
    }

    public function show(Term $term): JsonResponse
    {
        return $this->success(TermResource::make($term));
    }

    public function update(UpdateTermRequest $request, Term $term): JsonResponse
    {
        $term->fill($request->validated())->save();

        return $this->success(TermResource::make($term->fresh()));
    }

    public function destroy(Term $term): JsonResponse
    {
        try {
            $term->delete();
        } catch (QueryException) {
            return $this->error('Cannot delete term because it is referenced by other records.', 409, 'RESOURCE_IN_USE');
        }

        return $this->success(['message' => 'Term deleted successfully.']);
    }
}
