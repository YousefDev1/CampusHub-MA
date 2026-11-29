<?php

declare(strict_types=1);

namespace App\Modules\Identity\Http\Controllers;

use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\StudentDocument;
use App\Modules\Identity\Domain\Models\StudentPersonalDetail;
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

    public function upsertPersonalDetails(Request $request): JsonResponse
    {
        $student = $this->resolveStudent($request);
        if (! $student) {
            return $this->error('Student profile not found.', 404);
        }

        $validated = $request->validate([
            'national_id' => ['nullable', 'string', 'max:50'],
            'passport_number' => ['nullable', 'string', 'max:50'],
            'date_of_birth' => ['nullable', 'date'],
            'gender' => ['nullable', 'string', 'in:male,female'],
            'nationality' => ['nullable', 'string', 'max:80'],
            'governorate' => ['nullable', 'string', 'max:80'],
            'city' => ['nullable', 'string', 'max:80'],
            'address' => ['nullable', 'string', 'max:500'],
            'housing_type' => ['nullable', 'string', 'in:campus_dorm,off_campus,family'],
            'emergency_contact_name' => ['nullable', 'string', 'max:120'],
            'emergency_contact_relation' => ['nullable', 'string', 'max:60'],
            'emergency_contact_phone' => ['nullable', 'string', 'max:40'],
            'blood_type' => ['nullable', 'string', 'max:10'],
            'medical_notes' => ['nullable', 'string', 'max:1000'],
            'accessibility_needs' => ['nullable', 'string', 'max:500'],
            'previous_school' => ['nullable', 'string', 'max:160'],
            'graduation_year' => ['nullable', 'integer', 'min:1980', 'max:2100'],
            'high_school_score' => ['nullable', 'numeric', 'min:0', 'max:100'],
            'scholarship_type' => ['nullable', 'string', 'max:80'],
            'military_status' => ['nullable', 'string', 'max:40'],
            'military_education_status' => ['nullable', 'string', 'in:not_started,registered,passed,exempted'],
            'military_education_batch' => ['nullable', 'string', 'max:64'],
            'military_education_grade' => ['nullable', 'string', 'max:32'],
            'military_education_certificate_number' => ['nullable', 'string', 'max:80'],
            'military_education_completed_at' => ['nullable', 'date'],
        ]);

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

    public function uploadDocument(Request $request, string $studentId): JsonResponse
    {
        $student = $this->resolveTargetStudent($request, $studentId);
        if (! $student) {
            return $this->error('Student not found.', 404);
        }

        $validated = $request->validate([
            'document_type' => ['required', 'string', 'in:national_id,military_service,military_education,birth_certificate,high_school_certificate,other'],
            'title' => ['required', 'string', 'max:160'],
            'expires_at' => ['nullable', 'date'],
            'file' => ['required', 'file', 'mimes:pdf,jpg,jpeg,png', 'max:10240'],
        ]);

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

    public function updateDocumentStatus(Request $request, string $studentId, string $documentId): JsonResponse
    {
        $student = $this->resolveTargetStudent($request, $studentId);
        if (! $student) {
            return $this->error('Student not found.', 404);
        }

        $document = $this->resolveDocument($student->id, $documentId);
        if (! $document) {
            return $this->error('Document not found.', 404);
        }

        $validated = $request->validate([
            'status' => ['required', 'string', 'in:pending,verified,rejected'],
            'rejection_reason' => ['nullable', 'string', 'max:500'],
        ]);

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
