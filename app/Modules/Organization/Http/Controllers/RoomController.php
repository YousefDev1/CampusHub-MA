<?php

declare(strict_types=1);

namespace App\Modules\Organization\Http\Controllers;

use App\Modules\Organization\Domain\Models\Room;
use App\Modules\Organization\Http\Requests\StoreRoomRequest;
use App\Modules\Organization\Http\Requests\UpdateRoomRequest;
use App\Modules\Organization\Http\Resources\RoomResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Database\QueryException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

final class RoomController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $perPage = max(1, min($request->integer('per_page', 15), 100));
        $rooms = Room::query()->paginate($perPage);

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

    public function update(UpdateRoomRequest $request, Room $room): JsonResponse
    {
        $room->fill($request->validated())->save();

        return $this->success(RoomResource::make($room->fresh()));
    }

    public function destroy(Room $room): JsonResponse
    {
        try {
            $room->delete();
        } catch (QueryException) {
            return $this->error('Cannot delete room because it is referenced by other records.', 409, 'RESOURCE_IN_USE');
        }

        return $this->success(['message' => 'Room deleted successfully.']);
    }
}
