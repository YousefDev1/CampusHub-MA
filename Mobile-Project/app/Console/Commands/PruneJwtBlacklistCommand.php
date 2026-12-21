<?php

declare(strict_types=1);

namespace App\Console\Commands;

use Illuminate\Console\Command;
use Illuminate\Support\Facades\DB;

class PruneJwtBlacklistCommand extends Command
{
    /**
     * The name and signature of the console command.
     */
    protected $signature = 'tokens:prune-blacklist {--chunk=1000 : Rows to delete per batch}';

    /**
     * The console command description.
     */
    protected $description = 'Prune expired JWT jti entries from jwt_revoked_tokens';

    public function handle(): int
    {
        $chunkSize = max(100, (int) $this->option('chunk'));
        $totalDeleted = 0;
        $now = now();

        do {
            $deleted = DB::table('jwt_revoked_tokens')
                ->where('expires_at', '<', $now)
                ->limit($chunkSize)
                ->delete();

            $totalDeleted += $deleted;
        } while ($deleted === $chunkSize);

        $this->info("Pruned {$totalDeleted} expired JWT blacklist entries.");

        return self::SUCCESS;
    }
}
