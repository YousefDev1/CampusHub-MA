<?php

declare(strict_types=1);

namespace App\Console\Commands\Dean;

use App\Modules\Organization\Domain\Models\Faculty;
use App\Shared\Reporting\ExecutiveReportDispatcher;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class DeanFacultyWorkloadCommand extends Command
{
    protected $signature = 'dean:faculty-workload-attendance';

    protected $description = 'Report scheduled class sessions vs recorded attendance activity to faculty deans';

    public function __construct(
        private readonly ExecutiveReportDispatcher $dispatcher,
    ) {
        parent::__construct();
    }

    public function handle(): int
    {
        $sent = 0;
        $since = now()->subDays(7);

        Faculty::query()
            ->withoutGlobalScope('institution')
            ->with('institution')
            ->where('is_active', true)
            ->orderBy('id')
            ->chunkById(50, function (Collection $faculties) use ($since, &$sent): void {
                foreach ($faculties as $faculty) {
                    $totalSessions = DB::table('class_sessions as cls')
                        ->join('course_sections as cs', 'cs.id', '=', 'cls.course_section_id')
                        ->join('course_offerings as co', 'co.id', '=', 'cs.course_offering_id')
                        ->join('courses as c', 'c.id', '=', 'co.course_id')
                        ->join('departments as d', 'd.id', '=', 'c.department_id')
                        ->where('d.faculty_id', $faculty->id)
                        ->count();

                    $sessionsWithAttendance = DB::table('attendance_records as ar')
                        ->join('class_sessions as cls', 'cls.id', '=', 'ar.class_session_id')
                        ->join('course_sections as cs', 'cs.id', '=', 'cls.course_section_id')
                        ->join('course_offerings as co', 'co.id', '=', 'cs.course_offering_id')
                        ->join('courses as c', 'c.id', '=', 'co.course_id')
                        ->join('departments as d', 'd.id', '=', 'c.department_id')
                        ->where('d.faculty_id', $faculty->id)
                        ->where('ar.recorded_at', '>=', $since)
                        ->distinct()
                        ->count('cls.id');

                    $coverage = $totalSessions > 0
                        ? round(($sessionsWithAttendance / $totalSessions) * 100, 1).'%'
                        : 'N/A';

                    $sent += $this->dispatcher->dispatch(
                        institutionId: $faculty->institution_id,
                        institutionName: $faculty->institution?->name ?? 'University',
                        reportKey: 'dean_faculty_workload',
                        reportTitle: 'Weekly Teaching & Attendance Coverage',
                        scopeLabel: $faculty->name,
                        roleSlugs: ['faculty_admin'],
                        metrics: [
                            'Scheduled Sessions' => $totalSessions,
                            'Sessions Logged (7d)' => $sessionsWithAttendance,
                            'Logging Coverage' => $coverage,
                        ],
                        sections: [],
                        severity: 'info',
                        scopeType: 'faculty',
                        scopeId: $faculty->id,
                        summaryText: "Weekly class session attendance logging summary for {$faculty->name}.",
                    );
                }
            });

        $this->info("Dispatched dean faculty workload report to {$sent} recipient(s).");

        return self::SUCCESS;
    }
}
