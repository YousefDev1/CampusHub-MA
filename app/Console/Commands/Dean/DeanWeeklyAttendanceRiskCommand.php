<?php

declare(strict_types=1);

namespace App\Console\Commands\Dean;

use App\Modules\Organization\Domain\Models\Faculty;
use App\Shared\Reporting\ExecutiveReportDispatcher;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class DeanWeeklyAttendanceRiskCommand extends Command
{
    protected $signature = 'dean:weekly-attendance-risk {--threshold=15 : Absence percentage threshold}';

    protected $description = 'Alert faculty deans about students exceeding the absence risk threshold';

    public function __construct(
        private readonly ExecutiveReportDispatcher $dispatcher,
    ) {
        parent::__construct();
    }

    public function handle(): int
    {
        $threshold = max(1, (int) $this->option('threshold'));
        $sent = 0;

        Faculty::query()
            ->withoutGlobalScope('institution')
            ->with('institution')
            ->where('is_active', true)
            ->orderBy('id')
            ->chunkById(50, function (Collection $faculties) use ($threshold, &$sent): void {
                foreach ($faculties as $faculty) {
                    $atRisk = DB::table('attendance_records as ar')
                        ->join('students as s', 's.id', '=', 'ar.student_id')
                        ->join('users as u', 'u.id', '=', 's.user_id')
                        ->join('class_sessions as cls', 'cls.id', '=', 'ar.class_session_id')
                        ->join('course_sections as cs', 'cs.id', '=', 'cls.course_section_id')
                        ->join('course_offerings as co', 'co.id', '=', 'cs.course_offering_id')
                        ->join('courses as c', 'c.id', '=', 'co.course_id')
                        ->join('departments as d', 'd.id', '=', 'c.department_id')
                        ->where('d.faculty_id', $faculty->id)
                        ->groupBy('s.id', 'u.name', 's.student_number')
                        ->selectRaw("
                            s.student_number,
                            u.name as student_name,
                            COUNT(*) as total_sessions,
                            SUM(CASE WHEN ar.status = 'absent' THEN 1 ELSE 0 END) as absent_sessions
                        ")
                        ->havingRaw('COUNT(*) > 0 AND (SUM(CASE WHEN ar.status = \'absent\' THEN 1 ELSE 0 END) * 100.0 / COUNT(*)) >= ?', [$threshold])
                        ->limit(25)
                        ->get();

                    $rows = $atRisk->map(function (object $row): array {
                        $rate = round(((int) $row->absent_sessions / max(1, (int) $row->total_sessions)) * 100, 1);

                        return [$row->student_number, $row->student_name, "{$row->absent_sessions}/{$row->total_sessions}", "{$rate}%"];
                    })->all();

                    $sent += $this->dispatcher->dispatch(
                        institutionId: $faculty->institution_id,
                        institutionName: $faculty->institution?->name ?? 'University',
                        reportKey: 'dean_weekly_attendance_risk',
                        reportTitle: "Weekly Attendance Risk (>={$threshold}% Absence)",
                        scopeLabel: $faculty->name,
                        roleSlugs: ['faculty_admin'],
                        metrics: [
                            'At-Risk Students' => count($rows),
                            'Absence Threshold' => "{$threshold}%",
                        ],
                        sections: [
                            [
                                'title' => 'Students Approaching Deprivation Threshold',
                                'headers' => ['Student #', 'Name', 'Absent / Total', 'Absence %'],
                                'rows' => $rows,
                            ],
                        ],
                        severity: count($rows) > 0 ? 'warning' : 'info',
                        scopeType: 'faculty',
                        scopeId: $faculty->id,
                        summaryText: count($rows).' student(s) in '.$faculty->name." have an absence rate >= {$threshold}%.",
                    );
                }
            });

        $this->info("Dispatched dean attendance risk report to {$sent} recipient(s).");

        return self::SUCCESS;
    }
}
