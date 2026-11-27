<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Controllers;

use App\Modules\Identity\Application\Services\InstitutionService;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Http\Requests\StoreInstitutionRequest;
use App\Modules\Identity\Http\Resources\InstitutionResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;

final class InstitutionController extends BaseApiController
{
    public function __construct(
        private readonly InstitutionService $institutionService,
    ) {}

    public function index(): JsonResponse
    {
        $institutions = $this->institutionService->paginate();

        return $this->paginated($institutions, InstitutionResource::class);
    }

    public function store(StoreInstitutionRequest $request): JsonResponse
    {
        $institution = $this->institutionService->create($request->validated());

        return $this->created(InstitutionResource::make($institution));
    }

    public function show(Institution $institution): JsonResponse
    {
        return $this->success(InstitutionResource::make($institution));
    }
}
