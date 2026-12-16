<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Controllers;

use App\Modules\Academic\Application\Services\InstructorScopeService;
use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\AcademicOperations\Domain\Models\AttendanceExcuseRequest;
use App\Modules\AcademicOperations\Domain\Models\AttendanceRecord;
use App\Modules\AcademicOperations\Http\Requests\RecordAttendanceRequest;
use App\Modules\AcademicOperations\Http\Requests\SaveAttendanceSessionRequest;
use App\Modules\AcademicOperations\Http\Requests\SubmitAttendanceExcuseRequest;
use App\Modules\AcademicOperations\Http\Resources\AttendanceExcuseResource;
use App\Modules\AcademicOperations\Http\Resources\AttendanceRecordResource;
use App\Modules\Identity\Domain\Models\Student;
use App\Shared\Http\Controllers\BaseApiController;
use App\Shared\Infrastructure\Models\MediaFile;
use Illuminate\Database\Eloquent\Collection as EloquentCollection;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

class AttendanceController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $user = $request->user();
        $perPage = min(100, max(1, $request->integer('per_page', 15)));

        $query = AttendanceRecord::query()
            ->with(['classSession.courseSection.courseOffering.course', 'student.user'])
            ->when($user?->institution_id, fn ($q) => $q->where('institution_id', $user->institution_id))
            ->when($request->filled('class_session_id'), function ($q) use ($request): void {
                $val = (string) $request->query('class_session_id');
                $id = is_numeric($val) ? (int) $val : ClassSession::query()->where('public_id', $val)->value('id');
                $q->where('class_session_id', $id ?? 0);
            })
            ->when($request->filled('student_id'), function ($q) use ($request): void {
                $val = (string) $request->query('student_id');
                $id = is_numeric($val) ? (int) $val : Student::query()->where('public_id', $val)->value('id');
                $q->where('student_id', $id ?? 0);
            });

        $scope = app(InstructorScopeService::class);
        if ($user && $scope->isRestrictedInstructor($user)) {
            $sectionIds = $scope->assignedSectionIds($user);
            $query->whereHas('classSession', fn ($sq) => $sq->whereIn('course_section_id', $sectionIds !== [] ? $sectionIds : [0]));
        } elseif ($user && ! $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'registrar', 'instructor', 'teaching_assistant', 'department_head', 'academic_advisor')) {
            $studentId = Student::query()->where('user_id', $user->id)->value('id');
            $query->where('student_id', $studentId ?? 0);
        }

        $statusCounts = (clone $query)
            ->setEagerLoads([])
            ->reorder()
            ->select('status', DB::raw('COUNT(*) as cnt'))
            ->groupBy('status')
            ->pluck('cnt', 'status');

        $present = (int) ($statusCounts['present'] ?? 0);
        $absent = (int) ($statusCounts['absent'] ?? 0);
        $late = (int) ($statusCounts['late'] ?? 0);
        $excused = (int) ($statusCounts['excused'] ?? 0);
        $total = (int) $statusCounts->sum();
        $attended = $present + $late + $excused;
        $attendanceRate = $total > 0 ? round(($attended / $total) * 100, 1) : 0.0;

        return $this->paginated(
            $query->latest('id')->paginate($perPage),
            AttendanceRecordResource::class,
            [
                'summary' => [
                    'total' => $total,
                    'present' => $present,
                    'absent' => $absent,
                    'late' => $late,
                    'excused' => $excused,
                    'attendance_rate' => $attendanceRate,
                ],
            ],
        );
    }

    public function record(RecordAttendanceRequest $request): JsonResponse
    {
        $user = $request->user();
        $institutionId = $user?->institution_id;
        if (! $institutionId) {
            return $this->error('User is not scoped to an institution.', 403, 'INSTITUTION_REQUIRED');
        }

        $data = $request->validated();

        $session = ClassSession::query()
            ->where('institution_id', $institutionId)
            ->whereKey($data['class_session_id'])
            ->first();

        if (! $session) {
            return $this->error('Class session not found in your institution.', 404, 'SESSION_NOT_FOUND');
        }

        if (! app(InstructorScopeService::class)->canAccessSection($user, (int) $session->course_section_id)) {
            return $this->error('You are not assigned to this class session.', 403, 'PERMISSION_DENIED');
        }

        $studentExists = Student::query()
            ->where('institution_id', $institutionId)
            ->whereKey($data['student_id'])
            ->exists();

        if (! $studentExists) {
            return $this->error('Student not found in your institution.', 404, 'STUDENT_NOT_FOUND');
        }

        $record = AttendanceRecord::query()->firstOrNew([
            'class_session_id' => $data['class_session_id'],
            'student_id' => $data['student_id'],
        ]);

        if (! $record->exists) {
            $record->public_id = (string) Str::ulid();
        }
        $record->institution_id = $institutionId;
        $record->status = $data['status'];
        if (array_key_exists('remarks', $data)) {
            $record->remarks = $data['remarks'];
        }
        $record->recorded_at = now();
        $record->save();

        $record->load(['classSession.courseSection.courseOffering.course', 'student.user']);

        return $this->created(new AttendanceRecordResource($record));
    }

    public function saveSession(SaveAttendanceSessionRequest $request): JsonResponse
    {
        $user = $request->user();
        $institutionId = $user?->institution_id;
        if (! $institutionId) {
            return $this->error('User is not scoped to an institution.', 403, 'INSTITUTION_REQUIRED');
        }

        $validated = $request->validated();

        $rawSession = $validated['class_session_id'];
        $session = ClassSession::query()
            ->where('institution_id', $institutionId)
            ->where(fn ($q) => is_numeric($rawSession) ? $q->where('id', (int) $rawSession) : $q->where('public_id', (string) $rawSession))
            ->first();

        if (! $session) {
            return $this->error('Class session not found.', 404, 'SESSION_NOT_FOUND');
        }

        if (! app(InstructorScopeService::class)->canAccessSection($user, (int) $session->course_section_id)) {
            return $this->error('You are not assigned to this class session.', 403, 'PERMISSION_DENIED');
        }

        $sessionId = $session->id;

        $numericIds = [];
        $publicIds = [];
        foreach ($validated['records'] as $item) {
            $rawStudent = (string) $item['student_id'];
            if (ctype_digit($rawStudent)) {
                $numericIds[] = (int) $rawStudent;
            } else {
                $publicIds[] = $rawStudent;
            }
        }

        $studentLookup = [];
        if ($numericIds !== [] || $publicIds !== []) {
            $students = Student::query()
                ->where('institution_id', $institutionId)
                ->where(function ($q) use ($numericIds, $publicIds): void {
                    if ($numericIds !== []) {
                        $q->whereIn('id', array_unique($numericIds));
                    }
                    if ($publicIds !== []) {
                        if ($numericIds !== []) {
                            $q->orWhereIn('public_id', array_unique($publicIds));
                        } else {
                            $q->whereIn('public_id', array_unique($publicIds));
                        }
                    }
                })
                ->get(['id', 'public_id']);

            foreach ($students as $student) {
                $studentLookup[(string) $student->id] = (int) $student->id;
                $studentLookup[(string) $student->public_id] = (int) $student->id;
            }
        }

        $created = DB::transaction(function () use ($validated, $studentLookup, $sessionId, $institutionId): array {
            $savedModels = [];
            $now = now();
            foreach ($validated['records'] as $item) {
                $rawStudent = (string) $item['student_id'];
                $studentId = $studentLookup[$rawStudent] ?? null;
                if (! $studentId) {
                    continue;
                }

                $record = AttendanceRecord::query()->firstOrNew([
                    'class_session_id' => $sessionId,
                    'student_id' => $studentId,
                ]);

                if (! $record->exists) {
                    $record->public_id = (string) Str::ulid();
                }
                $record->institution_id = $institutionId;
                $record->status = $item['status'];
                $record->remarks = $item['remarks'] ?? null;
                $record->recorded_at = $now;
                $record->save();

                $savedModels[] = $record;
            }

            if ($savedModels !== []) {
                EloquentCollection::make($savedModels)->load([
                    'classSession.courseSection.courseOffering.course',
                    'student.user',
                ]);
            }

            return array_map(
                static fn (AttendanceRecord $record): AttendanceRecordResource => new AttendanceRecordResource($record),
                $savedModels,
            );
        });

        return $this->success([
            'saved_count' => count($created),
            'records' => $created,
        ]);
    }

    public function excuses(Request $request): JsonResponse
    {
        $user = $request->user();
        $studentId = Student::query()->where('user_id', $user->id)->value('id');

        $scope = app(InstructorScopeService::class);
        $query = AttendanceExcuseRequest::query()
            ->with(['student.user', 'attendanceRecord.classSession.courseSection.courseOffering.course', 'attachmentMedia'])
            ->when($user?->institution_id, fn ($q) => $q->where('institution_id', $user->institution_id))
            ->when($request->filled('status'), fn ($q) => $q->where('status', $request->string('status')->toString()))
            ->when($user && $scope->isRestrictedInstructor($user), function ($q) use ($scope, $user): void {
                $sectionIds = $scope->assignedSectionIds($user);
                $q->whereHas('attendanceRecord.classSession', fn ($sq) => $sq->whereIn('course_section_id', $sectionIds !== [] ? $sectionIds : [0]));
            })
            ->when(
                ! $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'department_head', 'registrar', 'instructor', 'teaching_assistant'),
                fn ($q) => $q->where('student_id', $studentId ?? 0)
            )
            ->latest('id')
            ->paginate(max(1, min($request->integer('per_page', 15), 100)));

        return $this->paginated($query, AttendanceExcuseResource::class);
    }

    public function submitExcuse(SubmitAttendanceExcuseRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $user = $request->user();
        $institutionId = $user?->institution_id;
        if (! $institutionId) {
            return $this->error('User is not scoped to an institution.', 403, 'INSTITUTION_REQUIRED');
        }

        $rawRec = $validated['attendance_record_id'];
        $record = AttendanceRecord::query()
            ->where('institution_id', $institutionId)
            ->where(fn ($q) => $q->where('public_id', (string) $rawRec)->orWhere('id', is_numeric($rawRec) ? (int) $rawRec : 0))
            ->firstOrFail();

        $isStaff = $user->hasRole('super_admin', 'university_admin', 'campus_admin', 'faculty_admin', 'department_head', 'registrar', 'instructor');
        if (! $isStaff) {
            $ownStudentId = Student::query()->where('user_id', $user->id)->value('id');
            if (! $ownStudentId || (int) $record->student_id !== (int) $ownStudentId) {
                return $this->error('You can only submit excuses for your own attendance records.', 403, 'FORBIDDEN');
            }
        }

        $studentId = $record->student_id;
        if ($isStaff && ! empty($validated['student_id'])) {
            $rawStu = $validated['student_id'];
            $resolvedStu = Student::query()
                ->where('institution_id', $institutionId)
                ->where(fn ($q) => is_numeric($rawStu) ? $q->where('id', (int) $rawStu) : $q->where('public_id', (string) $rawStu))
                ->value('id');
            if (! $resolvedStu) {
                return $this->error('Student not found.', 404, 'STUDENT_NOT_FOUND');
            }
            $studentId = (int) $resolvedStu;
        }

        $attachmentMediaId = null;
        $attachmentMediaPublicId = null;
        if (! empty($validated['attachment_media_id'])) {
            $rawMedia = $validated['attachment_media_id'];
            $media = MediaFile::query()
                ->where('institution_id', $institutionId)
                ->when(! $isStaff, fn ($q) => $q->where('uploaded_by', $user->id))
                ->where(fn ($q) => is_numeric($rawMedia) ? $q->where('id', (int) $rawMedia) : $q->where('public_id', (string) $rawMedia))
                ->first();

            if (! $media) {
                return $this->error('Attachment media file not found or access denied.', 404, 'MEDIA_NOT_FOUND');
            }

            $attachmentMediaId = $media->id;
            $attachmentMediaPublicId = $media->public_id;
        }

        $publicId = (string) Str::ulid();
        DB::table('attendance_excuse_requests')->insert([
            'public_id' => $publicId,
            'institution_id' => $institutionId,
            'attendance_record_id' => $record->id,
            'student_id' => $studentId,
            'reason' => $validated['reason'],
            'attachment_media_id' => $attachmentMediaId,
            'status' => 'pending',
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        return $this->created([
            'id' => $publicId,
            'attendance_record_id' => $record->public_id,
            'attachment_media_id' => $attachmentMediaPublicId,
            'status' => 'pending',
            'message' => 'Attendance excuse submitted successfully.',
        ]);
    }

    public function approveExcuse(Request $request, string $excuse): JsonResponse
    {
        $user = $request->user();
        $model = AttendanceExcuseRequest::query()
            ->with('attendanceRecord.classSession')
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $excuse)->orWhere('id', is_numeric($excuse) ? (int) $excuse : 0))
            ->firstOrFail();

        $sectionId = $model->attendanceRecord?->classSession?->course_section_id;
        if ($sectionId !== null && ! app(InstructorScopeService::class)->canAccessSection($user, (int) $sectionId)) {
            return $this->error('You are not assigned to this class session.', 403, 'PERMISSION_DENIED');
        }

        if ($model->status !== 'pending') {
            return $this->error('Attendance excuse request has already been reviewed.', 409, 'INVALID_EXCUSE_STATE');
        }

        $reviewNote = $request->input('review_note') ?? $request->input('note');
        $model->forceFill([
            'status' => 'approved',
            'reviewed_by' => $user?->id,
            'review_note' => is_string($reviewNote) ? trim($reviewNote) : null,
            'reviewed_at' => now(),
        ])->save();

        AttendanceRecord::query()
            ->whereKey($model->attendance_record_id)
            ->update(['status' => 'excused']);

        return $this->success([
            'id' => $model->public_id,
            'status' => $model->status,
        ]);
    }

    public function rejectExcuse(Request $request, string $excuse): JsonResponse
    {
        $user = $request->user();
        $model = AttendanceExcuseRequest::query()
            ->with('attendanceRecord.classSession')
            ->when($user?->institution_id && ! $user->hasRole('super_admin'), fn ($q) => $q->where('institution_id', $user->institution_id))
            ->where(fn ($q) => $q->where('public_id', $excuse)->orWhere('id', is_numeric($excuse) ? (int) $excuse : 0))
            ->firstOrFail();

        $sectionId = $model->attendanceRecord?->classSession?->course_section_id;
        if ($sectionId !== null && ! app(InstructorScopeService::class)->canAccessSection($user, (int) $sectionId)) {
            return $this->error('You are not assigned to this class session.', 403, 'PERMISSION_DENIED');
        }

        if ($model->status !== 'pending') {
            return $this->error('Attendance excuse request has already been reviewed.', 409, 'INVALID_EXCUSE_STATE');
        }

        $reviewNote = $request->input('review_note') ?? $request->input('note');
        $model->forceFill([
            'status' => 'rejected',
            'reviewed_by' => $user?->id,
            'review_note' => is_string($reviewNote) ? trim($reviewNote) : null,
            'reviewed_at' => now(),
        ])->save();

        return $this->success([
            'id' => $model->public_id,
            'status' => $model->status,
        ]);
    }
}
