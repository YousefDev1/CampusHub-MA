<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Controllers;

use App\Modules\Identity\Application\Services\DeviceService;
use App\Modules\Identity\Domain\Models\UserDevice;
use App\Modules\Identity\Http\Requests\RegisterDeviceRequest;
use App\Modules\Identity\Http\Resources\DeviceResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;

final class DeviceController extends BaseApiController
{
    public function __construct(
        private readonly DeviceService $deviceService,
    ) {}

    public function index(Request $request): JsonResponse
    {
        $devices = $this->deviceService->listForUser($request->user());

        return $this->success(DeviceResource::collection($devices));
    }

    public function store(RegisterDeviceRequest $request): JsonResponse
    {
        $familyId = $request->attributes->get('jwt_fam');
        $device = $this->deviceService->register(
            $request->user(),
            $request->validated(),
            is_string($familyId) ? $familyId : null,
        );

        return $this->created(DeviceResource::make($device));
    }

    public function destroy(Request $request, UserDevice $device): Response
    {
        $this->deviceService->revoke($request->user(), $device);

        return $this->noContent();
    }
}
