<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Controllers;

use App\Modules\Academic\Application\Services\InstructorScopeService;
use App\Modules\Organization\Domain\Models\Faculty;
use App\Modules\Organization\Http\Resources\FacultyResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class FacultyController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 50)));
        $query = Faculty::query();

        $scopeService = app(InstructorScopeService::class);
        if ($scopeService->isRestrictedInstructor($user)) {
            $facultyIds = $scopeService->assignedFacultyIds($user);
            if ($facultyIds !== []) {
                $query->whereIn('id', $facultyIds);
            } else {
                $query->whereRaw('1 = 0');
            }
        }

        $faculties = $query->latest('id')->paginate($perPage);

        return $this->paginated($faculties, FacultyResource::class);
    }

    public function show(Faculty $faculty): JsonResponse
    {
        return $this->success(FacultyResource::make($faculty));
    }
}
