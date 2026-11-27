<?php

declare(strict_types=1);

namespace App\Modules\Communications\Application\Jobs;

use App\Modules\Communications\Domain\Models\Notification;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Bus\Queueable;
use Illuminate\Contracts\Queue\ShouldQueue;
use Illuminate\Foundation\Bus\Dispatchable;
use Illuminate\Queue\InteractsWithQueue;
use Illuminate\Queue\SerializesModels;
use Illuminate\Support\Collection;

class FanOutNotificationBatchJob implements ShouldQueue
{
    use Dispatchable;
    use InteractsWithQueue;
    use Queueable;
    use SerializesModels;

    public function __construct(
        public readonly int $institutionId,
        public readonly string $type,
        public readonly string $title,
        public readonly string $body,
        public readonly array $data = [],
    ) {
        $this->onQueue('notifications');
    }

    public function handle(): void
    {
        User::query()
            ->where('institution_id', $this->institutionId)
            ->orderBy('id')
            ->chunkById(500, function (Collection $users): void {
                $now = now();
                $rows = $users->map(fn (User $user): array => [
                    'institution_id' => $this->institutionId,
                    'user_id' => $user->id,
                    'type' => $this->type,
                    'title' => $this->title,
                    'body' => $this->body,
                    'data' => json_encode($this->data, JSON_THROW_ON_ERROR),
                    'created_at' => $now,
                    'updated_at' => $now,
                ])->all();

                if ($rows !== []) {
                    Notification::query()->insert($rows);
                }
            });
    }
}
