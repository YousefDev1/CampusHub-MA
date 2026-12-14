<?php

declare(strict_types=1);

namespace App\Modules\Platform\Http\Controllers;

use App\Modules\Identity\Domain\Models\Student;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Carbon;
use Illuminate\Support\Facades\DB;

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

        $isStaff = $user && $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'department_head', 'registrar', 'instructor', 'teaching_assistant', 'student_affairs_staff');
        $announcementFilters = $isStaff
            ? ['institution_id' => $institutionId]
            : ['institution_id' => $institutionId, 'status' => 'published'];
        $assignmentFilters = $isStaff
            ? ['institution_id' => $institutionId]
            : ['institution_id' => $institutionId, 'is_published' => true];

        $payload = [
            'since' => $since->toIso8601String(),
            'server_time' => now()->toIso8601String(),
            'entities' => [
                'enrollments' => $studentId ? $this->fetchUpdated('enrollments', $since, ['student_id' => $studentId], 'updated_at', true) : [],
                'timetable_events' => $this->fetchUpdated('class_sessions', $since, ['institution_id' => $institutionId]),
                'assignments' => $this->fetchUpdated('assignments', $since, $assignmentFilters, 'updated_at', true),
                'announcements' => $this->fetchUpdated('announcements', $since, $announcementFilters),
                'notifications' => $this->fetchUpdated('notifications', $since, ['user_id' => $userId], 'created_at'),
            ],
        ];

        $etag = '"'.sha1((string) json_encode($payload)).'"';
        $ifNoneMatch = $request->header('If-None-Match');

        if ($ifNoneMatch !== null && trim($ifNoneMatch) === $etag) {
            return response('', 304)->header('ETag', $etag);
        }

        return $this->success($payload)->header('ETag', $etag);
    }

    /**
     * @param  array<string, mixed>  $filters
     * @return list<array<string, mixed>>
     */
    private function fetchUpdated(string $table, Carbon $since, array $filters = [], string $timestampCol = 'updated_at', bool $hasSoftDeletes = false): array
    {
        try {
            $query = DB::table($table)->where($timestampCol, '>=', $since);
            if ($hasSoftDeletes) {
                $query->whereNull('deleted_at');
            }
            foreach ($filters as $column => $value) {
                $query->where($column, $value);
            }

            return $query->limit(200)
                ->get()
                ->map(static fn (object $row): array => (array) $row)
                ->all();
        } catch (\Throwable) {
            return [];
        }
    }
}
