<?php

declare(strict_types=1);

namespace App\Modules\Academic\Application\Services;

use App\Modules\Academic\Domain\Models\ClassSession;
use App\Modules\Academic\Domain\Models\CourseInstructor;
use App\Modules\Academic\Domain\Models\CourseSection;
use App\Modules\Identity\Domain\Models\Employee;
use App\Modules\Identity\Domain\Models\User;
use Illuminate\Support\Facades\DB;

final class InstructorScopeService
{
    /**
     * Returns true when the user is an instructor without admin privileges.
     */
    public function isRestrictedInstructor(?User $user): bool
    {
        if (! $user) {
            return false;
        }

        if ($user->hasRole('admin')) {
            return false;
        }

        return $user->hasRole('instructor');
    }

    /**
     * @return list<int>
     */
    public function assignedSectionIds(User $user): array
    {
        $employeeId = Employee::query()
            ->where('user_id', $user->id)
            ->value('id');

        if (! $employeeId) {
            return [];
        }

        $fromInstructors = CourseInstructor::query()
            ->where('employee_id', $employeeId)
            ->pluck('course_section_id')
            ->all();

        $fromSessions = ClassSession::query()
            ->where('instructor_employee_id', $employeeId)
            ->pluck('course_section_id')
            ->all();

        return array_values(array_unique(array_map('intval', array_merge($fromInstructors, $fromSessions))));
    }

    /**
     * @return list<int>
     */
    public function assignedOfferingIds(User $user): array
    {
        $sectionIds = $this->assignedSectionIds($user);
        if ($sectionIds === []) {
            return [];
        }

        return CourseSection::query()
            ->whereIn('id', $sectionIds)
            ->distinct()
            ->pluck('course_offering_id')
            ->map(static fn ($id): int => (int) $id)
            ->values()
            ->all();
    }

    public function canAccessOffering(?User $user, int $offeringId): bool
    {
        if (! $this->isRestrictedInstructor($user)) {
            return true;
        }

        return in_array($offeringId, $this->assignedOfferingIds($user), true);
    }

    public function canAccessSection(?User $user, int $sectionId): bool
    {
        if (! $this->isRestrictedInstructor($user)) {
            return true;
        }

        return in_array($sectionId, $this->assignedSectionIds($user), true);
    }

    /**
     * Returns unique department IDs derived from the instructor's assigned courses.
     *
     * @return list<int>
     */
    public function assignedDepartmentIds(User $user): array
    {
        $offeringIds = $this->assignedOfferingIds($user);
        if ($offeringIds === []) {
            return [];
        }

        return DB::table('course_offerings')
            ->join('courses', 'courses.id', '=', 'course_offerings.course_id')
            ->whereIn('course_offerings.id', $offeringIds)
            ->whereNotNull('courses.department_id')
            ->distinct()
            ->pluck('courses.department_id')
            ->map(static fn ($id): int => (int) $id)
            ->values()
            ->all();
    }

    /**
     * Returns unique faculty IDs for the instructor's department(s) and assigned courses.
     *
     * @return list<int>
     */
    public function assignedFacultyIds(User $user): array
    {
        $deptIds = $this->assignedDepartmentIds($user);
        if ($deptIds === []) {
            return [];
        }

        return DB::table('departments')
            ->whereIn('id', $deptIds)
            ->whereNotNull('faculty_id')
            ->distinct()
            ->pluck('faculty_id')
            ->map(static fn ($id): int => (int) $id)
            ->values()
            ->all();
    }
}
