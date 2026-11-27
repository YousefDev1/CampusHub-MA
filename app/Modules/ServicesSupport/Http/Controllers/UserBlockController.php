<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\Identity\Domain\Models\User;
use App\Modules\ServicesSupport\Application\Services\UserBlockService;
use App\Modules\ServicesSupport\Http\Resources\UserBlockResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class UserBlockController extends BaseApiController
{
    public function __construct(
        private readonly UserBlockService $userBlockService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $blocks = $this->userBlockService->listBlocks($request->user());

        return $this->success(
            UserBlockResource::collection($blocks)->resolve($request),
        );
    }

    public function store(Request $request, string $user): JsonResponse
    {
        $actor = $request->user();

        $target = User::query()
            ->where('institution_id', $actor->institution_id)
            ->where(function ($q) use ($user): void {
                $q->where('public_id', $user)->orWhere('id', $user);
            })
            ->firstOrFail();

        $this->userBlockService->block($actor, $target);

        return $this->success(['blocked' => true]);
    }

    public function destroy(Request $request, string $user): JsonResponse
    {
        $actor = $request->user();

        $target = User::query()
            ->where('institution_id', $actor->institution_id)
            ->where(function ($q) use ($user): void {
                $q->where('public_id', $user)->orWhere('id', $user);
            })
            ->firstOrFail();

        $this->userBlockService->unblock($actor, $target);

        return $this->success(['unblocked' => true]);
    }
}
