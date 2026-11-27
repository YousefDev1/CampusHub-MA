<?php

declare(strict_types=1);

namespace App\Modules\Files\Http\Controllers;

use App\Modules\Files\Http\Requests\ConfirmMediaUploadRequest;
use App\Modules\Files\Http\Requests\InitMediaUploadRequest;
use App\Modules\Files\Http\Resources\MediaFileResource;
use App\Shared\Http\Controllers\BaseApiController;
use App\Shared\Infrastructure\Models\MediaFile;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\Storage;
use Illuminate\Support\Str;

class MediaController extends BaseApiController
{
    public function initUpload(InitMediaUploadRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $disk = config('filesystems.default', 'local');
        $extension = pathinfo($validated['filename'], PATHINFO_EXTENSION);
        $institutionId = $request->user()?->institution_id ?? 'shared';
        $category = $validated['category'] ?? 'general';
        $ownerSegment = ! empty($validated['owner_id']) ? '/'.$validated['owner_id'] : '';
        $objectKey = "campus-hub/universities/{$institutionId}/{$category}{$ownerSegment}/".Str::ulid().($extension ? '.'.$extension : '');

        $media = MediaFile::create([
            'institution_id' => $request->user()?->institution_id,
            'uploaded_by' => $request->user()?->id,
            'disk' => $disk,
            'object_key' => $objectKey,
            'original_name' => $validated['filename'],
            'mime_type' => $validated['mime_type'],
            'size_bytes' => $validated['size_bytes'],
            'scan_status' => 'pending',
        ]);

        $resource = new MediaFileResource($media);
        $expiresIn = 900;

        $uploadUrl = null;
        try {
            $storage = Storage::disk($disk);
            if (method_exists($storage, 'temporaryUploadUrl')) {
                $uploadData = $storage->temporaryUploadUrl($objectKey, now()->addSeconds($expiresIn));
                $uploadUrl = is_array($uploadData) ? ($uploadData['url'] ?? null) : $uploadData;
            }
        } catch (\Throwable $e) {
            // Silently fallback if cloud storage temporarily unavailable or on local driver
        }

        if (! $uploadUrl) {
            $uploadUrl = url("/api/v1/media/{$media->public_id}/upload");
        }

        $resource->withUploadUrl((string) $uploadUrl, $expiresIn);

        return $this->created($resource);
    }

    public function uploadContent(Request $request, string $mediaId): JsonResponse
    {
        $media = MediaFile::where('public_id', $mediaId)->firstOrFail();
        $disk = config('filesystems.default', 'local');
        $content = $request->getContent();
        Storage::disk($disk)->put($media->object_key, $content);
        $media->update(['scan_status' => 'clean']);

        return $this->success(new MediaFileResource($media));
    }

    public function confirm(ConfirmMediaUploadRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $media = MediaFile::where('public_id', $validated['media_id'])->first();

        if (! $media) {
            return $this->error('Media file not found.', 404, 'MEDIA_NOT_FOUND');
        }

        $media->forceFill(['scan_status' => 'clean'])->save();

        return $this->success(new MediaFileResource($media->fresh()));
    }

    public function download(string $mediaId): JsonResponse
    {
        $media = MediaFile::where('public_id', $mediaId)->first();

        if (! $media) {
            return $this->error('Media file not found.', 404, 'MEDIA_NOT_FOUND');
        }

        if ($media->scan_status !== 'clean') {
            return $this->error('Media file is not cleared for download.', 409, 'MEDIA_SCAN_PENDING');
        }

        $storage = Storage::disk($media->disk);
        $url = $media->disk === 's3'
            ? $storage->temporaryUrl($media->object_key, now()->addSeconds(120))
            : $storage->url($media->object_key);

        return $this->success([
            'download_url' => $url,
            'expires_at' => now()->addSeconds(120)->toIso8601ZuluString(),
        ]);
    }

    public function destroy(string $mediaId): JsonResponse|Response
    {
        $media = MediaFile::where('public_id', $mediaId)->first();

        if (! $media) {
            return $this->error('Media file not found.', 404, 'MEDIA_NOT_FOUND');
        }

        Storage::disk($media->disk)->delete($media->object_key);
        $media->delete();

        return $this->noContent();
    }
}
