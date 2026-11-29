<?php

declare(strict_types=1);

namespace App\Console\Commands;

use Illuminate\Console\Command;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Log;
use Illuminate\Support\Facades\Schema;

/**
 * Prunes old audit_logs, login_audits, and domain_events beyond the retention window
 * to keep database storage healthy on Shared Hosting.
 */
final class PruneSystemLogsCommand extends Command
{
    protected $signature = 'system:prune-logs {--days=180 : Retention period in days}';

    protected $description = 'Prune audit_logs, login_audits, and domain_events older than the retention period';

    public function handle(): int
    {
        $days = max(1, (int) $this->option('days'));
        $cutoff = now()->subDays($days);

        $targets = [
            'audit_logs' => 'created_at',
            'login_audits' => 'created_at',
            'domain_events' => 'occurred_at',
        ];

        $summary = [];

        foreach ($targets as $table => $column) {
            if (! Schema::hasTable($table)) {
                $summary[$table] = 0;

                continue;
            }

            $deleted = DB::table($table)
                ->where($column, '<', $cutoff)
                ->delete();

            $summary[$table] = $deleted;
            $this->info("Pruned {$deleted} rows from {$table} older than {$days} days.");
        }

        Log::info('System log retention pruning completed', [
            'retention_days' => $days,
            'cutoff' => $cutoff->toIso8601String(),
            'deleted' => $summary,
        ]);

        return self::SUCCESS;
    }
}
