<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\ServicesSupport\Application\Services\MessagingService;
use App\Modules\ServicesSupport\Domain\Models\Conversation;
use App\Modules\ServicesSupport\Domain\Models\ConversationMember;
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

        $beforeId = $request->query('before_id');
        $limit = (int) $request->query('limit', 30);

        $result = $this->messagingService->listMessages(
            conversation: $model,
            beforeId: $beforeId !== null ? (int) $beforeId : null,
            limit: $limit,
        );

        return $this->success(
            MessageResource::collection($result['items'])->resolve($request),
            200,
            ['next_cursor' => $result['next_cursor']],
        );
    }

    public function store(SendMessageRequest $request, string $conversation): JsonResponse
    {
        $user = $request->user();
        $model = $this->findAuthorizedConversation($user, $conversation);

        $message = $this->messagingService->sendMessage(
            conversation: $model,
            senderId: (int) $user->id,
            data: $request->validated(),
        );

        return $this->created(new MessageResource($message));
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
            ->exists();

        if (! $isMember) {
            throw new AuthorizationException('You are not a member of this conversation.');
        }

        return $model;
    }
}
