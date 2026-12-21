<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Controllers;

use App\Modules\Organization\Domain\Models\Faculty;
use App\Modules\Organization\Http\Resources\FacultyResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class FacultyController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $perPage = min(100, max(1, $request->integer('per_page', 50)));
        $faculties = Faculty::query()->latest('id')->paginate($perPage);

        return $this->paginated($faculties, FacultyResource::class);
    }

    public function show(Faculty $faculty): JsonResponse
    {
        return $this->success(FacultyResource::make($faculty));
    }
}
