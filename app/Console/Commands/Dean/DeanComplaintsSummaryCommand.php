<?php

declare(strict_types=1);

namespace App\Console\Commands\Dean;

use App\Modules\Organization\Domain\Models\Faculty;
use App\Shared\Reporting\ExecutiveReportDispatcher;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class DeanComplaintsSummaryCommand extends Command
{
    protected $signature = 'dean:complaints-sentiment-summary';

    protected $description = 'Send weekly complaints and content moderation summary to faculty deans';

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
                    $openComplaints = DB::table('complaints')
                        ->where('institution_id', $faculty->institution_id)
                        ->where('status', 'open')
                        ->count();

                    $newComplaints7d = DB::table('complaints')
                        ->where('institution_id', $faculty->institution_id)
                        ->where('created_at', '>=', $since)
                        ->count();

                    $byCategory = DB::table('complaints')
                        ->where('institution_id', $faculty->institution_id)
                        ->where('created_at', '>=', $since)
                        ->groupBy('category')
                        ->selectRaw('category, COUNT(*) as total')
                        ->get()
                        ->map(fn (object $row): array => [$row->category, (int) $row->total])
                        ->all();

                    $sent += $this->dispatcher->dispatch(
                        institutionId: $faculty->institution_id,
                        institutionName: $faculty->institution?->name ?? 'University',
                        reportKey: 'dean_complaints_summary',
                        reportTitle: 'Weekly Student Complaints Summary',
                        scopeLabel: $faculty->name,
                        roleSlugs: ['faculty_admin'],
                        metrics: [
                            'Open Complaints' => $openComplaints,
                            'New (Last 7 Days)' => $newComplaints7d,
                        ],
                        sections: [
                            [
                                'title' => '7-Day Complaints by Category',
                                'headers' => ['Category', 'Count'],
                                'rows' => $byCategory,
                            ],
                        ],
                        severity: $openComplaints > 10 ? 'warning' : 'info',
                        scopeType: 'faculty',
                        scopeId: $faculty->id,
                        summaryText: "Weekly student feedback and complaints overview for {$faculty->name}.",
                    );
                }
            });

        $this->info("Dispatched dean complaints summary to {$sent} recipient(s).");

        return self::SUCCESS;
    }
}
