<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Application\Services;

use App\Modules\Identity\Domain\Models\User;
use App\Modules\ServicesSupport\Domain\Models\UserBlock;
use App\Shared\Infrastructure\Models\AuditLog;
use App\Shared\Outbox\OutboxPublisher;
use Illuminate\Database\Eloquent\Collection;
use Illuminate\Support\Str;
use Symfony\Component\HttpKernel\Exception\HttpException;

class UserBlockService
{
    public function __construct(
        private readonly OutboxPublisher $outboxPublisher,
    ) {}

    public function block(User $actor, User $target): UserBlock
    {
        if ($actor->id === $target->id) {
            throw new HttpException(422, 'SELF_BLOCK_FORBIDDEN');
        }

        if ((int) $actor->institution_id !== (int) $target->institution_id) {
            throw new HttpException(404, 'User not found.');
        }

        $block = UserBlock::query()->firstOrCreate(
            [
                'institution_id' => $actor->institution_id,
                'blocker_user_id' => $actor->id,
                'blocked_user_id' => $target->id,
            ],
            [
                'created_at' => now(),
            ]
        );

        AuditLog::query()->create([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $actor->institution_id,
            'actor_id' => $actor->id,
            'action' => 'user.blocked',
            'subject_type' => 'user',
            'subject_id' => (string) $target->public_id,
            'metadata_json' => [
                'blocked_user_id' => $target->id,
            ],
            'ip_address' => request()->ip(),
            'created_at' => now(),
        ]);

        $this->outboxPublisher->record(
            aggregateType: 'user_block',
            aggregateId: (string) $target->public_id,
            eventType: 'user.blocked',
            payload: [
                'blocker_id' => $actor->id,
                'blocked_id' => $target->id,
            ],
        );

        return $block;
    }

    public function unblock(User $actor, User $target): void
    {
        $deleted = UserBlock::query()
            ->where('blocker_user_id', $actor->id)
            ->where('blocked_user_id', $target->id)
            ->delete();

        if ($deleted > 0) {
            AuditLog::query()->create([
                'public_id' => (string) Str::ulid(),
                'institution_id' => $actor->institution_id,
                'actor_id' => $actor->id,
                'action' => 'user.unblocked',
                'subject_type' => 'user',
                'subject_id' => (string) $target->public_id,
                'metadata_json' => [
                    'unblocked_user_id' => $target->id,
                ],
                'ip_address' => request()->ip(),
                'created_at' => now(),
            ]);

            $this->outboxPublisher->record(
                aggregateType: 'user_block',
                aggregateId: (string) $target->public_id,
                eventType: 'user.unblocked',
                payload: [
                    'blocker_id' => $actor->id,
                    'unblocked_id' => $target->id,
                ],
            );
        }
    }

    public function isBlockedEitherWay(int $userA, int $userB): bool
    {
        if ($userA === $userB) {
            return false;
        }

        return UserBlock::query()
            ->where(function ($q) use ($userA, $userB): void {
                $q->where('blocker_user_id', $userA)->where('blocked_user_id', $userB);
            })
            ->orWhere(function ($q) use ($userA, $userB): void {
                $q->where('blocker_user_id', $userB)->where('blocked_user_id', $userA);
            })
            ->exists();
    }

    /**
     * @return Collection<int, UserBlock>
     */
    public function listBlocks(User $actor): Collection
    {
        return UserBlock::query()
            ->where('blocker_user_id', $actor->id)
            ->with('blocked')
            ->orderByDesc('created_at')
            ->get();
    }
}
