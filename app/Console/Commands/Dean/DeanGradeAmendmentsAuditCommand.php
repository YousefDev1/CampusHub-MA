<?php

declare(strict_types=1);

namespace App\Console\Commands\Dean;

use App\Modules\Organization\Domain\Models\Faculty;
use App\Shared\Reporting\ExecutiveReportDispatcher;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class DeanGradeAmendmentsAuditCommand extends Command
{
    protected $signature = 'dean:grade-amendments-audit';

    protected $description = 'Audit weekly grade amendments within each faculty for the dean and registrar';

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
                    $amendments = DB::table('grade_amendments as ga')
                        ->join('student_course_grades as scg', 'scg.id', '=', 'ga.student_course_grade_id')
                        ->join('enrollments as e', 'e.id', '=', 'scg.enrollment_id')
                        ->join('course_offerings as co', 'co.id', '=', 'e.course_offering_id')
                        ->join('courses as c', 'c.id', '=', 'co.course_id')
                        ->join('departments as d', 'd.id', '=', 'c.department_id')
                        ->where('d.faculty_id', $faculty->id)
                        ->where('ga.created_at', '>=', $since)
                        ->orderByDesc('ga.id')
                        ->limit(25)
                        ->get(['c.code', 'ga.previous_score', 'ga.new_score', 'ga.status', 'ga.reason']);

                    $pendingCount = $amendments->where('status', 'pending')->count();
                    $approvedCount = $amendments->where('status', 'approved')->count();

                    $rows = $amendments->map(fn (object $row): array => [
                        $row->code,
                        (string) $row->previous_score,
                        (string) $row->new_score,
                        strtoupper((string) $row->status),
                    ])->all();

                    $sent += $this->dispatcher->dispatch(
                        institutionId: $faculty->institution_id,
                        institutionName: $faculty->institution?->name ?? 'University',
                        reportKey: 'dean_grade_amendments_audit',
                        reportTitle: 'Weekly Grade Amendments Audit',
                        scopeLabel: $faculty->name,
                        roleSlugs: ['faculty_admin', 'registrar'],
                        metrics: [
                            'Total Amendments (7d)' => $amendments->count(),
                            'Pending Approval' => $pendingCount,
                            'Approved' => $approvedCount,
                        ],
                        sections: [
                            [
                                'title' => 'Grade Amendment Requests (Last 7 Days)',
                                'headers' => ['Course', 'Previous', 'New', 'Status'],
                                'rows' => $rows,
                            ],
                        ],
                        severity: $pendingCount > 0 ? 'warning' : 'info',
                        scopeType: 'faculty',
                        scopeId: $faculty->id,
                        summaryText: "Weekly grade amendment audit for {$faculty->name}.",
                    );
                }
            });

        $this->info("Dispatched dean grade amendments audit to {$sent} recipient(s).");

        return self::SUCCESS;
    }
}
