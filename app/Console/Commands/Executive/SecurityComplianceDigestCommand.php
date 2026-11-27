<?php

declare(strict_types=1);

namespace App\Console\Commands\Executive;

use App\Modules\Identity\Domain\Models\Institution;
use App\Shared\Reporting\ExecutiveReportDispatcher;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;
use Illuminate\Support\Facades\DB;

class SecurityComplianceDigestCommand extends Command
{
    protected $signature = 'exec:security-compliance-digest';

    protected $description = 'Send daily security incidents, suspicious logins, and audit digest';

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
                    $incidentsCount = DB::table('security_incidents')
                        ->where('institution_id', $institution->id)
                        ->where('created_at', '>=', $since)
                        ->count();

                    $criticalIncidents = DB::table('security_incidents')
                        ->where('institution_id', $institution->id)
                        ->where('created_at', '>=', $since)
                        ->whereIn('severity', ['high', 'critical'])
                        ->count();

                    $failedLogins = DB::table('login_audits')
                        ->where('institution_id', $institution->id)
                        ->where('occurred_at', '>=', $since)
                        ->where('event_type', 'like', '%fail%')
                        ->count();

                    $auditEvents = DB::table('audit_logs')
                        ->where('institution_id', $institution->id)
                        ->where('created_at', '>=', $since)
                        ->count();

                    $incidentRows = DB::table('security_incidents')
                        ->where('institution_id', $institution->id)
                        ->where('created_at', '>=', $since)
                        ->orderByDesc('id')
                        ->limit(10)
                        ->get(['incident_type', 'severity', 'ip_address', 'created_at'])
                        ->map(fn (object $row): array => [
                            $row->incident_type,
                            strtoupper((string) $row->severity),
                            $row->ip_address ?? '-',
                            (string) $row->created_at,
                        ])
                        ->all();

                    $severity = $criticalIncidents > 0 ? 'critical' : ($incidentsCount > 0 ? 'warning' : 'info');

                    $sent += $this->dispatcher->dispatch(
                        institutionId: $institution->id,
                        institutionName: $institution->name,
                        reportKey: 'security_compliance_digest',
                        reportTitle: 'Daily Security & Compliance Digest',
                        scopeLabel: $institution->name,
                        roleSlugs: ['university_admin', 'super_admin'],
                        metrics: [
                            '24h Incidents' => $incidentsCount,
                            'High/Critical' => $criticalIncidents,
                            'Failed Logins' => $failedLogins,
                            'Audit Entries' => $auditEvents,
                        ],
                        sections: [
                            [
                                'title' => 'Recent Security Incidents (Top 10)',
                                'headers' => ['Type', 'Severity', 'IP Address', 'Timestamp'],
                                'rows' => $incidentRows,
                            ],
                        ],
                        severity: $severity,
                        scopeType: 'institution',
                        scopeId: $institution->id,
                        summaryText: "24-hour security and governance summary for {$institution->name}.",
                    );
                }
            });

        $this->info("Dispatched security compliance digest to {$sent} recipient(s).");

        return self::SUCCESS;
    }
}
