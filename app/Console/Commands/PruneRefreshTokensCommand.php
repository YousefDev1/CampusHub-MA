<?php

declare(strict_types=1);

namespace App\Console\Commands;

use Illuminate\Console\Command;
use Illuminate\Support\Facades\DB;

class PruneRefreshTokensCommand extends Command
{
    /**
     * The name and signature of the console command.
     */
    protected $signature = 'tokens:prune-refresh
        {--revoked-days=30 : Delete revoked tokens older than this many days}
        {--chunk=1000 : Rows to delete per batch}';

    /**
     * The console command description.
     */
    protected $description = 'Prune expired and stale revoked refresh tokens';

    public function handle(): int
    {
        $chunkSize = max(100, (int) $this->option('chunk'));
        $revokedCutoff = now()->subDays(max(1, (int) $this->option('revoked-days')));
        $now = now();
        $totalDeleted = 0;

        do {
            $deleted = DB::table('refresh_tokens')
                ->where(function ($query) use ($now, $revokedCutoff): void {
                    $query->where('expires_at', '<', $now)
                        ->orWhere(function ($q) use ($revokedCutoff): void {
                            $q->whereNotNull('revoked_at')
                                ->where('revoked_at', '<', $revokedCutoff);
                        });
                })
                ->limit($chunkSize)
                ->delete();

            $totalDeleted += $deleted;
        } while ($deleted === $chunkSize);

        $this->info("Pruned {$totalDeleted} expired/stale refresh tokens.");

        return self::SUCCESS;
    }
}
