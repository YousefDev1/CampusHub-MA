<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Controllers;

use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\CourseSection;
use App\Shared\Http\Controllers\BaseApiController;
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

        $sections = $query->latest('id')->paginate($perPage);

        $data = $sections->getCollection()->map(function (CourseSection $section): array {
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
        })->values();

        return $this->success($data, 200, [
            'pagination' => [
                'current_page' => $sections->currentPage(),
                'per_page' => $sections->perPage(),
                'total' => $sections->total(),
                'last_page' => $sections->lastPage(),
            ],
        ]);
    }
}
