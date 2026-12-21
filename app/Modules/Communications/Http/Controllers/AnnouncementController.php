<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Controllers;

use App\Modules\Communications\Application\Services\AnnouncementService;
use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Http\Requests\StoreAnnouncementRequest;
use App\Modules\Communications\Http\Requests\UpdateAnnouncementRequest;
use App\Modules\Communications\Http\Resources\AnnouncementResource;
use App\Modules\Identity\Domain\Models\User;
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
        $isStaff = $user && $user->hasRole('admin', 'instructor');

        $courseFilter = $request->query('courseId') ?? $request->query('course_id');
        $facultyFilter = $request->query('facultyId') ?? $request->query('faculty_id');

        $query = Announcement::query()
            ->select('announcements.*')
            ->with(['author', 'courseOffering.course', 'audiences'])
            ->where('institution_id', $user->institution_id)
            ->when(! $isStaff, fn ($q) => $q->where('status', 'published'))
            ->when($request->filled('priority'), fn ($q) => $q->where('priority', $request->string('priority')->toString()))
            ->when($request->filled('q'), function ($q) use ($request): void {
                $search = '%'.trim($request->string('q')->toString()).'%';
                $q->where(fn ($sub) => $sub->where('title', 'like', $search)->orWhere('body', 'like', $search));
            })
            ->when($courseFilter !== null && $courseFilter !== '', function ($q) use ($courseFilter): void {
                $val = (string) $courseFilter;
                $q->whereHas('courseOffering', function ($oq) use ($val): void {
                    if (is_numeric($val)) {
                        $oq->where('id', (int) $val)->orWhere('course_id', (int) $val);
                    } else {
                        $oq->where('public_id', $val)
                            ->orWhereHas('course', fn ($cq) => $cq->where('public_id', $val)->orWhere('code', $val));
                    }
                });
            })
            ->when($facultyFilter !== null && $facultyFilter !== '', function ($q) use ($facultyFilter): void {
                $val = (string) $facultyFilter;
                $q->whereHas('audiences', function ($aq) use ($val): void {
                    $aq->where('target_type', 'faculty');
                    if (is_numeric($val)) {
                        $aq->where('target_id', (int) $val);
                    } else {
                        $facultyId = DB::table('faculties')->where('public_id', $val)->value('id');
                        $aq->where('target_id', $facultyId ?? 0);
                    }
                });
            });

        if ($user !== null) {
            $query->selectSub(
                DB::table('announcement_reads')
                    ->selectRaw('COUNT(*)')
                    ->whereColumn('announcement_reads.announcement_id', 'announcements.id')
                    ->where('announcement_reads.user_id', $user->id),
                'is_read'
            );
        }

        $announcements = $query
            ->orderByDesc('is_pinned')
            ->latest('id')
            ->paginate($perPage);

        return $this->paginated($announcements, AnnouncementResource::class);
    }

    public function show(Request $request, string $announcement): JsonResponse
    {
        $user = $request->user();
        $isStaff = $user && $user->hasRole('admin', 'instructor');

        $query = Announcement::query()
            ->select('announcements.*')
            ->with(['author', 'courseOffering.course', 'audiences'])
            ->where('institution_id', $user->institution_id)
            ->when(! $isStaff, fn ($q) => $q->where('status', 'published'))
            ->where('public_id', $announcement);

        if ($user !== null) {
            $query->selectSub(
                DB::table('announcement_reads')
                    ->selectRaw('COUNT(*)')
                    ->whereColumn('announcement_reads.announcement_id', 'announcements.id')
                    ->where('announcement_reads.user_id', $user->id),
                'is_read'
            );
        }

        $model = $query->firstOrFail();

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

        if (! $this->isAdmin($user) && (int) $model->author_id !== (int) $user->id) {
            return $this->error('You can only publish your own announcements.', 403, 'PERMISSION_DENIED');
        }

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

        if (! $this->isAdmin($user) && (int) $model->author_id !== (int) $user->id) {
            return $this->error('You can only edit your own announcements.', 403, 'PERMISSION_DENIED');
        }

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

        if (! $this->isAdmin($user) && (int) $model->author_id !== (int) $user->id) {
            return $this->error('You can only delete your own announcements.', 403, 'PERMISSION_DENIED');
        }

        $model->delete();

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
        if (! $this->isAdmin($user)) {
            return $this->error('Only administrators can pin or unpin announcements.', 403, 'PERMISSION_DENIED');
        }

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

    private function isAdmin(?User $user): bool
    {
        return $user !== null && $user->hasRole('admin');
    }
}
