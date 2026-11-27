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
        $since = $sinceParam ? Carbon::parse((string) $sinceParam) : now()->subDay();

        $payload = [
            'since' => $since->toIso8601String(),
            'server_time' => now()->toIso8601String(),
            'entities' => [
                'enrollments' => $studentId ? $this->fetchUpdated('enrollments', $since, ['student_id' => $studentId]) : [],
                'timetable_events' => $this->fetchUpdated('class_sessions', $since, ['institution_id' => $institutionId]),
                'assignments' => $this->fetchUpdated('assignments', $since, ['institution_id' => $institutionId]),
                'announcements' => $this->fetchUpdated('announcements', $since, ['institution_id' => $institutionId]),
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
    private function fetchUpdated(string $table, Carbon $since, array $filters = [], string $timestampCol = 'updated_at'): array
    {
        try {
            $query = DB::table($table)->where($timestampCol, '>=', $since);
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
