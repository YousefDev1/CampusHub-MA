<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Controllers;

use App\Modules\Academic\Application\Services\InstructorScopeService;
use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\CourseSection;
use App\Modules\Academic\Http\Requests\StoreOfferingRequest;
use App\Modules\Academic\Http\Requests\UpdateOfferingRequest;
use App\Modules\Academic\Http\Resources\CourseOfferingResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Database\QueryException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

final class OfferingController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $perPage = min(100, max(1, $request->integer('per_page', 15)));
        $offerings = CourseOffering::query()->with(['course', 'term'])->latest('id')->paginate($perPage);

        return $this->paginated($offerings, CourseOfferingResource::class);
    }

    public function store(StoreOfferingRequest $request): JsonResponse
    {
        $offering = CourseOffering::query()->create($request->validated());
        $offering->load(['course', 'term']);

        return $this->created(CourseOfferingResource::make($offering));
    }

    public function show(CourseOffering $offering): JsonResponse
    {
        $offering->loadMissing(['course', 'term']);

        return $this->success(CourseOfferingResource::make($offering));
    }

    public function update(UpdateOfferingRequest $request, CourseOffering $offering): JsonResponse
    {
        $offering->fill($request->validated())->save();

        return $this->success(CourseOfferingResource::make($offering->fresh(['course', 'term'])));
    }

    public function destroy(CourseOffering $offering): JsonResponse
    {
        try {
            $offering->delete();
        } catch (QueryException) {
            return $this->error('Cannot delete course offering because it is referenced by other records.', 409, 'RESOURCE_IN_USE');
        }

        return $this->success(['message' => 'Course offering deleted successfully.']);
    }

    public function sectionRoster(Request $request, string $courseSection): JsonResponse
    {
        $user = $request->user();
        if (! $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'instructor', 'teaching_assistant', 'department_head', 'registrar')) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        $section = CourseSection::query()
            ->when($user->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $courseSection)->orWhere('id', ctype_digit($courseSection) ? (int) $courseSection : 0))
            ->firstOrFail();

        if (! app(InstructorScopeService::class)->canAccessSection($user, $section->id)) {
            return $this->error('You are not assigned to this course section.', 403, 'PERMISSION_DENIED');
        }

        $request->query->set('course_section_id', $section->public_id);

        return $this->roster($request, (string) $section->course_offering_id);
    }

    public function roster(Request $request, string $offering): JsonResponse
    {
        $user = $request->user();
        if (! $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'instructor', 'teaching_assistant', 'department_head', 'registrar')) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        $offeringModel = CourseOffering::query()
            ->when($user->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $offering)->orWhere('id', is_numeric($offering) ? (int) $offering : 0))
            ->firstOrFail();

        $scopeService = app(InstructorScopeService::class);
        if (! $scopeService->canAccessOffering($user, $offeringModel->id)) {
            return $this->error('You are not assigned to this course offering.', 403, 'PERMISSION_DENIED');
        }

        $filteredSectionId = null;
        if ($request->filled('course_section_id')) {
            $sectionParam = trim((string) $request->query('course_section_id'));
            $sectionModel = CourseSection::query()
                ->where('course_offering_id', $offeringModel->id)
                ->where(fn ($q) => $q->where('public_id', $sectionParam)->orWhere('id', ctype_digit($sectionParam) ? (int) $sectionParam : 0))
                ->first();

            if (! $sectionModel) {
                return $this->error('Course section not found.', 404, 'SECTION_NOT_FOUND');
            }

            if (! $scopeService->canAccessSection($user, $sectionModel->id)) {
                return $this->error('You are not assigned to this course section.', 403, 'PERMISSION_DENIED');
            }

            $filteredSectionId = $sectionModel->id;
        }

        $isRestrictedTa = $scopeService->isRestrictedInstructor($user)
            && $user->hasRole('teaching_assistant')
            && ! $user->hasRole('instructor');

        $restrictedSectionIds = null;
        if ($filteredSectionId !== null) {
            $sectionIds = [$filteredSectionId];
            $restrictedSectionIds = [$filteredSectionId];
        } elseif ($isRestrictedTa) {
            $assignedSectionIds = $scopeService->assignedSectionIds($user);
            $sectionIds = $assignedSectionIds !== []
                ? CourseSection::query()
                    ->where('course_offering_id', $offeringModel->id)
                    ->whereIn('id', $assignedSectionIds)
                    ->pluck('id')
                    ->all()
                : [];
            $restrictedSectionIds = $sectionIds;
        } else {
            $sectionIds = CourseSection::query()
                ->where('course_offering_id', $offeringModel->id)
                ->pluck('id')
                ->all();
        }

        $sessionIds = $sectionIds !== []
            ? ClassSession::query()->whereIn('course_section_id', $sectionIds)->pluck('id')->all()
            : [];

        $attendanceByStudent = [];
        if ($sessionIds !== []) {
            $rows = DB::table('attendance_records')
                ->whereIn('class_session_id', $sessionIds)
                ->select('student_id', 'status', DB::raw('COUNT(*) as cnt'))
                ->groupBy('student_id', 'status')
                ->get();

            foreach ($rows as $row) {
                $sid = (int) $row->student_id;
                $attendanceByStudent[$sid] ??= ['present' => 0, 'absent' => 0, 'late' => 0, 'excused' => 0, 'total' => 0];
                if (isset($attendanceByStudent[$sid][$row->status])) {
                    $attendanceByStudent[$sid][$row->status] += (int) $row->cnt;
                }
                $attendanceByStudent[$sid]['total'] += (int) $row->cnt;
            }
        }

        $roster = $offeringModel
            ->enrollments()
            ->with(['student.user', 'courseSection'])
            ->when($restrictedSectionIds !== null, fn ($q) => $restrictedSectionIds !== [] ? $q->whereIn('course_section_id', $restrictedSectionIds) : $q->whereRaw('1 = 0'))
            ->whereIn('status', ['enrolled', 'completed', 'waitlisted'])
            ->get()
            ->map(function ($enrollment) use ($attendanceByStudent): array {
                $stu = $enrollment->student;
                $stuId = $stu?->id ?? 0;
                $att = $attendanceByStudent[$stuId] ?? ['present' => 0, 'absent' => 0, 'late' => 0, 'excused' => 0, 'total' => 0];
                $attended = $att['present'] + $att['late'] + $att['excused'];
                $rate = $att['total'] > 0 ? round(($attended / $att['total']) * 100, 1) : 100.0;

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
                    'attendance_summary' => [
                        'total_sessions' => $att['total'],
                        'present' => $att['present'],
                        'absent' => $att['absent'],
                        'late' => $att['late'],
                        'excused' => $att['excused'],
                        'attendance_rate' => $rate,
                    ],
                ];
            })
            ->values();

        return $this->success($roster);
    }
}
