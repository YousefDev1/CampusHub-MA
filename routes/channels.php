<?php

declare(strict_types=1);

use App\Modules\Identity\Domain\Models\User;
use App\Modules\ServicesSupport\Domain\Models\ConversationMember;
use Illuminate\Support\Facades\Broadcast;

Broadcast::channel('conversation.{conversationPublicId}', function (User $user, string $conversationPublicId): bool {
    return ConversationMember::query()
        ->whereHas('conversation', function ($q) use ($conversationPublicId, $user): void {
            $q->where('public_id', $conversationPublicId)
                ->where('institution_id', $user->institution_id);
        })
        ->where('user_id', $user->id)
        ->whereNull('left_at')
        ->exists();
});

