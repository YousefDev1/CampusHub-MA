<?php

declare(strict_types=1);

namespace App\Modules\ServicesSupport\Application\Services;

use App\Modules\ServicesSupport\Domain\Models\RequestStatusHistory;
use App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue;
use App\Modules\ServicesSupport\Domain\Models\ServiceRequest;
use App\Modules\ServicesSupport\Domain\Models\ServiceRequestDocument;
use App\Shared\Infrastructure\Models\MediaFile;
use Illuminate\Support\Facades\DB;

class ServiceRequestService
{
    /**
     * Submit a new service request, attach optional media files, and record initial status history.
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
                'title' => $data['title'] ?? $catalogue->name,
                'payload_json' => $data['payload'] ?? [],
                'notes' => $data['notes'] ?? null,
            ]);

            if (! empty($data['media_ids']) && is_array($data['media_ids'])) {
                foreach ($data['media_ids'] as $rawMedia) {
                    $mediaId = is_numeric($rawMedia)
                        ? (int) $rawMedia
                        : MediaFile::withoutGlobalScope('institution')
                            ->where('public_id', (string) $rawMedia)
                            ->value('id');

                    if ($mediaId) {
                        ServiceRequestDocument::query()->firstOrCreate([
                            'service_request_id' => $serviceRequest->id,
                            'media_file_id' => $mediaId,
                        ]);
                    }
                }
            }

            RequestStatusHistory::query()->create([
                'service_request_id' => $serviceRequest->id,
                'changed_by' => $requesterId,
                'from_status' => null,
                'to_status' => 'submitted',
                'created_at' => now(),
            ]);

            return $serviceRequest->fresh(['serviceCatalogue', 'documents', 'statusHistory']);
        });
    }
}
