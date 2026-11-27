<?php

declare(strict_types=1);

namespace App\Modules\Finance\Application\Contracts;

interface PaymentGatewayInterface
{
    /**
     * Create a payment intent with the external payment provider.
     *
     * @param  array<string, mixed>  $metadata
     * @return array<string, mixed>
     */
    public function createIntent(string $amount, string $currency, array $metadata = []): array;

    /**
     * Verify the HMAC signature of an incoming webhook payload.
     */
    public function verifyWebhookSignature(string $rawPayload, string $signature): bool;

    /**
     * Issue a refund for a completed provider transaction.
     *
     * @return array<string, mixed>
     */
    public function refund(string $providerTransactionId, string $amount, string $reason = ''): array;
}
