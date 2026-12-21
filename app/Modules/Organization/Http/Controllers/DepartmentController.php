<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Controllers;

use App\Modules\Academic\Application\Services\InstructorScopeService;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Http\Resources\DepartmentResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class DepartmentController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 50)));
        $query = Department::query()->with('faculty');

        $scopeService = app(InstructorScopeService::class);
        if ($scopeService->isRestrictedInstructor($user)) {
            $departmentIds = $scopeService->assignedDepartmentIds($user);
            if ($departmentIds !== []) {
                $query->whereIn('id', $departmentIds);
            } else {
                $query->whereRaw('1 = 0');
            }
        }

        $departments = $query->latest('id')->paginate($perPage);

        return $this->paginated($departments, DepartmentResource::class);
    }

    public function show(Department $department): JsonResponse
    {
        $department->loadMissing('faculty');

        return $this->success(DepartmentResource::make($department));
    }
}
