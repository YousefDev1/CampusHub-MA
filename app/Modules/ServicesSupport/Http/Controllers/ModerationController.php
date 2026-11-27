<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\ServicesSupport\Domain\Models\ContentReport;
use App\Modules\ServicesSupport\Http\Requests\StoreContentReportRequest;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;

class ModerationController extends BaseApiController
{
    public function store(StoreContentReportRequest $request): JsonResponse
    {
        $user = $request->user();
        $data = $request->validated();

        $report = ContentReport::query()->create([
            'institution_id' => $user->institution_id,
            'reporter_id' => $user->id,
            'target_type' => $data['target_type'],
            'target_id' => $data['target_id'],
            'reason' => $data['reason'],
            'details' => $data['details'] ?? null,
            'status' => 'pending',
        ]);

        return $this->created([
            'id' => $report->public_id,
            'target_type' => $report->target_type,
            'target_id' => $report->target_id,
            'reason' => $report->reason,
            'status' => $report->status,
        ]);
    }
}
