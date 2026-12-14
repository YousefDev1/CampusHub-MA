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
    public function submit(int $institutionId, int $requesterId, array $data, bool $isStaff = false): ServiceRequest
    {
        return DB::transaction(function () use ($institutionId, $requesterId, $data, $isStaff): ServiceRequest {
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
                $numericIds = [];
                $publicIds = [];
                foreach ($data['media_ids'] as $rawMedia) {
                    if (is_numeric($rawMedia)) {
                        $numericIds[] = (int) $rawMedia;
                    } else {
                        $publicIds[] = (string) $rawMedia;
                    }
                }

                $numericIds = array_values(array_unique($numericIds));
                $publicIds = array_values(array_unique($publicIds));
                $resolvedIds = [];

                if ($numericIds !== []) {
                    $matchedNumeric = MediaFile::query()
                        ->where('institution_id', $institutionId)
                        ->when(! $isStaff, fn ($q) => $q->where('uploaded_by', $requesterId))
                        ->whereIn('id', $numericIds)
                        ->pluck('id')
                        ->map(static fn ($id): int => (int) $id)
                        ->all();

                    if (count($matchedNumeric) !== count($numericIds)) {
                        abort(403, 'One or more media files are not accessible.');
                    }

                    $resolvedIds = array_merge($resolvedIds, $matchedNumeric);
                }

                if ($publicIds !== []) {
                    $matchedPublic = MediaFile::query()
                        ->where('institution_id', $institutionId)
                        ->when(! $isStaff, fn ($q) => $q->where('uploaded_by', $requesterId))
                        ->whereIn('public_id', $publicIds)
                        ->pluck('id')
                        ->map(static fn ($id): int => (int) $id)
                        ->all();

                    if (count($matchedPublic) !== count($publicIds)) {
                        abort(403, 'One or more media files are not accessible.');
                    }

                    $resolvedIds = array_merge($resolvedIds, $matchedPublic);
                }

                $rows = array_map(static fn (int $mediaId): array => [
                    'service_request_id' => $serviceRequest->id,
                    'media_file_id' => $mediaId,
                ], array_values(array_unique(array_filter($resolvedIds))));

                if ($rows !== []) {
                    ServiceRequestDocument::query()->insertOrIgnore($rows);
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
