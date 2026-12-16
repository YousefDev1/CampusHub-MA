<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Controllers;

use App\Modules\Organization\Domain\Models\Faculty;
use App\Modules\Organization\Http\Requests\StoreFacultyRequest;
use App\Modules\Organization\Http\Requests\UpdateFacultyRequest;
use App\Modules\Organization\Http\Resources\FacultyResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class FacultyController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $perPage = min(max((int) $request->integer('per_page', 20), 1), 100);
        $faculties = Faculty::query()->paginate($perPage);

        return $this->paginated($faculties, FacultyResource::class);
    }

    public function store(StoreFacultyRequest $request): JsonResponse
    {
        $faculty = Faculty::query()->create($request->validated());

        return $this->created(FacultyResource::make($faculty));
    }

    public function show(Faculty $faculty): JsonResponse
    {
        return $this->success(FacultyResource::make($faculty));
    }

    public function update(UpdateFacultyRequest $request, Faculty $faculty): JsonResponse
    {
        $faculty->fill($request->validated())->save();

        return $this->success(FacultyResource::make($faculty->fresh()));
    }

    public function destroy(Faculty $faculty): JsonResponse
    {
        $faculty->delete();

        return $this->success(['message' => 'Faculty deleted successfully.']);
    }
}
