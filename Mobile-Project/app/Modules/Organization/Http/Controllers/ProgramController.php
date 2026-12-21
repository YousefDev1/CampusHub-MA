<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Controllers;

use App\Modules\Organization\Domain\Models\Program;
use App\Modules\Organization\Http\Resources\ProgramResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class ProgramController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $perPage = min(100, max(1, $request->integer('per_page', 50)));
        $programs = Program::query()->with('department')->latest('id')->paginate($perPage);

        return $this->paginated($programs, ProgramResource::class);
    }

    public function show(Program $program): JsonResponse
    {
        $program->loadMissing('department');

        return $this->success(ProgramResource::make($program));
    }
}
