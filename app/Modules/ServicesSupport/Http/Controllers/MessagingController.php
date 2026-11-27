<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\ServicesSupport\Application\Services\MessagingService;
use App\Modules\ServicesSupport\Domain\Models\Conversation;
use App\Modules\ServicesSupport\Http\Requests\SendMessageRequest;
use App\Modules\ServicesSupport\Http\Resources\MessageResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class MessagingController extends BaseApiController
{
    public function __construct(
        private readonly MessagingService $messagingService,
    ) {}

    public function index(Request $request, string $conversation): JsonResponse
    {
        $user = $request->user();

        $model = Conversation::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $conversation)
            ->firstOrFail();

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

        $model = Conversation::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $conversation)
            ->firstOrFail();

        $message = $this->messagingService->sendMessage(
            conversation: $model,
            senderId: (int) $user->id,
            data: $request->validated(),
        );

        return $this->created(new MessageResource($message));
    }
}
