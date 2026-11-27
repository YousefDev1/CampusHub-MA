<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\ServicesSupport\Domain\Models\SupportTicket;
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
            ->where('requester_id', $user->id)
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
            'requester_id' => $user->id,
            'category' => $data['category'],
            'subject' => $data['subject'],
            'description' => $data['description'],
            'priority' => $data['priority'] ?? 'normal',
            'status' => 'open',
        ]);

        return $this->created(new SupportTicketResource($ticket));
    }
}
