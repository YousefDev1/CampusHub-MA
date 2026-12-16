<?php

declare(strict_types=1);

namespace App\Modules\Platform\Http\Controllers;

use App\Modules\Academic\Application\Services\InstructorScopeService;
use App\Modules\Identity\Domain\Models\Student;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\DB;

/**
 * Role-based dashboard endpoints with versioned caching and ETag support.
 */
class DashboardController extends BaseApiController
{
    private const CACHE_VERSION = 'v2';

    private const CACHE_TTL_SECONDS = 60;

    public function __construct(
        private readonly InstructorScopeService $instructorScope,
    ) {}

    public function me(Request $request): JsonResponse|Response
    {
        $user = $request->user();
        $user?->loadMissing('roles');
        $institutionId = (int) ($user?->institution_id ?? 0);
        $userId = (int) ($user?->id ?? 0);
        $studentId = Student::query()->where('user_id', $userId)->value('id') ?? 0;
        $primaryRole = $user?->roles->first()?->slug ?? 'student';

        $cacheKey = sprintf('dashboard:%s:me:%d:%d', self::CACHE_VERSION, $institutionId, $userId);

        $payload = Cache::remember($cacheKey, self::CACHE_TTL_SECONDS, function () use ($institutionId, $userId, $studentId, $primaryRole): array {
            $pendingAssignments = 0;
            if ($studentId) {
                try {
                    $enrolledOfferingIds = DB::table('enrollments')
                        ->where('student_id', $studentId)
                        ->where('status', 'enrolled')
                        ->whereNull('deleted_at')
                        ->pluck('course_offering_id')
                        ->all();

                    if ($enrolledOfferingIds !== []) {
                        $pendingAssignments = (int) DB::table('assignments')
                            ->where('institution_id', $institutionId)
                            ->whereIn('course_offering_id', $enrolledOfferingIds)
                            ->where('is_published', true)
                            ->whereNull('deleted_at')
                            ->count();
                    }
                } catch (\Throwable) {
                    $pendingAssignments = 0;
                }
            }

            return [
                'role' => $primaryRole,
                'user_id' => $userId,
                'institution_id' => $institutionId,
                'enrollments_count' => $studentId ? $this->safeCount('enrollments', ['student_id' => $studentId, 'status' => 'enrolled']) : 0,
                'pending_assignments' => $pendingAssignments,
                'unread_notifications' => $this->safeCount('notifications', ['user_id' => $userId, 'read_at' => null]),
                'generated_at' => now()->toIso8601String(),
            ];
        });

        return $this->respondWithEtag($request, $payload);
    }

    public function instructor(Request $request): JsonResponse|Response
    {
        $user = $request->user();
        $institutionId = (int) ($user?->institution_id ?? 0);
        $userId = (int) ($user?->id ?? 0);
        $isRestricted = $this->instructorScope->isRestrictedInstructor($user);

        $cacheKey = sprintf('dashboard:%s:instructor:%d:%d', self::CACHE_VERSION, $institutionId, $userId);

        $payload = Cache::remember($cacheKey, self::CACHE_TTL_SECONDS, function () use ($user, $institutionId, $userId, $isRestricted): array {
            if ($isRestricted && $user !== null) {
                $assignedSectionIds = $this->instructorScope->assignedSectionIds($user);
                $assignedOfferingIds = $this->instructorScope->assignedOfferingIds($user);

                $activeCourses = 0;
                if ($assignedSectionIds !== []) {
                    try {
                        $activeCourses = (int) DB::table('course_sections')
                            ->where('institution_id', $institutionId)
                            ->whereIn('id', $assignedSectionIds)
                            ->whereNull('deleted_at')
                            ->count();
                    } catch (\Throwable) {
                        $activeCourses = 0;
                    }
                }

                $pendingSubmissions = 0;
                if ($assignedOfferingIds !== []) {
                    try {
                        $pendingSubmissions = (int) DB::table('submissions')
                            ->join('assignments', 'assignments.id', '=', 'submissions.assignment_id')
                            ->where('submissions.institution_id', $institutionId)
                            ->where('submissions.status', 'submitted')
                            ->whereNull('submissions.deleted_at')
                            ->whereNull('assignments.deleted_at')
                            ->whereIn('assignments.course_offering_id', $assignedOfferingIds)
                            ->count();
                    } catch (\Throwable) {
                        $pendingSubmissions = 0;
                    }
                }
            } else {
                $activeCourses = $this->safeCount('course_sections', ['institution_id' => $institutionId]);
                $pendingSubmissions = $this->safeCount('submissions', ['institution_id' => $institutionId, 'status' => 'submitted']);
            }

            return [
                'role' => 'instructor',
                'user_id' => $userId,
                'institution_id' => $institutionId,
                'active_courses' => $activeCourses,
                'pending_submissions' => $pendingSubmissions,
                'generated_at' => now()->toIso8601String(),
            ];
        });

        return $this->respondWithEtag($request, $payload);
    }

