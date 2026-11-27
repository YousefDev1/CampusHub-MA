<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Controllers;

use App\Modules\Academic\Domain\Models\ExamSession;
use App\Modules\Academic\Http\Requests\StoreExamSessionRequest;
use App\Modules\Academic\Http\Resources\ExamSessionResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;

final class ExamSessionController extends BaseApiController
{
    public function index(): JsonResponse
    {
        $examSessions = ExamSession::query()->paginate();

        return $this->paginated($examSessions, ExamSessionResource::class);
    }

    public function store(StoreExamSessionRequest $request): JsonResponse
    {
        $examSession = ExamSession::query()->create($request->validated());

        return $this->created(ExamSessionResource::make($examSession));
    }
}
