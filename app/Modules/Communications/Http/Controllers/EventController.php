<?php

declare(strict_types=1);

namespace App\Modules\Communications\Http\Controllers;

use App\Http\Controllers\Controller;
use App\Modules\Communications\Application\Services\EventRegistrationService;
use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Communications\Domain\Models\EventFeedback;
use App\Modules\Communications\Domain\Models\EventRegistration;
use App\Modules\Communications\Http\Requests\CheckInEventRequest;
use App\Modules\Communications\Http\Requests\StoreEventRequest;
use App\Modules\Communications\Http\Requests\SubmitEventFeedbackRequest;
use App\Modules\Communications\Http\Resources\EventRegistrationResource;
use App\Modules\Communications\Http\Resources\EventResource;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\AnonymousResourceCollection;
use Illuminate\Support\Facades\DB;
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

    public function show(Request $request, string $event): EventResource
    {
        $user = $request->user();

        $model = Event::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $event)
            ->firstOrFail();

        return new EventResource($model);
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

    public function cancelRegistration(Request $request, string $event): JsonResponse
    {
        $user = $request->user();

        $model = Event::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $event)
            ->firstOrFail();

        $deleted = EventRegistration::query()
            ->where('event_id', $model->id)
            ->where('user_id', $user->id)
            ->delete();

        if ($deleted > 0 && $model->registered_count > 0) {
            $model->decrement('registered_count');
        }

        return response()->json([
            'data' => [
                'event_id' => $model->public_id,
                'cancelled' => $deleted > 0,
                'message' => 'Event registration cancelled.',
            ],
        ]);
    }

    public function checkIn(CheckInEventRequest $request, string $event): JsonResponse
    {
        $user = $request->user();
        $model = Event::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $event)
            ->firstOrFail();

        $validated = $request->validated();

        $query = DB::table('event_registrations')
            ->where('event_id', $model->id);

        if (! empty($validated['registration_id']) || ! empty($validated['qr_code'])) {
            $regId = $validated['registration_id'] ?? $validated['qr_code'];
            $query->where('public_id', $regId);
        } elseif (! empty($validated['user_id'])) {
            $rawUid = $validated['user_id'];
            $uid = is_numeric($rawUid)
                ? (int) $rawUid
                : User::query()->where('public_id', (string) $rawUid)->value('id');
            $query->where('user_id', $uid ?: 0);
        } elseif (! empty($validated['student_id'])) {
            $rawStu = $validated['student_id'];
            $uid = is_numeric($rawStu)
                ? Student::query()->where('id', (int) $rawStu)->value('user_id')
                : Student::query()->where('public_id', (string) $rawStu)->value('user_id');
            $query->where('user_id', $uid ?: 0);
        } else {
            $query->where('user_id', $user->id);
        }

        $now = now();
        $updated = $query->update([
            'status' => 'attended',
            'checked_in_at' => $now,
            'updated_at' => $now,
        ]);

        if ($updated === 0 && empty($validated['registration_id']) && empty($validated['qr_code'])) {
            EventRegistration::query()->updateOrCreate(
                [
                    'event_id' => $model->id,
                    'user_id' => $user->id,
                ],
                [
                    'institution_id' => $user->institution_id,
                    'status' => 'attended',
                    'checked_in_at' => $now,
                ]
            );
        }

        return response()->json([
            'data' => [
                'event_id' => $model->public_id,
                'status' => 'attended',
                'checked_in_at' => $now->toIso8601ZuluString(),
                'message' => 'Attendee check-in recorded successfully.',
            ],
        ]);
    }

    public function feedback(SubmitEventFeedbackRequest $request, string $event): JsonResponse
    {
        $user = $request->user();
        $model = Event::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $event)
            ->firstOrFail();

        $validated = $request->validated();

        $fb = EventFeedback::query()->updateOrCreate(
            [
                'event_id' => $model->id,
                'user_id' => $user->id,
            ],
            [
                'institution_id' => $user->institution_id,
                'rating' => $validated['rating'],
                'comment' => $validated['comment'] ?? null,
            ]
        );

        return response()->json([
            'data' => [
                'id' => $fb->public_id,
                'event_id' => $model->public_id,
                'rating' => $fb->rating,
                'comment' => $fb->comment,
                'message' => 'Feedback submitted successfully.',
            ],
        ]);
    }

    public function attendees(Request $request, string $event): JsonResponse
    {
        $user = $request->user();
        $model = Event::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $event)
            ->firstOrFail();

        $attendees = DB::table('event_registrations')
            ->where('event_id', $model->id)
            ->latest('id')
            ->paginate(20);

        return response()->json([
            'data' => $attendees->items(),
            'meta' => [
                'pagination' => [
                    'current_page' => $attendees->currentPage(),
                    'per_page' => $attendees->perPage(),
                    'total' => $attendees->total(),
                    'last_page' => $attendees->lastPage(),
                ],
            ],
        ]);
    }
}
