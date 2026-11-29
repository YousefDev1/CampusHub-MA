<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Controllers;

use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\AcademicOperations\Domain\Models\AttendanceExcuseRequest;
use App\Modules\AcademicOperations\Domain\Models\AttendanceRecord;
use App\Modules\AcademicOperations\Http\Requests\RecordAttendanceRequest;
use App\Modules\AcademicOperations\Http\Requests\SaveAttendanceSessionRequest;
use App\Modules\AcademicOperations\Http\Requests\SubmitAttendanceExcuseRequest;
use App\Modules\AcademicOperations\Http\Resources\AttendanceRecordResource;
use App\Modules\Identity\Domain\Models\Student;
use App\Shared\Http\Controllers\BaseApiController;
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

        if ($user && $user->hasRole('student') && ! $user->hasRole('super_admin', 'university_admin', 'registrar', 'instructor', 'teaching_assistant', 'department_head')) {
            $studentId = Student::query()->where('user_id', $user->id)->value('id');
            $query->where('student_id', $studentId ?? 0);
        }

        return $this->paginated(
            $query->latest('id')->paginate($perPage),
            AttendanceRecordResource::class,
        );
    }

    public function record(RecordAttendanceRequest $request): JsonResponse
    {
        $data = $request->validated();
        $institutionId = $request->user()?->institution_id ?? 1;

        $record = AttendanceRecord::query()->firstOrNew([
            'class_session_id' => $data['class_session_id'],
            'student_id' => $data['student_id'],
        ]);

        if (! $record->exists) {
            $record->public_id = (string) Str::ulid();
        }
        $record->institution_id = $institutionId;
        $record->status = $data['status'];
        $record->recorded_at = now();
        $record->save();

        return $this->created(new AttendanceRecordResource($record));
    }

    public function saveSession(SaveAttendanceSessionRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $institutionId = $request->user()?->institution_id ?? 1;

        $rawSession = $validated['class_session_id'];
        $sessionId = is_numeric($rawSession)
            ? (int) $rawSession
            : ClassSession::query()->where('public_id', (string) $rawSession)->value('id');

        if (! $sessionId) {
            return $this->error('Class session not found.', 404, 'SESSION_NOT_FOUND');
        }

        $created = [];
        foreach ($validated['records'] as $item) {
            $rawStudent = $item['student_id'];
            $studentId = is_numeric($rawStudent)
                ? (int) $rawStudent
                : Student::query()->where('public_id', (string) $rawStudent)->value('id');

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
            $record->recorded_at = now();
            $record->save();

            $created[] = new AttendanceRecordResource($record);
        }

        return $this->success([
            'saved_count' => count($created),
            'records' => $created,
        ]);
    }

    public function excuses(Request $request): JsonResponse
    {
        $user = $request->user();
        $studentId = Student::query()->where('user_id', $user->id)->value('id');

        $query = AttendanceExcuseRequest::query()
            ->when($studentId && ! $user->hasRole('super_admin', 'university_admin', 'department_head', 'instructor'), fn ($q) => $q->where('student_id', $studentId))
            ->latest('id')
            ->paginate(max(1, min($request->integer('per_page', 15), 100)));

        return $this->success($query->items(), 200, [
            'pagination' => [
                'current_page' => $query->currentPage(),
                'per_page' => $query->perPage(),
                'total' => $query->total(),
                'last_page' => $query->lastPage(),
            ],
        ]);
    }

    public function submitExcuse(SubmitAttendanceExcuseRequest $request): JsonResponse
    {
        $validated = $request->validated();
        $user = $request->user();
        $institutionId = $user?->institution_id ?? 1;

        $rawRec = $validated['attendance_record_id'];
        $record = AttendanceRecord::query()
            ->where(fn ($q) => $q->where('public_id', (string) $rawRec)->orWhere('id', is_numeric($rawRec) ? (int) $rawRec : 0))
            ->firstOrFail();

        $studentId = $record->student_id;
        if (! empty($validated['student_id'])) {
            $rawStu = $validated['student_id'];
            $resolvedStu = is_numeric($rawStu)
                ? Student::query()->where('id', (int) $rawStu)->value('id')
                : Student::query()->where('public_id', (string) $rawStu)->value('id');
            if (! $resolvedStu) {
                return $this->error('Student not found.', 404, 'STUDENT_NOT_FOUND');
            }
            $studentId = (int) $resolvedStu;
        }

        $publicId = (string) Str::ulid();
        DB::table('attendance_excuse_requests')->insert([
            'public_id' => $publicId,
            'institution_id' => $institutionId,
            'attendance_record_id' => $record->id,
            'student_id' => $studentId,
            'reason' => $validated['reason'],
            'status' => 'pending',
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        return $this->created([
            'id' => $publicId,
            'attendance_record_id' => $record->public_id,
            'status' => 'pending',
            'message' => 'Attendance excuse submitted successfully.',
        ]);
    }

    public function approveExcuse(Request $request, string $excuse): JsonResponse
    {
        $model = AttendanceExcuseRequest::query()
            ->where(fn ($q) => $q->where('public_id', $excuse)->orWhere('id', is_numeric($excuse) ? (int) $excuse : 0))
            ->firstOrFail();

        $model->forceFill([
            'status' => 'approved',
            'reviewed_by' => $request->user()?->id,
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
        $model = AttendanceExcuseRequest::query()
            ->where(fn ($q) => $q->where('public_id', $excuse)->orWhere('id', is_numeric($excuse) ? (int) $excuse : 0))
            ->firstOrFail();

        $model->forceFill([
            'status' => 'rejected',
            'reviewed_by' => $request->user()?->id,
        ])->save();

        return $this->success([
            'id' => $model->public_id,
            'status' => $model->status,
        ]);
    }
}
