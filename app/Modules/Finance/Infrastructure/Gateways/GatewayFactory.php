<?php

declare(strict_types=1);

namespace App\Modules\Finance\Infrastructure\Gateways;

use App\Modules\Finance\Application\Contracts\PaymentGatewayInterface;
use InvalidArgumentException;

class GatewayFactory
{
    public function resolve(string $provider): PaymentGatewayInterface
    {
        return match (strtolower($provider)) {
            'stripe_like', 'stripe' => app(StripeLikeGateway::class),
            default => throw new InvalidArgumentException("Unsupported payment provider: {$provider}"),
        };
    }
}
