<?php

declare(strict_types=1);

namespace App\Console\Commands;

use Illuminate\Console\Command;
use Illuminate\Support\Facades\DB;

class PruneIdempotencyKeysCommand extends Command
{
    /**
     * The name and signature of the console command.
     */
    protected $signature = 'idempotency:prune {--chunk=1000 : Rows to delete per batch}';

    /**
     * The console command description.
     */
    protected $description = 'Prune expired idempotency keys from the database';

    public function handle(): int
    {
        $chunkSize = max(100, (int) $this->option('chunk'));
        $totalDeleted = 0;
        $now = now();

        do {
            $deleted = DB::table('idempotency_keys')
                ->where('expires_at', '<', $now)
                ->limit($chunkSize)
                ->delete();

            $totalDeleted += $deleted;
        } while ($deleted === $chunkSize);

        $this->info("Pruned {$totalDeleted} expired idempotency keys.");

        return self::SUCCESS;
    }
}
