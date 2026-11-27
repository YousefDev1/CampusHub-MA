<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Controllers;

use App\Http\Controllers\Controller;
use App\Modules\Communications\Application\Services\EventRegistrationService;
use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Communications\Http\Requests\StoreEventRequest;
use App\Modules\Communications\Http\Resources\EventRegistrationResource;
use App\Modules\Communications\Http\Resources\EventResource;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Symfony\Component\HttpFoundation\Response;

class EventController extends Controller
{
    public function __construct(
        private readonly EventRegistrationService $eventRegistrationService,
    ) {}

    public function index(Request $request): AnonymousResourceCollection
    {
        $user = $request->user();

        $events = Event::query()
            ->where('institution_id', $user->institution_id)
            ->orderBy('starts_at')
            ->paginate(20);

        return EventResource::collection($events);
    }

    public function store(StoreEventRequest $request): JsonResponse
    {
        $user = $request->user();

        $event = Event::query()->create([
            ...$request->validated(),
            'institution_id' => $user->institution_id,
            'registered_count' => 0,
        ]);

        return (new EventResource($event))
            ->response()
            ->setStatusCode(Response::HTTP_CREATED);
    }

    public function register(Request $request, string $event): JsonResponse
    {
        $user = $request->user();

        $model = Event::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $event)
            ->firstOrFail();

        $result = $this->eventRegistrationService->register(
            institutionId: (int) $user->institution_id,
            eventId: (int) $model->id,
            userId: (int) $user->id,
        );

        return (new EventRegistrationResource($result))
            ->response()
            ->setStatusCode(Response::HTTP_CREATED);
    }
}
