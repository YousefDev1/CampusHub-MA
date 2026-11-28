<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\Communications\Application\Services\FcmPushService;
use App\Modules\ServicesSupport\Domain\Models\Complaint;
use App\Modules\ServicesSupport\Http\Requests\StoreComplaintRequest;
use App\Modules\ServicesSupport\Http\Requests\UpdateComplaintStatusRequest;
use App\Modules\ServicesSupport\Http\Resources\ComplaintResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class ComplaintController extends BaseApiController
{
    public function __construct(
        private readonly FcmPushService $fcmPushService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 20)));

        $query = Complaint::query()
            ->where('institution_id', $user->institution_id);

        if (! $user->hasRole('super_admin', 'university_admin', 'student_affairs_staff')) {
            $query->where('user_id', $user->id);
        }

        if ($request->filled('status')) {
            $query->where('status', $request->string('status')->toString());
        }

        $paginator = $query->latest('id')->paginate($perPage);

        return $this->paginated($paginator, ComplaintResource::class);
    }

    public function store(StoreComplaintRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();

        $complaint = Complaint::query()->create([
            'institution_id' => $user->institution_id,
            'user_id' => $user->id,
            'category' => $data['category'],
            'subject' => $data['subject'],
            'description' => $data['description'],
            'is_anonymous' => (bool) ($data['is_anonymous'] ?? false),
            'status' => 'open',
        ]);

        return $this->created(new ComplaintResource($complaint));
    }

    public function show(Request $request, string $complaint): JsonResponse
    {
        $user = $request->user();
        $model = Complaint::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $complaint)
            ->firstOrFail();

        if ((int) $model->user_id !== (int) $user->id && ! $user->hasRole('super_admin', 'university_admin', 'student_affairs_staff')) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        return $this->success(new ComplaintResource($model));
    }

    public function updateStatus(UpdateComplaintStatusRequest $request, string $complaint): JsonResponse
    {
        $user = $request->user();
        if (! $user->hasRole('super_admin', 'university_admin', 'student_affairs_staff')) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        $model = Complaint::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $complaint)
            ->firstOrFail();

        $validated = $request->validated();
        $isResolved = in_array($validated['status'], ['resolved', 'closed', 'dismissed'], true);

        $model->forceFill([
            'status' => $validated['status'],
            'resolution_note' => $validated['resolution_note'] ?? $model->resolution_note,
            'resolved_by' => $isResolved ? $user->id : $model->resolved_by,
            'resolved_at' => $isResolved ? now() : $model->resolved_at,
        ])->save();

        if ($model->user_id) {
            $this->fcmPushService->notifyUser(
                institutionId: (int) $user->institution_id,
                userId: (int) $model->user_id,
                type: 'complaint_status',
                title: 'Complaint Status Updated',
                body: "Your complaint \"{$model->subject}\" is now {$model->status}.",
                data: ['complaint_id' => $model->public_id, 'status' => $model->status],
            );
        }

        return $this->success(new ComplaintResource($model));
    }
}
