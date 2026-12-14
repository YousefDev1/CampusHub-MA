<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Controllers;

use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\CourseSection;
use App\Modules\Academic\Http\Requests\StoreCourseSectionRequest;
use App\Modules\Academic\Http\Requests\UpdateCourseSectionRequest;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Database\QueryException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class CourseSectionController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 50)));

        $query = CourseSection::query()
            ->where('institution_id', $user->institution_id)
            ->with([
                'courseOffering.course',
                'courseOffering.term',
                'instructors.employee.user',
                'classSessions.room',
                'classSessions.instructor.user',
            ]);

        if ($request->filled('course_offering_id')) {
            $oid = (string) $request->query('course_offering_id');
            $offeringId = is_numeric($oid)
                ? (int) $oid
                : CourseOffering::query()->where('institution_id', $user->institution_id)->where('public_id', $oid)->value('id');
            $query->where('course_offering_id', $offeringId ?? 0);
        }

        if ($request->filled('course_id')) {
            $cid = (string) $request->query('course_id');
            $query->whereHas('courseOffering.course', function ($q) use ($cid): void {
                if (is_numeric($cid)) {
                    $q->where('id', (int) $cid);
                } else {
                    $q->where('public_id', $cid);
                }
            });
        }

        if ($request->filled('q')) {
            $search = trim($request->string('q')->toString());
            $query->where(function ($q) use ($search): void {
                $q->where('section_code', 'like', "%{$search}%")
                    ->orWhereHas('courseOffering.course', function ($cq) use ($search): void {
                        $cq->where('title', 'like', "%{$search}%")
                            ->orWhere('code', 'like', "%{$search}%");
                    });
            });
        }

        $sections = $query->latest('id')->paginate($perPage);

        $data = $sections->getCollection()->map(fn (CourseSection $section): array => $this->formatSection($section))->values();

        return $this->success($data, 200, [
            'pagination' => [
                'current_page' => $sections->currentPage(),
                'per_page' => $sections->perPage(),
                'total' => $sections->total(),
                'last_page' => $sections->lastPage(),
            ],
        ]);
    }

    public function store(StoreCourseSectionRequest $request): JsonResponse
    {
        $data = $request->validated();
        $user = $request->user();
        if ($user && $user->institution_id && (int) $data['institution_id'] !== (int) $user->institution_id && ! $user->hasRole('super_admin')) {
            abort(403, 'Cross-institution access denied.');
        }

        $section = CourseSection::query()->create([
            ...$data,
            'enrolled_count' => 0,
        ]);
        $section->load([
            'courseOffering.course',
            'courseOffering.term',
            'instructors.employee.user',
            'classSessions.room',
            'classSessions.instructor.user',
        ]);

        return $this->created($this->formatSection($section));
    }

    public function update(UpdateCourseSectionRequest $request, CourseSection $courseSection): JsonResponse
    {
        $courseSection->fill($request->validated())->save();
        $courseSection->load([
            'courseOffering.course',
            'courseOffering.term',
            'instructors.employee.user',
            'classSessions.room',
            'classSessions.instructor.user',
        ]);

        return $this->success($this->formatSection($courseSection));
    }

    public function destroy(CourseSection $courseSection): JsonResponse
    {
        if ((int) $courseSection->enrolled_count > 0) {
            return $this->error('Cannot delete a course section with enrolled students.', 409, 'RESOURCE_IN_USE');
        }

        try {
            $courseSection->delete();
        } catch (QueryException) {
            return $this->error('Cannot delete course section because it is referenced by other records.', 409, 'RESOURCE_IN_USE');
        }

        return $this->success(['message' => 'Course section deleted successfully.']);
    }

    /**
     * @return array<string, mixed>
     */
    private function formatSection(CourseSection $section): array
    {
        $offering = $section->courseOffering;
        $course = $offering?->course;
        $firstSession = $section->classSessions->first();
        $primaryInstructor = $section->instructors->first()?->employee?->user
            ?? $firstSession?->instructor?->user;
        $firstRoom = $firstSession?->room;

        return [
            'id' => $section->public_id,
            'numeric_id' => $section->id,
            'section_code' => $section->section_code,
            'capacity' => $section->capacity,
            'enrolled_count' => $section->enrolled_count,
            'available_seats' => max(0, (int) $section->capacity - (int) $section->enrolled_count),
            'course_offering_id' => $offering?->public_id,
            'course_offering_numeric_id' => $offering?->id,
            'course_id' => $course?->public_id,
            'course_code' => $course?->code,
            'course_title' => $course?->title,
            'course_name' => $course?->title,
            'credits' => $course?->credits !== null ? (float) $course->credits : null,
            'term_name' => $offering?->term?->name,
            'instructor_name' => $primaryInstructor?->name,
            'room' => $firstRoom ? trim(($firstRoom->building ? "{$firstRoom->building} - " : '').$firstRoom->code) : null,
            'sessions' => $section->classSessions->map(fn ($sess): array => [
                'id' => $sess->public_id,
                'day_of_week' => $sess->day_of_week,
                'starts_at' => $sess->starts_at,
                'ends_at' => $sess->ends_at,
                'room' => $sess->room ? trim(($sess->room->building ? "{$sess->room->building} - " : '').$sess->room->code) : null,
                'room_code' => $sess->room?->code,
                'building' => $sess->room?->building,
            ])->values()->all(),
        ];
    }
}
