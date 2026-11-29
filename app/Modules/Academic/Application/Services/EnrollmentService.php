<?php

declare(strict_types=1);

namespace App\Modules\Academic\Application\Services;

use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\Academic\Domain\Models\EnrollmentStatusHistory;
use App\Shared\Outbox\OutboxPublisher;
use Illuminate\Support\Facades\DB;

final class EnrollmentService
{
    public function __construct(
        private readonly OutboxPublisher $outboxPublisher,
    ) {
    }

    public function enroll(
        int $institutionId,
        int $studentId,
        int $offeringId,
        ?int $sectionId = null,
        ?int $actorId = null,
    ): Enrollment {
        return DB::transaction(function () use ($institutionId, $studentId, $offeringId, $sectionId, $actorId): Enrollment {
            /** @var CourseOffering $offering */
            $offering = CourseOffering::whereKey($offeringId)->lockForUpdate()->firstOrFail();

            $hasCapacity = $offering->enrolled_count < $offering->capacity;
            $status = $hasCapacity ? 'enrolled' : 'waitlisted';

            /** @var Enrollment $enrollment */
            $enrollment = Enrollment::query()->create([
                'institution_id' => $institutionId,
                'student_id' => $studentId,
                'course_offering_id' => $offering->id,
                'course_section_id' => $sectionId,
                'status' => $status,
                'enrolled_at' => $hasCapacity ? now() : null,
            ]);

            if ($hasCapacity) {
                $offering->increment('enrolled_count');
            }

            EnrollmentStatusHistory::query()->create([
                'enrollment_id' => $enrollment->id,
                'from_status' => null,
                'to_status' => $status,
                'changed_by' => $actorId,
                'reason' => $hasCapacity ? 'Enrolled within capacity' : 'Added to waitlist; offering at capacity',
            ]);

            if ($hasCapacity) {
                $this->outboxPublisher->record(
                    aggregateType: 'enrollment',
                    aggregateId: (string) $enrollment->public_id,
                    eventType: 'enrollment.confirmed',
                    payload: [
                        'enrollment_id' => $enrollment->id,
                        'public_id' => $enrollment->public_id,
                        'institution_id' => $institutionId,
                        'student_id' => $studentId,
                        'course_offering_id' => $offering->id,
                        'course_section_id' => $sectionId,
                        'status' => $status,
                    ],
                );
            }

            return $enrollment;
        });
    }

    public function drop(Enrollment $enrollment, ?int $actorId = null): void
    {
        DB::transaction(function () use ($enrollment, $actorId): void {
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

            $fromStatus = $lockedEnrollment->status;
            $lockedEnrollment->forceFill(['status' => 'dropped'])->save();

            EnrollmentStatusHistory::query()->create([
                'enrollment_id' => $enrollment->id,
                'from_status' => $fromStatus,
                'to_status' => 'dropped',
                'changed_by' => $actorId,
                'reason' => 'Student dropped course enrollment',
            ]);

            $this->outboxPublisher->record(
                aggregateType: 'enrollment',
                aggregateId: (string) $enrollment->public_id,
                eventType: 'enrollment.dropped',
                payload: [
                    'enrollment_id' => $enrollment->id,
                    'public_id' => $enrollment->public_id,
                    'institution_id' => $enrollment->institution_id,
                ],
            );
        });
    }
}
