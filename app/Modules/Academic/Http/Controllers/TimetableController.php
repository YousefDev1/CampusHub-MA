<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Controllers;

use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\Academic\Http\Requests\StoreClassSessionRequest;
use App\Modules\Academic\Http\Resources\ClassSessionResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;

final class TimetableController extends BaseApiController
{
    public function index(): JsonResponse
    {
        $sessions = ClassSession::query()->paginate();

        return $this->paginated($sessions, ClassSessionResource::class);
    }

    public function store(StoreClassSessionRequest $request): JsonResponse
    {
        $session = ClassSession::query()->create($request->validated());

        return $this->created(ClassSessionResource::make($session));
    }
}
