<?php

declare(strict_types=1);

namespace App\Console\Commands\Ops;

use App\Modules\Identity\Domain\Models\Institution;
use App\Shared\Reporting\ExecutiveReportDispatcher;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class OpsCommunityModerationDigestCommand extends Command
{
    protected $signature = 'ops:community-moderation-digest';

    protected $description = 'Daily digest of pending content reports and user blocks for student affairs';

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
                    $pendingReports = DB::table('content_reports')
                        ->where('institution_id', $institution->id)
                        ->where('status', 'pending')
                        ->count();

                    $newReports24h = DB::table('content_reports')
                        ->where('institution_id', $institution->id)
                        ->where('created_at', '>=', $since)
                        ->count();

                    $newBlocks24h = DB::table('user_blocks')
                        ->where('institution_id', $institution->id)
                        ->where('created_at', '>=', $since)
                        ->count();

                    $sent += $this->dispatcher->dispatch(
                        institutionId: $institution->id,
                        institutionName: $institution->name,
                        reportKey: 'ops_community_moderation',
                        reportTitle: 'Daily Community Moderation Digest',
                        scopeLabel: $institution->name,
                        roleSlugs: ['student_affairs_staff', 'university_admin'],
                        metrics: [
                            'Pending Reports' => $pendingReports,
                            'New Reports (24h)' => $newReports24h,
                            'User Blocks (24h)' => $newBlocks24h,
                        ],
                        sections: [],
                        severity: $pendingReports > 5 ? 'warning' : 'info',
                        scopeType: 'institution',
                        scopeId: $institution->id,
                        summaryText: "Daily community safety & moderation summary for {$institution->name}.",
                    );
                }
            });

        $this->info("Dispatched community moderation digest to {$sent} recipient(s).");

        return self::SUCCESS;
    }
}
