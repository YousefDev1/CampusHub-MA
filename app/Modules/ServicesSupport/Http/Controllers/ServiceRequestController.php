<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\Communications\Application\Services\FcmPushService;
use App\Modules\ServicesSupport\Application\Services\ServiceRequestService;
use App\Modules\ServicesSupport\Domain\Models\RequestStatusHistory;
use App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue;
use App\Modules\ServicesSupport\Domain\Models\ServiceRequest;
use App\Modules\ServicesSupport\Domain\Models\ServiceRequestDocument;
use App\Modules\ServicesSupport\Http\Requests\StoreServiceCatalogueRequest;
use App\Modules\ServicesSupport\Http\Requests\StoreServiceRequestRequest;
use App\Modules\ServicesSupport\Http\Requests\UpdateServiceCatalogueRequest;
use App\Modules\ServicesSupport\Http\Requests\UpdateServiceRequestRequest;
use App\Modules\ServicesSupport\Http\Requests\UpdateServiceRequestStatusRequest;
use App\Modules\ServicesSupport\Http\Requests\UploadServiceDocumentRequest;
use App\Modules\ServicesSupport\Http\Resources\ServiceCatalogueResource;
use App\Modules\ServicesSupport\Http\Resources\ServiceRequestResource;
use App\Shared\Http\Controllers\BaseApiController;
use App\Shared\Infrastructure\Models\MediaFile;
use Illuminate\Database\QueryException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class ServiceRequestController extends BaseApiController
{
    public function __construct(
        private readonly ServiceRequestService $serviceRequestService,
        private readonly FcmPushService $fcmPushService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 20)));

        $query = ServiceRequest::query()
            ->with(['serviceCatalogue', 'documents'])
            ->where('institution_id', $user->institution_id);

        if (! $user->hasRole('super_admin', 'university_admin', 'student_affairs_staff', 'registrar')) {
            $query->where('requester_user_id', $user->id);
        }

        if ($request->filled('status')) {
            $query->where('status', $request->string('status')->toString());
        }

        $paginator = $query->latest('id')->paginate($perPage);

        return $this->paginated($paginator, ServiceRequestResource::class);
    }

    public function show(Request $request, string $serviceRequest): JsonResponse
    {
        $user = $request->user();
        $model = ServiceRequest::query()
            ->with(['serviceCatalogue', 'documents'])
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $serviceRequest)
            ->firstOrFail();

        if ((int) $model->requester_user_id !== (int) $user->id && ! $user->hasRole('super_admin', 'university_admin', 'student_affairs_staff', 'registrar')) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        return $this->success(new ServiceRequestResource($model));
    }

    public function store(StoreServiceRequestRequest $request): JsonResponse
    {
        $user = $request->user();
        $isStaff = $user->hasRole('super_admin', 'university_admin', 'student_affairs_staff', 'registrar');

        $serviceRequest = $this->serviceRequestService->submit(
            institutionId: (int) $user->institution_id,
            requesterId: (int) $user->id,
            data: $request->validated(),
            isStaff: $isStaff,
        );

        return $this->created(new ServiceRequestResource($serviceRequest));
    }

    public function update(UpdateServiceRequestRequest $request, string $serviceRequest): JsonResponse
    {
        $user = $request->user();
        $model = ServiceRequest::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $serviceRequest)
            ->firstOrFail();

        if ((int) $model->requester_user_id !== (int) $user->id) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        if (in_array($model->status, ['approved', 'completed', 'rejected'], true)) {
            return $this->error(
                "Cannot modify a service request in '{$model->status}' status.",
                409,
                'REQUEST_LOCKED',
            );
        }

        $validated = $request->validated();
        $incomingPayload = $validated['payload_json'] ?? $validated['payload'] ?? null;
        $merged = $model->payload_json ?? [];
        $updates = [];

        if (is_array($incomingPayload)) {
            $merged = array_merge($merged, $incomingPayload);
            $updates['payload_json'] = $merged;
        }
        if (array_key_exists('notes', $validated)) {
            $updates['notes'] = $validated['notes'];
            if (array_key_exists('notes', $merged)) {
                $merged['notes'] = $validated['notes'];
                $updates['payload_json'] = $merged;
            }
        }

        if ($updates !== []) {
            $model->forceFill($updates)->save();
        }

        return $this->success(new ServiceRequestResource($model->fresh(['serviceCatalogue', 'documents'])));
    }

    public function updateStatus(UpdateServiceRequestStatusRequest $request, string $serviceRequest): JsonResponse
    {
        $user = $request->user();
        if (! $user->hasRole('super_admin', 'university_admin', 'student_affairs_staff', 'registrar')) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        $model = ServiceRequest::query()
            ->with('serviceCatalogue')
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $serviceRequest)
            ->firstOrFail();

        $validated = $request->validated();
        $fromStatus = $model->status;
        $toStatus = $validated['status'];

        $model->forceFill([
            'status' => $toStatus,
            'staff_note' => $validated['staff_note'] ?? $model->staff_note,
        ])->save();

        RequestStatusHistory::query()->create([
            'service_request_id' => $model->id,
            'changed_by' => $user->id,
            'from_status' => $fromStatus,
            'to_status' => $toStatus,
            'note' => $validated['staff_note'] ?? null,
            'created_at' => now(),
        ]);

        $this->fcmPushService->notifyUser(
            institutionId: (int) $user->institution_id,
            userId: (int) $model->requester_user_id,
            type: 'service_request_status',
            title: 'Service Request Updated',
            body: "Your request status changed to {$toStatus}.",
            data: ['service_request_id' => $model->public_id, 'status' => $toStatus],
        );

        return $this->success(new ServiceRequestResource($model->fresh(['serviceCatalogue', 'documents'])));
    }

    public function catalogue(Request $request): JsonResponse
    {
        $user = $request->user();

        $query = ServiceCatalogue::query();
        if ($user && $user->institution_id) {
            $query->where('institution_id', $user->institution_id);
        }

        $items = $query->where('is_active', true)->get();

        return $this->success(ServiceCatalogueResource::collection($items));
    }

    public function storeCatalogue(StoreServiceCatalogueRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();

        $item = ServiceCatalogue::query()->create([
            'institution_id' => $user->institution_id,
            'name' => $data['name'],
            'code' => $data['code'],
            'fee_amount' => $data['fee_amount'] ?? 0.00,
            'is_active' => $data['is_active'] ?? true,
        ]);

        return $this->created(new ServiceCatalogueResource($item));
    }

    public function updateCatalogue(UpdateServiceCatalogueRequest $request, string $serviceCatalogue): JsonResponse
    {
        $user = $request->user();
        $model = ServiceCatalogue::query()
            ->where('institution_id', $user->institution_id)
            ->where(fn ($q) => $q->where('public_id', $serviceCatalogue)->orWhere('id', is_numeric($serviceCatalogue) ? (int) $serviceCatalogue : 0))
            ->firstOrFail();

        $model->fill($request->validated())->save();

        return $this->success(new ServiceCatalogueResource($model->fresh()));
    }

    public function destroyCatalogue(Request $request, string $serviceCatalogue): JsonResponse
    {
        $user = $request->user();
        $model = ServiceCatalogue::query()
            ->where('institution_id', $user->institution_id)
            ->where(fn ($q) => $q->where('public_id', $serviceCatalogue)->orWhere('id', is_numeric($serviceCatalogue) ? (int) $serviceCatalogue : 0))
            ->firstOrFail();

        try {
            $model->delete();
        } catch (QueryException) {
            return $this->error('Cannot delete service catalogue item because it is referenced by existing service requests.', 409, 'RESOURCE_IN_USE');
        }

        return $this->success(['message' => 'Service catalogue item deleted successfully.']);
    }

    public function uploadDocument(UploadServiceDocumentRequest $request, string $serviceRequest): JsonResponse
    {
        $user = $request->user();
        $model = ServiceRequest::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $serviceRequest)
            ->firstOrFail();

        if ((int) $model->requester_user_id !== (int) $user->id && ! $user->hasRole('super_admin', 'university_admin', 'student_affairs_staff', 'registrar')) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        $validated = $request->validated();
        $rawMedia = $validated['media_file_id'];
        $isStaff = $user->hasRole('super_admin', 'university_admin', 'student_affairs_staff', 'registrar');
        $mediaId = MediaFile::query()
            ->where('institution_id', $user->institution_id)
            ->when(! $isStaff, fn ($q) => $q->where('uploaded_by', $user->id))
            ->where(fn ($q) => is_numeric($rawMedia) ? $q->where('id', (int) $rawMedia) : $q->where('public_id', (string) $rawMedia))
            ->value('id');

        if (! $mediaId) {
            return $this->error('Media file not found.', 404, 'MEDIA_NOT_FOUND');
        }

        $doc = ServiceRequestDocument::query()->create([
            'service_request_id' => $model->id,
            'media_file_id' => $mediaId,
        ]);

        return $this->created([
            'id' => $doc->id,
            'service_request_id' => $model->public_id,
            'media_file_id' => $doc->media_file_id,
            'created_at' => $doc->created_at?->toIso8601String(),
        ]);
    }
}
