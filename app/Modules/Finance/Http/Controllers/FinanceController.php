<?php

declare(strict_types=1);

namespace App\Modules\Finance\Http\Controllers;

use App\Modules\Finance\Domain\Models\PaymentIntent;
use App\Modules\Finance\Domain\Models\RefundRequest;
use App\Modules\Finance\Domain\Models\StudentFeeAssessment;
use App\Modules\Finance\Http\Requests\CreatePaymentIntentRequest;
use App\Modules\Finance\Http\Requests\RequestRefundRequest;
use App\Modules\Finance\Http\Resources\PaymentIntentResource;
use App\Modules\Finance\Http\Resources\StudentFeeAssessmentResource;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;

class FinanceController extends BaseApiController
{
    public function assessments(Request $request): JsonResponse
    {
        $user = $request->user();

        $paginator = StudentFeeAssessment::query()
            ->where('institution_id', $user->institution_id)
            ->where('student_id', $user->id)
            ->latest('id')
            ->paginate(20);

        return $this->paginated($paginator, StudentFeeAssessmentResource::class);
    }

    public function createIntent(CreatePaymentIntentRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();

        $intent = app(\App\Modules\Finance\Application\Services\PaymentService::class)->createPaymentIntent(
            institutionId: (int) $user->institution_id,
            userId: (int) $user->id,
            assessmentId: (int) $data['assessment_id'],
            provider: (string) $data['provider'],
            idempotencyKey: (string) ($request->header('Idempotency-Key') ?: \Illuminate\Support\Str::ulid()),
        );

        return $this->created(new PaymentIntentResource($intent));
    }

    public function requestRefund(RequestRefundRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();

        $refund = RefundRequest::query()->create([
            'institution_id' => $user->institution_id,
            'payment_intent_id' => $data['payment_intent_id'],
            'requester_id' => $user->id,
            'amount_cents' => $data['amount_cents'] ?? null,
            'reason' => $data['reason'],
            'status' => 'pending',
        ]);

        return $this->created([
            'id' => $refund->public_id ?? $refund->id,
            'payment_intent_id' => $refund->payment_intent_id,
            'status' => $refund->status,
        ]);
    }
}
