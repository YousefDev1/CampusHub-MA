<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Application\Services;

use App\Modules\ServicesSupport\Domain\Models\RequestStatusHistory;
use App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue;
use App\Modules\ServicesSupport\Domain\Models\ServiceRequest;
use Illuminate\Support\Facades\DB;

class ServiceRequestService
{
    /**
     * Submit a new service request and record its initial status history.
     *
     * @param  array<string, mixed>  $data
     */
    public function submit(int $institutionId, int $requesterId, array $data): ServiceRequest
    {
        return DB::transaction(function () use ($institutionId, $requesterId, $data): ServiceRequest {
            $catalogue = ServiceCatalogue::query()
                ->where('institution_id', $institutionId)
                ->where('public_id', $data['service_catalogue_id'])
                ->firstOrFail();

            $serviceRequest = ServiceRequest::query()->create([
                'institution_id' => $institutionId,
                'service_catalogue_id' => $catalogue->id,
                'requester_user_id' => $requesterId,
                'status' => 'submitted',
                'payload_json' => $data['payload'] ?? [],
            ]);

            RequestStatusHistory::query()->create([
                'service_request_id' => $serviceRequest->id,
                'changed_by' => $requesterId,
                'from_status' => null,
                'to_status' => 'submitted',
                'created_at' => now(),
            ]);

            return $serviceRequest->fresh(['serviceCatalogue', 'statusHistory']);
        });
    }
}
