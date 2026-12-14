<?php

declare(strict_types=1);

namespace App\Modules\Search\Http\Controllers;

use App\Modules\Search\Http\Requests\SearchRequest;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Support\Facades\DB;

class SearchController extends BaseApiController
{
    public function index(SearchRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $query = trim((string) $validated['q']);
        $type = (string) ($validated['type'] ?? 'all');
        $limit = min(max((int) ($validated['limit'] ?? 20), 1), 50);
        $user = $request->user();
        $institutionId = $user?->institution_id;
        $isStaff = $user && $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'department_head', 'registrar', 'instructor', 'student_affairs_staff');

        $results = [];
        $like = '%' . str_replace(['%', '_'], ['\\%', '\\_'], $query) . '%';

        if (in_array($type, ['all', 'courses'], true)) {
            $results = array_merge($results, $this->searchTable(
                'courses',
                'course',
                $institutionId,
                $like,
                ['title', 'code'],
                'title',
                $limit,
                hasSoftDeletes: true,
            ));
        }

        if (in_array($type, ['all', 'announcements'], true)) {
            $results = array_merge($results, $this->searchTable(
                'announcements',
                'announcement',
                $institutionId,
                $like,
                ['title', 'body'],
                'title',
                $limit,
                extraWhere: $isStaff ? [] : ['status' => 'published'],
            ));
        }

        if (in_array($type, ['all', 'events'], true)) {
            $results = array_merge($results, $this->searchTable(
                'events',
                'event',
                $institutionId,
                $like,
                ['title', 'location'],
                'title',
                $limit,
            ));
        }

        if (in_array($type, ['all', 'books'], true)) {
            $results = array_merge($results, $this->searchTable(
                'books',
                'book',
                $institutionId,
                $like,
                ['title', 'isbn'],
                'title',
                $limit,
                hasSoftDeletes: true,
            ));
        }

        $sliced = array_slice($results, 0, $limit);

        return $this->success([
            'query' => $query,
            'type' => $type,
            'results' => $sliced,
            'meta' => [
                'limit' => $limit,
                'total' => count($sliced),
            ],
        ]);
    }

    /**
     * @param  list<string>  $columns
     * @param  array<string, mixed>  $extraWhere
     * @return list<array<string, mixed>>
     */
    private function searchTable(
        string $table,
        string $entityType,
        ?int $institutionId,
        string $like,
        array $columns,
        string $titleCol,
        int $limit,
        array $extraWhere = [],
        bool $hasSoftDeletes = false,
    ): array {
        try {
            $q = DB::table($table);
            if ($institutionId !== null) {
                $q->where('institution_id', $institutionId);
            }
            if ($hasSoftDeletes) {
                $q->whereNull('deleted_at');
            }
            foreach ($extraWhere as $col => $val) {
                $q->where($col, $val);
            }
            $q->where(function ($sub) use ($columns, $like): void {
                foreach ($columns as $idx => $col) {
                    if ($idx === 0) {
                        $sub->where($col, 'like', $like);
                    } else {
                        $sub->orWhere($col, 'like', $like);
                    }
                }
            });

            return $q->limit($limit)->get()->map(static fn (object $row): array => [
                'type' => $entityType,
                'id' => $row->public_id ?? (string) $row->id,
                'title' => $row->{$titleCol} ?? '',
            ])->all();
        } catch (\Throwable) {
            return [];
        }
    }
}
