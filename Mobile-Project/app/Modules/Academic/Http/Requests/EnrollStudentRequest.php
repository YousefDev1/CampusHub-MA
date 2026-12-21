<?php

declare(strict_types=1);

namespace App\Modules\Academic\Http\Requests;

use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Academic\Domain\Models\CourseSection;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Organization\Domain\Models\Term;
use App\Shared\Http\Requests\BaseFormRequest;
use Illuminate\Support\Facades\DB;

final class EnrollStudentRequest extends BaseFormRequest
{
    /**
     * @return array<string, string>
     */
    protected function publicIdMap(): array
    {
        return [
            'institution_id' => 'institutions',
            'student_id' => 'students',
            'course_offering_id' => 'course_offerings',
            'course_section_id' => 'course_sections',
        ];
    }

    protected function prepareForValidation(): void
    {
        if (! $this->has('institution_id') && $this->user()?->institution_id) {
            $this->merge(['institution_id' => (int) $this->user()->institution_id]);
        }
        parent::prepareForValidation();

        $institutionId = is_numeric($this->input('institution_id'))
            ? (int) $this->input('institution_id')
            : $this->scopedInstitutionId();

        // Fallback if client sent users.public_id / users.id instead of students.public_id / students.id
        $rawStudent = $this->input('student_id');
        if ($rawStudent !== null && ! is_int($rawStudent)) {
            $trimmed = trim((string) $rawStudent);
            if ($trimmed !== '') {
                $userRow = DB::table('users')
                    ->when($institutionId !== null, fn ($q) => $q->where('institution_id', $institutionId))
                    ->where(function ($q) use ($trimmed): void {
                        $q->where('public_id', $trimmed)->orWhere('user_code', $trimmed);
                        if (ctype_digit($trimmed)) {
                            $q->orWhere('id', (int) $trimmed);
                        }
                    })
                    ->first();

                if ($userRow) {
                    $resolvedStudentId = DB::table('students')
                        ->where('user_id', $userRow->id)
                        ->value('id');

                    if (! $resolvedStudentId && $institutionId !== null) {
                        $student = Student::query()->firstOrCreate(
                            ['institution_id' => $institutionId, 'user_id' => $userRow->id],
                            [
                                'student_number' => 'STU-'.now()->format('Y').'-'.str_pad((string) $userRow->id, 6, '0', STR_PAD_LEFT),
                                'total_required_credits' => 144.00,
                                'status' => 'active',
                            ]
                        );
                        $resolvedStudentId = $student->id;
                    }

                    if ($resolvedStudentId) {
                        $this->merge(['student_id' => (int) $resolvedStudentId]);
                    }
                }
            }
        }

        // Fallback if client sent courses.public_id / courses.id instead of course_offerings.public_id
        $rawOffering = $this->input('course_offering_id');
        if ($rawOffering !== null && ! is_int($rawOffering)) {
            $trimmed = trim((string) $rawOffering);
            if ($trimmed !== '') {
                $courseRow = DB::table('courses')
                    ->when($institutionId !== null, fn ($q) => $q->where('institution_id', $institutionId))
                    ->whereNull('deleted_at')
                    ->where(function ($q) use ($trimmed): void {
                        $q->where('public_id', $trimmed);
                        if (ctype_digit($trimmed)) {
                            $q->orWhere('id', (int) $trimmed);
                        }
                    })
                    ->first();

                if ($courseRow) {
                    $resolvedOfferingId = CourseOffering::query()
                        ->where('course_id', $courseRow->id)
                        ->latest('id')
                        ->value('id');

                    if (! $resolvedOfferingId && $institutionId !== null) {
                        $termId = Term::query()
                            ->where('institution_id', $institutionId)
                            ->orderByDesc('is_current')
                            ->latest('id')
                            ->value('id');
                        if ($termId) {
                            $offering = CourseOffering::query()->create([
                                'institution_id' => $institutionId,
                                'course_id' => $courseRow->id,
                                'term_id' => $termId,
                                'capacity' => 60,
                                'enrolled_count' => 0,
                                'status' => 'open',
                            ]);
                            CourseSection::query()->create([
                                'institution_id' => $institutionId,
                                'course_offering_id' => $offering->id,
                                'section_code' => 'S1',
                                'capacity' => 60,
                                'enrolled_count' => 0,
                            ]);
                            $resolvedOfferingId = $offering->id;
                        }
                    }

                    if ($resolvedOfferingId) {
                        $this->merge(['course_offering_id' => (int) $resolvedOfferingId]);
                    }
                }
            }
        }
    }

    /**
     * @return array<string, array<int, string>>
     */
    public function rules(): array
    {
        return [
            'institution_id' => ['required', 'integer', 'exists:institutions,id'],
            'student_id' => ['required', 'integer', 'exists:students,id'],
            'course_offering_id' => ['required', 'integer', 'exists:course_offerings,id'],
            'course_section_id' => ['nullable', 'integer', 'exists:course_sections,id'],
        ];
    }
}
