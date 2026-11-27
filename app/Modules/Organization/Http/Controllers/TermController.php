<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Controllers;

use App\Modules\Organization\Domain\Models\Term;
use App\Modules\Organization\Http\Requests\StoreTermRequest;
use App\Modules\Organization\Http\Resources\TermResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;

final class TermController extends BaseApiController
{
    public function index(): JsonResponse
    {
        $terms = Term::query()->paginate();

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
}
