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
}
