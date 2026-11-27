<?php

declare(strict_types=1);

namespace App\Modules\AcademicOperations\Http\Controllers;

use App\Modules\AcademicOperations\Http\Requests\RecordAttendanceRequest;
use App\Modules\AcademicOperations\Http\Resources\AttendanceRecordResource;
use App\Modules\AcademicOperations\Domain\Models\AttendanceRecord;
use App\Shared\Http\Controllers\BaseApiController;
use Illuminate\Http\JsonResponse;
use Illuminate\Http\Request;
use Illuminate\Support\Str;

class AttendanceController extends BaseApiController
{
    public function index(Request $request): JsonResponse
    {
        $query = AttendanceRecord::query()
            ->when($request->filled('class_session_id'), fn ($q) => $q->where('class_session_id', $request->integer('class_session_id')))
            ->when($request->filled('student_id'), fn ($q) => $q->where('student_id', $request->integer('student_id')))
            ->latest('id');

        return $this->paginated(
            $query->paginate($request->integer('per_page', 15)),
            AttendanceRecordResource::class,
        );
    }

    public function record(RecordAttendanceRequest $request): JsonResponse
    {
        $data = $request->validated();

        $record = AttendanceRecord::query()->updateOrCreate(
            [
                'class_session_id' => $data['class_session_id'],
                'student_id' => $data['student_id'],
            ],
            [
                'public_id' => (string) Str::ulid(),
                'institution_id' => $request->user()?->institution_id ?? 1,
                'status' => $data['status'],
                'remarks' => $data['remarks'] ?? null,
                'recorded_by' => $request->user()?->id,
                'recorded_at' => now(),
            ],
        );

        return $this->created(new AttendanceRecordResource($record));
    }

    public function saveSession(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'class_session_id' => ['required', 'integer'],
            'records' => ['required', 'array'],
            'records.*.student_id' => ['required', 'integer'],
            'records.*.status' => ['required', 'string', 'in:present,absent,late,excused'],
            'records.*.remarks' => ['sometimes', 'nullable', 'string', 'max:255'],
        ]);

        $institutionId = $request->user()?->institution_id ?? 1;
        $created = [];
        foreach ($validated['records'] as $item) {
            $record = AttendanceRecord::query()->updateOrCreate(
                [
                    'class_session_id' => $validated['class_session_id'],
                    'student_id' => $item['student_id'],
                ],
                [
                    'public_id' => (string) Str::ulid(),
                    'institution_id' => $institutionId,
                    'status' => $item['status'],
                    'remarks' => $item['remarks'] ?? null,
                    'recorded_by' => $request->user()?->id,
                    'recorded_at' => now(),
                ],
            );
            $created[] = new AttendanceRecordResource($record);
        }

        return $this->success([
            'saved_count' => count($created),
            'records' => $created,
        ]);
    }

    public function submitExcuse(Request $request): JsonResponse
    {
        $validated = $request->validate([
            'attendance_record_id' => ['required', 'integer'],
            'student_id' => ['sometimes', 'integer'],
            'reason' => ['required', 'string', 'max:1000'],
        ]);

        $record = AttendanceRecord::findOrFail($validated['attendance_record_id']);
        $studentId = $validated['student_id'] ?? $record->student_id;
        $institutionId = $request->user()?->institution_id ?? 1;

        $excuseId = \Illuminate\Support\Facades\DB::table('attendance_excuse_requests')->insertGetId([
            'public_id' => (string) Str::ulid(),
            'institution_id' => $institutionId,
            'attendance_record_id' => $record->id,
            'student_id' => $studentId,
            'reason' => $validated['reason'],
            'status' => 'pending',
            'created_at' => now(),
            'updated_at' => now(),
        ]);

        return $this->created([
            'id' => $excuseId,
            'status' => 'pending',
            'message' => 'Attendance excuse submitted successfully.',
        ]);
    }
}
