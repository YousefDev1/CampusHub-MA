<?php

declare(strict_types=1);

namespace App\Console\Commands;

use Illuminate\Console\Command;
use Illuminate\Support\Facades\DB;

class PruneAuditLogsCommand extends Command
{
    /**
     * The name and signature of the console command.
     */
    protected $signature = 'audit:prune
        {--days=180 : Delete audit logs older than this many days}
        {--chunk=1000 : Rows to delete per batch}';

    /**
     * The console command description.
     */
    protected $description = 'Prune audit logs older than the configured retention period';

    public function handle(): int
    {
        $days = max(1, (int) $this->option('days'));
        $chunkSize = max(100, (int) $this->option('chunk'));
        $cutoff = now()->subDays($days);
        $totalDeleted = 0;

        do {
            $deleted = DB::table('audit_logs')
                ->where('created_at', '<', $cutoff)
                ->limit($chunkSize)
                ->delete();

            $totalDeleted += $deleted;
        } while ($deleted === $chunkSize);

        $this->info("Pruned {$totalDeleted} audit log(s) older than {$days} days.");

        return self::SUCCESS;
    }
}
