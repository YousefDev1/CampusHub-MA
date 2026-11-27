<?php

declare(strict_types=1);

namespace App\Console\Commands;

use App\Modules\Communications\Application\Services\AnnouncementService;
use App\Modules\Communications\Domain\Models\Announcement;
use Illuminate\Console\Command;
use Illuminate\Support\Collection;

class PublishScheduledAnnouncementsCommand extends Command
{
    /**
     * The name and signature of the console command.
     */
    protected $signature = 'announcements:publish-scheduled';

    /**
     * The console command description.
     */
    protected $description = 'Publish scheduled announcements whose published_at timestamp has arrived';

    public function __construct(
        private readonly AnnouncementService $announcementService,
    ) {
        parent::__construct();
    }

    public function handle(): int
    {
        $publishedCount = 0;

        Announcement::query()
            ->withoutGlobalScope('institution')
            ->where('status', 'scheduled')
            ->whereNotNull('published_at')
            ->where('published_at', '<=', now())
            ->orderBy('id')
            ->chunkById(100, function (Collection $announcements) use (&$publishedCount): void {
                foreach ($announcements as $announcement) {
                    $this->announcementService->publish($announcement);
                    $publishedCount++;
                }
            });

        $this->info("Published {$publishedCount} scheduled announcement(s).");

        return self::SUCCESS;
    }
}