    public function staff(Request $request): JsonResponse|Response
    {
        $user = $request->user();
        $institutionId = (int) ($user?->institution_id ?? 0);
        $userId = (int) ($user?->id ?? 0);

        $cacheKey = sprintf('dashboard:%s:staff:%d:%d', self::CACHE_VERSION, $institutionId, $userId);

        $payload = Cache::remember($cacheKey, self::CACHE_TTL_SECONDS, function () use ($institutionId, $userId): array {
            return [
                'role' => 'staff',
                'user_id' => $userId,
                'institution_id' => $institutionId,
                'open_tickets' => $this->safeCount('support_tickets', ['institution_id' => $institutionId, 'status' => 'open']),
                'pending_approvals' => $this->safeCount('service_requests', ['institution_id' => $institutionId, 'status' => 'submitted']),
                'generated_at' => now()->toIso8601String(),
            ];
        });

        return $this->respondWithEtag($request, $payload);
    }

    public function admin(Request $request): JsonResponse|Response
    {
        $user = $request->user();
        $institutionId = (int) ($user?->institution_id ?? 0);

        $cacheKey = sprintf('dashboard:%s:admin:%d', self::CACHE_VERSION, $institutionId);

        $payload = Cache::remember($cacheKey, self::CACHE_TTL_SECONDS, function () use ($institutionId): array {
            $deadLetter = 0;
            try {
                $deadLetter = (int) DB::table('outbox_events')->whereNotNull('failed_at')->count();
            } catch (\Throwable) {
                $deadLetter = 0;
            }

            $securityIncidents24h = 0;
            try {
                $securityIncidents24h = (int) DB::table('security_incidents')
                    ->where('institution_id', $institutionId)
                    ->where('created_at', '>=', now()->subDay())
                    ->count();
            } catch (\Throwable) {
                $securityIncidents24h = 0;
            }

            return [
                'role' => 'admin',
                'institution_id' => $institutionId,
                'users_count' => $this->safeCount('users', ['institution_id' => $institutionId]),
                'security_incidents_24h' => $securityIncidents24h,
                'dead_letter_outbox' => $deadLetter,
                'generated_at' => now()->toIso8601String(),
            ];
        });

        return $this->respondWithEtag($request, $payload);
    }

    /**
     * @param  array<string, mixed>  $payload
     */
    private function respondWithEtag(Request $request, array $payload): JsonResponse|Response
    {
        $etag = '"'.sha1((string) json_encode($payload)).'"';
        $ifNoneMatch = $request->header('If-None-Match');

        if ($ifNoneMatch !== null && trim($ifNoneMatch) === $etag) {
            return response('', 304)->header('ETag', $etag);
        }

        return $this->success($payload)->header('ETag', $etag);
    }

    /**
     * @param  array<string, mixed>  $where
     */
    private function safeCount(string $table, array $where = []): int
    {
        try {
            $query = DB::table($table);
            foreach ($where as $column => $value) {
                if ($value === null) {
                    $query->whereNull($column);
                } else {
                    $query->where($column, $value);
                }
            }

            return (int) $query->count();
        } catch (\Throwable) {
            return 0;
        }
    }
}
