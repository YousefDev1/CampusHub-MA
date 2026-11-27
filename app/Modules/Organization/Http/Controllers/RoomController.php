<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Controllers;

use App\Modules\Organization\Domain\Models\Room;
use App\Modules\Organization\Http\Requests\StoreRoomRequest;
use App\Modules\Organization\Http\Resources\RoomResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;

final class RoomController extends BaseApiController
{
    public function index(): JsonResponse
    {
        $rooms = Room::query()->paginate();

        return $this->paginated($rooms, RoomResource::class);
    }

    public function store(StoreRoomRequest $request): JsonResponse
    {
        $room = Room::query()->create($request->validated());

        return $this->created(RoomResource::make($room));
    }

    public function show(Room $room): JsonResponse
    {
        return $this->success(RoomResource::make($room));
    }
}
