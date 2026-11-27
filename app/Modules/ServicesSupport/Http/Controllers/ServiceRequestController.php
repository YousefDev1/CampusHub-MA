<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\ServicesSupport\Application\Services\ServiceRequestService;
use App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue;
use App\Modules\ServicesSupport\Domain\Models\ServiceRequest;
use App\Modules\ServicesSupport\Domain\Models\ServiceRequestDocument;
use App\Modules\ServicesSupport\Http\Requests\StoreServiceRequestRequest;
use App\Modules\ServicesSupport\Http\Resources\ServiceCatalogueResource;
use App\Modules\ServicesSupport\Http\Resources\ServiceRequestResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class ServiceRequestController extends BaseApiController
{
    public function __construct(
        private readonly ServiceRequestService $serviceRequestService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $user = $request->user();

        $paginator = ServiceRequest::query()
            ->with('serviceCatalogue')
            ->where('institution_id', $user->institution_id)
            ->where('requester_user_id', $user->id)
            ->latest('id')
            ->paginate(20);

        return $this->paginated($paginator, ServiceRequestResource::class);
    }

    public function store(StoreServiceRequestRequest $request): JsonResponse
    {
        $user = $request->user();

        $serviceRequest = $this->serviceRequestService->submit(
            institutionId: (int) $user->institution_id,
            requesterId: (int) $user->id,
            data: $request->validated(),
        );

        return $this->created(new ServiceRequestResource($serviceRequest));
    }

    public function catalogue(Request $request): JsonResponse
    {
        $user = $request->user();

        $query = ServiceCatalogue::query();
        if ($user && $user->institution_id) {
            $query->where('institution_id', $user->institution_id);
        }

        $items = $query->where('is_active', true)->get();

        return response()->json([
            'data' => ServiceCatalogueResource::collection($items),
        ]);
    }

    public function uploadDocument(Request $request, string $serviceRequest): JsonResponse
    {
        $user = $request->user();
        $model = ServiceRequest::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $serviceRequest)
            ->firstOrFail();

        $validated = $request->validate([
            'media_file_id' => ['required', 'integer'],
        ]);

        $doc = ServiceRequestDocument::query()->create([
            'service_request_id' => $model->id,
            'media_file_id' => $validated['media_file_id'],
        ]);

        return $this->created([
            'id' => $doc->id,
            'service_request_id' => $model->public_id,
            'media_file_id' => $doc->media_file_id,
            'created_at' => $doc->created_at?->toIso8601String(),
        ]);
    }
}
