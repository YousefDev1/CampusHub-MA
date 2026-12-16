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
use Illuminate\Validation\ValidationException;
use InvalidArgumentException;
use Symfony\Component\HttpKernel\Exception\HttpException;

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
        ?float $requestedAmount = null,
    ): PaymentIntent {
        return DB::transaction(function () use ($institutionId, $userId, $assessmentId, $provider, $idempotencyKey, $requestedAmount): PaymentIntent {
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

            if ($requestedAmount !== null) {
                $chargeAmount = number_format($requestedAmount, 2, '.', '');
                if (bccomp($chargeAmount, '0.01', 2) < 0 || bccomp($chargeAmount, $remainingAmount, 2) > 0) {
                    throw ValidationException::withMessages([
                        'amount' => ['Payment amount must be between 0.01 and the remaining balance.'],
                    ]);
                }
            } else {
                $chargeAmount = $remainingAmount;
            }

            $currency = (string) ($assessment->currency ?? 'EGP');
            $gateway = $this->gatewayFactory->resolve($provider);
            $gatewayResponse = $gateway->createIntent($chargeAmount, $currency, [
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
                'amount' => $chargeAmount,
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
            $eventType = strtolower(trim((string) ($payload['type'] ?? $payload['event_type'] ?? '')));

            $isSucceeded = $eventType === ''
                || in_array($eventType, ['payment_intent.succeeded', 'charge.succeeded', 'payment.succeeded'], true);
            $isFailed = in_array($eventType, ['payment_intent.payment_failed', 'payment_intent.failed', 'charge.failed', 'payment.failed'], true);
            $isCanceled = in_array($eventType, ['payment_intent.canceled', 'payment_intent.cancelled', 'payment.canceled', 'payment.cancelled'], true);

            if (! $isSucceeded) {
                if (($isFailed || $isCanceled) && $providerIntentId !== '') {
                    $intent = PaymentIntent::query()
                        ->where('provider', $provider)
                        ->where('provider_intent_id', $providerIntentId)
                        ->lockForUpdate()
                        ->first();

                    if ($intent !== null) {
                        $intent->update(['status' => $isFailed ? 'failed' : 'canceled']);
                    }

                    return [
                        'status' => 'processed',
                        'event_type' => $eventType,
                        'provider' => $provider,
                        'provider_event_id' => $providerEventId,
                    ];
                }

                return [
                    'status' => 'ignored',
                    'event_type' => $eventType,
                    'provider' => $provider,
                    'provider_event_id' => $providerEventId,
                ];
            }

            $intent = PaymentIntent::query()
                ->where('provider', $provider)
                ->where('provider_intent_id', $providerIntentId)
                ->lockForUpdate()
                ->firstOrFail();

            $amount = (string) ($data['amount'] ?? $intent->amount);

            $transaction = PaymentTransaction::query()->create([
                'institution_id' => $intent->institution_id,
                'payment_intent_id' => $intent->id,
                'provider_transaction_id' => $providerTransactionId,
                'amount' => $amount,
                'currency' => $intent->currency,
                'type' => 'charge',
                'status' => 'succeeded',
                'created_at' => now(),
            ]);

            $intent->update(['status' => 'succeeded']);

            $assessment = StudentFeeAssessment::query()
                ->whereKey($intent->assessment_id)
                ->lockForUpdate()
                ->firstOrFail();

            $newPaidAmount = bcadd((string) $assessment->paid_amount, $amount, 2);
            $newStatus = bccomp($newPaidAmount, (string) $assessment->total_amount, 2) >= 0
                ? 'paid'
                : 'partial';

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
                ->with('paymentIntent')
                ->where('institution_id', $institutionId)
                ->lockForUpdate()
                ->findOrFail($transactionId);

            if (bccomp($amount, '0.00', 2) <= 0 || bccomp($amount, (string) $transaction->amount, 2) > 0) {
                throw new InvalidArgumentException('Refund amount must be greater than zero and not exceed the transaction amount.');
            }

            $refundedSum = (string) Refund::query()
                ->where('payment_transaction_id', $transaction->id)
                ->where('status', '!=', 'rejected')
                ->sum('amount');

            $remaining = bcsub((string) $transaction->amount, number_format((float) $refundedSum, 2, '.', ''), 2);

            if (bccomp($remaining, '0.00', 2) <= 0 || bccomp($amount, $remaining, 2) > 0) {
                throw new HttpException(409, 'Refund amount exceeds the remaining refundable balance for this transaction.');
            }

            $refund = Refund::query()->create([
                'institution_id' => $institutionId,
                'payment_transaction_id' => $transaction->id,
                'amount' => $amount,
                'reason' => $reason,
                'status' => 'requested',
                'requested_by' => $userId,
            ]);

            $this->outboxPublisher->record(
                aggregateType: 'refund',
                aggregateId: (string) $refund->id,
                eventType: 'payment.refund_requested',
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

    /**
     * Execute gateway refund and decrement fee assessment paid_amount when a refund is approved/completed.
     * Must be invoked inside an active DB transaction while holding a lock on the refund row.
     */
    public function executeApprovedRefund(Refund $refund): void
    {
        $transaction = PaymentTransaction::query()
            ->with('paymentIntent')
            ->whereKey($refund->payment_transaction_id)
            ->lockForUpdate()
            ->first();

        if ($transaction === null) {
            return;
        }

        $provider = (string) ($transaction->paymentIntent?->provider ?? 'stripe');
        $gateway = $this->gatewayFactory->resolve($provider);
        $gateway->refund(
            (string) $transaction->provider_transaction_id,
            (string) $refund->amount,
            (string) $refund->reason,
        );

        $previouslyRefunded = (string) Refund::query()
            ->where('payment_transaction_id', $transaction->id)
            ->where('id', '!=', $refund->id)
            ->whereIn('status', ['approved', 'completed', 'processed'])
            ->sum('amount');

        $totalRefunded = bcadd(
            number_format((float) $previouslyRefunded, 2, '.', ''),
            number_format((float) $refund->amount, 2, '.', ''),
            2,
        );

        $transactionStatus = bccomp($totalRefunded, (string) $transaction->amount, 2) >= 0
            ? 'refunded'
            : 'partially_refunded';

        $transaction->update(['status' => $transactionStatus]);

        $assessmentId = $transaction->paymentIntent?->assessment_id;
        if ($assessmentId !== null) {
            $assessment = StudentFeeAssessment::query()
                ->whereKey($assessmentId)
                ->lockForUpdate()
                ->first();

            if ($assessment !== null) {
                $newPaidAmount = bcsub((string) $assessment->paid_amount, (string) $refund->amount, 2);
                if (bccomp($newPaidAmount, '0.00', 2) < 0) {
                    $newPaidAmount = '0.00';
                }

                if (bccomp($newPaidAmount, '0.00', 2) <= 0) {
                    $newStatus = 'unpaid';
                } elseif (bccomp($newPaidAmount, (string) $assessment->total_amount, 2) >= 0) {
                    $newStatus = 'paid';
                } else {
                    $newStatus = 'partial';
                }

                $assessment->update([
                    'paid_amount' => $newPaidAmount,
                    'status' => $newStatus,
                ]);
            }
        }

        $this->outboxPublisher->record(
            aggregateType: 'refund',
            aggregateId: (string) $refund->id,
            eventType: 'payment.refunded',
            payload: [
                'institution_id' => $refund->institution_id,
                'user_id' => $refund->requested_by,
                'transaction_id' => $transaction->id,
                'refund_id' => $refund->id,
                'amount' => (string) $refund->amount,
                'reason' => (string) $refund->reason,
            ],
        );
    }
}
