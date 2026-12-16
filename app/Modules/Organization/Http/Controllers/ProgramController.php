<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Controllers;

use App\Modules\Organization\Domain\Models\Program;
use App\Modules\Organization\Http\Requests\StoreProgramRequest;
use App\Modules\Organization\Http\Requests\UpdateProgramRequest;
use App\Modules\Organization\Http\Resources\ProgramResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Database\QueryException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class ProgramController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $perPage = min(max((int) $request->integer('per_page', 20), 1), 100);
        $programs = Program::query()->paginate($perPage);

        return $this->paginated($programs, ProgramResource::class);
    }

    public function store(StoreProgramRequest $request): JsonResponse
    {
        $program = Program::query()->create($request->validated());

        return $this->created(ProgramResource::make($program));
    }

    public function show(Program $program): JsonResponse
    {
        return $this->success(ProgramResource::make($program));
    }

    public function update(UpdateProgramRequest $request, Program $program): JsonResponse
    {
        $program->fill($request->validated())->save();

        return $this->success(ProgramResource::make($program->fresh()));
    }

    public function destroy(Program $program): JsonResponse
    {
        try {
            $program->delete();
        } catch (QueryException) {
            return $this->error('Cannot delete program because it is referenced by other records.', 409, 'RESOURCE_IN_USE');
        }

        return $this->success(['message' => 'Program deleted successfully.']);
    }
}
