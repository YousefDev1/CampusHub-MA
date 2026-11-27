<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\ServicesSupport\Domain\Models\SupportTicket;
use App\Modules\ServicesSupport\Domain\Models\SupportTicketMessage;
use App\Modules\ServicesSupport\Http\Requests\StoreSupportTicketRequest;
use App\Modules\ServicesSupport\Http\Resources\SupportTicketResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class SupportTicketController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();

        $paginator = SupportTicket::query()
            ->where('institution_id', $user->institution_id)
            ->where('user_id', $user->id)
            ->latest('id')
            ->paginate(20);

        return $this->paginated($paginator, SupportTicketResource::class);
    }

    public function store(StoreSupportTicketRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();

        $ticket = SupportTicket::query()->create([
            'institution_id' => $user->institution_id,
            'user_id' => $user->id,
            'subject' => $data['subject'],
            'priority' => $data['priority'] ?? 'normal',
            'status' => 'open',
        ]);

        return $this->created(new SupportTicketResource($ticket));
    }

    public function reply(Request $request, string $ticket): JsonResponse
    {
        $user = $request->user();
        $model = SupportTicket::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $ticket)
            ->firstOrFail();

        $validated = $request->validate([
            'body' => ['required', 'string', 'max:5000'],
        ]);

        $message = SupportTicketMessage::query()->create([
            'support_ticket_id' => $model->id,
            'user_id' => $user->id,
            'body' => $validated['body'],
        ]);

        $model->touch();

        return $this->created([
            'id' => $message->id,
            'ticket_id' => $model->public_id,
            'user_id' => $user->id,
            'body' => $message->body,
            'created_at' => $message->created_at?->toIso8601String(),
        ]);
    }
}
