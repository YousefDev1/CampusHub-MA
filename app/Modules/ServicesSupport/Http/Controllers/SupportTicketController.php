<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\ServicesSupport\Domain\Models\SupportTicket;
use App\Modules\ServicesSupport\Domain\Models\SupportTicketMessage;
use App\Modules\ServicesSupport\Http\Requests\ReplySupportTicketRequest;
use App\Modules\ServicesSupport\Http\Requests\StoreSupportTicketRequest;
use App\Modules\ServicesSupport\Http\Resources\SupportTicketResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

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

    public function show(Request $request, string $ticket): JsonResponse
    {
        $user = $request->user();
        $model = SupportTicket::query()
            ->with('messages')
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $ticket)
            ->firstOrFail();

        if ((int) $model->user_id !== (int) $user->id && ! $user->hasRole('super_admin', 'university_admin', 'support_agent')) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        return $this->success([
            'ticket' => new SupportTicketResource($model),
            'messages' => $model->messages->map(fn (SupportTicketMessage $m) => [
                'id' => $m->id,
                'user_id' => $m->user_id,
                'body' => $m->body,
                'created_at' => $m->created_at?->toIso8601String(),
            ]),
        ]);
    }

    public function store(StoreSupportTicketRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();

        $ticket = DB::transaction(function () use ($user, $data): SupportTicket {
            $ticket = SupportTicket::query()->create([
                'institution_id' => $user->institution_id,
                'user_id' => $user->id,
                'category' => $data['category'] ?? 'general',
                'subject' => $data['subject'],
                'description' => $data['description'] ?? null,
                'priority' => $data['priority'] ?? 'normal',
                'status' => 'open',
            ]);

            if (! empty($data['description'])) {
                SupportTicketMessage::query()->create([
                    'support_ticket_id' => $ticket->id,
                    'user_id' => $user->id,
                    'body' => $data['description'],
                ]);
            }

            return $ticket;
        });

        return $this->created(new SupportTicketResource($ticket));
    }

    public function reply(ReplySupportTicketRequest $request, string $ticket): JsonResponse
    {
        $user = $request->user();
        $model = SupportTicket::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $ticket)
            ->firstOrFail();

        if ((int) $model->user_id !== (int) $user->id && ! $user->hasRole('super_admin', 'university_admin', 'support_agent')) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        $validated = $request->validated();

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
