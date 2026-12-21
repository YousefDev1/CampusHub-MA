<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Controllers;

use App\Modules\Academic\Application\Services\InstructorScopeService;
use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\CourseSection;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\Academic\Http\Requests\StoreCourseMaterialRequest;
use App\Modules\Academic\Http\Requests\StoreCourseRequest;
use App\Modules\Academic\Http\Requests\UpdateCourseRequest;
use App\Modules\Academic\Http\Resources\CourseResource;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Organization\Domain\Models\Term;
use App\Shared\Http\Controllers\BaseApiController;
use App\Shared\Infrastructure\Models\MediaFile;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Storage;
use Illuminate\Support\Facades\URL;
use Illuminate\Support\Str;

final class CourseController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 15)));
        $isAdmin = $user && $user->hasRole('admin');
        $archivedFilter = strtolower($request->string('status')->toString());
        $wantsArchived = $isAdmin && ($request->boolean('archived') || $archivedFilter === 'archived' || $request->string('trashed')->toString() === 'only');

        $query = Course::query()
            ->when($wantsArchived, fn ($q) => $q->onlyTrashed())
            ->with(['department.faculty', 'offerings']);

        $scope = app(InstructorScopeService::class);
        if ($user && $scope->isRestrictedInstructor($user)) {
            $offeringIds = $scope->assignedOfferingIds($user);
            $courseIds = $offeringIds !== []
                ? CourseOffering::query()->whereIn('id', $offeringIds)->distinct()->pluck('course_id')->all()
                : [];
            $query->whereIn('id', $courseIds !== [] ? $courseIds : [0]);
        } elseif ($user && ! $isAdmin) {
            // Isolate students to courses within their own faculty
            $student = Student::query()->with('department')->where('user_id', $user->id)->first();
            $facultyId = $student?->department?->faculty_id;
            if ($facultyId !== null) {
                $query->whereHas('department', fn ($q) => $q->where('faculty_id', $facultyId));
            } elseif ($student !== null) {
                $enrolledOfferingIds = $student->enrollments()
                    ->where('status', '!=', 'dropped')
                    ->pluck('course_offering_id')
                    ->all();
                if ($enrolledOfferingIds !== []) {
                    $courseIds = CourseOffering::query()->whereIn('id', $enrolledOfferingIds)->pluck('course_id')->all();
                    $query->whereIn('id', $courseIds);
                } else {
                    $query->whereRaw('1 = 0');
                }
            }
        }

        if ($request->filled('faculty_id')) {
            $fid = trim((string) $request->query('faculty_id'));
            $query->whereHas('department.faculty', function ($fq) use ($fid): void {
                if (is_numeric($fid)) {
                    $fq->where('id', (int) $fid);
                } else {
                    $fq->where('public_id', $fid)->orWhere('code', $fid);
                }
            });
        }

        if ($request->filled('q')) {
            $search = trim($request->string('q')->toString());
            $query->where(function ($q) use ($search): void {
                $q->where('title', 'like', "%{$search}%")
                    ->orWhere('code', 'like', "%{$search}%");
            });
        }

        $courses = $query->latest('id')->paginate($perPage);

        return $this->paginated($courses, CourseResource::class);
    }

    public function store(StoreCourseRequest $request): JsonResponse
    {
        $data = $request->validated();
        $user = $request->user();
        if ($user && $user->institution_id && isset($data['institution_id']) && (int) $data['institution_id'] !== (int) $user->institution_id) {
            abort(403, 'Cross-institution access denied.');
        }

        $course = DB::transaction(function () use ($data): Course {
            $course = Course::query()->create($data);
            $termId = Term::query()
                ->where('institution_id', $course->institution_id)
                ->orderByDesc('is_current')
                ->latest('id')
                ->value('id');
            if ($termId !== null) {
                $offering = CourseOffering::query()->create([
                    'institution_id' => $course->institution_id,
                    'course_id' => $course->id,
                    'term_id' => $termId,
                    'capacity' => 60,
                    'enrolled_count' => 0,
                    'status' => 'open',
                ]);
                CourseSection::query()->create([
                    'institution_id' => $course->institution_id,
                    'course_offering_id' => $offering->id,
                    'section_code' => 'S1',
                    'capacity' => 60,
                    'enrolled_count' => 0,
                ]);
            }

            return $course;
        });

        $course->loadMissing(['department.faculty', 'offerings']);

        return $this->created(CourseResource::make($course));
    }

    public function show(Course $course): JsonResponse
    {
        $course->loadMissing(['department.faculty', 'offerings']);

        return $this->success(CourseResource::make($course));
    }

    public function update(UpdateCourseRequest $request, Course $course): JsonResponse
    {
        $course->fill($request->validated())->save();

        return $this->success(CourseResource::make($course->fresh(['department.faculty', 'offerings'])));
    }

    public function destroy(Course $course): JsonResponse
    {
        $course->forceFill(['is_active' => false])->save();
        $course->delete();

        return $this->success(['message' => 'Course archived successfully.']);
    }

    public function restore(Request $request, string $course): JsonResponse
    {
        $user = $request->user();
        $model = Course::onlyTrashed()
            ->when($user?->institution_id, fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $course)->orWhere('id', is_numeric($course) ? (int) $course : 0))
            ->firstOrFail();

        $model->restore();
        $model->forceFill(['is_active' => true])->save();
        $model->loadMissing(['department.faculty', 'offerings']);

        return $this->success(CourseResource::make($model));
    }

    public function materials(Request $request, string $course): JsonResponse
    {
        $user = $request->user();
        $offeringIds = $this->resolveOfferingIds($course);

        $isAcademicStaff = $user && $user->hasRole('admin', 'instructor');
        $scope = app(InstructorScopeService::class);

        if ($user && $scope->isRestrictedInstructor($user)) {
            $assignedIds = $scope->assignedOfferingIds($user);
            $offeringIds = array_values(array_intersect($offeringIds, $assignedIds));
            if ($offeringIds === []) {
                return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
            }
        } elseif (! $isAcademicStaff) {
            $enrolledOfferingIds = $this->enrolledOfferingIdsForStudent($user, $offeringIds);
            if ($enrolledOfferingIds === []) {
                return $this->error('You are not enrolled in this course offering.', 403, 'PERMISSION_DENIED');
            }
            $offeringIds = $enrolledOfferingIds;
        }

        $materials = DB::table('course_materials')
            ->where('institution_id', $user->institution_id)
            ->whereIn('course_offering_id', $offeringIds)
            ->when(! $isAcademicStaff, fn ($q) => $q->where('is_published', true))
            ->when($request->filled('q'), fn ($q) => $q->where('title', 'like', '%'.trim($request->string('q')->toString()).'%'))
            ->latest('id')
            ->get();

        $mediaMap = collect();
        $mediaIds = $materials->pluck('media_file_id')->filter()->unique()->values()->all();
        if ($mediaIds !== []) {
            $mediaMap = MediaFile::query()
                ->where('institution_id', $user->institution_id)
                ->whereIn('id', $mediaIds)
                ->get()
                ->keyBy('id');
        }

        $result = $materials->map(function (object $m) use ($course, $mediaMap): array {
            $directUrl = null;
            $media = $m->media_file_id ? $mediaMap->get($m->media_file_id) : null;
            if ($media) {
                try {
                    $storage = Storage::disk($media->disk);
                    if (in_array($media->disk, ['s3', 'r2'], true) && method_exists($storage, 'temporaryUrl')) {
                        $directUrl = $storage->temporaryUrl($media->object_key, now()->addMinutes(30));
                    } elseif ($media->disk === 'local') {
                        $directUrl = URL::temporarySignedRoute(
                            'media.signed-download',
                            now()->addMinutes(30),
                            ['mediaId' => $media->public_id]
                        );
                    } else {
                        $directUrl = $storage->url($media->object_key);
                    }
                } catch (\Throwable) {
                    $directUrl = null;
                }
            }

            $fallbackUrl = url("/api/v1/courses/{$course}/materials/{$m->public_id}/download");
            $externalUrl = property_exists($m, 'external_url') ? $m->external_url : null;

            return [
                'id' => $m->public_id,
                'course_offering_id' => $m->course_offering_id,
                'media_file_id' => $m->media_file_id,
                'media_public_id' => $media?->public_id,
                'file_name' => $media?->original_name,
                'mime_type' => $media?->mime_type,
                'size_bytes' => $media?->size_bytes,
                'title' => $m->title,
                'external_url' => $externalUrl,
                'is_published' => (bool) $m->is_published,
                'download_url' => $directUrl ?? ($externalUrl ?: $fallbackUrl),
                'download_endpoint' => $fallbackUrl,
                'created_at' => $this->formatIso8601Zulu($m->created_at),
            ];
        });

        return $this->success($result);
    }

    public function storeMaterial(StoreCourseMaterialRequest $request, string $course): JsonResponse
    {
        $user = $request->user();
        $validated = $request->validated();

        $offering = null;
        if (! empty($validated['course_offering_id'])) {
            $oid = $validated['course_offering_id'];
            $offering = CourseOffering::query()
                ->where(fn ($q) => $q->where('public_id', (string) $oid)->orWhere('id', is_numeric($oid) ? (int) $oid : 0))
                ->first();
        }

        if (! $offering) {
            $offering = $this->resolveSingleOffering($course);
        }

        if (! $offering) {
            return $this->error('No course offering found for this course.', 422, 'OFFERING_NOT_FOUND');
        }

        if (! app(InstructorScopeService::class)->canAccessOffering($user, (int) $offering->id)) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        $mediaFileId = null;
        if (! empty($validated['media_file_id'])) {
            $rawMedia = $validated['media_file_id'];
            $mediaFileId = MediaFile::query()
                ->where('institution_id', $user->institution_id)
                ->where(fn ($q) => is_numeric($rawMedia) ? $q->where('id', (int) $rawMedia) : $q->where('public_id', (string) $rawMedia))
                ->value('id');

            if (! $mediaFileId) {
                return $this->error('Media file not found in your institution.', 404, 'MEDIA_NOT_FOUND');
            }
        }

        $externalUrl = ! empty($validated['external_url']) ? trim((string) $validated['external_url']) : null;

        $id = DB::table('course_materials')->insertGetId([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $user->institution_id,
            'course_offering_id' => $offering->id,
            'media_file_id' => $mediaFileId,
            'external_url' => $externalUrl,
            'title' => $validated['title'],
            'is_published' => $validated['is_published'] ?? true,
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        $material = DB::table('course_materials')->where('id', $id)->first();
        $media = $mediaFileId ? MediaFile::query()->where('institution_id', $user->institution_id)->find($mediaFileId) : null;
        $signedDownloadUrl = null;
        if ($media) {
            try {
                $storage = Storage::disk($media->disk);
                if (in_array($media->disk, ['s3', 'r2'], true) && method_exists($storage, 'temporaryUrl')) {
                    $signedDownloadUrl = $storage->temporaryUrl($media->object_key, now()->addMinutes(30));
                } elseif ($media->disk === 'local') {
                    $signedDownloadUrl = URL::temporarySignedRoute(
                        'media.signed-download',
                        now()->addMinutes(30),
                        ['mediaId' => $media->public_id]
                    );
                } else {
                    $signedDownloadUrl = $storage->url($media->object_key);
                }
            } catch (\Throwable) {
                $signedDownloadUrl = null;
            }
        }

        return $this->created([
            'id' => $material->public_id,
            'course_offering_id' => $material->course_offering_id,
            'media_file_id' => $material->media_file_id,
            'media_public_id' => $media?->public_id,
            'file_name' => $media?->original_name,
            'mime_type' => $media?->mime_type,
            'size_bytes' => $media?->size_bytes,
            'external_url' => $material->external_url ?? null,
            'title' => $material->title,
            'is_published' => (bool) $material->is_published,
            'download_url' => $signedDownloadUrl ?? ($material->external_url ?? null) ?: url("/api/v1/courses/{$course}/materials/{$material->public_id}/download"),
            'created_at' => $this->formatIso8601Zulu($material->created_at),
        ]);
    }

    public function downloadMaterial(Request $request, string $course, string $material): JsonResponse
    {
        $user = $request->user();
        $offeringIds = $this->resolveOfferingIds($course);
        $isAcademicStaff = $user && $user->hasRole('admin', 'instructor');
        $scope = app(InstructorScopeService::class);

        if ($user && $scope->isRestrictedInstructor($user)) {
            $assignedIds = $scope->assignedOfferingIds($user);
            $offeringIds = array_values(array_intersect($offeringIds, $assignedIds));
            if ($offeringIds === []) {
                return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
            }
        } elseif (! $isAcademicStaff) {
            $enrolledOfferingIds = $this->enrolledOfferingIdsForStudent($user, $offeringIds);
            if ($enrolledOfferingIds === []) {
                return $this->error('You are not enrolled in this course offering.', 403, 'PERMISSION_DENIED');
            }
            $offeringIds = $enrolledOfferingIds;
        }

        $row = DB::table('course_materials')
            ->where('institution_id', $user->institution_id)
            ->whereIn('course_offering_id', $offeringIds)
            ->when(! $isAcademicStaff, fn ($q) => $q->where('is_published', true))
            ->where(fn ($q) => $q->where('public_id', $material)->orWhere('id', is_numeric($material) ? (int) $material : 0))
            ->first();

        if (! $row) {
            return $this->error('Material not found.', 404, 'MATERIAL_NOT_FOUND');
        }

        $downloadUrl = property_exists($row, 'external_url') && $row->external_url ? $row->external_url : null;
        if ($row->media_file_id) {
            $media = MediaFile::query()
                ->where('institution_id', $user->institution_id)
                ->find($row->media_file_id);
            if ($media) {
                $storage = Storage::disk($media->disk);
                if (in_array($media->disk, ['s3', 'r2'], true) && method_exists($storage, 'temporaryUrl')) {
                    $downloadUrl = $storage->temporaryUrl($media->object_key, now()->addMinutes(15));
                } elseif ($media->disk === 'local') {
                    $downloadUrl = URL::temporarySignedRoute(
                        'media.signed-download',
                        now()->addMinutes(15),
                        ['mediaId' => $media->public_id]
                    );
                } else {
                    $downloadUrl = $storage->url($media->object_key);
                }
            }
        }

        return $this->success([
            'id' => $row->public_id,
            'title' => $row->title,
            'download_url' => $downloadUrl,
        ]);
    }

    public function destroyMaterial(Request $request, string $course, string $material): JsonResponse
    {
        $user = $request->user();
        $offeringIds = $this->resolveOfferingIds($course);

        $row = DB::table('course_materials')
            ->where('institution_id', $user->institution_id)
            ->whereIn('course_offering_id', $offeringIds)
            ->where(fn ($q) => $q->where('public_id', $material)->orWhere('id', is_numeric($material) ? (int) $material : 0))
            ->first();

        if (! $row) {
            return $this->error('Material not found.', 404, 'MATERIAL_NOT_FOUND');
        }

        if (! app(InstructorScopeService::class)->canAccessOffering($user, (int) $row->course_offering_id)) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        $deleted = DB::table('course_materials')
            ->where('id', $row->id)
            ->delete();

        if ($deleted === 0) {
            return $this->error('Material not found.', 404, 'MATERIAL_NOT_FOUND');
        }

        return $this->success(['message' => 'Material deleted successfully.']);
    }

    /**
     * @return list<int>
     */
    private function resolveOfferingIds(string $identifier): array
    {
        $offering = CourseOffering::query()
            ->where(fn ($q) => $q->where('public_id', $identifier)->orWhere('id', is_numeric($identifier) ? (int) $identifier : 0))
            ->first();

        if ($offering) {
            return [$offering->id];
        }

        $course = Course::query()
            ->where(fn ($q) => $q->where('public_id', $identifier)->orWhere('id', is_numeric($identifier) ? (int) $identifier : 0))
            ->firstOrFail();

        return CourseOffering::query()
            ->where('course_id', $course->id)
            ->pluck('id')
            ->all();
    }

    private function resolveSingleOffering(string $identifier): ?CourseOffering
    {
        $offering = CourseOffering::query()
            ->where(fn ($q) => $q->where('public_id', $identifier)->orWhere('id', is_numeric($identifier) ? (int) $identifier : 0))
            ->first();

        if ($offering) {
            return $offering;
        }

        $course = Course::query()
            ->where(fn ($q) => $q->where('public_id', $identifier)->orWhere('id', is_numeric($identifier) ? (int) $identifier : 0))
            ->first();

        if (! $course) {
            return null;
        }

        return CourseOffering::query()
            ->where('course_id', $course->id)
            ->latest('id')
            ->first();
    }

    /**
     * @param  list<int>  $offeringIds
     * @return list<int>
     */
    private function enrolledOfferingIdsForStudent(mixed $user, array $offeringIds): array
    {
        if (! $user || $offeringIds === []) {
            return [];
        }

        $studentId = Student::query()
            ->where('user_id', $user->id)
            ->value('id');

        if (! $studentId) {
            return [];
        }

        return Enrollment::query()
            ->where('student_id', $studentId)
            ->whereIn('course_offering_id', $offeringIds)
            ->whereIn('status', ['enrolled', 'completed'])
            ->pluck('course_offering_id')
            ->map(static fn ($id): int => (int) $id)
            ->values()
            ->all();
    }

    private function formatIso8601Zulu(mixed $value): ?string
    {
        if ($value === null || $value === '') {
            return null;
        }

        try {
            return Carbon::parse($value)->utc()->toIso8601ZuluString();
        } catch (\Throwable) {
            return (string) $value;
        }
    }
}
