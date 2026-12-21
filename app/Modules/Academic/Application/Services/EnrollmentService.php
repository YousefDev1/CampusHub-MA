<?php

declare(strict_types=1);

namespace App\Modules\Academic\Application\Services;

use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\Enrollment;
use Illuminate\Support\Facades\DB;

final class EnrollmentService
{
    public function enroll(
        int $institutionId,
        int $studentId,
        int $offeringId,
        ?int $sectionId = null,
        ?int $actorId = null,
    ): Enrollment {
        return DB::transaction(function () use ($institutionId, $studentId, $offeringId, $sectionId): Enrollment {
            /** @var CourseOffering $offering */
            $offering = CourseOffering::whereKey($offeringId)->lockForUpdate()->firstOrFail();

            $existing = Enrollment::withTrashed()
                ->where('student_id', $studentId)
                ->where('course_offering_id', $offering->id)
                ->lockForUpdate()
                ->first();

            if ($existing !== null && ! $existing->trashed() && $existing->status !== 'dropped') {
                abort(409, 'Student is already enrolled in this course offering.');
            }

            $hasCapacity = $offering->enrolled_count < $offering->capacity;
            $status = $hasCapacity ? 'enrolled' : 'waitlisted';

            if ($existing !== null) {
                if ($existing->trashed()) {
                    $existing->restore();
                }
                $existing->forceFill([
                    'course_section_id' => $sectionId,
                    'status' => $status,
                    'enrolled_at' => $hasCapacity ? now() : null,
                    'dropped_at' => null,
                ])->save();
                $enrollment = $existing->refresh();
            } else {
                /** @var Enrollment $enrollment */
                $enrollment = Enrollment::query()->create([
                    'institution_id' => $institutionId,
                    'student_id' => $studentId,
                    'course_offering_id' => $offering->id,
                    'course_section_id' => $sectionId,
                    'status' => $status,
                    'enrolled_at' => $hasCapacity ? now() : null,
                ]);
            }

            if ($hasCapacity) {
                $offering->increment('enrolled_count');
            }

            return $enrollment;
        });
    }

    public function drop(Enrollment $enrollment, ?int $actorId = null): void
    {
        DB::transaction(function () use ($enrollment): void {
            $lockedEnrollment = Enrollment::whereKey($enrollment->id)->lockForUpdate()->first();
            if (! $lockedEnrollment || $lockedEnrollment->status === 'dropped') {
                return;
            }

            if ($lockedEnrollment->status === 'enrolled') {
                $offering = CourseOffering::whereKey($lockedEnrollment->course_offering_id)->lockForUpdate()->first();
                if ($offering && $offering->enrolled_count > 0) {
                    $offering->decrement('enrolled_count');
                }
            }

            $lockedEnrollment->forceFill([
                'status' => 'dropped',
                'dropped_at' => now(),
            ])->save();
        });
    }
}
