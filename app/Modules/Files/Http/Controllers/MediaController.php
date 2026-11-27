<?php

declare(strict_types=1);

namespace App\Modules\Files\Http\Controllers;

use App\Modules\Files\Http\Requests\ConfirmMediaUploadRequest;
use App\Modules\Files\Http\Requests\InitMediaUploadRequest;
use App\Modules\Files\Http\Resources\MediaFileResource;
use App\Modules\Identity\Domain\Models\User;
use App\Shared\Http\Controllers\BaseApiController;
use App\Shared\Infrastructure\Models\MediaFile;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\Storage;
use Illuminate\Support\Str;
use Lcobucci\JWT\Encoding\JoseEncoder;
use Lcobucci\JWT\Signer\Key\InMemory;
use Lcobucci\JWT\Signer\Rsa\Sha256;
use Lcobucci\JWT\Token\Parser;
use Lcobucci\JWT\UnencryptedToken;
use Lcobucci\JWT\Validation\Constraint\SignedWith;
use Lcobucci\JWT\Validation\Validator;

class MediaController extends BaseApiController
{
    public function initUpload(InitMediaUploadRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $user = $this->resolveOptionalUser($request);
        $disk = config('filesystems.default', 'local');
        $extension = pathinfo($validated['filename'], PATHINFO_EXTENSION);
        $institutionId = $user?->institution_id ?? 'shared';
        $category = $validated['category'] ?? 'general';
        $ownerSegment = ! empty($validated['owner_id']) ? '/'.$validated['owner_id'] : '';
        $objectKey = "campus-hub/universities/{$institutionId}/{$category}{$ownerSegment}/".Str::ulid().($extension ? '.'.$extension : '');

        $media = MediaFile::create([
            'institution_id' => $user?->institution_id,
            'uploaded_by' => $user?->id,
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
        } catch (\Throwable) {
            // Silently fallback if cloud storage temporarily unavailable or on local driver
        }

        if (! $uploadUrl) {
            $uploadUrl = url("/api/v1/media/{$media->public_id}/upload");
        }

        $resource->withUploadUrl((string) $uploadUrl, $expiresIn);

        return $this->created($resource);
    }

    public function show(Request $request, string $mediaId): JsonResponse
    {
        $user = $this->resolveOptionalUser($request);
        $media = $this->findAuthorizedMedia($mediaId, $user);

        if (! $media) {
            return $this->error('Media file not found.', 404, 'MEDIA_NOT_FOUND');
        }

        return $this->success(new MediaFileResource($media));
    }

    public function uploadContent(Request $request, string $mediaId): JsonResponse
    {
        $user = $this->resolveOptionalUser($request);
        $media = $this->findAuthorizedMedia($mediaId, $user);

        if (! $media) {
            return $this->error('Media file not found.', 404, 'MEDIA_NOT_FOUND');
        }

        $disk = $media->disk ?: config('filesystems.default', 'local');
        $content = $request->getContent();
        Storage::disk($disk)->put($media->object_key, $content);
        $media->forceFill(['scan_status' => 'clean'])->save();

        return $this->success(new MediaFileResource($media->fresh()));
    }

    public function confirm(ConfirmMediaUploadRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $mediaPublicId = $validated['media_id'] ?? $validated['media_public_id'];
        $user = $this->resolveOptionalUser($request);
        $media = $this->findAuthorizedMedia((string) $mediaPublicId, $user);

        if (! $media) {
            return $this->error('Media file not found.', 404, 'MEDIA_NOT_FOUND');
        }

        $media->forceFill(['scan_status' => 'clean'])->save();

        return $this->success(new MediaFileResource($media->fresh()));
    }

    public function download(Request $request, string $mediaId): JsonResponse
    {
        $user = $this->resolveOptionalUser($request);
        $media = $this->findAuthorizedMedia($mediaId, $user);

        if (! $media) {
            return $this->error('Media file not found.', 404, 'MEDIA_NOT_FOUND');
        }

        if ($media->scan_status !== 'clean') {
            return $this->error('Media file is not cleared for download.', 409, 'MEDIA_SCAN_PENDING');
        }

        $storage = Storage::disk($media->disk);
        $url = in_array($media->disk, ['s3', 'r2'], true) && method_exists($storage, 'temporaryUrl')
            ? $storage->temporaryUrl($media->object_key, now()->addSeconds(120))
            : $storage->url($media->object_key);

        return $this->success([
            'download_url' => $url,
            'expires_at' => now()->addSeconds(120)->toIso8601ZuluString(),
        ]);
    }

    public function destroy(Request $request, string $mediaId): JsonResponse|Response
    {
        $user = $request->user() ?? $this->resolveOptionalUser($request);
        if (! $user) {
            return $this->error('Authentication required.', 401, 'UNAUTHENTICATED');
        }

        $media = $this->findAuthorizedMedia($mediaId, $user);
        if (! $media) {
            return $this->error('Media file not found.', 404, 'MEDIA_NOT_FOUND');
        }

        if ($media->uploaded_by !== null && (int) $media->uploaded_by !== (int) $user->id && ! $user->hasRole('super_admin', 'university_admin')) {
            return $this->error('Forbidden.', 403, 'PERMISSION_DENIED');
        }

        Storage::disk($media->disk)->delete($media->object_key);
        $media->delete();

        return $this->noContent();
    }

    private function findAuthorizedMedia(string $mediaId, ?User $user): ?MediaFile
    {
        $media = MediaFile::withoutGlobalScope('institution')
            ->where('public_id', $mediaId)
            ->first();

        if (! $media) {
            return null;
        }

        if ($media->institution_id !== null && $user !== null && (int) $media->institution_id !== (int) $user->institution_id) {
            return null;
        }

        return $media;
    }

    private function resolveOptionalUser(Request $request): ?User
    {
        if ($request->user() instanceof User) {
            return $request->user();
        }

        $bearer = $request->bearerToken();
        if (! is_string($bearer) || $bearer === '') {
            return null;
        }

        try {
            $token = (new Parser(new JoseEncoder()))->parse($bearer);
            if (! $token instanceof UnencryptedToken) {
                return null;
            }
            $kid = $token->headers()->get('kid');
            $publicKey = is_string($kid) ? config("jwt.keys.{$kid}.public") : null;
            if (! is_string($publicKey) || $publicKey === '') {
                return null;
            }
            if (! (new Validator())->validate($token, new SignedWith(new Sha256(), InMemory::plainText($publicKey)))) {
                return null;
            }
            $sub = (string) $token->claims()->get('sub', '');
            if ($sub === '') {
                return null;
            }

            return User::query()->where('public_id', $sub)->first();
        } catch (\Throwable) {
            return null;
        }
    }
}
