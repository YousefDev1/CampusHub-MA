<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Controllers;

use App\Modules\Academic\Application\Services\InstructorScopeService;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Http\Resources\CourseOfferingResource;
use App\Modules\Identity\Domain\Models\Student;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class OfferingController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 15)));
        $query = CourseOffering::query()->with(['course.department.faculty', 'term']);

        $scope = app(InstructorScopeService::class);
        if ($user && $scope->isRestrictedInstructor($user)) {
            $offeringIds = $scope->assignedOfferingIds($user);
            $query->whereIn('id', $offeringIds !== [] ? $offeringIds : [0]);
        } elseif ($user && ! $user->hasRole('admin', 'instructor')) {
            $student = Student::query()->with('department')->where('user_id', $user->id)->first();
            $facultyId = $student?->department?->faculty_id;
            if ($facultyId !== null) {
                $query->whereHas('course.department', fn ($q) => $q->where('faculty_id', $facultyId));
            } elseif ($student !== null) {
                $offeringIds = $student->enrollments()->pluck('course_offering_id')->all();
                $query->whereIn('id', $offeringIds !== [] ? $offeringIds : [0]);
            }
        }

        $offerings = $query->latest('id')->paginate($perPage);

        return $this->paginated($offerings, CourseOfferingResource::class);
    }

    public function show(CourseOffering $offering): JsonResponse
    {
        $offering->loadMissing(['course', 'term']);

        return $this->success(CourseOfferingResource::make($offering));
    }

    public function roster(Request $request, string $offering): JsonResponse
    {
        $user = $request->user();
        if (! $user->hasRole('admin', 'instructor')) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        $offeringModel = CourseOffering::query()
            ->when($user->institution_id, fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $offering)->orWhere('id', is_numeric($offering) ? (int) $offering : 0))
            ->firstOrFail();

        if (! app(InstructorScopeService::class)->canAccessOffering($user, $offeringModel->id)) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        $roster = $offeringModel
            ->enrollments()
            ->with(['student.user', 'courseSection'])
            ->whereIn('status', ['enrolled', 'completed', 'waitlisted'])
            ->get()
            ->map(function ($enrollment): array {
                $stu = $enrollment->student;

                return [
                    'student_id' => $stu?->public_id,
                    'student_numeric_id' => $stu?->id,
                    'university_id' => $stu?->student_number,
                    'student_number' => $stu?->student_number,
                    'name' => $stu?->user?->name,
                    'name_ar' => $stu?->user?->name_ar,
                    'email' => $stu?->user?->email,
                    'avatar_media_id' => $stu?->user?->avatar_media_id,
                    'enrollment_id' => $enrollment->public_id,
                    'section_code' => $enrollment->courseSection?->section_code,
                    'status' => $enrollment->status,
                ];
            })
            ->values();

        return $this->success($roster);
    }
}
