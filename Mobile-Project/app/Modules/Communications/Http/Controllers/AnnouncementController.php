<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Controllers;

use App\Modules\Academic\Application\Services\InstructorScopeService;
use App\Modules\Communications\Application\Services\AnnouncementService;
use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Http\Requests\StoreAnnouncementRequest;
use App\Modules\Communications\Http\Requests\UpdateAnnouncementRequest;
use App\Modules\Communications\Http\Resources\AnnouncementResource;
use App\Modules\Identity\Domain\Models\Student;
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

        $scopeService = app(InstructorScopeService::class);
        if ($scopeService->isRestrictedInstructor($user)) {
            $offeringIds = $scopeService->assignedOfferingIds($user);
            $deptIds = $scopeService->assignedDepartmentIds($user);
            $facultyIds = $scopeService->assignedFacultyIds($user);

            $query->where(function ($sub) use ($user, $offeringIds, $deptIds, $facultyIds): void {
                $sub->where('author_id', $user->id)
                    ->orWhereIn('scope', ['institution', 'university']);

                if ($offeringIds !== []) {
                    $sub->orWhereIn('course_offering_id', $offeringIds);
                }
                if ($facultyIds !== []) {
                    $sub->orWhereHas('audiences', fn ($aq) => $aq->where('target_type', 'faculty')->whereIn('target_id', $facultyIds));
                }
                if ($deptIds !== []) {
                    $sub->orWhereHas('audiences', fn ($aq) => $aq->where('target_type', 'department')->whereIn('target_id', $deptIds));
                }
            });
        } elseif ($user && ! $user->hasRole('admin')) {
            $this->applyStudentAnnouncementScope($query, $user);
        }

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

        $scopeService = app(InstructorScopeService::class);
        if ($scopeService->isRestrictedInstructor($user)) {
            $offeringIds = $scopeService->assignedOfferingIds($user);
            $deptIds = $scopeService->assignedDepartmentIds($user);
            $facultyIds = $scopeService->assignedFacultyIds($user);

            $query->where(function ($sub) use ($user, $offeringIds, $deptIds, $facultyIds): void {
                $sub->where('author_id', $user->id)
                    ->orWhereIn('scope', ['institution', 'university']);

                if ($offeringIds !== []) {
                    $sub->orWhereIn('course_offering_id', $offeringIds);
                }
                if ($facultyIds !== []) {
                    $sub->orWhereHas('audiences', fn ($aq) => $aq->where('target_type', 'faculty')->whereIn('target_id', $facultyIds));
                }
                if ($deptIds !== []) {
                    $sub->orWhereHas('audiences', fn ($aq) => $aq->where('target_type', 'department')->whereIn('target_id', $deptIds));
                }
            });
        } elseif ($user && ! $user->hasRole('admin')) {
            $this->applyStudentAnnouncementScope($query, $user);
        }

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
        $data = $request->validated();

        $scopeService = app(InstructorScopeService::class);
        if ($scopeService->isRestrictedInstructor($user)) {
            $scopeError = $this->validateInstructorScope($user, $data, $scopeService);
            if ($scopeError !== null) {
                return $this->error($scopeError, 403, 'FORBIDDEN_SCOPE');
            }
        }

        $announcement = $this->announcementService->create(
            institutionId: (int) $user->institution_id,
            authorId: (int) $user->id,
            data: $data,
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
        $fresh = $model->fresh(['author', 'courseOffering.course', 'audiences']);

        if ($fresh && $fresh->status === 'published') {
            $this->announcementService->notifyUpdated($fresh);
        }

        return $this->success(new AnnouncementResource($fresh ?? $model));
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

    /**
     * Ensures instructors can only publish announcements to their own assigned courses,
     * department(s), or faculty — never university-wide or to other faculties/departments/courses.
     *
     * @param  array<string, mixed>  $data
     */
    private function validateInstructorScope(User $user, array $data, InstructorScopeService $scopeService): ?string
    {
        $scope = strtolower((string) ($data['scope'] ?? ''));
        $offeringId = isset($data['course_offering_id']) ? (int) $data['course_offering_id'] : null;
        $departmentId = isset($data['department_id']) ? (int) $data['department_id'] : null;
        $facultyId = isset($data['faculty_id']) ? (int) $data['faculty_id'] : null;

        if ($scope === '' && $offeringId !== null) {
            $scope = 'course';
        } elseif ($scope === '' && $departmentId !== null) {
            $scope = 'department';
        } elseif ($scope === '' && $facultyId !== null) {
            $scope = 'faculty';
        }

        if ($scope === '' || in_array($scope, ['institution', 'university'], true)) {
            return 'Instructors can only post announcements to their assigned courses, department, or faculty.';
        }

        if ($scope === 'course') {
            if (! $offeringId || ! $scopeService->canAccessOffering($user, $offeringId)) {
                return 'You can only post course announcements for courses assigned to you.';
            }

            return null;
        }

        if ($scope === 'department') {
            if (! $departmentId || ! in_array($departmentId, $scopeService->assignedDepartmentIds($user), true)) {
                return 'You can only post department announcements for your own department.';
            }

            return null;
        }

        if ($scope === 'faculty') {
            if (! $facultyId || ! in_array($facultyId, $scopeService->assignedFacultyIds($user), true)) {
                return 'You can only post faculty announcements for your own faculty.';
            }

            return null;
        }

        return 'Invalid announcement scope for instructor.';
    }

    private function applyStudentAnnouncementScope(\Illuminate\Database\Eloquent\Builder $query, User $user): void
    {
        $student = Student::query()->with('department')->where('user_id', $user->id)->first();
        if (! $student) {
            $query->whereIn('scope', ['institution', 'university']);

            return;
        }

        $deptId = $student->department_id;
        $facultyId = $student->department?->faculty_id;
        $enrolledOfferingIds = DB::table('enrollments')
            ->where('student_id', $student->id)
            ->where('status', '!=', 'dropped')
            ->pluck('course_offering_id')
            ->map(static fn ($id): int => (int) $id)
            ->all();

        $facultyCourseOfferingIds = [];
        if ($facultyId !== null) {
            $facultyCourseOfferingIds = DB::table('course_offerings')
                ->join('courses', 'courses.id', '=', 'course_offerings.course_id')
                ->join('departments', 'departments.id', '=', 'courses.department_id')
                ->where('departments.faculty_id', $facultyId)
                ->pluck('course_offerings.id')
                ->map(static fn ($id): int => (int) $id)
                ->all();
        }

        $allowedOfferingIds = array_values(array_unique(array_merge($enrolledOfferingIds, $facultyCourseOfferingIds)));

        $query->where(function ($sub) use ($allowedOfferingIds, $facultyId, $deptId): void {
            $sub->whereIn('scope', ['institution', 'university']);

            if ($allowedOfferingIds !== []) {
                $sub->orWhereIn('course_offering_id', $allowedOfferingIds);
            }
            if ($facultyId !== null) {
                $sub->orWhereHas('audiences', fn ($aq) => $aq->where('target_type', 'faculty')->where('target_id', $facultyId));
            }
            if ($deptId !== null) {
                $sub->orWhereHas('audiences', fn ($aq) => $aq->where('target_type', 'department')->where('target_id', $deptId));
            }
        });
    }
}
