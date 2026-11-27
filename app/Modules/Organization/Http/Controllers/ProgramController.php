<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Controllers;

use App\Modules\Organization\Domain\Models\Program;
use App\Modules\Organization\Http\Requests\StoreProgramRequest;
use App\Modules\Organization\Http\Resources\ProgramResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;

final class ProgramController extends BaseApiController
{
    public function index(): JsonResponse
    {
        $programs = Program::query()->paginate();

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
}
