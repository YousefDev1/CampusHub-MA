<?php

declare(strict_types=1);

namespace App\Modules\Finance\Http\Controllers;

use App\Modules\Finance\Application\Services\PaymentService;
use App\Modules\Finance\Domain\Models\FeeType;
use App\Modules\Finance\Domain\Models\PaymentIntent;
use App\Modules\Finance\Domain\Models\PaymentTransaction;
use App\Modules\Finance\Domain\Models\Refund;
use App\Modules\Finance\Domain\Models\StudentFeeAssessment;
use App\Modules\Finance\Http\Requests\CreatePaymentIntentRequest;
use App\Modules\Finance\Http\Requests\RequestRefundRequest;
use App\Modules\Finance\Http\Requests\StoreFeeAssessmentRequest;
use App\Modules\Finance\Http\Requests\UpdateRefundStatusRequest;
use App\Modules\Finance\Http\Resources\PaymentIntentResource;
use App\Modules\Finance\Http\Resources\PaymentTransactionResource;
use App\Modules\Finance\Http\Resources\RefundResource;
use App\Modules\Finance\Http\Resources\StudentFeeAssessmentResource;
use App\Modules\Identity\Domain\Models\Student;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Resources\Json\JsonResource;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

class FinanceController extends BaseApiController
{
    public function assessments(Request $request): JsonResponse
    {
        $user = $request->user();
        $isFinanceStaff = $user->hasRole('super_admin', 'university_admin', 'finance_officer');

        $query = StudentFeeAssessment::query()
            ->with('feeType')
            ->when($user->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id));

        if ($isFinanceStaff) {
            if ($request->filled('student_id')) {
                $raw = (string) $request->query('student_id');
                $targetId = is_numeric($raw)
                    ? (int) $raw
                    : (int) (Student::query()->where('public_id', $raw)->value('id') ?? 0);
                $query->where('student_id', $targetId);
            }
        } else {
            $studentId = Student::query()->where('user_id', $user->id)->value('id');
            if ($studentId) {
                $query->where('student_id', $studentId);
            } else {
                $query->whereRaw('1 = 0');
            }
        }

        $totalOutstanding = (float) ((clone $query)
            ->setEagerLoads([])
            ->selectRaw('COALESCE(SUM(CASE WHEN total_amount > paid_amount THEN total_amount - paid_amount ELSE 0 END), 0) as total_outstanding')
            ->value('total_outstanding') ?? 0);

        $perPage = min(max((int) $request->integer('per_page', 20), 1), 100);
        $paginator = $query->latest('id')->paginate($perPage);

