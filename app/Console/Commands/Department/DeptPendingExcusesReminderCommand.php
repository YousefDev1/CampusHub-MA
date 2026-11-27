<?php

declare(strict_types=1);

namespace App\Console\Commands\Department;

use App\Modules\Organization\Domain\Models\Department;
use App\Shared\Reporting\ExecutiveReportDispatcher;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class DeptPendingExcusesReminderCommand extends Command
{
    protected $signature = 'dept:pending-excuses-reminder {--hours=48 : Pending threshold in hours}';

    protected $description = 'Remind department heads about attendance excuse requests pending review';

    public function __construct(
        private readonly ExecutiveReportDispatcher $dispatcher,
    ) {
        parent::__construct();
    }

    public function handle(): int
    {
        $hours = max(1, (int) $this->option('hours'));
        $cutoff = now()->subHours($hours);
        $sent = 0;

        Department::query()
            ->withoutGlobalScope('institution')
            ->with('institution')
            ->where('is_active', true)
            ->orderBy('id')
            ->chunkById(50, function (Collection $departments) use ($cutoff, $hours, &$sent): void {
                foreach ($departments as $department) {
                    $pendingCount = DB::table('attendance_excuse_requests as aer')
                        ->join('attendance_records as ar', 'ar.id', '=', 'aer.attendance_record_id')
                        ->join('class_sessions as cls', 'cls.id', '=', 'ar.class_session_id')
                        ->join('course_sections as cs', 'cs.id', '=', 'cls.course_section_id')
                        ->join('course_offerings as co', 'co.id', '=', 'cs.course_offering_id')
                        ->join('courses as c', 'c.id', '=', 'co.course_id')
                        ->where('c.department_id', $department->id)
                        ->where('aer.status', 'pending')
                        ->where('aer.created_at', '<', $cutoff)
                        ->distinct()
                        ->count('aer.id');

                    if ($pendingCount === 0) {
                        continue;
                    }

                    $sent += $this->dispatcher->dispatch(
                        institutionId: $department->institution_id,
                        institutionName: $department->institution?->name ?? 'University',
                        reportKey: 'dept_pending_excuses',
                        reportTitle: "Pending Attendance Excuses (>{$hours}h)",
                        scopeLabel: $department->name,
                        roleSlugs: ['department_head'],
                        metrics: [
                            'Pending Excuses' => $pendingCount,
                            'Threshold' => "{$hours}h",
                        ],
                        sections: [],
                        severity: 'warning',
                        scopeType: 'department',
                        scopeId: $department->id,
                        summaryText: "{$pendingCount} attendance excuse request(s) in {$department->name} have been pending for over {$hours} hours.",
                    );
                }
            });

        $this->info("Dispatched pending excuse reminders to {$sent} recipient(s).");

        return self::SUCCESS;
    }
}
