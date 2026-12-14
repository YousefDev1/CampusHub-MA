<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Controllers;

use App\Modules\Identity\Application\Services\InstitutionService;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Http\Requests\StoreInstitutionRequest;
use App\Modules\Identity\Http\Resources\InstitutionResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class InstitutionController extends BaseApiController
{
    public function __construct(
        private readonly InstitutionService $institutionService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        if ($user && ! $user->hasRole('super_admin') && $user->institution_id !== null) {
            $institutions = Institution::query()
                ->where('id', $user->institution_id)
                ->paginate(max(1, min($request->integer('per_page', 15), 100)));

            return $this->paginated($institutions, InstitutionResource::class);
        }

        $institutions = $this->institutionService->paginate();

        return $this->paginated($institutions, InstitutionResource::class);
    }

    public function store(StoreInstitutionRequest $request): JsonResponse
    {
        $institution = $this->institutionService->create($request->validated());

        return $this->created(InstitutionResource::make($institution));
    }

    public function show(Request $request, Institution $institution): JsonResponse
    {
        $user = $request->user();
        if ($user && ! $user->hasRole('super_admin') && $user->institution_id !== null && (int) $institution->id !== (int) $user->institution_id) {
            abort(403, 'Cross-institution access is forbidden.');
        }

        return $this->success(InstitutionResource::make($institution));
    }
}