        return $this->paginated($paginator, StudentFeeAssessmentResource::class, [
            'summary' => [
                'total_outstanding' => round($totalOutstanding, 2),
            ],
        ]);
    }

    public function storeAssessment(StoreFeeAssessmentRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();

        $student = Student::query()
            ->when($user->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->findOrFail($data['student_id']);

        $feeType = FeeType::query()
            ->when($user->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->findOrFail($data['fee_type_id']);

        $status = $data['status'] ?? 'unpaid';
        $totalAmount = (float) $data['total_amount'];

        $assessment = StudentFeeAssessment::query()->create([
            'institution_id' => $student->institution_id,
            'student_id' => $student->id,
            'fee_type_id' => $feeType->id,
            'total_amount' => $totalAmount,
            'paid_amount' => $status === 'paid' ? $totalAmount : 0.00,
            'currency' => strtoupper((string) ($data['currency'] ?? 'EGP')),
            'status' => $status,
            'due_date' => $data['due_date'] ?? null,
        ]);

        return $this->created(new StudentFeeAssessmentResource($assessment->load('feeType')));
    }

    public function transactions(Request $request): JsonResponse
    {
        $user = $request->user();
        $isFinanceStaff = $user->hasRole('super_admin', 'university_admin', 'finance_officer');
        $perPage = min(max((int) $request->integer('per_page', 20), 1), 100);

        $paginator = PaymentTransaction::query()
            ->with('paymentIntent.assessment')
            ->when($user->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->when(! $isFinanceStaff, fn ($q) => $q->whereHas('paymentIntent', fn ($iq) => $iq->where('user_id', $user->id)))
            ->latest('id')
            ->paginate($perPage);

        return $this->paginated($paginator, PaymentTransactionResource::class);
    }

    public function refunds(Request $request): JsonResponse
    {
        $user = $request->user();
        $isFinanceStaff = $user->hasRole('super_admin', 'university_admin', 'finance_officer');
        $perPage = min(max((int) $request->integer('per_page', 20), 1), 100);

        $paginator = Refund::query()
            ->with(['paymentTransaction.paymentIntent.assessment', 'requester'])
            ->when($user->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->when(! $isFinanceStaff, fn ($q) => $q->where(function ($sub) use ($user): void {
                $sub->where('requested_by', $user->id)
                    ->orWhereHas('paymentTransaction.paymentIntent', fn ($iq) => $iq->where('user_id', $user->id));
            }))
            ->when($request->filled('status'), fn ($q) => $q->where('status', (string) $request->query('status')))
            ->latest('id')
            ->paginate($perPage);

        return $this->paginated($paginator, RefundResource::class);
    }

    public function createIntent(CreatePaymentIntentRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();
        $isFinanceStaff = $user->hasRole('super_admin', 'university_admin', 'finance_officer');

        $rawAssessment = $data['assessment_id'];
        $assessment = StudentFeeAssessment::query()
            ->when($user->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', (string) $rawAssessment)->orWhere('id', is_numeric($rawAssessment) ? (int) $rawAssessment : 0))
            ->firstOrFail();

        if (! $isFinanceStaff) {
            $ownStudentId = Student::query()->where('user_id', $user->id)->value('id');
            if (! $ownStudentId || (int) $assessment->student_id !== (int) $ownStudentId) {
                return $this->error('You can only initiate payment for your own fee assessments.', 403, 'FORBIDDEN');
            }
        }

        $requestedAmount = isset($data['amount'])
            ? (float) $data['amount']
            : (isset($data['amount_cents']) ? round(((int) $data['amount_cents']) / 100, 2) : null);

        $intent = app(PaymentService::class)->createPaymentIntent(
            institutionId: (int) $assessment->institution_id,
            userId: (int) $user->id,
            assessmentId: (int) $assessment->id,
            provider: (string) ($data['provider'] ?? 'stripe'),
            idempotencyKey: (string) ($request->header('Idempotency-Key') ?: $request->header('X-Idempotency-Key') ?: Str::ulid()),
            requestedAmount: $requestedAmount,
        );

        return $this->created(new PaymentIntentResource($intent->load(['assessment.student', 'user'])));
    }

    public function requestRefund(RequestRefundRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();
        $isFinanceStaff = $user->hasRole('super_admin', 'university_admin', 'finance_officer');

        $transaction = null;
        if (! empty($data['payment_transaction_id'])) {
            $rawTx = $data['payment_transaction_id'];
            $transaction = PaymentTransaction::query()
                ->with('paymentIntent')
                ->when($user->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
                ->where(fn ($q) => $q->where('public_id', (string) $rawTx)->orWhere('id', is_numeric($rawTx) ? (int) $rawTx : 0))
                ->first();
        }

        if (! $transaction && ! empty($data['payment_intent_id'])) {
            $rawPi = $data['payment_intent_id'];
            $intent = PaymentIntent::query()
                ->when($user->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
                ->where(fn ($q) => $q->where('public_id', (string) $rawPi)->orWhere('id', is_numeric($rawPi) ? (int) $rawPi : 0))
                ->first();

            if ($intent) {
                $transaction = PaymentTransaction::query()
                    ->with('paymentIntent')
                    ->where('payment_intent_id', $intent->id)
                    ->latest('id')
                    ->first();
            }
        }

        if (! $transaction) {
            return $this->error('Payment transaction not found for refund.', 404, 'TRANSACTION_NOT_FOUND');
        }

        if (! $isFinanceStaff && (int) $transaction->paymentIntent?->user_id !== (int) $user->id) {
            return $this->error('You can only request a refund for your own transactions.', 403, 'FORBIDDEN');
        }

        $amount = (string) ($data['amount']
            ?? (isset($data['amount_cents']) ? number_format(((int) $data['amount_cents']) / 100, 2, '.', '') : $transaction->amount));

        $refund = app(PaymentService::class)->requestRefund(
            institutionId: (int) $transaction->institution_id,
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

    public function updateRefundStatus(UpdateRefundStatusRequest $request, string $refund): JsonResponse
    {
        $user = $request->user();
        $newStatus = $request->validated()['status'];

        $result = DB::transaction(function () use ($user, $refund, $newStatus): Refund|JsonResponse {
            $model = Refund::query()
                ->when($user->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
                ->where(fn ($q) => $q->where('public_id', $refund)->orWhere('id', is_numeric($refund) ? (int) $refund : 0))
                ->lockForUpdate()
                ->firstOrFail();

            if (in_array($model->status, ['rejected', 'completed', 'processed'], true)) {
                return $this->error(
                    "Cannot transition refund from terminal status '{$model->status}'.",
                    409,
                    'INVALID_REFUND_STATE',
                );
            }

            $alreadyRefunded = in_array($model->status, ['approved', 'completed', 'processed'], true);
            $isApprovingOrCompleting = in_array($newStatus, ['approved', 'completed', 'processed'], true);

            if (! $alreadyRefunded && $isApprovingOrCompleting) {
                app(PaymentService::class)->executeApprovedRefund($model);
            }

            $model->forceFill(['status' => $newStatus])->save();

            return $model->fresh();
        });

        if ($result instanceof JsonResponse) {
            return $result;
        }

        return $this->success([
            'id' => $result->public_id,
            'payment_transaction_id' => $result->payment_transaction_id,
            'amount' => (float) $result->amount,
            'reason' => $result->reason,
            'status' => $result->status,
            'updated_at' => $result->updated_at?->toIso8601ZuluString(),
        ]);
    }
}
