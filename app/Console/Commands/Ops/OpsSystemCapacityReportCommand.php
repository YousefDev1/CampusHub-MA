<?php

declare(strict_types=1);

namespace App\Console\Commands\Ops;

use App\Modules\Identity\Domain\Models\Institution;
use App\Shared\Reporting\ExecutiveReportDispatcher;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class OpsSystemCapacityReportCommand extends Command
{
    protected $signature = 'ops:system-capacity-report';

    protected $description = 'Weekly storage consumption, failed queue jobs, and outbox error report for IT admins';

    public function __construct(
        private readonly ExecutiveReportDispatcher $dispatcher,
    ) {
        parent::__construct();
    }

    public function handle(): int
    {
        $sent = 0;

        $failedJobs = DB::table('failed_jobs')->count();
        $failedOutbox = DB::table('outbox_events')->whereNotNull('failed_at')->count();

        Institution::query()
            ->where('status', 'active')
            ->orderBy('id')
            ->chunkById(50, function (Collection $institutions) use ($failedJobs, $failedOutbox, &$sent): void {
                foreach ($institutions as $institution) {
                    $fileCount = DB::table('media_files')
                        ->where('institution_id', $institution->id)
                        ->count();

                    $totalBytes = (int) DB::table('media_files')
                        ->where('institution_id', $institution->id)
                        ->sum('size_bytes');

                    $totalMb = round($totalBytes / (1024 * 1024), 2).' MB';

                    $sent += $this->dispatcher->dispatch(
                        institutionId: $institution->id,
                        institutionName: $institution->name,
                        reportKey: 'ops_system_capacity',
                        reportTitle: 'Weekly System Capacity & Reliability Report',
                        scopeLabel: $institution->name,
                        roleSlugs: ['super_admin', 'university_admin'],
                        metrics: [
                            'Stored Files' => $fileCount,
                            'Storage Used' => $totalMb,
                            'Failed Queue Jobs' => $failedJobs,
                            'Failed Outbox Events' => $failedOutbox,
                        ],
                        sections: [],
                        severity: ($failedJobs > 0 || $failedOutbox > 0) ? 'warning' : 'info',
                        scopeType: 'institution',
                        scopeId: $institution->id,
                        summaryText: "Weekly R2 storage and queue health report for {$institution->name}.",
                    );
                }
            });

        $this->info("Dispatched system capacity report to {$sent} recipient(s).");

        return self::SUCCESS;
    }
}
