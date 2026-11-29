<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Controllers;

use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\StudentDocument;
use App\Modules\Identity\Domain\Models\StudentPersonalDetail;
use App\Modules\Identity\Http\Requests\UpdateStudentDocumentStatusRequest;
use App\Modules\Identity\Http\Requests\UploadStudentDocumentRequest;
use App\Modules\Identity\Http\Requests\UpsertStudentPersonalDetailsRequest;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\Storage;
use Symfony\Component\HttpFoundation\StreamedResponse;

final class StudentDossierController extends BaseApiController
{
    public function showPersonalDetails(Request $request): JsonResponse
    {
        $student = $this->resolveStudent($request);
        if (! $student) {
            return $this->error('Student profile not found.', 404);
        }

        $details = StudentPersonalDetail::query()
            ->where('student_id', $student->id)
            ->first();

        return $this->success($details);
    }

    public function upsertPersonalDetails(UpsertStudentPersonalDetailsRequest $request): JsonResponse
    {
        $student = $this->resolveStudent($request);
        if (! $student) {
            return $this->error('Student profile not found.', 404);
        }

        $validated = $request->validated();

        $details = StudentPersonalDetail::query()->updateOrCreate(
            ['student_id' => $student->id],
            array_merge($validated, ['institution_id' => $student->institution_id]),
        );

        return $this->success($details);
    }

    public function listDocuments(Request $request, string $studentId): JsonResponse
    {
        $student = $this->resolveTargetStudent($request, $studentId);
        if (! $student) {
            return $this->error('Student not found.', 404);
        }

        $documents = StudentDocument::query()
            ->where('student_id', $student->id)
            ->latest('id')
            ->get();

        return $this->success($documents);
    }

    public function uploadDocument(UploadStudentDocumentRequest $request, string $studentId): JsonResponse
    {
        $student = $this->resolveTargetStudent($request, $studentId);
        if (! $student) {
            return $this->error('Student not found.', 404);
        }

        $validated = $request->validated();

        $file = $request->file('file');
        $disk = (string) config('filesystems.default', 'local');
        $directory = "student-documents/{$student->institution_id}/{$student->id}";
        $path = $file->store($directory, $disk);

        $document = StudentDocument::query()->create([
            'institution_id' => $student->institution_id,
            'student_id' => $student->id,
            'document_type' => $validated['document_type'],
            'title' => $validated['title'],
            'disk' => $disk,
            'file_path' => $path,
            'mime_type' => $file->getClientMimeType() ?? 'application/octet-stream',
            'file_size' => $file->getSize(),
            'status' => 'verified',
            'verified_by' => $request->user()?->id,
            'verified_at' => now(),
            'expires_at' => $validated['expires_at'] ?? null,
        ]);

        return $this->success($document, 201);
    }

    public function downloadDocument(Request $request, string $studentId, string $documentId): StreamedResponse|JsonResponse
    {
        $student = $this->resolveTargetStudent($request, $studentId);
        if (! $student) {
            return $this->error('Student not found.', 404);
        }

        $document = $this->resolveDocument($student->id, $documentId);
        if (! $document || ! Storage::disk($document->disk)->exists($document->file_path)) {
            return $this->error('Document not found.', 404);
        }

        return Storage::disk($document->disk)->download($document->file_path, basename($document->file_path));
    }

    public function updateDocumentStatus(UpdateStudentDocumentStatusRequest $request, string $studentId, string $documentId): JsonResponse
    {
        $student = $this->resolveTargetStudent($request, $studentId);
        if (! $student) {
            return $this->error('Student not found.', 404);
        }

        $document = $this->resolveDocument($student->id, $documentId);
        if (! $document) {
            return $this->error('Document not found.', 404);
        }

        $validated = $request->validated();

        $document->update([
            'status' => $validated['status'],
            'rejection_reason' => $validated['status'] === 'rejected' ? ($validated['rejection_reason'] ?? null) : null,
            'verified_by' => $validated['status'] === 'verified' ? $request->user()?->id : null,
            'verified_at' => $validated['status'] === 'verified' ? now() : null,
        ]);

        return $this->success($document->fresh());
    }

    public function deleteDocument(Request $request, string $studentId, string $documentId): JsonResponse
    {
        $student = $this->resolveTargetStudent($request, $studentId);
        if (! $student) {
            return $this->error('Student not found.', 404);
        }

        $document = $this->resolveDocument($student->id, $documentId);
        if (! $document) {
            return $this->error('Document not found.', 404);
        }

        if (Storage::disk($document->disk)->exists($document->file_path)) {
            Storage::disk($document->disk)->delete($document->file_path);
        }

        $document->delete();

        return $this->success(['deleted' => true]);
    }

    private function resolveStudent(Request $request): ?Student
    {
        $user = $request->user();
        if (! $user) {
            return null;
        }

        return Student::query()->where('user_id', $user->id)->first();
    }

    private function resolveTargetStudent(Request $request, string $studentId): ?Student
    {
        $institutionId = $request->user()?->institution_id;

        return Student::query()
            ->when($institutionId !== null, fn ($q) => $q->where('institution_id', $institutionId))
            ->where(function ($q) use ($studentId): void {
                $q->where('public_id', $studentId);
                if (ctype_digit($studentId)) {
                    $q->orWhere('id', (int) $studentId);
                }
            })
            ->first();
    }

    private function resolveDocument(int $studentId, string $documentId): ?StudentDocument
    {
        return StudentDocument::query()
            ->where('student_id', $studentId)
            ->where(function ($q) use ($documentId): void {
                $q->where('public_id', $documentId);
                if (ctype_digit($documentId)) {
                    $q->orWhere('id', (int) $documentId);
                }
            })
            ->first();
    }
}
