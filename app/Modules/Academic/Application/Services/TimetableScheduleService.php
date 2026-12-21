<?php

declare(strict_types=1);

namespace App\Modules\Academic\Application\Services;

use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CourseInstructor;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\CourseSection;
use App\Modules\Organization\Domain\Models\Term;
use Illuminate\Support\Facades\DB;

final class TimetableScheduleService
{
    /**
     * Resolves a target CourseSection from course_section_id, course_offering_id, or course_id,
     * auto-creating an open offering and S1 section for a course when none exists yet.
     */
    public function resolveOrCreateSection(
        int $institutionId,
        ?int $courseSectionId,
        ?int $courseOfferingId,
        ?int $courseId,
    ): CourseSection {
        if ($courseSectionId !== null) {
            return CourseSection::query()
                ->where('institution_id', $institutionId)
                ->findOrFail($courseSectionId);
        }

        $offering = null;
        if ($courseOfferingId !== null) {
            $offering = CourseOffering::query()
                ->where('institution_id', $institutionId)
                ->findOrFail($courseOfferingId);
        } elseif ($courseId !== null) {
            $course = Course::query()
                ->where('institution_id', $institutionId)
                ->findOrFail($courseId);
            $offering = CourseOffering::query()
                ->where('institution_id', $institutionId)
                ->where('course_id', $course->id)
                ->latest('id')
                ->first();
            if ($offering === null) {
                $termId = Term::query()
                    ->where('institution_id', $institutionId)
                    ->orderByDesc('is_current')
                    ->latest('id')
                    ->value('id');
                if ($termId === null) {
                    abort(422, 'No active academic term found to schedule this course.');
                }
                $offering = CourseOffering::query()->create([
                    'institution_id' => $institutionId,
                    'course_id' => $course->id,
                    'term_id' => $termId,
                    'capacity' => 60,
                    'enrolled_count' => 0,
                    'status' => 'open',
                ]);
            }
        } else {
            abort(422, 'A course or course section is required.');
        }

        return CourseSection::query()->firstOrCreate(
            [
                'institution_id' => $institutionId,
                'course_offering_id' => $offering->id,
                'section_code' => 'S1',
            ],
            [
                'capacity' => $offering->capacity > 0 ? $offering->capacity : 60,
                'enrolled_count' => 0,
            ]
        );
    }

    /**
     * Checks room, instructor, and course-section time overlaps on the given day.
     *
     * @return array{message: string, field: string}|null
     */
    public function detectConflict(
        int $institutionId,
        int $courseSectionId,
        ?int $roomId,
        ?int $instructorEmployeeId,
        int $dayOfWeek,
        string $startsAt,
        string $endsAt,
        ?int $excludeSessionId = null,
    ): ?array {
        $startNorm = substr($startsAt, 0, 5);
        $endNorm = substr($endsAt, 0, 5);

        $sameDay = ClassSession::query()
            ->with(['courseSection.courseOffering.course', 'room', 'instructor.user'])
            ->where('institution_id', $institutionId)
            ->where('day_of_week', $dayOfWeek)
            ->when($excludeSessionId !== null, fn ($q) => $q->where('id', '!=', $excludeSessionId))
            ->get();

        $dayLabel = $this->dayName($dayOfWeek);

        foreach ($sameDay as $existing) {
            $exStart = substr((string) $existing->starts_at, 0, 5);
            $exEnd = substr((string) $existing->ends_at, 0, 5);
            // Adjacent intervals (e.g. 09:00-10:30 and 10:30-12:00) do NOT overlap
            if (! ($exStart < $endNorm && $exEnd > $startNorm)) {
                continue;
            }

            $otherCourse = $existing->courseSection?->courseOffering?->course?->code ?? 'another class';

            if ($roomId !== null && (int) $existing->room_id === $roomId) {
                $roomCode = $existing->room?->code ?? 'Selected room';
                return [
                    'field' => 'room_id',
                    'message' => "Room conflict: {$roomCode} is already booked on {$dayLabel} ({$exStart}–{$exEnd}) for {$otherCourse}.",
                ];
            }

            if ($instructorEmployeeId !== null && (int) $existing->instructor_employee_id === $instructorEmployeeId) {
                $instName = $existing->instructor?->user?->name ?? 'Selected instructor';
                return [
                    'field' => 'instructor_employee_id',
                    'message' => "Instructor conflict: {$instName} already has {$otherCourse} on {$dayLabel} ({$exStart}–{$exEnd}).",
                ];
            }

            if ((int) $existing->course_section_id === $courseSectionId) {
                return [
                    'field' => 'course_section_id',
                    'message' => "Schedule conflict: {$otherCourse} already has a session on {$dayLabel} ({$exStart}–{$exEnd}).",
                ];
            }
        }

        return null;
    }

    public function syncSectionInstructor(int $courseSectionId, ?int $employeeId): void
    {
        if ($employeeId === null) {
            return;
        }

        DB::transaction(function () use ($courseSectionId, $employeeId): void {
            CourseInstructor::query()->updateOrCreate(
                [
                    'course_section_id' => $courseSectionId,
                    'employee_id' => $employeeId,
                ],
                ['role' => 'primary']
            );
        });
    }

    private function dayName(int $day): string
    {
        return match ($day) {
            0 => 'Saturday',
            1 => 'Sunday',
            2 => 'Monday',
            3 => 'Tuesday',
            4 => 'Wednesday',
            5 => 'Thursday',
            6 => 'Friday',
            default => 'Day',
        };
    }
}
