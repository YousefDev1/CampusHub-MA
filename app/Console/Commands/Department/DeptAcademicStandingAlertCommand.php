<?php

declare(strict_types=1);

namespace App\Console\Commands\Department;

use App\Modules\Organization\Domain\Models\Department;
use App\Shared\Reporting\ExecutiveReportDispatcher;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class DeptAcademicStandingAlertCommand extends Command
{
    protected $signature = 'dept:academic-standing-alert';

    protected $description = 'Alert department heads and advisors about students on academic warning or probation';

    public function __construct(
        private readonly ExecutiveReportDispatcher $dispatcher,
    ) {
        parent::__construct();
    }

    public function handle(): int
    {
        $sent = 0;

        Department::query()
            ->withoutGlobalScope('institution')
            ->with('institution')
            ->where('is_active', true)
            ->orderBy('id')
            ->chunkById(50, function (Collection $departments) use (&$sent): void {
                foreach ($departments as $department) {
                    $flagged = DB::table('academic_standing as ast')
                        ->join('students as s', 's.id', '=', 'ast.student_id')
                        ->join('users as u', 'u.id', '=', 's.user_id')
                        ->join('enrollments as e', 'e.student_id', '=', 's.id')
                        ->join('course_offerings as co', 'co.id', '=', 'e.course_offering_id')
                        ->join('courses as c', 'c.id', '=', 'co.course_id')
                        ->where('c.department_id', $department->id)
                        ->where(function ($query): void {
                            $query->where('ast.cumulative_gpa', '<', 2.0)
                                ->orWhereIn('ast.standing', ['warning', 'probation', 'dismissed']);
                        })
                        ->distinct()
                        ->orderBy('ast.cumulative_gpa')
                        ->limit(25)
                        ->get(['s.student_number', 'u.name', 'ast.cumulative_gpa', 'ast.standing']);

                    $rows = $flagged->map(fn (object $row): array => [
                        $row->student_number,
                        $row->name,
                        number_format((float) $row->cumulative_gpa, 2),
                        strtoupper((string) $row->standing),
                    ])->all();

                    $sent += $this->dispatcher->dispatch(
                        institutionId: $department->institution_id,
                        institutionName: $department->institution?->name ?? 'University',
                        reportKey: 'dept_academic_standing_alert',
                        reportTitle: 'Academic Standing & Probation Alert',
                        scopeLabel: $department->name,
                        roleSlugs: ['department_head', 'academic_advisor'],
                        metrics: [
                            'Flagged Students' => count($rows),
                        ],
                        sections: [
                            [
                                'title' => 'Students on Warning / Probation / GPA < 2.00',
                                'headers' => ['Student #', 'Name', 'CGPA', 'Standing'],
                                'rows' => $rows,
                            ],
                        ],
                        severity: count($rows) > 0 ? 'warning' : 'info',
                        scopeType: 'department',
                        scopeId: $department->id,
                        summaryText: count($rows)." student(s) in {$department->name} require academic advising follow-up.",
                    );
                }
            });

        $this->info("Dispatched department academic standing alerts to {$sent} recipient(s).");

        return self::SUCCESS;
    }
}
