<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Controllers;

use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Http\Requests\StoreDepartmentRequest;
use App\Modules\Organization\Http\Requests\UpdateDepartmentRequest;
use App\Modules\Organization\Http\Resources\DepartmentResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class DepartmentController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $perPage = min(100, max(1, $request->integer('per_page', 15)));
        $departments = Department::query()->with('faculty')->paginate($perPage);

        return $this->paginated($departments, DepartmentResource::class);
    }

    public function contacts(Request $request): JsonResponse
    {
        $user = $request->user();
        $departments = Department::query()
            ->with('faculty')
            ->when($user?->institution_id, fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where('is_active', true)
            ->orderBy('name')
            ->get();

        return $this->success(DepartmentResource::collection($departments));
    }

    public function store(StoreDepartmentRequest $request): JsonResponse
    {
        $department = Department::query()->create($request->validated());
        $department->load('faculty');

        return $this->created(DepartmentResource::make($department));
    }

    public function show(Department $department): JsonResponse
    {
        $department->load('faculty');

        return $this->success(DepartmentResource::make($department));
    }

    public function update(UpdateDepartmentRequest $request, Department $department): JsonResponse
    {
        $department->fill($request->validated())->save();

        return $this->success(DepartmentResource::make($department->fresh('faculty')));
    }

    public function destroy(Department $department): JsonResponse
    {
        $department->delete();

        return $this->success(['message' => 'Department deleted successfully.']);
    }
}
