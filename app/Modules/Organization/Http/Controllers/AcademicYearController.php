<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Controllers;

use App\Modules\Organization\Domain\Models\AcademicYear;
use App\Modules\Organization\Http\Requests\StoreAcademicYearRequest;
use App\Modules\Organization\Http\Requests\UpdateAcademicYearRequest;
use App\Modules\Organization\Http\Resources\AcademicYearResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Database\QueryException;
use Illuminate\Http\JsonResponse;

final class AcademicYearController extends BaseApiController
{
    public function index(): JsonResponse
    {
        $academicYears = AcademicYear::query()->paginate();

        return $this->paginated($academicYears, AcademicYearResource::class);
    }

    public function store(StoreAcademicYearRequest $request): JsonResponse
    {
        $academicYear = AcademicYear::query()->create($request->validated());

        return $this->created(AcademicYearResource::make($academicYear));
    }

    public function show(AcademicYear $academicYear): JsonResponse
    {
        return $this->success(AcademicYearResource::make($academicYear));
    }

    public function update(UpdateAcademicYearRequest $request, AcademicYear $academicYear): JsonResponse
    {
        $academicYear->fill($request->validated())->save();

        return $this->success(AcademicYearResource::make($academicYear->fresh()));
    }

    public function destroy(AcademicYear $academicYear): JsonResponse
    {
        try {
            $academicYear->delete();
        } catch (QueryException) {
            return $this->error('Cannot delete academic year because it is referenced by other records.', 409, 'RESOURCE_IN_USE');
        }

        return $this->success(['message' => 'Academic year deleted successfully.']);
    }
}
