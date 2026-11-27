<?php

declare(strict_types=1);

namespace App\Modules\Finance\Http\Controllers;

use App\Modules\Finance\Application\Services\PaymentService;
use App\Modules\Finance\Domain\Models\PaymentIntent;
use App\Modules\Finance\Domain\Models\PaymentTransaction;
use App\Modules\Finance\Domain\Models\StudentFeeAssessment;
use App\Modules\Finance\Http\Requests\CreatePaymentIntentRequest;
use App\Modules\Finance\Http\Requests\RequestRefundRequest;
use App\Modules\Finance\Http\Resources\PaymentIntentResource;
use App\Modules\Finance\Http\Resources\StudentFeeAssessmentResource;
use App\Modules\Identity\Domain\Models\Student;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Str;

class FinanceController extends BaseApiController
{
    public function assessments(Request $request): JsonResponse
    {
        $user = $request->user();
        $studentId = Student::query()->where('user_id', $user->id)->value('id');

        $paginator = StudentFeeAssessment::query()
            ->where('institution_id', $user->institution_id)
            ->where(function ($q) use ($user, $studentId): void {
                $q->where('student_id', $user->id);
                if ($studentId) {
                    $q->orWhere('student_id', $studentId);
                }
            })
            ->latest('id')
            ->paginate(20);

        return $this->paginated($paginator, StudentFeeAssessmentResource::class);
    }

    public function transactions(Request $request): JsonResponse
    {
        $user = $request->user();

        $paginator = PaymentTransaction::query()
            ->where('institution_id', $user->institution_id)
            ->whereHas('paymentIntent', fn ($q) => $q->where('user_id', $user->id))
            ->latest('id')
            ->paginate(20);

        return $this->paginated($paginator, \Illuminate\Http\Resources\Json\JsonResource::class);
    }

    public function createIntent(CreatePaymentIntentRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();

        $rawAssessment = $data['assessment_id'];
        $assessment = StudentFeeAssessment::query()
            ->where('institution_id', $user->institution_id)
            ->where(fn ($q) => $q->where('public_id', (string) $rawAssessment)->orWhere('id', is_numeric($rawAssessment) ? (int) $rawAssessment : 0))
            ->firstOrFail();

        $intent = app(PaymentService::class)->createPaymentIntent(
            institutionId: (int) $user->institution_id,
            userId: (int) $user->id,
            assessmentId: (int) $assessment->id,
            provider: (string) ($data['provider'] ?? 'stripe'),
            idempotencyKey: (string) ($request->header('Idempotency-Key') ?: $request->header('X-Idempotency-Key') ?: Str::ulid()),
        );

        return $this->created(new PaymentIntentResource($intent));
    }

    public function requestRefund(RequestRefundRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();

        $transaction = null;
        if (! empty($data['payment_transaction_id'])) {
            $rawTx = $data['payment_transaction_id'];
            $transaction = PaymentTransaction::query()
                ->where('institution_id', $user->institution_id)
                ->where(fn ($q) => $q->where('public_id', (string) $rawTx)->orWhere('id', is_numeric($rawTx) ? (int) $rawTx : 0))
                ->first();
        }

        if (! $transaction && ! empty($data['payment_intent_id'])) {
            $rawPi = $data['payment_intent_id'];
            $intent = PaymentIntent::query()
                ->where('institution_id', $user->institution_id)
                ->where(fn ($q) => $q->where('public_id', (string) $rawPi)->orWhere('id', is_numeric($rawPi) ? (int) $rawPi : 0))
                ->first();

            if ($intent) {
                $transaction = PaymentTransaction::query()
                    ->where('payment_intent_id', $intent->id)
                    ->latest('id')
                    ->first();
            }
        }

        if (! $transaction) {
            return $this->error('Payment transaction not found for refund.', 404, 'TRANSACTION_NOT_FOUND');
        }

        $amount = (string) ($data['amount']
            ?? (isset($data['amount_cents']) ? number_format(((int) $data['amount_cents']) / 100, 2, '.', '') : $transaction->amount));

        $refund = app(PaymentService::class)->requestRefund(
            institutionId: (int) $user->institution_id,
            userId: (int) $user->id,
            transactionId: (int) $transaction->id,
            amount: $amount,
            reason: (string) $data['reason'],
        );

        return $this->created([
            'id' => $refund->public_id,
            'payment_transaction_id' => $refund->payment_transaction_id,
            'amount' => (float) $refund->amount,
            'status' => $refund->status,
            'created_at' => $refund->created_at?->toIso8601ZuluString(),
        ]);
    }
}
