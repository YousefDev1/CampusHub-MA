<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Controllers;

use App\Http\Controllers\Controller;
use App\Modules\Communications\Application\Services\AnnouncementService;
use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Http\Requests\StoreAnnouncementRequest;
use App\Modules\Communications\Http\Resources\AnnouncementResource;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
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
            ->latest('id')
            ->paginate(20);

        return AnnouncementResource::collection($announcements);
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

    public function update(Request $request, string $announcement): JsonResponse
    {
        $user = $request->user();
        $validated = $request->validate([
            'title' => ['sometimes', 'string', 'max:255'],
            'body' => ['sometimes', 'string'],
            'priority' => ['sometimes', 'string', 'in:low,normal,high,urgent'],
            'is_pinned' => ['sometimes', 'boolean'],
        ]);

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

        \Illuminate\Support\Facades\DB::table('announcement_reads')->updateOrInsert(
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
