<?php

declare(strict_types=1);

namespace App\Console\Commands;

use Illuminate\Console\Command;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Schema;

class OutboxHealthCommand extends Command
{
    protected $signature = 'outbox:health
        {--max-pending=500 : Alert threshold for pending outbox/delivery/queue items}
        {--max-failed=10 : Alert threshold for failed jobs/outbox/deliveries}';

    protected $description = 'Check Outbox, Event Deliveries, and Database Queue backlog health';

    public function handle(): int
    {
        $maxPending = max(1, (int) $this->option('max-pending'));
        $maxFailed = max(0, (int) $this->option('max-failed'));

        $metrics = [
            'outbox_pending' => Schema::hasTable('outbox_events')
                ? DB::table('outbox_events')->whereNull('published_at')->whereNull('failed_at')->count()
                : 0,
            'outbox_failed' => Schema::hasTable('outbox_events')
                ? DB::table('outbox_events')->whereNotNull('failed_at')->count()
                : 0,
            'deliveries_pending' => Schema::hasTable('event_deliveries')
                ? DB::table('event_deliveries')->where('status', 'pending')->count()
                : 0,
            'deliveries_failed' => Schema::hasTable('event_deliveries')
                ? DB::table('event_deliveries')->where('status', 'failed')->count()
                : 0,
            'queue_jobs' => Schema::hasTable('jobs')
                ? DB::table('jobs')->count()
                : 0,
            'queue_failed' => Schema::hasTable('failed_jobs')
                ? DB::table('failed_jobs')->count()
                : 0,
        ];

        $this->table(['Metric', 'Count'], collect($metrics)->map(fn ($v, $k) => [$k, $v])->values()->all());

        $pendingTotal = $metrics['outbox_pending'] + $metrics['deliveries_pending'] + $metrics['queue_jobs'];
        $failedTotal = $metrics['outbox_failed'] + $metrics['deliveries_failed'] + $metrics['queue_failed'];

        if ($pendingTotal > $maxPending || $failedTotal > $maxFailed) {
            $this->error("Health check threshold exceeded (pending={$pendingTotal}/{$maxPending}, failed={$failedTotal}/{$maxFailed}).");

            return self::FAILURE;
        }

        $this->info('Outbox and Queue health is within thresholds.');

        return self::SUCCESS;
    }
}
