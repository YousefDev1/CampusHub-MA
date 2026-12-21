<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Controllers;

use App\Modules\Communications\Application\Services\EventRegistrationService;
use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Communications\Domain\Models\EventRegistration;
use App\Modules\Communications\Http\Requests\StoreEventRequest;
use App\Modules\Communications\Http\Requests\UpdateEventRequest;
use App\Modules\Communications\Http\Resources\EventRegistrationResource;
use App\Modules\Communications\Http\Resources\EventResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Database\QueryException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;

class EventController extends BaseApiController
{
    public function __construct(
        private readonly EventRegistrationService $eventRegistrationService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 20)));

        $events = Event::query()
            ->where('institution_id', $user->institution_id)
            ->with(['registrations' => fn ($q) => $q->where('user_id', $user->id)])
            ->orderBy('starts_at')
            ->paginate($perPage);

        return $this->paginated($events, EventResource::class);
    }

    public function myEvents(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 20)));

        $events = Event::query()
            ->where('institution_id', $user->institution_id)
            ->whereHas('registrations', fn ($q) => $q->where('user_id', $user->id))
            ->with(['registrations' => fn ($q) => $q->where('user_id', $user->id)])
            ->orderBy('starts_at')
            ->paginate($perPage);

        return $this->paginated($events, EventResource::class);
    }

    public function show(Request $request, string $event): JsonResponse
    {
        $user = $request->user();

        $model = Event::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $event)
            ->with(['registrations' => fn ($q) => $q->where('user_id', $user->id)])
            ->firstOrFail();

        return $this->success(new EventResource($model));
    }

    public function store(StoreEventRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();
        $data['capacity'] = $data['capacity'] ?? 0;

        $event = Event::query()->create([
            ...$data,
            'institution_id' => $user->institution_id,
            'registered_count' => 0,
        ]);

        return $this->created(new EventResource($event));
    }

    public function update(UpdateEventRequest $request, string $event): JsonResponse
    {
        $user = $request->user();
        $model = Event::query()
            ->where('institution_id', $user->institution_id)
            ->where(fn ($q) => $q->where('public_id', $event)->orWhere('id', is_numeric($event) ? (int) $event : 0))
            ->firstOrFail();

        $model->fill($request->validated())->save();

        return $this->success(new EventResource($model->fresh()));
    }

    public function destroy(Request $request, string $event): JsonResponse
    {
        $user = $request->user();
        $model = Event::query()
            ->where('institution_id', $user->institution_id)
            ->where(fn ($q) => $q->where('public_id', $event)->orWhere('id', is_numeric($event) ? (int) $event : 0))
            ->firstOrFail();

        try {
            $model->delete();
        } catch (QueryException) {
            return $this->error('Cannot delete event because it is referenced by other records.', 409, 'RESOURCE_IN_USE');
        }

        return $this->success(['message' => 'Event deleted successfully.']);
    }

    public function rsvp(Request $request, string $event): JsonResponse
    {
        $validated = $request->validate([
            'status' => ['sometimes', 'string', 'in:going,not_going'],
        ]);

        $status = $validated['status'] ?? 'going';

        if ($status === 'not_going') {
            return $this->cancelRegistration($request, $event);
        }

        return $this->register($request, $event);
    }

    private function register(Request $request, string $event): JsonResponse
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

        return $this->created(new EventRegistrationResource($result));
    }

    private function cancelRegistration(Request $request, string $event): JsonResponse
    {
        $user = $request->user();

        $model = Event::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $event)
            ->firstOrFail();

        $cancelled = DB::transaction(function () use ($model, $user): bool {
            $registration = EventRegistration::query()
                ->where('event_id', $model->id)
                ->where('user_id', $user->id)
                ->lockForUpdate()
                ->first();

            if (! $registration) {
                return false;
            }

            $wasRegistered = in_array($registration->status, ['confirmed', 'registered'], true);
            $registration->delete();

            if ($wasRegistered && $model->registered_count > 0) {
                $model->decrement('registered_count');
            }

            return true;
        });

        return $this->success([
            'event_id' => $model->public_id,
            'status' => 'not_going',
            'cancelled' => $cancelled,
            'message' => 'Event RSVP updated to not going.',
        ]);
    }
}
