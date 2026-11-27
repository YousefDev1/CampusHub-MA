<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Http\Controllers;

use App\Modules\ServicesSupport\Application\Services\ContentModerationService;
use App\Modules\ServicesSupport\Http\Requests\StoreContentReportRequest;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;

class ModerationController extends BaseApiController
{
    public function __construct(
        private readonly ContentModerationService $contentModerationService,
    ) {}

    public function store(StoreContentReportRequest $request): JsonResponse
    {
        $report = $this->contentModerationService->submitReport(
            reporter: $request->user(),
            data: $request->validated(),
        );

        return $this->created([
            'id' => $report->public_id,
            'target_type' => $report->target_type,
            'target_id' => $report->target_id,
            'reason' => $report->reason,
            'status' => $report->status,
        ]);
    }
}
