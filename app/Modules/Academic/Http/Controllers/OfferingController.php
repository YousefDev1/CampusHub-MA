<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Controllers;

use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Http\Requests\StoreOfferingRequest;
use App\Modules\Academic\Http\Resources\CourseOfferingResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;

final class OfferingController extends BaseApiController
{
    public function index(): JsonResponse
    {
        $offerings = CourseOffering::query()->paginate();

        return $this->paginated($offerings, CourseOfferingResource::class);
    }

    public function store(StoreOfferingRequest $request): JsonResponse
    {
        $offering = CourseOffering::query()->create($request->validated());

        return $this->created(CourseOfferingResource::make($offering));
    }

    public function show(CourseOffering $offering): JsonResponse
    {
        return $this->success(CourseOfferingResource::make($offering));
    }
}
