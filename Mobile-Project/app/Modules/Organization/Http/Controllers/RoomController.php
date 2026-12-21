<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Controllers;

use App\Modules\Organization\Domain\Models\Room;
use App\Modules\Organization\Http\Resources\RoomResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class RoomController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $perPage = min(100, max(1, $request->integer('per_page', 100)));
        $rooms = Room::query()->latest('id')->paginate($perPage);

        return $this->paginated($rooms, RoomResource::class);
    }

    public function show(Room $room): JsonResponse
    {
        return $this->success(RoomResource::make($room));
    }
}
