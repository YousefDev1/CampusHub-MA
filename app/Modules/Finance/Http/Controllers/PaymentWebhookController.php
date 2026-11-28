<?php

declare(strict_types=1);

namespace App\Modules\Finance\Http\Controllers;

use App\Modules\Finance\Application\Services\PaymentService;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Symfony\Component\HttpFoundation\Response;

class PaymentWebhookController extends BaseApiController
{
    /** Providers allowed to call the webhook endpoint. */
    private const ALLOWED_PROVIDERS = ['stripe', 'stripe_like'];

    public function handle(Request $request, string $provider): JsonResponse
    {
        $provider = strtolower($provider);
        if (! in_array($provider, self::ALLOWED_PROVIDERS, true)) {
            return response()->json(['message' => 'Unsupported payment provider.'], Response::HTTP_NOT_FOUND);
        }

        $signature = (string) ($request->header('X-Webhook-Signature') ?? $request->header('X-Signature') ?? '');

        // Fail closed: the gateway rejects the request when the secret is not
        // configured or the HMAC signature does not match.
        $result = app(PaymentService::class)
            ->handleWebhook($provider, $request->getContent(), $signature);

        return $this->success($result);
    }
}
