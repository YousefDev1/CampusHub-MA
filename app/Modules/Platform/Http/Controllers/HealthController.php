<?php

namespace App\Modules\Platform\Http\Controllers;

use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Support\Facades\Cache;
use Illuminate\Support\Facades\DB;
use Throwable;

class HealthController extends BaseApiController
{
    public function liveness(): JsonResponse
    {
        return response()->json(['status' => 'ok'], 200);
    }

    public function readiness(): JsonResponse
    {
        $checks = [
            'database' => 'ok',
            'cache' => 'ok',
        ];
        $healthy = true;

        try {
            DB::select('SELECT 1');
        } catch (Throwable $e) {
            $checks['database'] = 'error';
            $healthy = false;
        }

        try {
            $key = 'health:readiness:' . uniqid('', true);
            Cache::put($key, 'ok', 10);
            $val = Cache::get($key);
            Cache::forget($key);

            if ($val !== 'ok') {
                $checks['cache'] = 'error';
                $healthy = false;
            }
        } catch (Throwable $e) {
            $checks['cache'] = 'error';
            $healthy = false;
        }

        return response()->json([
            'status' => $healthy ? 'ok' : 'degraded',
            'checks' => $checks,
        ], $healthy ? 200 : 503);
    }
}
