<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\ServicesSupport\Application\Services\ServiceRequestService;
use App\Modules\ServicesSupport\Domain\Models\ServiceRequest;
use App\Modules\ServicesSupport\Http\Requests\StoreServiceRequestRequest;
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
}
