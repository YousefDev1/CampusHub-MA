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
use App\Modules\Communications\Http\Requests\UpdateEventRequest;
use App\Modules\Communications\Http\Resources\EventRegistrationResource;
use App\Modules\Communications\Http\Resources\EventResource;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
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

        return $this->created(new EventRegistrationResource($result));
    }

    public function cancelRegistration(Request $request, string $event): JsonResponse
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
            'cancelled' => $cancelled,
            'message' => 'Event registration cancelled.',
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
        $resolvedTargetUserId = null;
        $hasTargetParam = ! empty($validated['registration_id'])
            || ! empty($validated['qr_code'])
            || ! empty($validated['user_id'])
            || ! empty($validated['student_id']);

        if (! empty($validated['registration_id']) || ! empty($validated['qr_code'])) {
            $rawToken = trim((string) ($validated['registration_id'] ?? $validated['qr_code']));
            if (str_contains($rawToken, ':')) {
                $parts = explode(':', $rawToken);
                $candidate = count($parts) >= 3 ? (string) end($parts) : $rawToken;
            } elseif (str_contains($rawToken, '-')) {
                $parts = explode('-', $rawToken);
                $candidate = (string) $parts[0];
            } else {
                $candidate = $rawToken;
            }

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
                $targetUid = User::query()
                    ->where('institution_id', $user->institution_id)
                    ->where('public_id', $candidate)
                    ->value('id');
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
            $rawUid = (string) $validated['user_id'];
            $uid = User::query()
                ->where('institution_id', $user->institution_id)
                ->where(fn ($q) => ctype_digit($rawUid) ? $q->where('id', (int) $rawUid) : $q->where('public_id', $rawUid))
                ->value('id');
            if (! $uid) {
                return $this->error('Attendee user not found in your institution.', 404, 'USER_NOT_FOUND');
            }
            $resolvedTargetUserId = (int) $uid;
            $registration = EventRegistration::query()
                ->where('event_id', $model->id)
                ->where('user_id', $resolvedTargetUserId)
                ->first();
        } elseif (! empty($validated['student_id'])) {
            $rawStu = (string) $validated['student_id'];
            $uid = Student::query()
                ->where('institution_id', $user->institution_id)
                ->where(fn ($q) => ctype_digit($rawStu) ? $q->where('id', (int) $rawStu) : $q->where('public_id', $rawStu))
                ->value('user_id');
            if (! $uid) {
                return $this->error('Student not found in your institution.', 404, 'STUDENT_NOT_FOUND');
            }
            $resolvedTargetUserId = (int) $uid;
            $registration = EventRegistration::query()
                ->where('event_id', $model->id)
                ->where('user_id', $resolvedTargetUserId)
                ->first();
        } else {
            $resolvedTargetUserId = (int) $user->id;
            $registration = EventRegistration::query()
                ->where('event_id', $model->id)
                ->where('user_id', $user->id)
                ->first();
        }

        $now = now();
        if ($registration) {
            if ((int) $registration->user_id !== (int) $user->id
                && ! $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'student_affairs_staff')) {
                return $this->error('Only authorized staff can check in another attendee.', 403, 'FORBIDDEN');
            }

            $registration->forceFill([
                'status' => 'attended',
                'checked_in_at' => $now,
            ])->save();
        } elseif (! $hasTargetParam || ! empty($validated['student_id']) || ! empty($validated['user_id'])) {
            $targetUserId = $resolvedTargetUserId ?? (int) $user->id;

            if ($targetUserId !== (int) $user->id
                && ! $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'student_affairs_staff')) {
                return $this->error('Only authorized staff can check in another attendee.', 403, 'FORBIDDEN');
            }

            if ($model->capacity !== null && (int) $model->registered_count >= (int) $model->capacity) {
                return $this->error('Event has reached maximum capacity.', 422, 'EVENT_FULL');
            }

            $registration = DB::transaction(function () use ($model, $targetUserId, $user, $now): EventRegistration {
                $reg = EventRegistration::query()->updateOrCreate(
                    [
                        'event_id' => $model->id,
                        'user_id' => $targetUserId,
                    ],
                    [
                        'institution_id' => $user->institution_id,
                        'status' => 'attended',
                        'checked_in_at' => $now,
                    ]
                );

                if ($reg->wasRecentlyCreated) {
                    $model->increment('registered_count');
                }

                return $reg;
            });
        }

        $registration?->loadMissing('user');

        return $this->success([
            'event_id' => $model->public_id,
            'registration_id' => $registration?->public_id,
            'attendee_name' => $registration?->user?->name,
            'attendee_email' => $registration?->user?->email,
            'status' => 'attended',
            'is_checked_in' => true,
            'checked_in_at' => $now->toIso8601ZuluString(),
            'message' => 'Attendee check-in recorded successfully.',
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

        return $this->success([
            'id' => $fb->public_id,
            'event_id' => $model->public_id,
            'rating' => $fb->rating,
            'comment' => $fb->comment,
            'message' => 'Feedback submitted successfully.',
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
            'user_name' => $reg->user?->name,
            'name_ar' => $reg->user?->name_ar,
            'email' => $reg->user?->email,
            'status' => $reg->status,
            'is_checked_in' => $reg->status === 'attended' || $reg->checked_in_at !== null,
            'checked_in_at' => $reg->checked_in_at?->toIso8601ZuluString(),
            'created_at' => $reg->created_at?->toIso8601ZuluString(),
        ])->values();

        return $this->success($items, 200, [
            'pagination' => [
                'current_page' => $attendees->currentPage(),
                'per_page' => $attendees->perPage(),
                'total' => $attendees->total(),
                'last_page' => $attendees->lastPage(),
            ],
        ]);
    }
}
