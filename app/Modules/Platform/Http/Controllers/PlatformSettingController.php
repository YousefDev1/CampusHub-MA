<?php

namespace App\Modules\Platform\Http\Controllers;

use App\Modules\Platform\Http\Requests\UpdatePlatformSettingRequest;
use App\Modules\Platform\Http\Resources\PlatformSettingResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Support\Facades\DB;

class PlatformSettingController extends BaseApiController
{
    public function index(): JsonResponse
    {
        $settings = DB::table('platform_settings')
            ->orderBy('key')
            ->get();

        return $this->success(PlatformSettingResource::collection($settings));
    }

    public function update(UpdatePlatformSettingRequest $request, string $key): JsonResponse
    {
        $validated = $request->validated();
        $now = now();

        $existing = DB::table('platform_settings')->where('key', $key)->first();

        if ($existing) {
            DB::table('platform_settings')
                ->where('key', $key)
                ->update([
                    'value' => is_array($validated['value']) || is_object($validated['value'])
                        ? json_encode($validated['value'])
                        : (string) $validated['value'],
                    'description' => $validated['description'] ?? $existing->description ?? null,
                    'is_public' => $validated['is_public'] ?? $existing->is_public ?? false,
                    'updated_at' => $now,
                ]);
        } else {
            DB::table('platform_settings')->insert([
                'key' => $key,
                'value' => is_array($validated['value']) || is_object($validated['value'])
                    ? json_encode($validated['value'])
                    : (string) $validated['value'],
                'description' => $validated['description'] ?? null,
                'is_public' => $validated['is_public'] ?? false,
                'created_at' => $now,
                'updated_at' => $now,
            ]);
        }

        $setting = DB::table('platform_settings')->where('key', $key)->first();

        return $this->success(new PlatformSettingResource($setting));
    }
}
