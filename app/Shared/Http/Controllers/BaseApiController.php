<?php

declare(strict_types=1);

namespace App\Shared\Http\Controllers;

use Illuminate\Contracts\Pagination\LengthAwarePaginator;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Resources\Json\JsonResource;
use Illuminate\Http\Response;
use Illuminate\Routing\Controller;

/**
 * Base API controller providing standardized JSON response envelopes.
 */
abstract class BaseApiController extends Controller
{
    /**
     * Return a standard success response.
     *
     * @param  mixed  $data
     * @param  array<string, mixed>  $meta
     */
    protected function success(mixed $data, int $status = 200, array $meta = []): JsonResponse
    {
        return response()->json([
            'data' => $data,
            'meta' => $this->buildMeta($meta),
        ], $status);
    }

    /**
     * Return a 201 Created response.
     *
     * @param  mixed  $data
     * @param  array<string, mixed>  $meta
     */
    protected function created(mixed $data, array $meta = []): JsonResponse
    {
        return $this->success($data, 201, $meta);
    }

    /**
     * Return a 204 No Content response.
     */
    protected function noContent(): Response
    {
        return response()->noContent();
    }

    protected function error(string $message, int $status = 400, string $code = 'ERROR', mixed $details = null): JsonResponse
    {
        return response()->json([
            'error' => [
                'code' => $code,
                'message' => $message,
                'details' => $details,
                'request_id' => request()->attributes->get('request_id'),
            ],
        ], $status);
    }

    /**
     * Return a paginated response wrapped in the standard envelope.
     *
     * @param  class-string<JsonResource>  $resourceClass
     * @param  array<string, mixed>  $meta
     */
    protected function paginated(LengthAwarePaginator $paginator, string $resourceClass, array $meta = []): JsonResponse
    {
        $items = $resourceClass::collection($paginator->items())->resolve(request());

        $paginationMeta = [
            'pagination' => [
                'current_page' => $paginator->currentPage(),
                'per_page' => $paginator->perPage(),
                'total' => $paginator->total(),
                'last_page' => $paginator->lastPage(),
            ],
        ];

        return $this->success($items, 200, array_merge($paginationMeta, $meta));
    }

    /**
     * Build the standard response metadata block.
     *
     * @param  array<string, mixed>  $extra
     * @return array<string, mixed>
     */
    private function buildMeta(array $extra = []): array
    {
        return array_merge([
            'request_id' => request()->attributes->get('request_id'),
            'timestamp' => now()->toIso8601ZuluString(),
        ], $extra);
    }
}
