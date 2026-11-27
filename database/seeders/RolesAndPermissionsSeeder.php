<?php

declare(strict_types=1);

namespace Database\Seeders;

use App\Modules\Identity\Domain\Models\Permission;
use App\Modules\Identity\Domain\Models\Role;
use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\DB;

class RolesAndPermissionsSeeder extends Seeder
{
    public function run(): void
    {
        $roles = [
            ['slug' => 'super_admin', 'name' => 'Super Admin', 'scope_level' => 'platform'],
            ['slug' => 'university_admin', 'name' => 'University Admin', 'scope_level' => 'institution'],
            ['slug' => 'campus_admin', 'name' => 'Campus Admin', 'scope_level' => 'campus'],
            ['slug' => 'faculty_admin', 'name' => 'Faculty Admin', 'scope_level' => 'faculty'],
            ['slug' => 'department_head', 'name' => 'Department Head', 'scope_level' => 'department'],
            ['slug' => 'instructor', 'name' => 'Instructor', 'scope_level' => 'section'],
            ['slug' => 'teaching_assistant', 'name' => 'Teaching Assistant', 'scope_level' => 'section'],
            ['slug' => 'academic_advisor', 'name' => 'Academic Advisor', 'scope_level' => 'department'],
            ['slug' => 'student', 'name' => 'Student', 'scope_level' => 'self'],
            ['slug' => 'registrar', 'name' => 'Registrar', 'scope_level' => 'institution'],
            ['slug' => 'finance_officer', 'name' => 'Finance Officer', 'scope_level' => 'institution'],
            ['slug' => 'student_affairs_staff', 'name' => 'Student Affairs Staff', 'scope_level' => 'campus'],
            ['slug' => 'support_agent', 'name' => 'Support Agent', 'scope_level' => 'institution'],
        ];

        $roleModels = [];
        foreach ($roles as $role) {
            $roleModels[$role['slug']] = Role::query()->updateOrCreate(
                ['slug' => $role['slug']],
                [
                    'name' => $role['name'],
                    'scope_level' => $role['scope_level'],
                    'is_system' => true,
                ]
            );
        }

        $permissions = [
            // Identity & Platform
            ['slug' => 'identity.institutions.manage', 'name' => 'Manage Institutions', 'module' => 'Identity'],
            ['slug' => 'identity.users.view', 'name' => 'View Users', 'module' => 'Identity'],
            ['slug' => 'identity.users.manage', 'name' => 'Manage Users', 'module' => 'Identity'],
            ['slug' => 'identity.roles.assign', 'name' => 'Assign User Roles', 'module' => 'Identity'],
            ['slug' => 'platform.settings.manage', 'name' => 'Manage Platform Settings', 'module' => 'Platform'],
            ['slug' => 'platform.observability.view', 'name' => 'View Metrics, Audit Logs & Security Incidents', 'module' => 'Platform'],
            ['slug' => 'platform.outbox.replay', 'name' => 'Replay Dead-Letter Outbox Events', 'module' => 'Platform'],

            // Organization
            ['slug' => 'organization.structure.view', 'name' => 'View Academic Structure', 'module' => 'Organization'],
            ['slug' => 'organization.structure.manage', 'name' => 'Manage Faculties, Departments, Programs & Rooms', 'module' => 'Organization'],
            ['slug' => 'organization.calendar.manage', 'name' => 'Manage Academic Years & Terms', 'module' => 'Organization'],

            // Academic & Operations
            ['slug' => 'academic.courses.view', 'name' => 'View Courses & Offerings', 'module' => 'Academic'],
            ['slug' => 'academic.courses.manage', 'name' => 'Manage Courses, Offerings & Timetable', 'module' => 'Academic'],
            ['slug' => 'academic.enrollments.self', 'name' => 'Enroll & Drop Courses', 'module' => 'Academic'],
            ['slug' => 'academic.enrollments.manage', 'name' => 'Manage All Enrollments', 'module' => 'Academic'],
            ['slug' => 'academic.materials.manage', 'name' => 'Upload & Manage Course Materials', 'module' => 'Academic'],
            ['slug' => 'operations.grades.view', 'name' => 'View Grades', 'module' => 'AcademicOperations'],
            ['slug' => 'operations.grades.record', 'name' => 'Record & Update Draft Grades', 'module' => 'AcademicOperations'],
            ['slug' => 'operations.grades.publish', 'name' => 'Publish Grades & Review Amendments', 'module' => 'AcademicOperations'],
            ['slug' => 'operations.assignments.manage', 'name' => 'Create & Grade Assignments', 'module' => 'AcademicOperations'],
            ['slug' => 'operations.assignments.submit', 'name' => 'Submit Assignments', 'module' => 'AcademicOperations'],
            ['slug' => 'operations.attendance.record', 'name' => 'Record Session Attendance', 'module' => 'AcademicOperations'],
            ['slug' => 'operations.attendance.excuses.review', 'name' => 'Approve or Reject Attendance Excuses', 'module' => 'AcademicOperations'],

            // Communications
            ['slug' => 'comms.announcements.manage', 'name' => 'Create, Publish & Pin Announcements', 'module' => 'Communications'],
            ['slug' => 'comms.events.manage', 'name' => 'Create Events & Manage Check-In', 'module' => 'Communications'],
            ['slug' => 'comms.events.register', 'name' => 'Register & Submit Event Feedback', 'module' => 'Communications'],

            // Services & Support
            ['slug' => 'services.requests.submit', 'name' => 'Submit Service Requests', 'module' => 'ServicesSupport'],
            ['slug' => 'services.requests.process', 'name' => 'Review & Process Service Requests', 'module' => 'ServicesSupport'],
            ['slug' => 'support.tickets.manage', 'name' => 'View & Reply to All Support Tickets', 'module' => 'ServicesSupport'],
            ['slug' => 'moderation.reports.review', 'name' => 'Review Content Moderation Reports', 'module' => 'ServicesSupport'],

            // Community, Library, Finance
            ['slug' => 'community.posts.moderate', 'name' => 'Moderate Community Posts & Groups', 'module' => 'Community'],
            ['slug' => 'library.circulation.borrow', 'name' => 'Borrow & Reserve Library Books', 'module' => 'Library'],
            ['slug' => 'library.circulation.manage', 'name' => 'Manage Library Catalog & Returns', 'module' => 'Library'],
            ['slug' => 'finance.assessments.view', 'name' => 'View Own Assessments & Pay Fees', 'module' => 'Finance'],
            ['slug' => 'finance.ledger.manage', 'name' => 'Manage Assessments, Refunds & Financial Holds', 'module' => 'Finance'],
        ];

        $permissionIds = [];
        foreach ($permissions as $perm) {
            $model = Permission::query()->updateOrCreate(
                ['slug' => $perm['slug']],
                ['name' => $perm['name'], 'module' => $perm['module']]
            );
            $permissionIds[$perm['slug']] = $model->id;
        }

        $allPermissionSlugs = array_keys($permissionIds);
        $roleMatrix = [
            'super_admin' => $allPermissionSlugs,
            'university_admin' => array_values(array_diff($allPermissionSlugs, ['identity.institutions.manage'])),
            'campus_admin' => [
                'identity.users.view', 'identity.users.manage', 'organization.structure.view',
                'organization.structure.manage', 'academic.courses.view', 'comms.announcements.manage',
                'comms.events.manage', 'services.requests.process', 'moderation.reports.review',
                'community.posts.moderate',
            ],
            'faculty_admin' => [
                'identity.users.view', 'organization.structure.view', 'organization.structure.manage',
                'academic.courses.view', 'academic.courses.manage', 'operations.grades.view',
                'operations.grades.publish', 'operations.attendance.excuses.review', 'comms.announcements.manage',
                'comms.events.manage',
            ],
            'department_head' => [
                'identity.users.view', 'organization.structure.view', 'academic.courses.view',
                'academic.courses.manage', 'operations.grades.view', 'operations.grades.record',
                'operations.grades.publish', 'operations.attendance.excuses.review', 'comms.announcements.manage',
            ],
            'instructor' => [
                'organization.structure.view', 'academic.courses.view', 'academic.materials.manage',
                'operations.grades.view', 'operations.grades.record', 'operations.assignments.manage',
                'operations.attendance.record', 'operations.attendance.excuses.review', 'comms.announcements.manage',
            ],
            'teaching_assistant' => [
                'organization.structure.view', 'academic.courses.view', 'academic.materials.manage',
                'operations.assignments.manage', 'operations.attendance.record',
            ],
            'academic_advisor' => [
                'identity.users.view', 'organization.structure.view', 'academic.courses.view',
                'operations.grades.view', 'services.requests.process',
            ],
            'student' => [
                'organization.structure.view', 'academic.courses.view', 'academic.enrollments.self',
                'operations.grades.view', 'operations.assignments.submit', 'comms.events.register',
                'services.requests.submit', 'library.circulation.borrow', 'finance.assessments.view',
            ],
            'registrar' => [
                'identity.users.view', 'identity.users.manage', 'organization.structure.view',
                'organization.calendar.manage', 'academic.courses.view', 'academic.courses.manage',
                'academic.enrollments.manage', 'operations.grades.view', 'operations.grades.publish',
            ],
            'finance_officer' => [
                'identity.users.view', 'finance.assessments.view', 'finance.ledger.manage',
                'platform.observability.view',
            ],
            'student_affairs_staff' => [
                'identity.users.view', 'comms.announcements.manage', 'comms.events.manage',
                'services.requests.process', 'moderation.reports.review', 'community.posts.moderate',
            ],
            'support_agent' => [
                'identity.users.view', 'support.tickets.manage', 'moderation.reports.review',
            ],
        ];

        $rows = [];
        foreach ($roleMatrix as $roleSlug => $slugs) {
            $role = $roleModels[$roleSlug] ?? null;
            if (! $role) {
                continue;
            }
            foreach ($slugs as $permSlug) {
                if (isset($permissionIds[$permSlug])) {
                    $rows[] = [
                        'role_id' => $role->id,
                        'permission_id' => $permissionIds[$permSlug],
                    ];
                }
            }
        }

        if ($rows !== []) {
            DB::table('role_permissions')->insertOrIgnore($rows);
        }
    }
}
