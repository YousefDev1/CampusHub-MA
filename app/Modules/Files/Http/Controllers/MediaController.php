<?php

declare(strict_types=1);

namespace App\Modules\Files\Http\Controllers;

use App\Modules\Files\Http\Requests\ConfirmMediaUploadRequest;
use App\Modules\Files\Http\Requests\InitMediaUploadRequest;
use App\Modules\Files\Http\Resources\MediaFileResource;
use App\Modules\Identity\Domain\Models\User;
use App\Shared\Http\Controllers\BaseApiController;
use App\Shared\Infrastructure\Models\MediaFile;
use Illuminate\Database\QueryException;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Http\Response;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Storage;
use Illuminate\Support\Facades\URL;
use Illuminate\Support\Str;
use Symfony\Component\HttpFoundation\StreamedResponse;

/**
 * All media routes require JWT authentication. Write operations are limited
 * to the uploader (or an administrator); reads are limited to the same institution.
 */
class MediaController extends BaseApiController
{
    public function initUpload(InitMediaUploadRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $user = $this->currentUser($request);
        if (! $user) {
            return $this->unauthenticated();
        }

        $disk = config('filesystems.default', 'local');
        $extension = strtolower(pathinfo($validated['filename'], PATHINFO_EXTENSION));
        $institutionId = $user->institution_id ?? 'shared';
        $category = $validated['category'] ?? 'general';
        $ownerSegment = ! empty($validated['owner_id']) ? '/'.preg_replace('/[^A-Za-z0-9_-]/', '', (string) $validated['owner_id']) : '';
        $objectKey = "campus-hub/universities/{$institutionId}/{$category}{$ownerSegment}/".Str::ulid().($extension ? '.'.$extension : '');

        $media = MediaFile::create([
            'institution_id' => $user->institution_id,
            'uploaded_by' => $user->id,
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
            report($e); // fall back to the authenticated direct-upload endpoint
        }

        if (! $uploadUrl) {
            $uploadUrl = url("/api/v1/media/{$media->public_id}/upload");
        }

        $resource->withUploadUrl((string) $uploadUrl, $expiresIn);

        return $this->created($resource);
    }

    public function show(Request $request, string $mediaId): JsonResponse
    {
        $media = $this->findAuthorizedMedia($mediaId, $this->currentUser($request));

        if (! $media) {
            return $this->error('Media file not found.', 404, 'MEDIA_NOT_FOUND');
        }

        return $this->success(new MediaFileResource($media));
    }

    public function uploadContent(Request $request, string $mediaId): JsonResponse
    {
        $media = $this->findAuthorizedMedia($mediaId, $this->currentUser($request), ownerOnly: true);

        if (! $media) {
            return $this->error('Media file not found.', 404, 'MEDIA_NOT_FOUND');
        }

        if ($media->scan_status !== 'pending') {
            return $this->error('Media content was already uploaded.', 409, 'MEDIA_ALREADY_UPLOADED');
        }

        $content = $request->getContent();
        if ($content === '' || strlen($content) > (int) $media->size_bytes) {
            return $this->error('Uploaded content is empty or exceeds the declared size.', 422, 'MEDIA_SIZE_MISMATCH');
        }

        $disk = $media->disk ?: config('filesystems.default', 'local');
        Storage::disk($disk)->put($media->object_key, $content);
        $media->forceFill(['scan_status' => 'clean'])->save();

        return $this->success(new MediaFileResource($media->fresh()));
    }

    public function confirm(ConfirmMediaUploadRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $mediaPublicId = $validated['media_id'] ?? $validated['media_public_id'];
        $media = $this->findAuthorizedMedia((string) $mediaPublicId, $this->currentUser($request), ownerOnly: true);

        if (! $media) {
            return $this->error('Media file not found.', 404, 'MEDIA_NOT_FOUND');
        }

        if ($media->scan_status === 'pending') {
            // Only mark as cleared once the object really exists in storage.
            try {
                $exists = Storage::disk($media->disk)->exists($media->object_key);
            } catch (\Throwable $e) {
                report($e);
                $exists = false;
            }

            if (! $exists) {
                return $this->error('Uploaded file was not found in storage.', 409, 'MEDIA_NOT_UPLOADED');
            }

            $media->forceFill(['scan_status' => 'clean'])->save();
        }

        return $this->success(new MediaFileResource($media->fresh()));
    }

    public function download(Request $request, string $mediaId): JsonResponse
    {
        $media = $this->findAuthorizedMedia($mediaId, $this->currentUser($request));

        if (! $media) {
            return $this->error('Media file not found.', 404, 'MEDIA_NOT_FOUND');
        }

        if ($media->scan_status !== 'clean') {
            return $this->error('Media file is not cleared for download.', 409, 'MEDIA_SCAN_PENDING');
        }

        $storage = Storage::disk($media->disk);
        if (in_array($media->disk, ['s3', 'r2'], true) && method_exists($storage, 'temporaryUrl')) {
            $url = $storage->temporaryUrl($media->object_key, now()->addSeconds(120));
        } elseif ($media->disk === 'local') {
            $url = URL::temporarySignedRoute(
                'media.signed-download',
                now()->addSeconds(120),
                ['mediaId' => $media->public_id]
            );
        } else {
            $url = $storage->url($media->object_key);
        }

        return $this->success([
            'download_url' => $url,
            'expires_at' => now()->addSeconds(120)->toIso8601ZuluString(),
        ]);
    }

    public function streamSigned(Request $request, string $mediaId): JsonResponse|StreamedResponse
    {
        $media = MediaFile::withoutGlobalScope('institution')
            ->where('public_id', $mediaId)
            ->first();

        if (! $media) {
            return $this->error('Media file not found.', 404, 'MEDIA_NOT_FOUND');
        }

        if ($media->scan_status !== 'clean') {
            return $this->error('Media file is not cleared for download.', 409, 'MEDIA_SCAN_PENDING');
        }

        $storage = Storage::disk($media->disk);
        if (! $storage->exists($media->object_key)) {
            return $this->error('Media file not found.', 404, 'MEDIA_NOT_FOUND');
        }

        return $storage->response($media->object_key, $media->original_name);
    }

    public function destroy(Request $request, string $mediaId): JsonResponse|Response
    {
        $media = $this->findAuthorizedMedia($mediaId, $this->currentUser($request), ownerOnly: true);
        if (! $media) {
            return $this->error('Media file not found.', 404, 'MEDIA_NOT_FOUND');
        }

        $disk = $media->disk;
        $objectKey = $media->object_key;

        try {
            $media->delete();
        } catch (QueryException) {
            return $this->error('Cannot delete media file because it is referenced by other records.', 409, 'RESOURCE_IN_USE');
        }

        Storage::disk($disk)->delete($objectKey);

        return $this->noContent();
    }

    private function currentUser(Request $request): ?User
    {
        $user = $request->user();

        return $user instanceof User ? $user : null;
    }

    private function unauthenticated(): JsonResponse
    {
        return $this->error('Authentication required.', 401, 'UNAUTHENTICATED');
    }

    /**
     * Resolve a media file the user may access.
     *  - Reads: same institution (or uploader / platform admin).
     *  - Writes ($ownerOnly): uploader or institution administrator only.
     */
    private function findAuthorizedMedia(string $mediaId, ?User $user, bool $ownerOnly = false): ?MediaFile
    {
        if ($user === null) {
            return null;
        }

        $media = MediaFile::withoutGlobalScope('institution')
            ->where('public_id', $mediaId)
            ->first();

        if (! $media) {
            return null;
        }

        $user->loadMissing('roles');
        $isSuperAdmin = $user->hasRole('super_admin');
        $isOwner = $media->uploaded_by !== null && (int) $media->uploaded_by === (int) $user->id;

        if (! $isSuperAdmin && $media->institution_id !== null && (int) $media->institution_id !== (int) $user->institution_id) {
            return null;
        }

        if (! $isSuperAdmin && $media->institution_id === null && ! $isOwner) {
            return null;
        }

        if ($ownerOnly && ! $isOwner && ! $isSuperAdmin && ! $user->hasRole('university_admin')) {
            return null;
        }

        if (! $ownerOnly && ! $isOwner && ! $isSuperAdmin && ! $user->hasRole('university_admin', 'campus_admin', 'student_affairs_staff', 'registrar')) {
            if (! $this->userCanReadMedia($media, $user)) {
                return null;
            }
        }

        return $media;
    }

    private function userCanReadMedia(MediaFile $media, User $user): bool
    {
        $mediaId = $media->id;

        // Public profile avatar within the institution
        if (\Illuminate\Support\Facades\DB::table('users')
            ->where('avatar_media_id', $media->public_id)
            ->when($user->institution_id !== null, fn ($q) => $q->where('institution_id', $user->institution_id))
            ->exists()) {
            return true;
        }

        // Published course material or assignment/announcement attachment
        if (\Illuminate\Support\Facades\DB::table('course_materials')->where('media_file_id', $mediaId)->where('is_published', true)->exists()) {
            return true;
        }
        if (\Illuminate\Support\Facades\DB::table('assignment_attachments')->where('media_file_id', $mediaId)->exists()) {
            return true;
        }
        if (\Illuminate\Support\Facades\DB::table('announcement_attachments')->where('media_file_id', $mediaId)->exists()) {
            return true;
        }

        // Published community post media within the institution (checking group membership for private groups)
        $postRows = DB::table('social_posts')
            ->leftJoin('social_groups', 'social_groups.id', '=', 'social_posts.social_group_id')
            ->where('social_posts.status', 'published')
            ->when($user->institution_id !== null, fn ($q) => $q->where('social_posts.institution_id', $user->institution_id))
            ->whereJsonContains('social_posts.media_ids', $media->public_id)
            ->get(['social_posts.social_group_id', 'social_groups.is_private']);

        foreach ($postRows as $postRow) {
            if ($postRow->social_group_id === null || ! (bool) $postRow->is_private) {
                return true;
            }

            if (DB::table('social_group_members')
                ->where('social_group_id', $postRow->social_group_id)
                ->where('user_id', $user->id)
                ->exists()) {
                return true;
            }
        }

        // Service request documents: requester or authorized staff/admin
        $serviceRequestIds = DB::table('service_request_documents')
            ->where('media_file_id', $mediaId)
            ->pluck('service_request_id');
        if ($serviceRequestIds->isNotEmpty()) {
            if ($user->hasRole('student_affairs_staff', 'registrar', 'support_agent', 'university_admin', 'super_admin')) {
                return true;
            }

            return DB::table('service_requests')
                ->whereIn('id', $serviceRequestIds)
                ->where('requester_user_id', $user->id)
                ->exists();
        }

        // Chat message attachment: only active members of that conversation
        $convIds = DB::table('message_attachments')
            ->join('messages', 'messages.id', '=', 'message_attachments.message_id')
            ->where('message_attachments.media_file_id', $mediaId)
            ->pluck('messages.conversation_id');
        if ($convIds->isNotEmpty()) {
            return DB::table('conversation_members')
                ->whereIn('conversation_id', $convIds)
                ->where('user_id', $user->id)
                ->whereNull('left_at')
                ->exists();
        }

        // Assignment submission attachment: academic staff only (student uploader is already covered by $isOwner)
        if ($user->hasRole('instructor', 'teaching_assistant', 'department_head', 'faculty_admin')) {
            if (\Illuminate\Support\Facades\DB::table('submission_attachments')->where('media_file_id', $mediaId)->exists()) {
                return true;
            }
            if (\Illuminate\Support\Facades\DB::table('course_materials')->where('media_file_id', $mediaId)->exists()) {
                return true;
            }
        }

        return false;
    }
}
