<?php

declare(strict_types=1);

namespace App\Modules\Search\Http\Controllers;

use App\Modules\Academic\Application\Services\InstructorScopeService;
use App\Modules\Identity\Domain\Models\Student;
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
        $isAdmin = $user && $user->hasRole('admin');
        $isStaff = $user && $user->hasRole('admin', 'instructor');
        $scope = app(InstructorScopeService::class);
        $studentFacultyId = (! $isStaff && $user)
            ? Student::query()->with('department')->where('user_id', $user->id)->first()?->department?->faculty_id
            : null;
        $instructorCourseIds = ($user && $scope->isRestrictedInstructor($user))
            ? DB::table('course_offerings')
                ->whereIn('id', $scope->assignedOfferingIds($user) ?: [0])
                ->pluck('course_id')
                ->all()
            : null;

        $results = [];
        $like = '%' . str_replace(['%', '_'], ['\\%', '\\_'], $query) . '%';

        if (in_array($type, ['all', 'courses'], true)) {
            $coursesQuery = DB::table('courses')
                ->whereNull('courses.deleted_at')
                ->when($institutionId !== null, fn ($q) => $q->where('courses.institution_id', $institutionId))
                ->when($studentFacultyId !== null, function ($q) use ($studentFacultyId): void {
                    $q->join('departments', 'departments.id', '=', 'courses.department_id')
                        ->where('departments.faculty_id', $studentFacultyId);
                })
                ->when($instructorCourseIds !== null, fn ($q) => $q->whereIn('courses.id', $instructorCourseIds ?: [0]))
                ->where(fn ($sub) => $sub->where('courses.title', 'like', $like)->orWhere('courses.code', 'like', $like))
                ->select('courses.public_id', 'courses.id', 'courses.title')
                ->limit($limit)
                ->get()
                ->map(static fn (object $row): array => [
                    'type' => 'course',
                    'id' => $row->public_id ?? (string) $row->id,
                    'title' => $row->title ?? '',
                ])
                ->all();
            $results = array_merge($results, $coursesQuery);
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
                extraWhere: $isAdmin || $isStaff ? [] : ['status' => 'published'],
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
