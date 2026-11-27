<?php

declare(strict_types=1);

namespace App\Console\Commands\Executive;

use App\Modules\Identity\Domain\Models\Institution;
use App\Shared\Reporting\ExecutiveReportDispatcher;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class PresidentMorningBriefCommand extends Command
{
    protected $signature = 'exec:president-morning-brief';

    protected $description = 'Send daily morning executive briefing to university leadership';

    public function __construct(
        private readonly ExecutiveReportDispatcher $dispatcher,
    ) {
        parent::__construct();
    }

    public function handle(): int
    {
        $sent = 0;
        $since = now()->subDay();

        Institution::query()
            ->where('status', 'active')
            ->orderBy('id')
            ->chunkById(50, function (Collection $institutions) use ($since, &$sent): void {
                foreach ($institutions as $institution) {
                    $totalAttendance = DB::table('attendance_records')
                        ->where('institution_id', $institution->id)
                        ->where('recorded_at', '>=', $since)
                        ->count();

                    $presentCount = DB::table('attendance_records')
                        ->where('institution_id', $institution->id)
                        ->where('recorded_at', '>=', $since)
                        ->whereIn('status', ['present', 'late'])
                        ->count();

                    $attendanceRate = $totalAttendance > 0
                        ? round(($presentCount / $totalAttendance) * 100, 1).'%'
                        : 'N/A';

                    $recentIncidents = DB::table('security_incidents')
                        ->where('institution_id', $institution->id)
                        ->where('created_at', '>=', $since)
                        ->count();

                    $openComplaints = DB::table('complaints')
                        ->where('institution_id', $institution->id)
                        ->whereIn('status', ['open', 'in_progress'])
                        ->count();

                    $revenue24h = (float) DB::table('payment_transactions')
                        ->where('institution_id', $institution->id)
                        ->where('status', 'succeeded')
                        ->where('created_at', '>=', $since)
                        ->sum('amount');

                    $failedJobs = DB::table('failed_jobs')->count();

                    $severity = $recentIncidents > 0 ? 'warning' : 'info';

                    $sent += $this->dispatcher->dispatch(
                        institutionId: $institution->id,
                        institutionName: $institution->name,
                        reportKey: 'president_morning_brief',
                        reportTitle: 'Daily Executive Morning Brief',
                        scopeLabel: $institution->name,
                        roleSlugs: ['university_admin'],
                        metrics: [
                            '24h Attendance' => $attendanceRate,
                            '24h Security Incidents' => $recentIncidents,
                            'Open Complaints' => $openComplaints,
                            '24h Collections' => number_format($revenue24h, 2),
                        ],
                        sections: [
                            [
                                'title' => 'System Health Snapshot',
                                'headers' => ['Indicator', 'Value'],
                                'rows' => [
                                    ['Total Attendance Records (24h)', $totalAttendance],
                                    ['Open Complaints', $openComplaints],
                                    ['Global Failed Queue Jobs', $failedJobs],
                                ],
                            ],
                        ],
                        severity: $severity,
                        scopeType: 'institution',
                        scopeId: $institution->id,
                        summaryText: "Morning operational snapshot for {$institution->name} covering the past 24 hours.",
                    );
                }
            });

        $this->info("Dispatched president morning brief to {$sent} recipient(s).");

        return self::SUCCESS;
    }
}
