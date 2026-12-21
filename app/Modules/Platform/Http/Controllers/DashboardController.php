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
 * Role-based dashboard and admin statistics endpoints.
 */
class DashboardController extends BaseApiController
{
    private const CACHE_VERSION = 'v3';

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
            return [
                'role' => $primaryRole,
                'user_id' => $userId,
                'institution_id' => $institutionId,
                'enrollments_count' => $studentId ? $this->safeCount('enrollments', ['student_id' => $studentId, 'status' => 'enrolled']) : 0,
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
                $activeCourses = $assignedSectionIds !== []
                    ? (int) DB::table('course_sections')
                        ->where('institution_id', $institutionId)
                        ->whereIn('id', $assignedSectionIds)
                        ->whereNull('deleted_at')
                        ->count()
                    : 0;
            } else {
                $activeCourses = $this->safeCount('courses', ['institution_id' => $institutionId]);
            }

            return [
                'role' => 'instructor',
                'user_id' => $userId,
                'institution_id' => $institutionId,
                'active_courses' => $activeCourses,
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
            $scope = ['institution_id' => $institutionId];

            return [
                'role' => 'admin',
                'institution_id' => $institutionId,
                'users_count' => $this->safeCount('users', $scope),
                'courses_count' => $this->safeCount('courses', $scope),
                'enrollments_count' => $this->safeCount('enrollments', $scope),
                'announcements_count' => $this->safeCount('announcements', array_merge($scope, ['status' => 'published'])),
                'events_count' => $this->safeCount('events', $scope),
                'generated_at' => now()->toIso8601String(),
            ];
        });

        return $this->respondWithEtag($request, $payload);
    }

    public function analytics(Request $request): JsonResponse
    {
        $user = $request->user();
        $institutionId = $user?->institution_id;
        $scope = $institutionId !== null ? ['institution_id' => $institutionId] : [];

        return $this->success([
            'total_users' => $this->safeCount('users', $scope),
            'total_courses' => $this->safeCount('courses', $scope),
            'total_enrollments' => $this->safeCount('enrollments', $scope),
            'announcements_published' => $this->safeCount('announcements', array_merge($scope, ['status' => 'published'])),
            'events_total' => $this->safeCount('events', $scope),
            'system_timestamp' => now()->toIso8601String(),
        ]);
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
