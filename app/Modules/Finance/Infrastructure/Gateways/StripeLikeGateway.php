<?php

declare(strict_types=1);

namespace App\Modules\Finance\Infrastructure\Gateways;

use App\Modules\Finance\Application\Contracts\PaymentGatewayInterface;
use Illuminate\Support\Str;

class StripeLikeGateway implements PaymentGatewayInterface
{
    private string $webhookSecret;

    public function __construct(?string $webhookSecret = null)
    {
        $this->webhookSecret = $webhookSecret ?? (string) config('services.stripe_like.webhook_secret', '');
    }

    public function createIntent(string $amount, string $currency, array $metadata = []): array
    {
        return [
            'provider_intent_id' => 'pi_' . Str::random(24),
            'client_secret' => 'cs_' . Str::random(32),
            'status' => 'requires_payment_method',
            'amount' => $amount,
            'currency' => $currency,
            'metadata' => $metadata,
        ];
    }

    public function verifyWebhookSignature(string $rawPayload, string $signature): bool
    {
        $secret = $this->webhookSecret !== '' ? $this->webhookSecret : (string) config('services.stripe.webhook_secret', '');

        if ($secret === '' || $signature === '') {
            return false;
        }

        $expectedSignature = hash_hmac('sha256', $rawPayload, $secret);

        return hash_equals($expectedSignature, $signature);
    }

    public function refund(string $providerTransactionId, string $amount, string $reason = ''): array
    {
        return [
            'provider_refund_id' => 're_' . Str::random(24),
            'provider_transaction_id' => $providerTransactionId,
            'amount' => $amount,
            'reason' => $reason,
            'status' => 'succeeded',
        ];
    }
}
