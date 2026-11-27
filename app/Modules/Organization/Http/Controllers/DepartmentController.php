<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Controllers;

use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Http\Requests\StoreDepartmentRequest;
use App\Modules\Organization\Http\Resources\DepartmentResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;

final class DepartmentController extends BaseApiController
{
    public function index(): JsonResponse
    {
        $departments = Department::query()->paginate();

        return $this->paginated($departments, DepartmentResource::class);
    }

    public function store(StoreDepartmentRequest $request): JsonResponse
    {
        $department = Department::query()->create($request->validated());

        return $this->created(DepartmentResource::make($department));
    }

    public function show(Department $department): JsonResponse
    {
        return $this->success(DepartmentResource::make($department));
    }

    public function destroy(Department $department): JsonResponse
    {
        $department->delete();

        return response()->json(['data' => ['message' => 'Department deleted successfully.']]);
    }
}
