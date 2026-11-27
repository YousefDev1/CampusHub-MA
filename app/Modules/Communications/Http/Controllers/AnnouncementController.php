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
}
