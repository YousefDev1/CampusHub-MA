<?php

declare(strict_types=1);

namespace App\Modules\Platform\Http\Controllers;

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

    public function me(Request $request): JsonResponse|Response
    {
        $user = $request->user();
        $institutionId = (int) ($user?->institution_id ?? 0);
        $userId = (int) ($user?->id ?? 0);
        $studentId = Student::query()->where('user_id', $userId)->value('id') ?? 0;

        $cacheKey = sprintf('dashboard:%s:me:%d:%d', self::CACHE_VERSION, $institutionId, $userId);

        $payload = Cache::remember($cacheKey, self::CACHE_TTL_SECONDS, function () use ($institutionId, $userId, $studentId): array {
            return [
                'role' => 'student',
                'user_id' => $userId,
                'institution_id' => $institutionId,
                'enrollments_count' => $studentId ? $this->safeCount('enrollments', ['student_id' => $studentId, 'status' => 'enrolled']) : 0,
                'pending_assignments' => $this->safeCount('assignments', ['institution_id' => $institutionId]),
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

        $cacheKey = sprintf('dashboard:%s:instructor:%d:%d', self::CACHE_VERSION, $institutionId, $userId);

        $payload = Cache::remember($cacheKey, self::CACHE_TTL_SECONDS, function () use ($institutionId, $userId): array {
            return [
                'role' => 'instructor',
                'user_id' => $userId,
                'institution_id' => $institutionId,
                'active_courses' => $this->safeCount('course_sections', ['institution_id' => $institutionId]),
                'pending_submissions' => $this->safeCount('submissions', ['institution_id' => $institutionId, 'status' => 'submitted']),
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

            return [
                'role' => 'admin',
                'institution_id' => $institutionId,
                'users_count' => $this->safeCount('users', ['institution_id' => $institutionId]),
                'security_incidents_24h' => $this->safeCount('security_incidents', ['institution_id' => $institutionId]),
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
