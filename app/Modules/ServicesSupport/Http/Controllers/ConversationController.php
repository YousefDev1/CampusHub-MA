<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\Identity\Domain\Models\User;
use App\Modules\ServicesSupport\Application\Services\ConversationService;
use App\Modules\ServicesSupport\Domain\Models\Conversation;
use App\Modules\ServicesSupport\Domain\Models\ConversationMember;
use App\Modules\ServicesSupport\Http\Requests\AddMemberRequest;
use App\Modules\ServicesSupport\Http\Requests\CreateConversationRequest;
use App\Modules\ServicesSupport\Http\Requests\MarkReadRequest;
use App\Modules\ServicesSupport\Http\Resources\ConversationResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Auth\Access\AuthorizationException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class ConversationController extends BaseApiController
{
    public function __construct(
        private readonly ConversationService $conversationService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $conversations = $this->conversationService->listUserConversations($request->user());

        return $this->success(
            ConversationResource::collection($conversations)->resolve($request),
        );
    }

    public function store(CreateConversationRequest $request): JsonResponse
    {
        $user = $request->user();
        $type = $request->input('type');

        if ($type === 'direct') {
            $recipient = User::query()
                ->where('institution_id', $user->institution_id)
                ->where('public_id', $request->input('recipient_id'))
                ->firstOrFail();

            $conversation = $this->conversationService->createOrGetDirect($user, $recipient);

            return $this->created(new ConversationResource($conversation));
        }

        if ($type === 'group') {
            $memberIds = $request->input('member_ids', []);
            $memberUsers = User::query()
                ->where('institution_id', $user->institution_id)
                ->whereIn('public_id', $memberIds)
                ->get()
                ->all();

            $conversation = $this->conversationService->createGroup(
                $user,
                (string) $request->input('title'),
                $memberUsers,
            );

            return $this->created(new ConversationResource($conversation));
        }

        return $this->error('Unsupported conversation type.', 422, 'INVALID_TYPE');
    }

    public function show(Request $request, string $conversation): JsonResponse
    {
        $conv = $this->findAuthorizedConversation($request->user(), $conversation);

        $conv->load([
            'lastMessage.sender',
            'lastMessage.replyTo.sender',
            'members' => function ($q): void {
                $q->whereNull('left_at')->with('user');
            },
        ]);

        return $this->success(new ConversationResource($conv));
    }

    public function markRead(MarkReadRequest $request, string $conversation): JsonResponse
    {
        $conv = $this->findAuthorizedConversation($request->user(), $conversation);

        $this->conversationService->markRead(
            $request->user(),
            $conv,
            $request->input('last_message_id'),
        );

        return $this->success(['read' => true]);
    }

    public function addMember(AddMemberRequest $request, string $conversation): JsonResponse
    {
        $conv = $this->findAuthorizedConversation($request->user(), $conversation);

        $target = User::query()
            ->where('institution_id', $request->user()->institution_id)
            ->where('public_id', $request->input('user_id'))
            ->firstOrFail();

        $this->conversationService->addMember($request->user(), $conv, $target);

        return $this->success(['added' => true]);
    }

    public function removeMember(Request $request, string $conversation, string $user): JsonResponse
    {
        $conv = $this->findAuthorizedConversation($request->user(), $conversation);

        $target = User::query()
            ->where('institution_id', $request->user()->institution_id)
            ->where(function ($q) use ($user): void {
                $q->where('public_id', $user)->orWhere('id', $user);
            })
            ->firstOrFail();

        $this->conversationService->removeMember($request->user(), $conv, $target);

        return $this->success(['removed' => true]);
    }

    private function findAuthorizedConversation(\App\Modules\Identity\Domain\Models\User $user, string $publicId): Conversation
    {
        $conv = Conversation::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $publicId)
            ->firstOrFail();

        $isMember = ConversationMember::query()
            ->where('conversation_id', $conv->id)
            ->where('user_id', $user->id)
            ->whereNull('left_at')
            ->exists();

        if (! $isMember) {
            throw new AuthorizationException('You are not an active member of this conversation.');
        }

        return $conv;
    }
}
