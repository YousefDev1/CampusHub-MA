<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Controllers;

use App\Modules\Communications\Application\Services\AnnouncementService;
use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Http\Requests\StoreAnnouncementRequest;
use App\Modules\Communications\Http\Requests\UpdateAnnouncementRequest;
use App\Modules\Communications\Http\Resources\AnnouncementResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

class AnnouncementController extends BaseApiController
{
    public function __construct(
        private readonly AnnouncementService $announcementService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 20)));

        $announcements = Announcement::query()
            ->where('institution_id', $user->institution_id)
            ->when($request->filled('priority'), fn ($q) => $q->where('priority', $request->string('priority')->toString()))
            ->orderByDesc('is_pinned')
            ->latest('id')
            ->paginate($perPage);

        return $this->paginated($announcements, AnnouncementResource::class);
    }

    public function show(Request $request, string $announcement): JsonResponse
    {
        $user = $request->user();

        $model = Announcement::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $announcement)
            ->firstOrFail();

        return $this->success(new AnnouncementResource($model));
    }

    public function store(StoreAnnouncementRequest $request): JsonResponse
    {
        $user = $request->user();

        $announcement = $this->announcementService->create(
            institutionId: (int) $user->institution_id,
            authorId: (int) $user->id,
            data: $request->validated(),
        );

        return $this->created(new AnnouncementResource($announcement));
    }

    public function publish(Request $request, string $announcement): JsonResponse
    {
        $user = $request->user();

        $model = Announcement::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $announcement)
            ->firstOrFail();

        $published = $this->announcementService->publish($model);

        return $this->success(new AnnouncementResource($published));
    }

    public function update(UpdateAnnouncementRequest $request, string $announcement): JsonResponse
    {
        $user = $request->user();
        $validated = $request->validated();

        $model = Announcement::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $announcement)
            ->firstOrFail();

        $model->fill($validated)->save();

        return $this->success(new AnnouncementResource($model->fresh()));
    }

    public function destroy(Request $request, string $announcement): JsonResponse
    {
        $user = $request->user();
        $model = Announcement::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $announcement)
            ->firstOrFail();

        DB::transaction(function () use ($model): void {
            $model->revisions()->delete();
            $model->delete();
        });

        return $this->success(['message' => 'Announcement deleted successfully.']);
    }

    public function markRead(Request $request, string $announcement): JsonResponse
    {
        $user = $request->user();
        $model = Announcement::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $announcement)
            ->firstOrFail();

        DB::table('announcement_reads')->updateOrInsert(
            [
                'announcement_id' => $model->id,
                'user_id' => $user->id,
            ],
            [
                'read_at' => now(),
            ]
        );

        return $this->success(['message' => 'Announcement marked as read.']);
    }

    public function togglePin(Request $request, string $announcement): JsonResponse
    {
        $user = $request->user();
        $model = Announcement::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $announcement)
            ->firstOrFail();

        $model->forceFill(['is_pinned' => ! $model->is_pinned])->save();

        return $this->success([
            'is_pinned' => $model->is_pinned,
            'message' => $model->is_pinned ? 'Announcement pinned.' : 'Announcement unpinned.',
        ]);
    }
}
