<?php

declare(strict_types=1);

namespace App\Console\Commands;

use App\Modules\Communications\Domain\Models\Notification;
use App\Modules\Finance\Domain\Models\FinancialHold;
use App\Modules\Finance\Domain\Models\StudentFeeAssessment;
use App\Shared\Outbox\OutboxPublisher;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class ApplyOverdueFinancialHoldsCommand extends Command
{
    /**
     * The name and signature of the console command.
     */
    protected $signature = 'finance:apply-overdue-holds';

    /**
     * The console command description.
     */
    protected $description = 'Mark past-due student fee assessments as overdue and apply financial holds';

    public function __construct(
        private readonly OutboxPublisher $outboxPublisher,
    ) {
        parent::__construct();
    }

    public function handle(): int
    {
        $overdueAssessments = 0;
        $holdsApplied = 0;

        StudentFeeAssessment::query()
            ->withoutGlobalScope('institution')
            ->with(['feeType'])
            ->whereIn('status', ['unpaid', 'partial'])
            ->whereNotNull('due_date')
            ->where('due_date', '<', today())
            ->whereColumn('paid_amount', '<', 'total_amount')
            ->orderBy('id')
            ->chunkById(200, function (Collection $assessments) use (&$overdueAssessments, &$holdsApplied): void {
                foreach ($assessments as $assessment) {
                    DB::transaction(function () use ($assessment, &$overdueAssessments, &$holdsApplied): void {
                        $locked = StudentFeeAssessment::query()
                            ->withoutGlobalScope('institution')
                            ->whereKey($assessment->id)
                            ->whereIn('status', ['unpaid', 'partial'])
                            ->lockForUpdate()
                            ->first();

                        if ($locked === null) {
                            return;
                        }

                        $locked->update(['status' => 'overdue']);
                        $overdueAssessments++;

                        $hasActiveHold = FinancialHold::query()
                            ->withoutGlobalScope('institution')
                            ->where('institution_id', $locked->institution_id)
                            ->where('student_id', $locked->student_id)
                            ->where('is_active', true)
                            ->exists();

                        if ($hasActiveHold) {
                            return;
                        }

                        $feeName = $assessment->feeType?->name ?? 'Tuition/Fee';

                        $hold = FinancialHold::query()->create([
                            'institution_id' => $locked->institution_id,
                            'student_id' => $locked->student_id,
                            'reason' => "Overdue balance for {$feeName} (due {$locked->due_date?->toDateString()}).",
                            'is_active' => true,
                        ]);

                        Notification::query()->create([
                            'institution_id' => $locked->institution_id,
                            'user_id' => $locked->student_id,
                            'type' => 'finance.hold.applied',
                            'title' => 'Financial Hold Applied',
                            'body' => "A financial hold has been placed on your account due to an overdue {$feeName} balance.",
                            'data_json' => [
                                'hold_public_id' => $hold->public_id,
                                'assessment_public_id' => $locked->public_id,
                            ],
                        ]);

                        $this->outboxPublisher->record(
                            aggregateType: 'financial_hold',
                            aggregateId: (string) $hold->public_id,
                            eventType: 'finance.hold.applied',
                            payload: [
                                'hold_id' => $hold->id,
                                'public_id' => $hold->public_id,
                                'institution_id' => $hold->institution_id,
                                'student_id' => $hold->student_id,
                                'assessment_id' => $locked->id,
                            ],
                        );

                        $holdsApplied++;
                    });
                }
            });

        $this->info("Marked {$overdueAssessments} assessment(s) overdue and applied {$holdsApplied} financial hold(s).");

        return self::SUCCESS;
    }
}
