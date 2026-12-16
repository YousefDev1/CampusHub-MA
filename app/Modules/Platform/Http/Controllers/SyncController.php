<?php

declare(strict_types=1);

namespace App\Modules\Platform\Http\Controllers;

use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\Academic\Domain\Models\Enrollment;
use App\Modules\Academic\Http\Resources\ClassSessionResource;
use App\Modules\Academic\Http\Resources\EnrollmentResource;
use App\Modules\AcademicOperations\Domain\Models\Assignment;
use App\Modules\AcademicOperations\Http\Resources\AssignmentResource;
use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Domain\Models\Notification;
use App\Modules\Communications\Http\Resources\AnnouncementResource;
use App\Modules\Communications\Http\Resources\NotificationResource;
use App\Modules\Identity\Domain\Models\Student;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Carbon;

/**
 * Delta synchronization endpoint for mobile offline Room DB.
 */
class SyncController extends BaseApiController
{
    public function delta(Request $request): JsonResponse|Response
    {
        $user = $request->user();
        $institutionId = (int) ($user?->institution_id ?? 0);
        $userId = (int) ($user?->id ?? 0);
        $studentId = Student::query()->where('user_id', $userId)->value('id') ?? 0;

        $sinceParam = $request->query('since');
        if ($sinceParam !== null && $sinceParam !== '') {
            try {
                $since = Carbon::parse((string) $sinceParam);
            } catch (\Throwable) {
                return $this->error('Invalid since parameter. Expected a valid ISO-8601 date/time string.', 422, 'INVALID_SINCE_PARAMETER');
            }
        } else {
            $since = now()->subDay();
        }

        $isStaff = $user && $user->hasRole(
            'super_admin',
            'university_admin',
            'campus_admin',
            'faculty_admin',
            'department_head',
            'registrar',
            'instructor',
            'teaching_assistant',
            'student_affairs_staff',
        );

        $entities = [
            'enrollments' => $studentId
                ? $this->safeCollect(fn (): array => EnrollmentResource::collection(
                    Enrollment::query()
                        ->with(['student.user', 'courseOffering.course', 'courseSection'])
                        ->where('student_id', $studentId)
                        ->where('updated_at', '>=', $since)
                        ->limit(200)
                        ->get()
                )->resolve($request))
                : [],
            'timetable_events' => $this->safeCollect(fn (): array => ClassSessionResource::collection(
                ClassSession::query()
                    ->with(['courseSection.courseOffering.course', 'room', 'instructor.user'])
                    ->where('institution_id', $institutionId)
                    ->where('updated_at', '>=', $since)
                    ->limit(200)
                    ->get()
            )->resolve($request)),
            'assignments' => $this->safeCollect(fn (): array => AssignmentResource::collection(
                Assignment::query()
                    ->with(['courseOffering'])
                    ->where('institution_id', $institutionId)
                    ->when(! $isStaff, fn ($q) => $q->where('is_published', true))
                    ->where('updated_at', '>=', $since)
                    ->limit(200)
                    ->get()
            )->resolve($request)),
            'announcements' => $this->safeCollect(fn (): array => AnnouncementResource::collection(
                Announcement::query()
                    ->with(['author', 'courseOffering.course'])
                    ->where('institution_id', $institutionId)
                    ->when(! $isStaff, fn ($q) => $q->where('status', 'published'))
                    ->where('updated_at', '>=', $since)
                    ->limit(200)
                    ->get()
            )->resolve($request)),
            'notifications' => $this->safeCollect(fn (): array => NotificationResource::collection(
                Notification::query()
                    ->where('user_id', $userId)
                    ->where('created_at', '>=', $since)
                    ->limit(200)
                    ->get()
            )->resolve($request)),
        ];

        $sinceIso = $since->toIso8601ZuluString();
        $etagSource = [
            'since' => $sinceIso,
            'entities' => $entities,
        ];

        $etag = '"'.sha1((string) json_encode($etagSource)).'"';
        $ifNoneMatch = $request->header('If-None-Match');

        if ($ifNoneMatch !== null && trim($ifNoneMatch) === $etag) {
            return response('', 304)->header('ETag', $etag);
        }

        $payload = [
            'since' => $sinceIso,
            'server_time' => now()->toIso8601ZuluString(),
            'entities' => $entities,
        ];

        return $this->success($payload)->header('ETag', $etag);
    }

    /**
     * @param  callable(): array<int, mixed>  $resolver
     * @return array<int, mixed>
     */
    private function safeCollect(callable $resolver): array
    {
        try {
            return $resolver();
        } catch (\Throwable) {
            return [];
        }
    }
}
