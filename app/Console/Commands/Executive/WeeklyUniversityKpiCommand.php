<?php

declare(strict_types=1);

namespace App\Console\Commands\Executive;

use App\Modules\Identity\Domain\Models\Institution;
use App\Shared\Reporting\ExecutiveReportDispatcher;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class WeeklyUniversityKpiCommand extends Command
{
    protected $signature = 'exec:weekly-university-kpi';

    protected $description = 'Send weekly university-wide KPI comparison across faculties to leadership';

    public function __construct(
        private readonly ExecutiveReportDispatcher $dispatcher,
    ) {
        parent::__construct();
    }

    public function handle(): int
    {
        $sent = 0;
        $since = now()->subDays(7);

        Institution::query()
            ->where('status', 'active')
            ->orderBy('id')
            ->chunkById(50, function (Collection $institutions) use ($since, &$sent): void {
                foreach ($institutions as $institution) {
                    $activeStudents = DB::table('students')
                        ->where('institution_id', $institution->id)
                        ->count();

                    $openRequests = DB::table('service_requests')
                        ->where('institution_id', $institution->id)
                        ->whereIn('status', ['submitted', 'in_review'])
                        ->count();

                    $resolvedRequests = DB::table('service_requests')
                        ->where('institution_id', $institution->id)
                        ->whereIn('status', ['approved', 'completed', 'rejected'])
                        ->where('updated_at', '>=', $since)
                        ->count();

                    $openComplaints = DB::table('complaints')
                        ->where('institution_id', $institution->id)
                        ->where('status', 'open')
                        ->count();

                    $facultyRows = DB::table('faculties as f')
                        ->leftJoin('departments as d', 'd.faculty_id', '=', 'f.id')
                        ->leftJoin('courses as c', 'c.department_id', '=', 'd.id')
                        ->leftJoin('course_offerings as co', 'co.course_id', '=', 'c.id')
                        ->leftJoin('enrollments as e', function ($join): void {
                            $join->on('e.course_offering_id', '=', 'co.id')
                                ->where('e.status', '=', 'enrolled');
                        })
                        ->where('f.institution_id', $institution->id)
                        ->where('f.is_active', true)
                        ->groupBy('f.id', 'f.name')
                        ->selectRaw('f.name as faculty_name, COUNT(DISTINCT e.student_id) as student_count')
                        ->orderBy('f.name')
                        ->get()
                        ->map(fn (object $row): array => [$row->faculty_name, (int) $row->student_count])
                        ->all();

                    $sent += $this->dispatcher->dispatch(
                        institutionId: $institution->id,
                        institutionName: $institution->name,
                        reportKey: 'weekly_university_kpi',
                        reportTitle: 'Weekly University KPI Digest',
                        scopeLabel: $institution->name,
                        roleSlugs: ['university_admin'],
                        metrics: [
                            'Total Students' => $activeStudents,
                            'Open Service Requests' => $openRequests,
                            '7d Resolved Requests' => $resolvedRequests,
                            'Open Complaints' => $openComplaints,
                        ],
                        sections: [
                            [
                                'title' => 'Active Faculties Overview',
                                'headers' => ['Faculty', 'Enrolled Students'],
                                'rows' => $facultyRows,
                            ],
                        ],
                        severity: 'info',
                        scopeType: 'institution',
                        scopeId: $institution->id,
                        summaryText: "Weekly operational and service-level KPIs for {$institution->name}.",
                    );
                }
            });

        $this->info("Dispatched weekly university KPI digest to {$sent} recipient(s).");

        return self::SUCCESS;
    }
}
