<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Controllers;

use App\Modules\Organization\Domain\Models\AcademicYear;
use App\Modules\Organization\Http\Requests\StoreAcademicYearRequest;
use App\Modules\Organization\Http\Resources\AcademicYearResource;
use App\Shared\Http\Controllers\BaseApiController;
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
}
