<?php

declare(strict_types=1);

namespace App\Modules\Communications\Application\Jobs;

use App\Modules\Communications\Application\Services\FcmPushService;
use App\Modules\Communications\Domain\Models\Notification;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Bus\Queueable;
use Illuminate\Contracts\Queue\ShouldQueue;
use Illuminate\Foundation\Bus\Dispatchable;
use Illuminate\Queue\InteractsWithQueue;
use Illuminate\Queue\SerializesModels;
use Illuminate\Support\Collection;
use Illuminate\Support\Str;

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
        public readonly ?array $targetUserIds = null,
    ) {
        $this->onQueue('notifications');
    }

    public function handle(FcmPushService $fcmPushService): void
    {
        User::query()
            ->where('institution_id', $this->institutionId)
            ->where('status', 'active')
            ->when(
                $this->targetUserIds !== null,
                fn ($q) => $q->whereIn('id', $this->targetUserIds !== [] ? $this->targetUserIds : [0]),
            )
            ->orderBy('id')
            ->chunkById(500, function (Collection $users) use ($fcmPushService): void {
                $now = now();
                $rows = $users->map(fn (User $user): array => [
                    'public_id' => (string) Str::ulid(),
                    'institution_id' => $this->institutionId,
                    'user_id' => $user->id,
                    'type' => $this->type,
                    'title' => $this->title,
                    'body' => $this->body,
                    'data_json' => json_encode($this->data, JSON_THROW_ON_ERROR),
                    'created_at' => $now,
                ])->all();

                if ($rows !== []) {
                    Notification::query()->insert($rows);
                    foreach ($users as $user) {
                        if ($fcmPushService->isChannelEnabled((int) $user->id, 'push', $this->type)) {
                            $fcmPushService->sendToUserDevices(
                                userId: (int) $user->id,
                                title: $this->title,
                                body: $this->body,
                                data: $this->data,
                            );
                        }

                        if ($fcmPushService->isChannelEnabled((int) $user->id, 'email', $this->type)) {
                            $fcmPushService->sendEmailToUser(
                                userId: (int) $user->id,
                                type: $this->type,
                                title: $this->title,
                                body: $this->body,
                                data: $this->data,
                            );
                        }
                    }
                }
            });
    }
}
