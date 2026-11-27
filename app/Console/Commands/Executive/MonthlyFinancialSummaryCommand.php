<?php

declare(strict_types=1);

namespace App\Console\Commands\Executive;

use App\Modules\Identity\Domain\Models\Institution;
use App\Shared\Reporting\ExecutiveReportDispatcher;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class MonthlyFinancialSummaryCommand extends Command
{
    protected $signature = 'exec:monthly-financial-summary';

    protected $description = 'Send monthly financial collections, overdue balances, and holds summary';

    public function __construct(
        private readonly ExecutiveReportDispatcher $dispatcher,
    ) {
        parent::__construct();
    }

    public function handle(): int
    {
        $sent = 0;
        $monthStart = now()->subMonth()->startOfMonth();

        Institution::query()
            ->where('status', 'active')
            ->orderBy('id')
            ->chunkById(50, function (Collection $institutions) use ($monthStart, &$sent): void {
                foreach ($institutions as $institution) {
                    $totalAssessed = (float) DB::table('student_fee_assessments')
                        ->where('institution_id', $institution->id)
                        ->sum('total_amount');

                    $totalPaid = (float) DB::table('student_fee_assessments')
                        ->where('institution_id', $institution->id)
                        ->sum('paid_amount');

                    $overdueBalance = (float) DB::table('student_fee_assessments')
                        ->where('institution_id', $institution->id)
                        ->where('status', 'overdue')
                        ->selectRaw('COALESCE(SUM(total_amount - paid_amount), 0) as balance')
                        ->value('balance');

                    $monthlyCollected = (float) DB::table('payment_transactions')
                        ->where('institution_id', $institution->id)
                        ->where('status', 'succeeded')
                        ->where('created_at', '>=', $monthStart)
                        ->sum('amount');

                    $refundsTotal = (float) DB::table('refunds')
                        ->where('institution_id', $institution->id)
                        ->where('created_at', '>=', $monthStart)
                        ->sum('amount');

                    $activeHolds = DB::table('financial_holds')
                        ->where('institution_id', $institution->id)
                        ->where('is_active', true)
                        ->count();

                    $collectionRate = $totalAssessed > 0
                        ? round(($totalPaid / $totalAssessed) * 100, 1).'%'
                        : '0%';

                    $sent += $this->dispatcher->dispatch(
                        institutionId: $institution->id,
                        institutionName: $institution->name,
                        reportKey: 'monthly_financial_summary',
                        reportTitle: 'Monthly Financial Summary',
                        scopeLabel: $institution->name,
                        roleSlugs: ['university_admin', 'finance_officer'],
                        metrics: [
                            'Collection Rate' => $collectionRate,
                            'Period Collected' => number_format($monthlyCollected, 2),
                            'Overdue Balance' => number_format($overdueBalance, 2),
                            'Active Holds' => $activeHolds,
                        ],
                        sections: [
                            [
                                'title' => 'Receivables & Refunds Breakdown',
                                'headers' => ['Metric', 'Amount / Count'],
                                'rows' => [
                                    ['Total Assessed Fees', number_format($totalAssessed, 2)],
                                    ['Total Collected Fees', number_format($totalPaid, 2)],
                                    ['Total Refunds Requested/Issued', number_format($refundsTotal, 2)],
                                    ['Students with Active Financial Holds', $activeHolds],
                                ],
                            ],
                        ],
                        severity: $overdueBalance > 0 ? 'warning' : 'info',
                        scopeType: 'institution',
                        scopeId: $institution->id,
                        summaryText: "Monthly financial performance report for {$institution->name}.",
                    );
                }
            });

        $this->info("Dispatched monthly financial summary to {$sent} recipient(s).");

        return self::SUCCESS;
    }
}
