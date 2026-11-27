<?php

declare(strict_types=1);

namespace App\Modules\Finance\Http\Controllers;

use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

class PaymentWebhookController extends BaseApiController
{
    public function handle(Request $request, string $provider): JsonResponse
    {
        $secret = (string) config("services.{$provider}.webhook_secret", '');
        $signature = (string) ($request->header('X-Webhook-Signature') ?? $request->header('X-Signature') ?? '');

        if ($secret !== '') {
            $expected = hash_hmac('sha256', $request->getContent(), $secret);
            if ($signature === '' || ! hash_equals($expected, $signature)) {
                return response()->json(['message' => 'Invalid webhook signature.'], Response::HTTP_UNAUTHORIZED);
            }
        }

        $result = app(\App\Modules\Finance\Application\Services\PaymentService::class)
            ->handleWebhook($provider, $request->getContent(), $signature);

        return $this->success($result);
    }
}
