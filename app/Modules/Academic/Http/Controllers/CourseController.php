<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Controllers;

use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Http\Requests\StoreCourseRequest;
use App\Modules\Academic\Http\Resources\CourseResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;

final class CourseController extends BaseApiController
{
    public function index(): JsonResponse
    {
        $courses = Course::query()->paginate();

        return $this->paginated($courses, CourseResource::class);
    }

    public function store(StoreCourseRequest $request): JsonResponse
    {
        $course = Course::query()->create($request->validated());

        return $this->created(CourseResource::make($course));
    }

    public function show(Course $course): JsonResponse
    {
        return $this->success(CourseResource::make($course));
    }

    public function destroy(Course $course): JsonResponse
    {
        $course->delete();

        return $this->success(['message' => 'Course deleted successfully.']);
    }

    public function materials(Request $request, string $courseId): JsonResponse
    {
        $course = Course::query()
            ->where('public_id', $courseId)
            ->orWhere('id', is_numeric($courseId) ? (int) $courseId : 0)
            ->firstOrFail();

        $materials = \Illuminate\Support\Facades\DB::table('course_materials')
            ->where('course_offering_id', $course->id)
            ->latest('id')
            ->get();

        return $this->success($materials);
    }

    public function storeMaterial(Request $request, string $courseId): JsonResponse
    {
        $course = Course::query()
            ->where('public_id', $courseId)
            ->orWhere('id', is_numeric($courseId) ? (int) $courseId : 0)
            ->firstOrFail();

        $validated = $request->validate([
            'title' => ['required', 'string', 'max:255'],
            'media_file_id' => ['sometimes', 'nullable'],
            'is_published' => ['sometimes', 'boolean'],
        ]);

        $id = \Illuminate\Support\Facades\DB::table('course_materials')->insertGetId([
            'public_id' => (string) \Illuminate\Support\Str::ulid(),
            'institution_id' => $course->institution_id ?? 1,
            'course_offering_id' => $course->id,
            'media_file_id' => $validated['media_file_id'] ?? null,
            'title' => $validated['title'],
            'is_published' => $validated['is_published'] ?? true,
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        $material = \Illuminate\Support\Facades\DB::table('course_materials')->where('id', $id)->first();

        return $this->created($material);
    }

    public function destroyMaterial(Request $request, string $courseId, string $materialId): JsonResponse
    {
        \Illuminate\Support\Facades\DB::table('course_materials')
            ->where('public_id', $materialId)
            ->orWhere('id', is_numeric($materialId) ? (int) $materialId : 0)
            ->delete();

        return $this->success(['message' => 'Material deleted successfully.']);
    }
}
