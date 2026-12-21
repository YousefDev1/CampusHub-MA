<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Controllers;

use App\Modules\Organization\Domain\Models\Term;
use App\Modules\Organization\Http\Resources\TermResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class TermController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $perPage = min(100, max(1, $request->integer('per_page', 50)));
        $terms = Term::query()->latest('id')->paginate($perPage);

        return $this->paginated($terms, TermResource::class);
    }

    public function show(Term $term): JsonResponse
    {
        return $this->success(TermResource::make($term));
    }
}
