<?php

namespace App\Modules\Search\Http\Controllers;

use App\Modules\Search\Http\Requests\SearchRequest;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;

class SearchController extends BaseApiController
{
    public function index(SearchRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $query = $validated['q'];
        $type = $validated['type'] ?? 'all';
        $limit = (int) ($validated['limit'] ?? 20);

        return $this->success([
            'query' => $query,
            'type' => $type,
            'results' => [],
            'meta' => [
                'limit' => $limit,
                'total' => 0,
            ],
        ]);
    }
}
