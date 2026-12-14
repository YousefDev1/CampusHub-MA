<?php

declare(strict_types=1);

namespace App\Modules\Platform\Http\Controllers;

use App\Modules\Platform\Http\Requests\UpdatePlatformSettingRequest;
use App\Modules\Platform\Http\Resources\PlatformSettingResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

class PlatformSettingController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $query = DB::table('platform_settings')->orderBy('key');

        if ($user === null) {
            $query->where('is_public', true);

            $instParam = $request->query('institution_id');
            if (is_string($instParam) && $instParam !== '') {
                $resolvedId = DB::table('institutions')
                    ->where('public_id', $instParam)
                    ->orWhere('code', $instParam)
                    ->when(ctype_digit($instParam), fn ($q) => $q->orWhere('id', (int) $instParam))
                    ->value('id');

                if ($resolvedId !== null) {
                    $query->where(fn ($q) => $q->where('institution_id', (int) $resolvedId)->orWhereNull('institution_id'));
                } else {
                    $query->whereNull('institution_id');
                }
            } else {
                $defaultInstitutionId = DB::table('institutions')->orderBy('id')->value('id');
                if ($defaultInstitutionId !== null) {
                    $query->where(fn ($q) => $q->where('institution_id', (int) $defaultInstitutionId)->orWhereNull('institution_id'));
                } else {
                    $query->whereNull('institution_id');
                }
            }
        } else {
            if ($user->institution_id !== null) {
                $query->where(fn ($q) => $q->where('institution_id', $user->institution_id)->orWhereNull('institution_id'));
            }
            if (! $user->hasRole('super_admin', 'university_admin')) {
                $query->where('is_public', true);
            }
        }

        return $this->success(PlatformSettingResource::collection($query->get()));
    }

    public function update(UpdatePlatformSettingRequest $request, string $key): JsonResponse
    {
        $validated = $request->validated();
        $user = $request->user();
        $institutionId = $user?->institution_id;
        $now = now();

        $encodedValue = json_encode($validated['value'], JSON_THROW_ON_ERROR);

        $existing = DB::table('platform_settings')
            ->where('key', $key)
            ->when($institutionId !== null, fn ($q) => $q->where('institution_id', $institutionId), fn ($q) => $q->whereNull('institution_id'))
            ->first();

        if ($existing) {
            DB::table('platform_settings')
                ->where('id', $existing->id)
                ->update([
                    'value_json' => $encodedValue,
                    'is_public' => $validated['is_public'] ?? $existing->is_public ?? false,
                    'description' => array_key_exists('description', $validated) ? $validated['description'] : ($existing->description ?? null),
                    'updated_at' => $now,
                ]);
        } else {
            DB::table('platform_settings')->insert([
                'public_id' => (string) Str::ulid(),
                'institution_id' => $institutionId,
                'key' => $key,
                'value_json' => $encodedValue,
                'is_public' => $validated['is_public'] ?? false,
                'description' => $validated['description'] ?? null,
                'created_at' => $now,
                'updated_at' => $now,
            ]);
        }

        $setting = DB::table('platform_settings')
            ->where('key', $key)
            ->when($institutionId !== null, fn ($q) => $q->where('institution_id', $institutionId), fn ($q) => $q->whereNull('institution_id'))
            ->first();

        return $this->success(new PlatformSettingResource($setting));
    }
}
