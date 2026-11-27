<?php

declare(strict_types=1);

namespace App\Modules\Finance\Application\Services;

use App\Modules\Finance\Domain\Models\PaymentIntent;
use App\Modules\Finance\Domain\Models\PaymentTransaction;
use App\Modules\Finance\Domain\Models\Refund;
use App\Modules\Finance\Domain\Models\StudentFeeAssessment;
use App\Modules\Finance\Infrastructure\Gateways\GatewayFactory;
use App\Shared\Outbox\OutboxPublisher;
use Illuminate\Auth\AuthenticationException;
use Illuminate\Support\Facades\DB;
use InvalidArgumentException;

class PaymentService
{
    public function __construct(
        private readonly GatewayFactory $gatewayFactory,
        private readonly OutboxPublisher $outboxPublisher,
    ) {}

    public function createPaymentIntent(
        int $institutionId,
        int $userId,
        int $assessmentId,
        string $provider,
        string $idempotencyKey,
    ): PaymentIntent {
        return DB::transaction(function () use ($institutionId, $userId, $assessmentId, $provider, $idempotencyKey): PaymentIntent {
            $existing = PaymentIntent::query()
                ->where('institution_id', $institutionId)
                ->where('idempotency_key', $idempotencyKey)
                ->first();

            if ($existing !== null) {
                return $existing;
            }

            $assessment = StudentFeeAssessment::query()
                ->where('institution_id', $institutionId)
                ->lockForUpdate()
                ->findOrFail($assessmentId);

            $remainingAmount = bcsub((string) $assessment->total_amount, (string) $assessment->paid_amount, 2);

            if (bccomp($remainingAmount, '0.00', 2) <= 0) {
                throw new InvalidArgumentException('Assessment is already fully paid.');
            }

            $currency = (string) ($assessment->currency ?? 'USD');
            $gateway = $this->gatewayFactory->resolve($provider);
            $gatewayResponse = $gateway->createIntent($remainingAmount, $currency, [
                'institution_id' => $institutionId,
                'user_id' => $userId,
                'assessment_id' => $assessmentId,
            ]);

            return PaymentIntent::query()->create([
                'institution_id' => $institutionId,
                'user_id' => $userId,
                'assessment_id' => $assessmentId,
                'provider' => $provider,
                'provider_intent_id' => $gatewayResponse['provider_intent_id'],
                'client_secret' => $gatewayResponse['client_secret'] ?? null,
                'amount' => $remainingAmount,
                'currency' => $currency,
                'status' => $gatewayResponse['status'] ?? 'requires_payment_method',
                'idempotency_key' => $idempotencyKey,
            ]);
        });
    }

