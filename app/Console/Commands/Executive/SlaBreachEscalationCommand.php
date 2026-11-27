<?php

declare(strict_types=1);

namespace App\Console\Commands\Executive;

use App\Modules\Identity\Domain\Models\Institution;
use App\Shared\Reporting\ExecutiveReportDispatcher;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class SlaBreachEscalationCommand extends Command
{
    protected $signature = 'exec:sla-breach-escalation {--hours=48 : SLA threshold in hours}';

    protected $description = 'Escalate unresolved complaints, tickets, and service requests exceeding SLA';

    public function __construct(
        private readonly ExecutiveReportDispatcher $dispatcher,
    ) {
        parent::__construct();
    }

    public function handle(): int
    {
        $hours = max(1, (int) $this->option('hours'));
        $cutoff = now()->subHours($hours);
        $sent = 0;

        Institution::query()
            ->where('status', 'active')
            ->orderBy('id')
            ->chunkById(50, function (Collection $institutions) use ($cutoff, $hours, &$sent): void {
                foreach ($institutions as $institution) {
                    $overdueComplaints = DB::table('complaints')
                        ->where('institution_id', $institution->id)
                        ->whereIn('status', ['open', 'in_progress'])
                        ->where('created_at', '<', $cutoff)
                        ->count();

                    $overdueTickets = DB::table('support_tickets')
                        ->where('institution_id', $institution->id)
                        ->whereIn('status', ['open', 'in_progress'])
                        ->where('created_at', '<', $cutoff)
                        ->count();

                    $overdueRequests = DB::table('service_requests')
                        ->where('institution_id', $institution->id)
                        ->whereIn('status', ['submitted', 'in_review'])
                        ->where('created_at', '<', $cutoff)
                        ->count();

                    $totalBreaches = $overdueComplaints + $overdueTickets + $overdueRequests;

                    if ($totalBreaches === 0) {
                        continue;
                    }

                    $sent += $this->dispatcher->dispatch(
                        institutionId: $institution->id,
                        institutionName: $institution->name,
                        reportKey: 'sla_breach_escalation',
                        reportTitle: "SLA Breach Escalation (>{$hours}h)",
                        scopeLabel: $institution->name,
                        roleSlugs: ['university_admin', 'support_agent'],
                        metrics: [
                            'Total Breaches' => $totalBreaches,
                            'Overdue Complaints' => $overdueComplaints,
                            'Overdue Tickets' => $overdueTickets,
                            'Overdue Requests' => $overdueRequests,
                        ],
                        sections: [],
                        severity: 'critical',
                        scopeType: 'institution',
                        scopeId: $institution->id,
                        summaryText: "{$totalBreaches} unresolved item(s) have exceeded the {$hours}-hour SLA threshold.",
                        dedupeMinutes: 230,
                    );
                }
            });

        $this->info("Dispatched SLA escalation alerts to {$sent} recipient(s).");

        return self::SUCCESS;
    }
}
