<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\ServicesSupport\Application\Services\ContentModerationService;
use App\Modules\ServicesSupport\Domain\Models\ContentReport;
use App\Modules\ServicesSupport\Http\Requests\StoreContentReportRequest;
use App\Modules\ServicesSupport\Http\Requests\UpdateContentReportRequest;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class ModerationController extends BaseApiController
{
    public function __construct(
        private readonly ContentModerationService $contentModerationService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 20)));

        $query = ContentReport::query()
            ->with(['reporter', 'reviewer'])
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->when($request->filled('status'), fn ($q) => $q->where('status', $request->string('status')->toString()))
            ->when($request->filled('target_type'), fn ($q) => $q->where('target_type', $request->string('target_type')->toString()))
            ->latest('id');

        $paginator = $query->paginate($perPage);
        $items = collect($paginator->items())->map(fn (ContentReport $r): array => [
            'id' => $r->public_id,
            'target_type' => $r->target_type,
            'target_id' => $r->target_id,
            'reason' => $r->reason,
            'details' => $r->details,
            'status' => $r->status,
            'moderation_action' => $r->moderation_action,
            'review_note' => $r->review_note,
            'reviewed_at' => $r->reviewed_at?->toIso8601ZuluString(),
            'reporter' => $r->reporter ? [
                'id' => $r->reporter->public_id,
                'name' => $r->reporter->name,
                'email' => $r->reporter->email,
            ] : null,
            'reviewer' => $r->reviewer ? [
                'id' => $r->reviewer->public_id,
                'name' => $r->reviewer->name,
            ] : null,
            'target_snapshot' => $r->target_snapshot_json,
            'created_at' => $r->created_at?->toIso8601ZuluString(),
        ])->all();

        return $this->success($items, 200, [
            'pagination' => [
                'current_page' => $paginator->currentPage(),
                'per_page' => $paginator->perPage(),
                'total' => $paginator->total(),
                'last_page' => $paginator->lastPage(),
            ],
        ]);
    }

    public function store(StoreContentReportRequest $request): JsonResponse
    {
        $report = $this->contentModerationService->submitReport(
            reporter: $request->user(),
            data: $request->validated(),
        );

        return $this->created([
            'id' => $report->public_id,
            'target_type' => $report->target_type,
            'target_id' => $report->target_id,
            'reason' => $report->reason,
            'status' => $report->status,
        ]);
    }

    public function update(UpdateContentReportRequest $request, string $report): JsonResponse
    {
        $user = $request->user();
        $model = ContentReport::query()
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $report)->orWhere('id', is_numeric($report) ? (int) $report : 0))
            ->firstOrFail();

        $validated = $request->validated();
        $model->forceFill([
            'status' => $validated['status'] ?? $model->status,
            'moderation_action' => array_key_exists('moderation_action', $validated) ? $validated['moderation_action'] : $model->moderation_action,
            'review_note' => array_key_exists('review_note', $validated) ? $validated['review_note'] : $model->review_note,
            'reviewed_by' => $user->id,
            'reviewed_at' => now(),
        ])->save();

        $model->load(['reporter', 'reviewer']);

        return $this->success([
            'id' => $model->public_id,
            'target_type' => $model->target_type,
            'target_id' => $model->target_id,
            'reason' => $model->reason,
            'status' => $model->status,
            'moderation_action' => $model->moderation_action,
            'review_note' => $model->review_note,
            'reviewed_by' => $model->reviewer?->public_id,
            'reviewed_at' => $model->reviewed_at?->toIso8601ZuluString(),
        ]);
    }
}
