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
        $perPage = min(100, max(1, $request->integer('per_page', 20)));

        $events = Event::query()
            ->where('institution_id', $user->institution_id)
            ->with(['registrations' => fn ($q) => $q->where('user_id', $user->id)])
            ->orderBy('starts_at')
            ->paginate($perPage);

        return EventResource::collection($events);
    }

    public function myEvents(Request $request): AnonymousResourceCollection
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 20)));

        $events = Event::query()
            ->where('institution_id', $user->institution_id)
            ->whereHas('registrations', fn ($q) => $q->where('user_id', $user->id))
            ->with(['registrations' => fn ($q) => $q->where('user_id', $user->id)])
            ->orderBy('starts_at')
            ->paginate($perPage);

        return EventResource::collection($events);
    }

    public function show(Request $request, string $event): EventResource
    {
        $user = $request->user();

        $model = Event::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $event)
            ->with(['registrations' => fn ($q) => $q->where('user_id', $user->id)])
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

        $registration = null;
        $hasTargetParam = ! empty($validated['registration_id'])
            || ! empty($validated['qr_code'])
            || ! empty($validated['user_id'])
            || ! empty($validated['student_id']);

        if (! empty($validated['registration_id']) || ! empty($validated['qr_code'])) {
            $rawToken = (string) ($validated['registration_id'] ?? $validated['qr_code']);
            $parts = explode(':', $rawToken);
            $candidate = count($parts) >= 3 ? end($parts) : $rawToken;

            $registration = EventRegistration::query()
                ->where('event_id', $model->id)
                ->where(function ($q) use ($candidate): void {
                    $q->where('public_id', $candidate);
                    if (is_numeric($candidate)) {
                        $q->orWhere('id', (int) $candidate);
                    }
                })
                ->first();

            // Fallback: QR code might carry user public_id
            if (! $registration) {
                $targetUid = User::query()->where('public_id', $candidate)->value('id');
                if ($targetUid) {
                    $registration = EventRegistration::query()
                        ->where('event_id', $model->id)
                        ->where('user_id', $targetUid)
                        ->first();
                }
            }

            if (! $registration) {
                return response()->json([
                    'error' => [
                        'code' => 'REGISTRATION_NOT_FOUND',
                        'message' => 'No matching event registration found for this QR pass.',
                        'details' => null,
                        'request_id' => $request->attributes->get('request_id'),
                    ],
                ], 404);
            }
        } elseif (! empty($validated['user_id'])) {
            $rawUid = $validated['user_id'];
            $uid = is_numeric($rawUid)
                ? (int) $rawUid
                : User::query()->where('public_id', (string) $rawUid)->value('id');
            $registration = EventRegistration::query()
                ->where('event_id', $model->id)
                ->where('user_id', $uid ?: 0)
                ->first();
        } elseif (! empty($validated['student_id'])) {
            $rawStu = $validated['student_id'];
            $uid = is_numeric($rawStu)
                ? Student::query()->where('id', (int) $rawStu)->value('user_id')
                : Student::query()->where('public_id', (string) $rawStu)->value('user_id');
            $registration = EventRegistration::query()
                ->where('event_id', $model->id)
                ->where('user_id', $uid ?: 0)
                ->first();
        } else {
            $registration = EventRegistration::query()
                ->where('event_id', $model->id)
                ->where('user_id', $user->id)
                ->first();
        }

        $now = now();
        if ($registration) {
            $registration->forceFill([
                'status' => 'attended',
                'checked_in_at' => $now,
            ])->save();
        } elseif (! $hasTargetParam || ! empty($validated['student_id']) || ! empty($validated['user_id'])) {
            $registration = EventRegistration::query()->updateOrCreate(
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

        $registration?->loadMissing('user');

        return response()->json([
            'data' => [
                'event_id' => $model->public_id,
                'registration_id' => $registration?->public_id,
                'attendee_name' => $registration?->user?->name,
                'attendee_email' => $registration?->user?->email,
                'status' => 'attended',
                'is_checked_in' => true,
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
        $perPage = min(100, max(1, $request->integer('per_page', 20)));

        $model = Event::query()
            ->where('institution_id', $user->institution_id)
            ->where('public_id', $event)
            ->firstOrFail();

        $attendees = EventRegistration::query()
            ->with(['user.student'])
            ->where('event_id', $model->id)
            ->latest('id')
            ->paginate($perPage);

        $items = collect($attendees->items())->map(fn (EventRegistration $reg): array => [
            'id' => $reg->public_id,
            'registration_id' => $reg->public_id,
            'event_id' => $model->public_id,
            'user_id' => $reg->user?->public_id,
            'user_code' => $reg->user?->user_code,
            'student_number' => $reg->user?->student?->student_number,
            'name' => $reg->user?->name,
            'name_ar' => $reg->user?->name_ar,
            'email' => $reg->user?->email,
            'status' => $reg->status,
            'is_checked_in' => $reg->status === 'attended' || $reg->checked_in_at !== null,
            'checked_in_at' => $reg->checked_in_at?->toIso8601ZuluString(),
            'created_at' => $reg->created_at?->toIso8601ZuluString(),
        ])->values();

        return response()->json([
            'data' => $items,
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