    /**
     * @return array<string, mixed>
     *
     * @throws AuthenticationException
     */
    public function handleWebhook(string $provider, string $rawPayload, string $signature): array
    {
        $gateway = $this->gatewayFactory->resolve($provider);

        if (! $gateway->verifyWebhookSignature($rawPayload, $signature)) {
            throw new AuthenticationException('INVALID_WEBHOOK_SIGNATURE');
        }

        /** @var array<string, mixed> $payload */
        $payload = json_decode($rawPayload, true, 512, JSON_THROW_ON_ERROR);
        $providerEventId = (string) ($payload['id'] ?? $payload['event_id'] ?? '');

        if ($providerEventId === '') {
            throw new InvalidArgumentException('Webhook payload is missing event identifier.');
        }

        return DB::transaction(function () use ($provider, $providerEventId, $payload): array {
            $inserted = DB::table('payment_webhook_events')->insertOrIgnore([
                'provider' => $provider,
                'provider_event_id' => $providerEventId,
                'payload_json' => json_encode($payload, JSON_THROW_ON_ERROR),
                'processed_at' => now(),
            ]);

            if ($inserted === 0) {
                return [
                    'status' => 'duplicate',
                    'provider' => $provider,
                    'provider_event_id' => $providerEventId,
                ];
            }

            $data = is_array($payload['data'] ?? null) ? $payload['data'] : $payload;
            $providerIntentId = (string) ($data['provider_intent_id'] ?? $data['intent_id'] ?? '');
            $providerTransactionId = (string) ($data['provider_transaction_id'] ?? $data['transaction_id'] ?? $providerEventId);

            $intent = PaymentIntent::query()
                ->where('provider', $provider)
                ->where('provider_intent_id', $providerIntentId)
                ->lockForUpdate()
                ->firstOrFail();

            $amount = (string) ($data['amount'] ?? $intent->amount);

            $transaction = PaymentTransaction::query()->create([
                'institution_id' => $intent->institution_id,
                'payment_intent_id' => $intent->id,
                'user_id' => $intent->user_id,
                'provider' => $provider,
                'provider_transaction_id' => $providerTransactionId,
                'amount' => $amount,
                'currency' => $intent->currency,
                'status' => 'succeeded',
                'payload' => $payload,
            ]);

            $intent->update(['status' => 'succeeded']);

            $assessment = StudentFeeAssessment::query()
                ->whereKey($intent->assessment_id)
                ->lockForUpdate()
                ->firstOrFail();

            $newPaidAmount = bcadd((string) $assessment->paid_amount, $amount, 2);
            $newStatus = bccomp($newPaidAmount, (string) $assessment->total_amount, 2) >= 0
                ? 'paid'
                : 'partially_paid';

            $assessment->update([
                'paid_amount' => $newPaidAmount,
                'status' => $newStatus,
            ]);

            $this->outboxPublisher->record(
                aggregateType: 'payment_transaction',
                aggregateId: (string) $transaction->id,
                eventType: 'payment.succeeded',
                payload: [
                    'institution_id' => $intent->institution_id,
                    'user_id' => $intent->user_id,
                    'assessment_id' => $assessment->id,
                    'payment_intent_id' => $intent->id,
                    'transaction_id' => $transaction->id,
                    'amount' => $amount,
                    'currency' => $intent->currency,
                ],
            );

            return [
                'status' => 'processed',
                'provider' => $provider,
                'provider_event_id' => $providerEventId,
                'transaction_id' => $transaction->id,
            ];
        });
    }

    public function requestRefund(
        int $institutionId,
        int $userId,
        int $transactionId,
        string $amount,
        string $reason,
    ): Refund {
        return DB::transaction(function () use ($institutionId, $userId, $transactionId, $amount, $reason): Refund {
            $transaction = PaymentTransaction::query()
                ->where('institution_id', $institutionId)
                ->lockForUpdate()
                ->findOrFail($transactionId);

            if (bccomp($amount, '0.00', 2) <= 0 || bccomp($amount, (string) $transaction->amount, 2) > 0) {
                throw new InvalidArgumentException('Refund amount must be greater than zero and not exceed the transaction amount.');
            }

            $gateway = $this->gatewayFactory->resolve((string) $transaction->provider);
            $gatewayResponse = $gateway->refund((string) $transaction->provider_transaction_id, $amount, $reason);

            $refund = Refund::query()->create([
                'institution_id' => $institutionId,
                'payment_transaction_id' => $transaction->id,
                'user_id' => $userId,
                'provider' => $transaction->provider,
                'provider_refund_id' => $gatewayResponse['provider_refund_id'],
                'amount' => $amount,
                'reason' => $reason,
                'status' => $gatewayResponse['status'] ?? 'succeeded',
            ]);

            $this->outboxPublisher->record(
                aggregateType: 'refund',
                aggregateId: (string) $refund->id,
                eventType: 'payment.refunded',
                payload: [
                    'institution_id' => $institutionId,
                    'user_id' => $userId,
                    'transaction_id' => $transaction->id,
                    'refund_id' => $refund->id,
                    'amount' => $amount,
                    'reason' => $reason,
                ],
            );

            return $refund;
        });
    }
}
