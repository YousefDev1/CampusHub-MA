<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\ServicesSupport\Application\Services\MessagingService;
use App\Modules\ServicesSupport\Domain\Models\Conversation;
use App\Modules\ServicesSupport\Domain\Models\ConversationMember;
use App\Modules\ServicesSupport\Domain\Models\Message;
use App\Modules\ServicesSupport\Http\Requests\AddReactionRequest;
use App\Modules\ServicesSupport\Http\Requests\EditMessageRequest;
use App\Modules\ServicesSupport\Http\Requests\SendMessageRequest;
use App\Modules\ServicesSupport\Http\Resources\MessageResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Auth\Access\AuthorizationException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class MessagingController extends BaseApiController
{
    public function __construct(
        private readonly MessagingService $messagingService,
    ) {}

    public function index(Request $request, string $conversation): JsonResponse
    {
        $model = $this->findAuthorizedConversation($request->user(), $conversation);

        $cursor = $request->query('cursor');
        $beforeId = $request->query('before_id');
        $limit = (int) $request->query('limit', 30);

        $result = $this->messagingService->listMessages(
            conversation: $model,
            cursor: $cursor !== null ? (string) $cursor : null,
            beforeId: $beforeId !== null ? (string) $beforeId : null,
            limit: $limit,
        );

        return $this->success(
            MessageResource::collection($result['items'])->resolve($request),
            200,
            [
                'next_cursor' => $result['next_cursor'],
                'has_more' => $result['has_more'],
            ],
        );
    }

    public function store(SendMessageRequest $request, string $conversation): JsonResponse
    {
        $user = $request->user();
        $model = $this->findAuthorizedConversation($user, $conversation);

        $message = $this->messagingService->sendMessage(
            conversation: $model,
            sender: $user,
            data: $request->validated(),
        );

        return $this->created(new MessageResource($message));
    }

    public function update(EditMessageRequest $request, string $message): JsonResponse
    {
        $user = $request->user();
        $msg = $this->findAuthorizedMessage($user, $message);

        $updated = $this->messagingService->editMessage(
            actor: $user,
            message: $msg,
            newBody: (string) $request->input('body'),
        );

        return $this->success(new MessageResource($updated));
    }

    public function destroy(Request $request, string $message): JsonResponse
    {
        $user = $request->user();
        $msg = $this->findAuthorizedMessage($user, $message);

        $deleted = $this->messagingService->deleteMessage(
            actor: $user,
            message: $msg,
        );

        return $this->success(new MessageResource($deleted));
    }

    public function react(AddReactionRequest $request, string $message): JsonResponse
    {
        $user = $request->user();
        $msg = $this->findAuthorizedMessage($user, $message);

        $reaction = $this->messagingService->react(
            actor: $user,
            message: $msg,
            emoji: (string) $request->input('emoji'),
        );

        return $this->success([
            'emoji' => $reaction->emoji,
            'user_id' => $user->public_id,
        ]);
    }

    public function removeReaction(Request $request, string $message, string $reactionCode): JsonResponse
    {
        $user = $request->user();
        $msg = $this->findAuthorizedMessage($user, $message);

        $this->messagingService->removeReaction(
            actor: $user,
            message: $msg,
            emoji: $reactionCode,
        );

        return $this->success(['removed' => true]);
    }

    private function findAuthorizedConversation(\App\Modules\Identity\Domain\Models\User $user, string $publicId): Conversation
    {
        $model = Conversation::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $publicId)
            ->firstOrFail();

        $isMember = ConversationMember::query()
            ->where('conversation_id', $model->id)
            ->where('user_id', $user->id)
            ->whereNull('left_at')
            ->exists();

        if (! $isMember) {
            throw new AuthorizationException('You are not a member of this conversation.');
        }

        return $model;
    }

    private function findAuthorizedMessage(\App\Modules\Identity\Domain\Models\User $user, string $messageId): Message
    {
        $message = Message::query()
            ->where(function ($q) use ($messageId): void {
                $q->where('public_id', $messageId);
                if (ctype_digit($messageId)) {
                    $q->orWhere('id', (int) $messageId);
                }
            })
            ->firstOrFail();

        // Check user belongs to same institution
        if ($message->institution_id && (int) $message->institution_id !== (int) $user->institution_id) {
            throw new AuthorizationException('Cross-institution message access is forbidden.');
        }

        // Check user is active member of conversation
        $isMember = ConversationMember::query()
            ->where('conversation_id', $message->conversation_id)
            ->where('user_id', $user->id)
            ->whereNull('left_at')
            ->exists();

        if (! $isMember) {
            throw new AuthorizationException('You are not an active member of this conversation.');
        }

        return $message;
    }
}
