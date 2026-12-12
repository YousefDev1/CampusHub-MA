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

            $existing = Enrollment::withTrashed()
                ->where('student_id', $studentId)
                ->where('course_offering_id', $offering->id)
                ->lockForUpdate()
                ->first();

            if ($existing !== null && ! $existing->trashed() && $existing->status !== 'dropped') {
                abort(409, 'Student is already enrolled or waitlisted in this course offering.');
            }

            $hasCapacity = $offering->enrolled_count < $offering->capacity;
            $status = $hasCapacity ? 'enrolled' : 'waitlisted';

            if ($existing !== null) {
                $fromStatus = $existing->trashed() ? 'dropped' : $existing->status;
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
                $fromStatus = null;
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

            EnrollmentStatusHistory::query()->create([
                'enrollment_id' => $enrollment->id,
                'from_status' => $fromStatus,
                'to_status' => $status,
                'changed_by' => $actorId,
                'reason' => $fromStatus === 'dropped'
                    ? ($hasCapacity ? 'Re-enrolled within capacity' : 'Re-added to waitlist; offering at capacity')
                    : ($hasCapacity ? 'Enrolled within capacity' : 'Added to waitlist; offering at capacity'),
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

            $promoted = null;
            if ($lockedEnrollment->status === 'enrolled') {
                $offering = CourseOffering::whereKey($lockedEnrollment->course_offering_id)->lockForUpdate()->first();
                if ($offering && $offering->enrolled_count > 0) {
                    $offering->decrement('enrolled_count');
                }

                if ($offering && $offering->enrolled_count < $offering->capacity) {
                    $nextWaitlisted = Enrollment::query()
                        ->where('course_offering_id', $offering->id)
                        ->where('status', 'waitlisted')
                        ->orderBy('id')
                        ->lockForUpdate()
                        ->first();

                    if ($nextWaitlisted) {
                        $nextWaitlisted->forceFill([
                            'status' => 'enrolled',
                            'enrolled_at' => now(),
                        ])->save();

                        $offering->increment('enrolled_count');

                        EnrollmentStatusHistory::query()->create([
                            'enrollment_id' => $nextWaitlisted->id,
                            'from_status' => 'waitlisted',
                            'to_status' => 'enrolled',
                            'changed_by' => $actorId,
                            'reason' => 'Automatically promoted from waitlist after seat opened',
                        ]);

                        $promoted = $nextWaitlisted;
                    }
                }
            }

            $fromStatus = $lockedEnrollment->status;
            $lockedEnrollment->forceFill([
                'status' => 'dropped',
                'dropped_at' => now(),
            ])->save();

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

            if ($promoted !== null) {
                $this->outboxPublisher->record(
                    aggregateType: 'enrollment',
                    aggregateId: (string) $promoted->public_id,
                    eventType: 'enrollment.confirmed',
                    payload: [
                        'enrollment_id' => $promoted->id,
                        'public_id' => $promoted->public_id,
                        'institution_id' => $promoted->institution_id,
                        'student_id' => $promoted->student_id,
                        'course_offering_id' => $promoted->course_offering_id,
                        'course_section_id' => $promoted->course_section_id,
                        'status' => 'enrolled',
                        'promoted_from_waitlist' => true,
                    ],
                );
            }
        });
    }
}
