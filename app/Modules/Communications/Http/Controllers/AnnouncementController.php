<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Controllers;

use App\Http\Controllers\Controller;
use App\Modules\Communications\Application\Services\AnnouncementService;
use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Http\Requests\StoreAnnouncementRequest;
use App\Modules\Communications\Http\Requests\UpdateAnnouncementRequest;
use App\Modules\Communications\Http\Resources\AnnouncementResource;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Illuminate\Support\Facades\DB;
use Symfony\Component\HttpFoundation\Response;

class AnnouncementController extends Controller
{
    public function __construct(
        private readonly AnnouncementService $announcementService,
    ) {}

    public function index(Request $request): AnonymousResourceCollection
    {
        $user = $request->user();

        $announcements = Announcement::query()
            ->where('institution_id', $user->institution_id)
            ->when($request->filled('priority'), fn ($q) => $q->where('priority', $request->string('priority')->toString()))
            ->orderByDesc('is_pinned')
            ->latest('id')
            ->paginate(20);

        return AnnouncementResource::collection($announcements);
    }

    public function show(Request $request, string $announcement): AnnouncementResource
    {
        $user = $request->user();

        $model = Announcement::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $announcement)
            ->firstOrFail();

        return new AnnouncementResource($model);
    }

    public function store(StoreAnnouncementRequest $request): JsonResponse
    {
        $user = $request->user();

        $announcement = $this->announcementService->create(
            institutionId: (int) $user->institution_id,
            authorId: (int) $user->id,
            data: $request->validated(),
        );

        return (new AnnouncementResource($announcement))
            ->response()
            ->setStatusCode(Response::HTTP_CREATED);
    }

    public function publish(Request $request, string $announcement): AnnouncementResource
    {
        $user = $request->user();

        $model = Announcement::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $announcement)
            ->firstOrFail();

        $published = $this->announcementService->publish($model);

        return new AnnouncementResource($published);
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

        return response()->json(['data' => new AnnouncementResource($model->fresh())]);
    }

    public function destroy(Request $request, string $announcement): JsonResponse
    {
        $user = $request->user();
        $model = Announcement::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $announcement)
            ->firstOrFail();

        $model->delete();

        return response()->json(['data' => ['message' => 'Announcement deleted successfully.']]);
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

        return response()->json(['data' => ['message' => 'Announcement marked as read.']]);
    }

    public function togglePin(Request $request, string $announcement): JsonResponse
    {
        $user = $request->user();
        $model = Announcement::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $announcement)
            ->firstOrFail();

        $model->forceFill(['is_pinned' => ! $model->is_pinned])->save();

        return response()->json(['data' => [
            'is_pinned' => $model->is_pinned,
            'message' => $model->is_pinned ? 'Announcement pinned.' : 'Announcement unpinned.',
        ]]);
    }
}
