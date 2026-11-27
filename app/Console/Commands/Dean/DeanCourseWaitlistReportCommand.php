<?php

declare(strict_types=1);

namespace App\Console\Commands\Dean;

use App\Modules\Organization\Domain\Models\Faculty;
use App\Shared\Reporting\ExecutiveReportDispatcher;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class DeanCourseWaitlistReportCommand extends Command
{
    protected $signature = 'dean:course-drop-waitlist-report';

    protected $description = 'Report full course sections with high waitlist demand to faculty deans';

    public function __construct(
        private readonly ExecutiveReportDispatcher $dispatcher,
    ) {
        parent::__construct();
    }

    public function handle(): int
    {
        $sent = 0;

        Faculty::query()
            ->withoutGlobalScope('institution')
            ->with('institution')
            ->where('is_active', true)
            ->orderBy('id')
            ->chunkById(50, function (Collection $faculties) use (&$sent): void {
                foreach ($faculties as $faculty) {
                    $sections = DB::table('course_sections as cs')
                        ->join('course_offerings as co', 'co.id', '=', 'cs.course_offering_id')
                        ->join('courses as c', 'c.id', '=', 'co.course_id')
                        ->join('departments as d', 'd.id', '=', 'c.department_id')
                        ->leftJoin('enrollments as e', function ($join): void {
                            $join->on('e.course_offering_id', '=', 'co.id')
                                ->where('e.status', '=', 'waitlisted');
                        })
                        ->where('d.faculty_id', $faculty->id)
                        ->where('cs.capacity', '>', 0)
                        ->whereRaw('(cs.enrolled_count * 100.0 / cs.capacity) >= 95')
                        ->groupBy('cs.id', 'c.code', 'cs.section_code', 'cs.enrolled_count', 'cs.capacity')
                        ->selectRaw('c.code, cs.section_code, cs.enrolled_count, cs.capacity, COUNT(e.id) as waitlist_count')
                        ->orderByDesc('waitlist_count')
                        ->limit(20)
                        ->get();

                    $rows = $sections->map(fn (object $row): array => [
                        "{$row->code} ({$row->section_code})",
                        "{$row->enrolled_count}/{$row->capacity}",
                        (int) $row->waitlist_count,
                    ])->all();

                    $totalWaitlisted = $sections->sum(fn (object $row): int => (int) $row->waitlist_count);

                    $sent += $this->dispatcher->dispatch(
                        institutionId: $faculty->institution_id,
                        institutionName: $faculty->institution?->name ?? 'University',
                        reportKey: 'dean_course_waitlist',
                        reportTitle: 'High-Demand Sections & Waitlist Report',
                        scopeLabel: $faculty->name,
                        roleSlugs: ['faculty_admin', 'registrar'],
                        metrics: [
                            'Near-Full Sections' => count($rows),
                            'Waitlisted Students' => $totalWaitlisted,
                        ],
                        sections: [
                            [
                                'title' => 'Sections >= 95% Capacity',
                                'headers' => ['Course / Section', 'Enrolled / Capacity', 'Waitlisted'],
                                'rows' => $rows,
                            ],
                        ],
                        severity: $totalWaitlisted > 0 ? 'warning' : 'info',
                        scopeType: 'faculty',
                        scopeId: $faculty->id,
                        summaryText: count($rows)." section(s) in {$faculty->name} are at or above 95% capacity.",
                    );
                }
            });

        $this->info("Dispatched dean course waitlist report to {$sent} recipient(s).");

        return self::SUCCESS;
    }
}
