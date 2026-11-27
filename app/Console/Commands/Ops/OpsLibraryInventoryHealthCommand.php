<?php

declare(strict_types=1);

namespace App\Console\Commands\Ops;

use App\Modules\Identity\Domain\Models\Institution;
use App\Shared\Reporting\ExecutiveReportDispatcher;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class OpsLibraryInventoryHealthCommand extends Command
{
    protected $signature = 'ops:library-inventory-health';

    protected $description = 'Monthly library inventory health report (out-of-stock books & severely overdue loans)';

    public function __construct(
        private readonly ExecutiveReportDispatcher $dispatcher,
    ) {
        parent::__construct();
    }

    public function handle(): int
    {
        $sent = 0;
        $overdueCutoff = now()->subDays(30);

        Institution::query()
            ->where('status', 'active')
            ->orderBy('id')
            ->chunkById(50, function (Collection $institutions) use ($overdueCutoff, &$sent): void {
                foreach ($institutions as $institution) {
                    $totalBooks = DB::table('books')
                        ->where('institution_id', $institution->id)
                        ->count();

                    $outOfStock = DB::table('books')
                        ->where('institution_id', $institution->id)
                        ->where('available_copies', '<=', 0)
                        ->count();

                    $severelyOverdue = DB::table('book_loans')
                        ->where('institution_id', $institution->id)
                        ->where('status', 'overdue')
                        ->where('due_at', '<', $overdueCutoff)
                        ->count();

                    $topBooks = DB::table('books')
                        ->where('institution_id', $institution->id)
                        ->where('available_copies', '<=', 0)
                        ->orderByDesc('total_copies')
                        ->limit(10)
                        ->get(['title', 'total_copies'])
                        ->map(fn (object $row): array => [$row->title, (int) $row->total_copies])
                        ->all();

                    $sent += $this->dispatcher->dispatch(
                        institutionId: $institution->id,
                        institutionName: $institution->name,
                        reportKey: 'ops_library_inventory_health',
                        reportTitle: 'Monthly Library Inventory Health',
                        scopeLabel: $institution->name,
                        roleSlugs: ['university_admin', 'student_affairs_staff'],
                        metrics: [
                            'Catalog Titles' => $totalBooks,
                            'Zero-Available Titles' => $outOfStock,
                            'Overdue > 30 Days' => $severelyOverdue,
                        ],
                        sections: [
                            [
                                'title' => 'Out-of-Stock Titles (Candidates for Procurement)',
                                'headers' => ['Book Title', 'Total Copies'],
                                'rows' => $topBooks,
                            ],
                        ],
                        severity: $severelyOverdue > 0 ? 'warning' : 'info',
                        scopeType: 'institution',
                        scopeId: $institution->id,
                        summaryText: "Monthly library stock and overdue circulation report for {$institution->name}.",
                    );
                }
            });

        $this->info("Dispatched library inventory health report to {$sent} recipient(s).");

        return self::SUCCESS;
    }
}
