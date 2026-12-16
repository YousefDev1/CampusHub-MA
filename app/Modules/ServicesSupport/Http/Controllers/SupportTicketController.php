<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\Communications\Application\Services\FcmPushService;
use App\Modules\ServicesSupport\Domain\Models\SupportTicket;
use App\Modules\ServicesSupport\Domain\Models\SupportTicketMessage;
use App\Modules\ServicesSupport\Http\Requests\RateSupportTicketRequest;
use App\Modules\ServicesSupport\Http\Requests\ReplySupportTicketRequest;
use App\Modules\ServicesSupport\Http\Requests\StoreSupportTicketRequest;
use App\Modules\ServicesSupport\Http\Requests\UpdateSupportTicketStatusRequest;
use App\Modules\ServicesSupport\Http\Resources\SupportTicketResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

class SupportTicketController extends BaseApiController
{
    public function __construct(
        private readonly FcmPushService $fcmPushService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 20)));

        $query = SupportTicket::query()
            ->with('assignee')
            ->where('institution_id', $user->institution_id);

        if (! $user->hasRole('super_admin', 'university_admin', 'support_agent')) {
            $query->where('user_id', $user->id);
        }

        if ($request->filled('status')) {
            $query->where('status', $request->string('status')->toString());
        }

        $paginator = $query->latest('id')->paginate($perPage);

        return $this->paginated($paginator, SupportTicketResource::class);
    }

    public function show(Request $request, string $ticket): JsonResponse
    {
        $user = $request->user();
        $model = SupportTicket::query()
            ->with(['messages.user.roles', 'assignee'])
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
                'user_id' => $m->user?->public_id ?? (string) $m->user_id,
                'user_public_id' => $m->user?->public_id,
                'user_name' => $m->user?->name,
                'is_staff' => $m->user?->hasRole('super_admin', 'university_admin', 'campus_admin', 'support_agent', 'student_affairs_staff') ?? false,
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

        if ((int) $model->user_id !== (int) $user->id) {
            $this->fcmPushService->notifyUser(
                institutionId: (int) $user->institution_id,
                userId: (int) $model->user_id,
                type: 'support_ticket_reply',
                title: 'New Support Ticket Reply',
                body: "Support replied to \"{$model->subject}\".",
                data: ['ticket_id' => $model->public_id],
            );
        }

        $user->loadMissing('roles');

        return $this->created([
            'id' => $message->id,
            'ticket_id' => $model->public_id,
            'user_id' => $user->public_id,
            'user_public_id' => $user->public_id,
            'user_name' => $user->name,
            'is_staff' => $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'support_agent', 'student_affairs_staff'),
            'body' => $message->body,
            'created_at' => $message->created_at?->toIso8601String(),
        ]);
    }

    public function updateStatus(UpdateSupportTicketStatusRequest $request, string $ticket): JsonResponse
    {
        $user = $request->user();
        if (! $user->hasRole('super_admin', 'university_admin', 'support_agent')) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        $model = SupportTicket::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $ticket)
            ->firstOrFail();

        $validated = $request->validated();
        $model->forceFill(['status' => $validated['status']])->save();

        if ((int) $model->user_id !== (int) $user->id) {
            $this->fcmPushService->notifyUser(
                institutionId: (int) $user->institution_id,
                userId: (int) $model->user_id,
                type: 'support_ticket_status',
                title: 'Support Ticket Updated',
                body: "Ticket \"{$model->subject}\" is now {$model->status}.",
                data: ['ticket_id' => $model->public_id, 'status' => $model->status],
            );
        }

        return $this->success(new SupportTicketResource($model));
    }

    public function rate(RateSupportTicketRequest $request, string $ticket): JsonResponse
    {
        $user = $request->user();
        $model = SupportTicket::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $ticket)
            ->where('user_id', $user->id)
            ->firstOrFail();

        $validated = $request->validated();

        $model->forceFill([
            'rating' => $validated['rating'],
            'feedback' => $validated['feedback'] ?? null,
        ])->save();

        return $this->success(new SupportTicketResource($model));
    }
}
