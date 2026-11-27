<?php

declare(strict_types=1);

namespace App\Console\Commands;

use App\Shared\Outbox\PublishOutboxEventsJob;
use Illuminate\Console\Command;

class OutboxRelayCommand extends Command
{
    /**
     * The name and signature of the console command.
     */
    protected $signature = 'outbox:relay {--batch=100 : Maximum number of outbox events to process per batch}';

    /**
     * The console command description.
     */
    protected $description = 'Relay pending outbox events to the event bus';

    public function handle(): int
    {
        $batchSize = max(1, (int) $this->option('batch'));

        PublishOutboxEventsJob::dispatchSync($batchSize);

        $this->info("Outbox relay completed (batch size: {$batchSize}).");

        return self::SUCCESS;
    }
}
