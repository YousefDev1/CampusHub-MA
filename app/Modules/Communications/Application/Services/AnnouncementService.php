<?php

declare(strict_types=1);

namespace App\Modules\Communications\Application\Services;

use App\Modules\Communications\Domain\Models\Announcement;
use App\Shared\Outbox\OutboxPublisher;
use Illuminate\Support\Facades\DB;

class AnnouncementService
{
    public function __construct(
        private readonly OutboxPublisher $outboxPublisher,
    ) {}

    /**
     * Create a new draft announcement.
     */
    public function create(int $institutionId, int $authorId, array $data): Announcement
    {
        return Announcement::query()->create([
            'institution_id' => $institutionId,
            'author_id' => $authorId,
            'title' => $data['title'],
            'body' => $data['body'],
            'priority' => $data['priority'] ?? 'normal',
            'status' => 'draft',
        ]);
    }

    /**
     * Publish an announcement and record an outbox event.
     */
    public function publish(Announcement $announcement): Announcement
    {
        return DB::transaction(function () use ($announcement): Announcement {
            $announcement->update([
                'status' => 'published',
                'published_at' => now(),
            ]);

            $this->outboxPublisher->record(
                aggregateType: 'announcement',
                aggregateId: (string) $announcement->public_id,
                eventType: 'announcement.published',
                payload: [
                    'announcement_id' => $announcement->id,
                    'public_id' => $announcement->public_id,
                    'institution_id' => $announcement->institution_id,
                    'title' => $announcement->title,
                    'priority' => $announcement->priority,
                    'published_at' => $announcement->published_at?->toIso8601String(),
                ],
            );

            return $announcement->fresh();
        });
    }
}
