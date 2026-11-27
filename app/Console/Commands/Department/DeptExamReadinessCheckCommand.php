<?php

declare(strict_types=1);

namespace App\Console\Commands\Department;

use App\Modules\Organization\Domain\Models\Department;
use App\Shared\Reporting\ExecutiveReportDispatcher;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class DeptExamReadinessCheckCommand extends Command
{
    protected $signature = 'dept:exam-readiness-check {--days=7 : Lookahead days for upcoming exams}';

    protected $description = 'Verify upcoming exam sessions have rooms assigned and sufficient capacity';

    public function __construct(
        private readonly ExecutiveReportDispatcher $dispatcher,
    ) {
        parent::__construct();
    }

    public function handle(): int
    {
        $days = max(1, (int) $this->option('days'));
        $windowEnd = now()->addDays($days);
        $sent = 0;

        Department::query()
            ->withoutGlobalScope('institution')
            ->with('institution')
            ->where('is_active', true)
            ->orderBy('id')
            ->chunkById(50, function (Collection $departments) use ($windowEnd, $days, &$sent): void {
                foreach ($departments as $department) {
                    $sessions = DB::table('exam_sessions as es')
                        ->join('course_offerings as co', 'co.id', '=', 'es.course_offering_id')
                        ->join('courses as c', 'c.id', '=', 'co.course_id')
                        ->leftJoin('rooms as r', 'r.id', '=', 'es.room_id')
                        ->where('c.department_id', $department->id)
                        ->whereBetween('es.starts_at', [now(), $windowEnd])
                        ->selectRaw('c.code, es.exam_type, es.starts_at, es.room_id, r.code as room_code, r.capacity as room_capacity')
                        ->get();

                    if ($sessions->isEmpty()) {
                        continue;
                    }

                    $missingRooms = $sessions->whereNull('room_id');
                    $rows = $missingRooms->map(fn (object $row): array => [
                        $row->code,
                        strtoupper((string) $row->exam_type),
                        (string) $row->starts_at,
                        'UNASSIGNED',
                    ])->values()->all();

                    $sent += $this->dispatcher->dispatch(
                        institutionId: $department->institution_id,
                        institutionName: $department->institution?->name ?? 'University',
                        reportKey: 'dept_exam_readiness',
                        reportTitle: "Exam Readiness Check (Next {$days} Days)",
                        scopeLabel: $department->name,
                        roleSlugs: ['department_head', 'registrar'],
                        metrics: [
                            'Upcoming Exams' => $sessions->count(),
                            'Missing Room' => $missingRooms->count(),
                        ],
                        sections: [
                            [
                                'title' => 'Exam Sessions Missing Room Assignment',
                                'headers' => ['Course', 'Type', 'Starts At', 'Room'],
                                'rows' => $rows,
                            ],
                        ],
                        severity: $missingRooms->isNotEmpty() ? 'critical' : 'info',
                        scopeType: 'department',
                        scopeId: $department->id,
                        summaryText: $missingRooms->count()." upcoming exam(s) in {$department->name} are missing room assignments.",
                    );
                }
            });

        $this->info("Dispatched department exam readiness checks to {$sent} recipient(s).");

        return self::SUCCESS;
    }
}
