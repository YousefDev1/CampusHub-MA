<?php

declare(strict_types=1);

namespace Database\Seeders;

use App\Modules\Identity\Domain\Models\Campus;
use App\Modules\Identity\Domain\Models\Employee;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Profile;
use App\Modules\Identity\Domain\Models\Role;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Domain\Models\UserDevice;
use App\Modules\Identity\Domain\Models\UserRoleAssignment;
use App\Modules\Organization\Domain\Models\AcademicCohort;
use App\Modules\Organization\Domain\Models\AcademicLevel;
use App\Modules\Organization\Domain\Models\AcademicYear;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Faculty;
use App\Modules\Organization\Domain\Models\Program;
use App\Modules\Organization\Domain\Models\Room;
use App\Modules\Organization\Domain\Models\Term;
use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Facades\Hash;
use Illuminate\Support\Str;

class OrganizationAndIdentitySeeder extends Seeder
{
    public function run(): void
    {
        $passwordHash = Hash::make('Secret123!');

        // 1. Primary Institution (Cairo University) + Secondary Tenant (Alexandria National University)
        $cu = Institution::query()->updateOrCreate(
            ['code' => 'CU'],
            [
                'name' => 'Cairo University',
                'status' => 'active',
                'timezone' => 'Africa/Cairo',
                'default_locale' => 'ar',
                'settings_json' => [
                    'max_term_credits' => 21,
                    'min_gpa_good_standing' => 2.0,
                    'attendance_warning_pct' => 15,
                    'attendance_deprivation_pct' => 25,
                ],
            ]
        );

        $anu = Institution::query()->updateOrCreate(
            ['code' => 'ANU'],
            [
                'name' => 'Alexandria National University',
                'status' => 'active',
                'timezone' => 'Africa/Cairo',
                'default_locale' => 'en',
                'settings_json' => ['max_term_credits' => 19],
            ]
        );

        // 2. Campuses
        $mainCampus = Campus::query()->updateOrCreate(
            ['institution_id' => $cu->id, 'code' => 'MAIN'],
            ['name' => 'Main Campus (Giza)', 'timezone' => 'Africa/Cairo', 'status' => 'active']
        );
        $zayedCampus = Campus::query()->updateOrCreate(
            ['institution_id' => $cu->id, 'code' => 'ZAYED'],
            ['name' => 'Sheikh Zayed International Campus', 'timezone' => 'Africa/Cairo', 'status' => 'active']
        );
        $kasrCampus = Campus::query()->updateOrCreate(
            ['institution_id' => $cu->id, 'code' => 'KASR'],
            ['name' => 'Kasr Al-Ainy Medical Campus', 'timezone' => 'Africa/Cairo', 'status' => 'active']
        );
        $anuCampus = Campus::query()->updateOrCreate(
            ['institution_id' => $anu->id, 'code' => 'MAIN'],
            ['name' => 'Alexandria Main Campus', 'timezone' => 'Africa/Cairo', 'status' => 'active']
        );

        // 3. Faculties
        $facultiesData = [
            ['code' => 'FCAI', 'name' => 'Faculty of Computers & Artificial Intelligence', 'campus_id' => $mainCampus->id],
            ['code' => 'ENG', 'name' => 'Faculty of Engineering', 'campus_id' => $mainCampus->id],
            ['code' => 'MED', 'name' => 'Faculty of Medicine', 'campus_id' => $kasrCampus->id],
            ['code' => 'BUS', 'name' => 'Faculty of Business & Economics', 'campus_id' => $zayedCampus->id],
            ['code' => 'SCI', 'name' => 'Faculty of Science', 'campus_id' => $mainCampus->id],
        ];
        $faculties = [];
        foreach ($facultiesData as $f) {
            $faculties[$f['code']] = Faculty::query()->updateOrCreate(
                ['institution_id' => $cu->id, 'code' => $f['code']],
                ['campus_id' => $f['campus_id'], 'name' => $f['name'], 'is_active' => true]
            );
        }
        $anuFaculty = Faculty::query()->updateOrCreate(
            ['institution_id' => $anu->id, 'code' => 'FCDS'],
            ['campus_id' => $anuCampus->id, 'name' => 'Faculty of Computer & Data Science', 'is_active' => true]
        );

        // 4. Departments (12 in CU + 1 in ANU)
        $departmentsData = [
            ['code' => 'CS', 'faculty' => 'FCAI', 'name' => 'Computer Science', 'phone' => '+20235674001', 'email' => 'cs-dept@cu.edu.eg', 'office' => 'FCAI Building, Floor 2, Room 201', 'head' => 'Prof. Sherif Nabil'],
            ['code' => 'AI', 'faculty' => 'FCAI', 'name' => 'Artificial Intelligence', 'phone' => '+20235674002', 'email' => 'ai-dept@cu.edu.eg', 'office' => 'FCAI Building, Floor 3, Room 301', 'head' => 'Prof. Dina Soliman'],
            ['code' => 'IS', 'faculty' => 'FCAI', 'name' => 'Information Systems', 'phone' => '+20235674003', 'email' => 'is-dept@cu.edu.eg', 'office' => 'FCAI Building, Floor 2, Room 210', 'head' => 'Prof. Amr El-Masry'],
            ['code' => 'SE', 'faculty' => 'FCAI', 'name' => 'Software Engineering', 'phone' => '+20235674004', 'email' => 'se-dept@cu.edu.eg', 'office' => 'FCAI Building, Floor 4, Room 402', 'head' => 'Prof. Nadia Kamal'],
            ['code' => 'CE', 'faculty' => 'ENG', 'name' => 'Computer Engineering', 'phone' => '+20235674005', 'email' => 'ce-dept@cu.edu.eg', 'office' => 'Engineering Hall A, Room 112', 'head' => 'Prof. Yasser Mahmoud'],
            ['code' => 'EE', 'faculty' => 'ENG', 'name' => 'Electrical Power & Communications', 'phone' => '+20235674006', 'email' => 'ee-dept@cu.edu.eg', 'office' => 'Engineering Hall B, Room 105', 'head' => 'Prof. Tarek Abdelaziz'],
            ['code' => 'ME', 'faculty' => 'ENG', 'name' => 'Mechanical Design & Production', 'phone' => '+20235674007', 'email' => 'me-dept@cu.edu.eg', 'office' => 'Engineering Workshops, Room 101', 'head' => 'Prof. Hisham Farid'],
            ['code' => 'SURG', 'faculty' => 'MED', 'name' => 'General Surgery & Anatomy', 'phone' => '+20235674008', 'email' => 'surg-dept@cu.edu.eg', 'office' => 'Medical Sciences, Floor 1, Room 110', 'head' => 'Prof. Ahmed El-Gendy'],
            ['code' => 'PHARM', 'faculty' => 'MED', 'name' => 'Pharmacology & Clinical Medicine', 'phone' => '+20235674009', 'email' => 'pharm-dept@cu.edu.eg', 'office' => 'Medical Sciences, Floor 2, Room 208', 'head' => 'Prof. Salwa Reda'],
            ['code' => 'FIN', 'faculty' => 'BUS', 'name' => 'Finance & Investment', 'phone' => '+20235674010', 'email' => 'fin-dept@cu.edu.eg', 'office' => 'Business Wing, Floor 1, Room 104', 'head' => 'Prof. Laila Mansour'],
            ['code' => 'MGT', 'faculty' => 'BUS', 'name' => 'Business Administration', 'phone' => '+20235674011', 'email' => 'mgt-dept@cu.edu.eg', 'office' => 'Business Wing, Floor 2, Room 206', 'head' => 'Prof. Magdy Helmy'],
            ['code' => 'MATH', 'faculty' => 'SCI', 'name' => 'Mathematics & Applied Statistics', 'phone' => '+20235674012', 'email' => 'math-dept@cu.edu.eg', 'office' => 'Science Building, Floor 3, Room 315', 'head' => 'Prof. Karim Fouad'],
        ];
        $departments = [];
        foreach ($departmentsData as $d) {
            $departments[$d['code']] = Department::query()->updateOrCreate(
                ['institution_id' => $cu->id, 'code' => $d['code']],
                [
                    'faculty_id' => $faculties[$d['faculty']]->id,
                    'name' => $d['name'],
                    'phone' => $d['phone'],
                    'email' => $d['email'],
                    'office_location' => $d['office'],
                    'head_name' => $d['head'],
                    'is_active' => true,
                ]
            );
        }
        $anuDept = Department::query()->updateOrCreate(
            ['institution_id' => $anu->id, 'code' => 'DS'],
            ['faculty_id' => $anuFaculty->id, 'name' => 'Data Science', 'is_active' => true]
        );

        // 5. Programs (10 across degree types)
        $programsData = [
            ['code' => 'BSC-CS', 'dept' => 'CS', 'name' => 'B.Sc. Computer Science', 'degree_type' => 'bachelor', 'credits' => '132.00'],
            ['code' => 'BSC-AI', 'dept' => 'AI', 'name' => 'B.Sc. Artificial Intelligence', 'degree_type' => 'bachelor', 'credits' => '136.00'],
            ['code' => 'BSC-IS', 'dept' => 'IS', 'name' => 'B.Sc. Information Systems', 'degree_type' => 'bachelor', 'credits' => '132.00'],
            ['code' => 'BSC-SE', 'dept' => 'SE', 'name' => 'B.Sc. Software Engineering', 'degree_type' => 'bachelor', 'credits' => '140.00'],
            ['code' => 'BSC-CE', 'dept' => 'CE', 'name' => 'B.Eng. Computer Engineering', 'degree_type' => 'bachelor', 'credits' => '160.00'],
            ['code' => 'BSC-EE', 'dept' => 'EE', 'name' => 'B.Eng. Electrical Engineering', 'degree_type' => 'bachelor', 'credits' => '160.00'],
            ['code' => 'MBBCH', 'dept' => 'SURG', 'name' => 'Bachelor of Medicine & Surgery', 'degree_type' => 'bachelor', 'credits' => '210.00'],
            ['code' => 'BBA-FIN', 'dept' => 'FIN', 'name' => 'B.B.A. Finance & Banking', 'degree_type' => 'bachelor', 'credits' => '128.00'],
            ['code' => 'MSC-CS', 'dept' => 'CS', 'name' => 'M.Sc. Computer Science', 'degree_type' => 'master', 'credits' => '36.00'],
            ['code' => 'PHD-AI', 'dept' => 'AI', 'name' => 'Ph.D. Machine Learning & AI', 'degree_type' => 'phd', 'credits' => '48.00'],
        ];
        $programs = [];
        foreach ($programsData as $p) {
            $programs[$p['code']] = Program::query()->updateOrCreate(
                ['institution_id' => $cu->id, 'code' => $p['code']],
                [
                    'department_id' => $departments[$p['dept']]->id,
                    'name' => $p['name'],
                    'degree_type' => $p['degree_type'],
                    'total_credits' => $p['credits'],
                    'is_active' => true,
                ]
            );
        }

        // 6. Academic Levels & Cohorts
        $levelsData = [
            ['code' => 'L1', 'name' => 'Level 1 (Freshman)', 'sort_order' => 1],
            ['code' => 'L2', 'name' => 'Level 2 (Sophomore)', 'sort_order' => 2],
            ['code' => 'L3', 'name' => 'Level 3 (Junior)', 'sort_order' => 3],
            ['code' => 'L4', 'name' => 'Level 4 (Senior)', 'sort_order' => 4],
            ['code' => 'PG', 'name' => 'Postgraduate', 'sort_order' => 5],
        ];
        foreach ($levelsData as $lv) {
            AcademicLevel::query()->updateOrCreate(
                ['institution_id' => $cu->id, 'code' => $lv['code']],
                ['name' => $lv['name'], 'sort_order' => $lv['sort_order']]
            );
        }

        $cohortsData = [
            ['program' => 'BSC-CS', 'name' => 'CS Class of 2027', 'entry_year' => 2023],
            ['program' => 'BSC-CS', 'name' => 'CS Class of 2028', 'entry_year' => 2024],
            ['program' => 'BSC-CS', 'name' => 'CS Class of 2029', 'entry_year' => 2025],
            ['program' => 'BSC-CS', 'name' => 'CS Class of 2030', 'entry_year' => 2026],
            ['program' => 'BSC-AI', 'name' => 'AI Class of 2029', 'entry_year' => 2025],
            ['program' => 'BSC-CE', 'name' => 'CE Class of 2028', 'entry_year' => 2024],
            ['program' => 'BBA-FIN', 'name' => 'Finance Class of 2028', 'entry_year' => 2024],
            ['program' => 'MSC-CS', 'name' => 'M.Sc. CS Cohort 2026', 'entry_year' => 2026],
        ];
        foreach ($cohortsData as $c) {
            AcademicCohort::query()->firstOrCreate(
                ['institution_id' => $cu->id, 'program_id' => $programs[$c['program']]->id, 'entry_year' => $c['entry_year']],
                ['name' => $c['name']]
            );
        }

        // 7. Academic Years & Terms
        $y24 = AcademicYear::query()->updateOrCreate(
            ['institution_id' => $cu->id, 'name' => '2024-2025'],
            ['starts_on' => '2024-09-01', 'ends_on' => '2025-06-30', 'is_current' => false]
        );
        $y25 = AcademicYear::query()->updateOrCreate(
            ['institution_id' => $cu->id, 'name' => '2025-2026'],
            ['starts_on' => '2025-09-01', 'ends_on' => '2026-06-30', 'is_current' => false]
        );
        $y26 = AcademicYear::query()->updateOrCreate(
            ['institution_id' => $cu->id, 'name' => '2026-2027'],
            ['starts_on' => '2026-09-01', 'ends_on' => '2027-06-30', 'is_current' => true]
        );

        $termsData = [
            ['code' => 'FALL24', 'year' => $y24, 'name' => 'Fall 2024', 'start' => '2024-09-01', 'end' => '2025-01-15', 'current' => false],
            ['code' => 'SPRING25', 'year' => $y24, 'name' => 'Spring 2025', 'start' => '2025-02-01', 'end' => '2025-06-20', 'current' => false],
            ['code' => 'FALL25', 'year' => $y25, 'name' => 'Fall 2025', 'start' => '2025-09-01', 'end' => '2026-01-15', 'current' => false],
            ['code' => 'SPRING26', 'year' => $y25, 'name' => 'Spring 2026', 'start' => '2026-02-01', 'end' => '2026-06-20', 'current' => false],
            ['code' => 'FALL26', 'year' => $y26, 'name' => 'Fall 2026', 'start' => '2026-09-01', 'end' => '2027-01-15', 'current' => true],
        ];
        foreach ($termsData as $t) {
            Term::query()->updateOrCreate(
                ['institution_id' => $cu->id, 'code' => $t['code']],
                [
                    'academic_year_id' => $t['year']->id,
                    'name' => $t['name'],
                    'starts_on' => $t['start'],
                    'ends_on' => $t['end'],
                    'registration_starts_at' => $t['start'].' 08:00:00',
                    'registration_ends_at' => date('Y-m-d', strtotime($t['start'].' +21 days')).' 23:59:59',
                    'add_drop_ends_at' => date('Y-m-d', strtotime($t['start'].' +28 days')).' 23:59:59',
                    'is_current' => $t['current'],
                ]
            );
        }

        // 8. Rooms (18 varied rooms across campuses & room_types)
        $roomsData = [
            ['code' => 'HALL-101', 'campus' => $mainCampus->id, 'building' => 'Main Building', 'cap' => 150, 'type' => 'lecture_hall'],
            ['code' => 'HALL-102', 'campus' => $mainCampus->id, 'building' => 'Main Building', 'cap' => 120, 'type' => 'lecture_hall'],
            ['code' => 'AUD-01', 'campus' => $mainCampus->id, 'building' => 'Grand Auditorium', 'cap' => 300, 'type' => 'auditorium'],
            ['code' => 'FCAI-L1', 'campus' => $mainCampus->id, 'building' => 'FCAI Building', 'cap' => 45, 'type' => 'lab'],
            ['code' => 'FCAI-L2', 'campus' => $mainCampus->id, 'building' => 'FCAI Building', 'cap' => 40, 'type' => 'lab'],
            ['code' => 'FCAI-L3', 'campus' => $mainCampus->id, 'building' => 'FCAI Building', 'cap' => 35, 'type' => 'lab'],
            ['code' => 'FCAI-R201', 'campus' => $mainCampus->id, 'building' => 'FCAI Building', 'cap' => 80, 'type' => 'classroom'],
            ['code' => 'FCAI-R202', 'campus' => $mainCampus->id, 'building' => 'FCAI Building', 'cap' => 80, 'type' => 'classroom'],
            ['code' => 'FCAI-SEM1', 'campus' => $mainCampus->id, 'building' => 'FCAI Building', 'cap' => 25, 'type' => 'seminar_room'],
            ['code' => 'ENG-H1', 'campus' => $mainCampus->id, 'building' => 'Engineering Hall A', 'cap' => 180, 'type' => 'lecture_hall'],
            ['code' => 'ENG-H2', 'campus' => $mainCampus->id, 'building' => 'Engineering Hall A', 'cap' => 140, 'type' => 'lecture_hall'],
            ['code' => 'ENG-LAB1', 'campus' => $mainCampus->id, 'building' => 'Engineering Labs', 'cap' => 36, 'type' => 'lab'],
            ['code' => 'ENG-LAB2', 'campus' => $mainCampus->id, 'building' => 'Engineering Labs', 'cap' => 36, 'type' => 'lab'],
            ['code' => 'ZYD-A101', 'campus' => $zayedCampus->id, 'building' => 'Business Wing', 'cap' => 90, 'type' => 'classroom'],
            ['code' => 'ZYD-A102', 'campus' => $zayedCampus->id, 'building' => 'Business Wing', 'cap' => 90, 'type' => 'classroom'],
            ['code' => 'ZYD-TRD', 'campus' => $zayedCampus->id, 'building' => 'Trading Simulation Center', 'cap' => 30, 'type' => 'lab'],
            ['code' => 'KSR-ANAT', 'campus' => $kasrCampus->id, 'building' => 'Medical Sciences', 'cap' => 100, 'type' => 'lab'],
            ['code' => 'KSR-H1', 'campus' => $kasrCampus->id, 'building' => 'Medical Amphitheater', 'cap' => 220, 'type' => 'lecture_hall'],
        ];
        foreach ($roomsData as $r) {
            Room::query()->updateOrCreate(
                ['institution_id' => $cu->id, 'code' => $r['code']],
                [
                    'campus_id' => $r['campus'],
                    'building' => $r['building'],
                    'capacity' => $r['cap'],
                    'room_type' => $r['type'],
                    'is_active' => true,
                ]
            );
        }

        // 9. Staff, Leadership, Instructors & Admins (covering all 13 roles)
        $roles = Role::query()->get()->keyBy('slug');

        $staffAccounts = [
            ['email' => 'superadmin@campushub.edu', 'name' => 'Eng. Tarek El-Masry', 'name_ar' => 'م. طارق المصري', 'role' => 'super_admin', 'scope' => 'global', 'scope_id' => null, 'emp_no' => 'EMP-0001', 'title' => 'Platform Super Administrator', 'locale' => 'en'],
            ['email' => 'admin@cu.edu.eg', 'name' => 'Dr. Khaled Mansour', 'name_ar' => 'د. خالد منصور', 'role' => 'university_admin', 'scope' => 'institution', 'scope_id' => $cu->id, 'emp_no' => 'EMP-0002', 'title' => 'University President / Admin', 'locale' => 'ar'],
            ['email' => 'campusadmin@cu.edu.eg', 'name' => 'Hossam Abdelrahman', 'name_ar' => 'حسام عبد الرحمن', 'role' => 'campus_admin', 'scope' => 'campus', 'scope_id' => $mainCampus->id, 'emp_no' => 'EMP-0003', 'title' => 'Main Campus Director', 'locale' => 'ar'],
            ['email' => 'fcai-dean@cu.edu.eg', 'name' => 'Prof. Mona El-Shenawy', 'name_ar' => 'أ.د منى الشناوي', 'role' => 'faculty_admin', 'scope' => 'faculty', 'scope_id' => $faculties['FCAI']->id, 'emp_no' => 'EMP-0004', 'title' => 'Dean of FCAI', 'locale' => 'ar'],
            ['email' => 'eng-dean@cu.edu.eg', 'name' => 'Prof. Adel Fawzy', 'name_ar' => 'أ.د عادل فوزي', 'role' => 'faculty_admin', 'scope' => 'faculty', 'scope_id' => $faculties['ENG']->id, 'emp_no' => 'EMP-0005', 'title' => 'Dean of Engineering', 'locale' => 'en'],
            ['email' => 'cs-head@cu.edu.eg', 'name' => 'Prof. Sherif Nabil', 'name_ar' => 'أ.د شريف نبيل', 'role' => 'department_head', 'scope' => 'department', 'scope_id' => $departments['CS']->id, 'emp_no' => 'EMP-0006', 'title' => 'Head of Computer Science', 'locale' => 'en'],
            ['email' => 'ai-head@cu.edu.eg', 'name' => 'Prof. Dina Soliman', 'name_ar' => 'أ.د دينا سليمان', 'role' => 'department_head', 'scope' => 'department', 'scope_id' => $departments['AI']->id, 'emp_no' => 'EMP-0007', 'title' => 'Head of Artificial Intelligence', 'locale' => 'ar'],
            ['email' => 'instructor@cu.edu.eg', 'name' => 'Dr. Sara Hassan', 'name_ar' => 'د. سارة حسن', 'role' => 'instructor', 'scope' => 'institution', 'scope_id' => $cu->id, 'emp_no' => 'EMP-1001', 'title' => 'Associate Professor of CS', 'locale' => 'en'],
            ['email' => 'dr.omar.ai@cu.edu.eg', 'name' => 'Dr. Omar Youssef', 'name_ar' => 'د. عمر يوسف', 'role' => 'instructor', 'scope' => 'institution', 'scope_id' => $cu->id, 'emp_no' => 'EMP-1002', 'title' => 'Assistant Professor of AI', 'locale' => 'ar'],
            ['email' => 'dr.nadia.se@cu.edu.eg', 'name' => 'Dr. Nadia Kamal', 'name_ar' => 'د. نادية كمال', 'role' => 'instructor', 'scope' => 'institution', 'scope_id' => $cu->id, 'emp_no' => 'EMP-1003', 'title' => 'Associate Professor of SE', 'locale' => 'en'],
            ['email' => 'dr.yasser.eng@cu.edu.eg', 'name' => 'Dr. Yasser Mahmoud', 'name_ar' => 'د. ياسر محمود', 'role' => 'instructor', 'scope' => 'institution', 'scope_id' => $cu->id, 'emp_no' => 'EMP-1004', 'title' => 'Professor of Computer Engineering', 'locale' => 'ar'],
            ['email' => 'dr.laila.fin@cu.edu.eg', 'name' => 'Dr. Laila Mansour', 'name_ar' => 'د. ليلى منصور', 'role' => 'instructor', 'scope' => 'institution', 'scope_id' => $cu->id, 'emp_no' => 'EMP-1005', 'title' => 'Associate Professor of Finance', 'locale' => 'en'],
            ['email' => 'dr.karim.math@cu.edu.eg', 'name' => 'Dr. Karim Fouad', 'name_ar' => 'د. كريم فؤاد', 'role' => 'instructor', 'scope' => 'institution', 'scope_id' => $cu->id, 'emp_no' => 'EMP-1006', 'title' => 'Lecturer of Mathematics', 'locale' => 'ar'],
            ['email' => 'ta.mostafa@cu.edu.eg', 'name' => 'Eng. Mostafa Adel', 'name_ar' => 'م. مصطفى عادل', 'role' => 'teaching_assistant', 'scope' => 'institution', 'scope_id' => $cu->id, 'emp_no' => 'EMP-2001', 'title' => 'Teaching Assistant (CS)', 'locale' => 'ar'],
            ['email' => 'ta.rana@cu.edu.eg', 'name' => 'Eng. Rana Magdy', 'name_ar' => 'م. رنا مجدي', 'role' => 'teaching_assistant', 'scope' => 'institution', 'scope_id' => $cu->id, 'emp_no' => 'EMP-2002', 'title' => 'Teaching Assistant (AI)', 'locale' => 'en'],
            ['email' => 'ta.ziad@cu.edu.eg', 'name' => 'Eng. Ziad Tamer', 'name_ar' => 'م. زياد تامر', 'role' => 'teaching_assistant', 'scope' => 'institution', 'scope_id' => $cu->id, 'emp_no' => 'EMP-2003', 'title' => 'Teaching Assistant (ENG)', 'locale' => 'ar'],
            ['email' => 'advisor.hany@cu.edu.eg', 'name' => 'Dr. Hany Ibrahim', 'name_ar' => 'د. هاني إبراهيم', 'role' => 'academic_advisor', 'scope' => 'department', 'scope_id' => $departments['CS']->id, 'emp_no' => 'EMP-3001', 'title' => 'Senior Academic Advisor', 'locale' => 'ar'],
            ['email' => 'advisor.reem@cu.edu.eg', 'name' => 'Dr. Reem El-Sayed', 'name_ar' => 'د. ريم السيد', 'role' => 'academic_advisor', 'scope' => 'department', 'scope_id' => $departments['AI']->id, 'emp_no' => 'EMP-3002', 'title' => 'Academic Advisor (AI)', 'locale' => 'en'],
            ['email' => 'registrar@cu.edu.eg', 'name' => 'Samira El-Gamal', 'name_ar' => 'سميرة الجمل', 'role' => 'registrar', 'scope' => 'institution', 'scope_id' => $cu->id, 'emp_no' => 'EMP-4001', 'title' => 'University Registrar', 'locale' => 'ar'],
            ['email' => 'finance@cu.edu.eg', 'name' => 'Wael El-Shazly', 'name_ar' => 'وائل الشاذلي', 'role' => 'finance_officer', 'scope' => 'institution', 'scope_id' => $cu->id, 'emp_no' => 'EMP-5001', 'title' => 'Chief Finance Officer', 'locale' => 'ar'],
            ['email' => 'affairs@cu.edu.eg', 'name' => 'Noha El-Banna', 'name_ar' => 'نهى البنا', 'role' => 'student_affairs_staff', 'scope' => 'campus', 'scope_id' => $mainCampus->id, 'emp_no' => 'EMP-6001', 'title' => 'Student Affairs Specialist', 'locale' => 'ar'],
            ['email' => 'support@cu.edu.eg', 'name' => 'Amr El-Kholy', 'name_ar' => 'عمرو الخولي', 'role' => 'support_agent', 'scope' => 'institution', 'scope_id' => $cu->id, 'emp_no' => 'EMP-7001', 'title' => 'IT & Student Support Lead', 'locale' => 'en'],
        ];

        foreach ($staffAccounts as $idx => $s) {
            $user = User::query()->updateOrCreate(
                ['email' => $s['email']],
                [
                    'institution_id' => $cu->id,
                    'user_code' => sprintf('26%04d', 9001 + $idx),
                    'name' => $s['name'],
                    'name_ar' => $s['name_ar'],
                    'phone' => sprintf('+20100%07d', 1000000 + $idx),
                    'password' => $passwordHash,
                    'status' => 'active',
                    'last_login_at' => now()->subHours($idx + 1),
                ]
            );

            Profile::query()->updateOrCreate(
                ['user_id' => $user->id],
                [
                    'preferred_locale' => $s['locale'],
                    'timezone' => 'Africa/Cairo',
                    'bio' => "{$s['title']} at Cairo University.",
                    'privacy_settings' => ['show_email' => true, 'show_phone' => false],
                ]
            );

            Employee::query()->updateOrCreate(
                ['institution_id' => $cu->id, 'employee_number' => $s['emp_no']],
                ['user_id' => $user->id, 'title' => $s['title'], 'status' => 'active']
            );

            if (isset($roles[$s['role']])) {
                UserRoleAssignment::query()->updateOrCreate(
                    [
                        'user_id' => $user->id,
                        'role_id' => $roles[$s['role']]->id,
                        'institution_id' => $cu->id,
                        'scope_type' => $s['scope'],
                        'scope_id' => $s['scope_id'],
                    ],
                    ['is_active' => true]
                );
            }
        }

        // Give instructor@cu.edu.eg an academic_advisor secondary role too for multi-role testing
        $primaryInstructor = User::query()->where('email', 'instructor@cu.edu.eg')->first();
        if ($primaryInstructor && isset($roles['academic_advisor'])) {
            UserRoleAssignment::query()->updateOrCreate(
                [
                    'user_id' => $primaryInstructor->id,
                    'role_id' => $roles['academic_advisor']->id,
                    'institution_id' => $cu->id,
                    'scope_type' => 'department',
                    'scope_id' => $departments['CS']->id,
                ],
                ['is_active' => true]
            );
        }

        // 10. 30 Diverse Students in CU (mix of locales, statuses, 2FA, bios)
        $studentProfiles = [
            ['email' => 'youesfabuaysa.dev@gmail.com', 'name' => 'Omar Ahmed', 'name_ar' => 'عمر أحمد', 'num' => '20260001', 'status' => 'active', 'locale' => 'ar', 'bio' => 'CS senior building Campus Hub mobile client.'],
            ['email' => 'student01@cu.edu.eg', 'name' => 'Mariam Tarek', 'name_ar' => 'مريم طارق', 'num' => '20260002', 'status' => 'active', 'locale' => 'en', 'bio' => 'AI enthusiast & robotics team lead.'],
            ['email' => 'student02@cu.edu.eg', 'name' => 'Youssef Khaled', 'name_ar' => 'يوسف خالد', 'num' => '20260003', 'status' => 'active', 'locale' => 'ar', 'bio' => 'Competitive programmer & ICPC finalist.'],
            ['email' => 'student03@cu.edu.eg', 'name' => 'Salma Mohamed', 'name_ar' => 'سلمى محمد', 'num' => '20260004', 'status' => 'active', 'locale' => 'ar', 'bio' => 'Software engineering junior.'],
            ['email' => 'student04@cu.edu.eg', 'name' => 'Abdelrahman Ali', 'name_ar' => 'عبد الرحمن علي', 'num' => '20260005', 'status' => 'active', 'locale' => 'en', 'bio' => 'Cloud & distributed systems learner.'],
            ['email' => 'student05@cu.edu.eg', 'name' => 'Hana Mostafa', 'name_ar' => 'هنا مصطفى', 'num' => '20260006', 'status' => 'active', 'locale' => 'ar', 'bio' => 'UI/UX and Flutter mobile developer.'],
            ['email' => 'student06@cu.edu.eg', 'name' => 'Zeyad Hesham', 'name_ar' => 'زياد هشام', 'num' => '20260007', 'status' => 'active', 'locale' => 'en', 'bio' => 'Embedded systems & FPGA researcher.'],
            ['email' => 'student07@cu.edu.eg', 'name' => 'Nourhan Samir', 'name_ar' => 'نورهان سمير', 'num' => '20260008', 'status' => 'active', 'locale' => 'ar', 'bio' => 'Data science and NLP research assistant.'],
            ['email' => 'student08@cu.edu.eg', 'name' => 'Seif El-Din Amr', 'name_ar' => 'سيف الدين عمرو', 'num' => '20260009', 'status' => 'active', 'locale' => 'en', 'bio' => 'Computer engineering sophomore.'],
            ['email' => 'student09@cu.edu.eg', 'name' => 'Yasmin Gamal', 'name_ar' => 'ياسمين جمال', 'num' => '20260010', 'status' => 'active', 'locale' => 'ar', 'bio' => 'Finance & FinTech undergraduate.'],
            ['email' => 'student10@cu.edu.eg', 'name' => 'Ahmed Ashraf', 'name_ar' => 'أحمد أشرف', 'num' => '20260011', 'status' => 'active', 'locale' => 'ar', 'bio' => 'IEEE student branch volunteer.'],
            ['email' => 'student11@cu.edu.eg', 'name' => 'Farida Walid', 'name_ar' => 'فريدة وليد', 'num' => '20260012', 'status' => 'active', 'locale' => 'en', 'bio' => 'Cybersecurity CTF player.'],
            ['email' => 'student12@cu.edu.eg', 'name' => 'Kareem Essam', 'name_ar' => 'كريم عصام', 'num' => '20260013', 'status' => 'active', 'locale' => 'ar', 'bio' => 'Android Kotlin & Jetpack Compose developer.'],
            ['email' => 'student13@cu.edu.eg', 'name' => 'Menna Allah Magdy', 'name_ar' => 'منة الله مجدي', 'num' => '20260014', 'status' => 'active', 'locale' => 'ar', 'bio' => 'Biomedical informatics student.'],
            ['email' => 'student14@cu.edu.eg', 'name' => 'Ali Reda', 'name_ar' => 'علي رضا', 'num' => '20260015', 'status' => 'active', 'locale' => 'en', 'bio' => 'Mathematics & cryptography major.'],
            ['email' => 'student15@cu.edu.eg', 'name' => 'Jana Sherif', 'name_ar' => 'جنى شريف', 'num' => '20260016', 'status' => 'active', 'locale' => 'en', 'bio' => 'Entrepreneurship club co-founder.'],
            ['email' => 'student16@cu.edu.eg', 'name' => 'Mahmoud Hassan', 'name_ar' => 'محمود حسن', 'num' => '20260017', 'status' => 'active', 'locale' => 'ar', 'bio' => 'Electrical power engineering student.'],
            ['email' => 'student17@cu.edu.eg', 'name' => 'Habiba Ayman', 'name_ar' => 'حبيبة أيمن', 'num' => '20260018', 'status' => 'active', 'locale' => 'ar', 'bio' => 'Information systems honor student.'],
            ['email' => 'student18@cu.edu.eg', 'name' => 'Basel Hossam', 'name_ar' => 'باسل حسام', 'num' => '20260019', 'status' => 'active', 'locale' => 'en', 'bio' => 'Backend Laravel & Go enthusiast.'],
            ['email' => 'student19@cu.edu.eg', 'name' => 'Aya Osama', 'name_ar' => 'آية أسامة', 'num' => '20260020', 'status' => 'active', 'locale' => 'ar', 'bio' => 'Medical sciences third-year student.'],
            ['email' => 'student20@cu.edu.eg', 'name' => 'Adam Hatem', 'name_ar' => 'آدم حاتم', 'num' => '20260021', 'status' => 'active', 'locale' => 'en', 'bio' => 'AI computer vision student.'],
            ['email' => 'student21@cu.edu.eg', 'name' => 'Lina Wael', 'name_ar' => 'لينا وائل', 'num' => '20260022', 'status' => 'active', 'locale' => 'en', 'bio' => 'Product design & accessibility advocate.'],
            ['email' => 'student22@cu.edu.eg', 'name' => 'Mazen Nader', 'name_ar' => 'مازن نادر', 'num' => '20260023', 'status' => 'active', 'locale' => 'ar', 'bio' => 'Open source contributor.'],
            ['email' => 'student23@cu.edu.eg', 'name' => 'Rana Emad', 'name_ar' => 'رنا عماد', 'num' => '20260024', 'status' => 'active', 'locale' => 'ar', 'bio' => 'Business analytics major.'],
            ['email' => 'student24@cu.edu.eg', 'name' => 'Tamer Fawzy', 'name_ar' => 'تامر فوزي', 'num' => '20260025', 'status' => 'active', 'locale' => 'en', 'bio' => 'Software testing & QA automation.'],
            ['email' => 'student25@cu.edu.eg', 'name' => 'Dalia Samir', 'name_ar' => 'داليا سمير', 'num' => '20260026', 'status' => 'active', 'locale' => 'ar', 'bio' => 'Database internals student.'],
            ['email' => 'student26@cu.edu.eg', 'name' => 'Islam Sabry', 'name_ar' => 'إسلام صبري', 'num' => '20260027', 'status' => 'active', 'locale' => 'ar', 'bio' => 'Networking & SDN student.'],
            ['email' => 'student27@cu.edu.eg', 'name' => 'Malak Yasser', 'name_ar' => 'ملك ياسر', 'num' => '20260028', 'status' => 'active', 'locale' => 'en', 'bio' => 'Music & Arts society member.'],
            ['email' => 'student28@cu.edu.eg', 'name' => 'Suspended Student', 'name_ar' => 'طالب موقوف', 'num' => '20260029', 'status' => 'suspended', 'locale' => 'ar', 'bio' => 'Account suspended for auth rejection testing.'],
            ['email' => 'student29@cu.edu.eg', 'name' => 'Inactive Student', 'name_ar' => 'طالب غير نشط', 'num' => '20260030', 'status' => 'inactive', 'locale' => 'en', 'bio' => 'Account inactive for auth rejection testing.'],
        ];

        $studRole = $roles['student'] ?? null;
        $defaultAdvisorEmpId = Employee::query()->where('institution_id', $cu->id)->where('employee_number', 'EMP-3001')->value('id');
        $csProgram = $programs['BSC-CS'] ?? null;
        $aiProgram = $programs['BSC-AI'] ?? null;
        foreach ($studentProfiles as $idx => $st) {
            $user = User::query()->updateOrCreate(
                ['email' => $st['email']],
                [
                    'institution_id' => $cu->id,
                    'user_code' => sprintf('26%04d', $idx + 1),
                    'name' => $st['name'],
                    'name_ar' => $st['name_ar'],
                    'phone' => sprintf('+20111%07d', 2000000 + $idx),
                    'password' => $passwordHash,
                    'status' => $st['status'],
                    'two_factor_enabled' => $idx === 1,
                    'two_factor_secret' => $idx === 1 ? 'JBSWY3DPEHPK3PXP' : null,
                    'last_login_at' => $st['status'] === 'active' ? now()->subMinutes(($idx + 1) * 15) : null,
                ]
            );

            Profile::query()->updateOrCreate(
                ['user_id' => $user->id],
                [
                    'preferred_locale' => $st['locale'],
                    'timezone' => 'Africa/Cairo',
                    'bio' => $st['bio'],
                    'privacy_settings' => [
                        'show_email' => $idx % 2 === 0,
                        'show_phone' => false,
                        'allow_direct_messages' => true,
                    ],
                ]
            );

            $assignedProgram = ($idx % 3 === 1 && $aiProgram) ? $aiProgram : $csProgram;
            $assignedDeptId = $assignedProgram?->department_id ?? $departments['CS']->id;
            $levelNum = ($idx % 4) + 1;
            $levelLabel = match ($levelNum) {
                1 => 'Level 1 (Freshman)',
                2 => 'Level 2 (Sophomore)',
                3 => 'Level 3 (Junior)',
                default => 'Level 4 (Senior)',
            };

            Student::query()->updateOrCreate(
                ['institution_id' => $cu->id, 'student_number' => $st['num']],
                [
                    'user_id' => $user->id,
                    'department_id' => $assignedDeptId,
                    'program_id' => $assignedProgram?->id,
                    'advisor_employee_id' => $defaultAdvisorEmpId,
                    'academic_level' => $idx === 0 ? 'Level 4 (Senior)' : $levelLabel,
                    'total_required_credits' => $assignedProgram?->total_credits ?? 132.00,
                    'status' => $st['status'] === 'active' ? 'active' : 'suspended',
                ]
            );

            if ($studRole) {
                UserRoleAssignment::query()->updateOrCreate(
                    [
                        'user_id' => $user->id,
                        'role_id' => $studRole->id,
                        'institution_id' => $cu->id,
                        'scope_type' => 'institution',
                        'scope_id' => $cu->id,
                    ],
                    ['is_active' => true]
                );
            }

            // Register push devices for active users across android, ios, web
            if ($idx < 15) {
                $platforms = ['android', 'ios', 'web'];
                $platform = $platforms[$idx % 3];
                $device = UserDevice::query()->updateOrCreate(
                    ['user_id' => $user->id, 'device_uuid' => sprintf('cu-device-%03d', $idx + 1)],
                    [
                        'platform' => $platform,
                        'push_token' => "fcm_demo_token_{$platform}_".($idx + 1),
                        'is_active' => true,
                        'last_seen_at' => now()->subMinutes($idx * 10),
                    ]
                );

                // Seed active refresh token sessions & login audit trail for top users
                if ($idx < 5) {
                    $jti = sprintf('01SEEDREFRESH%013d', $idx + 1);
                    DB::table('refresh_tokens')->updateOrInsert(
                        ['jti' => $jti],
                        [
                            'user_id' => $user->id,
                            'family_id' => sprintf('01SEEDFAMILY%014d', $idx + 1),
                            'token_hash' => hash('sha256', "seed_refresh_secret_{$idx}"),
                            'device_id' => $device->id,
                            'ip_address' => '10.0.2.'.($idx + 10),
                            'last_used_at' => null,
                            'revoked_at' => null,
                            'expires_at' => now()->addDays(14),
                            'created_at' => now(),
                            'updated_at' => now(),
                        ]
                    );
                }
            }

            DB::table('login_audits')->updateOrInsert(
                ['institution_id' => $cu->id, 'email' => $st['email'], 'event_type' => $st['status'] === 'active' ? 'login_success' : 'login_blocked_inactive'],
                [
                    'user_id' => $user->id,
                    'ip_address' => '197.45.12.'.(10 + $idx),
                    'user_agent' => $idx % 2 === 0 ? 'CampusHubAndroid/1.4.0 (Android 15)' : 'CampusHubIOS/1.4.0 (iOS 18.1)',
                    'occurred_at' => now()->subHours($idx + 1),
                ]
            );
        }

        // Seed a failed login audit sample
        DB::table('login_audits')->updateOrInsert(
            ['institution_id' => $cu->id, 'email' => 'youesfabuaysa.dev@gmail.com', 'event_type' => 'login_failed'],
            [
                'user_id' => User::query()->where('email', 'youesfabuaysa.dev@gmail.com')->value('id'),
                'ip_address' => '41.33.100.55',
                'user_agent' => 'PostmanRuntime/7.40.0',
                'occurred_at' => now()->subDays(1),
            ]
        );

        // 11. Secondary Tenant Users (ANU — for cross-institution 404 isolation verification)
        $anuUsers = [
            ['email' => 'admin@anu.edu.eg', 'name' => 'Dr. Tarek ANU Admin', 'role' => 'university_admin', 'is_student' => false, 'num' => 'ANU-EMP-1'],
            ['email' => 'instructor@anu.edu.eg', 'name' => 'Dr. Heba ANU Instructor', 'role' => 'instructor', 'is_student' => false, 'num' => 'ANU-EMP-2'],
            ['email' => 'student@anu.edu.eg', 'name' => 'Hassan ANU Student', 'role' => 'student', 'is_student' => true, 'num' => 'ANU-202601'],
        ];
        foreach ($anuUsers as $idx => $au) {
            $u = User::query()->updateOrCreate(
                ['email' => $au['email']],
                [
                    'institution_id' => $anu->id,
                    'user_code' => sprintf('26%04d', 8001 + $idx),
                    'name' => $au['name'],
                    'password' => $passwordHash,
                    'status' => 'active',
                ]
            );
            Profile::query()->updateOrCreate(['user_id' => $u->id], ['preferred_locale' => 'en', 'timezone' => 'Africa/Cairo']);
            if ($au['is_student']) {
                Student::query()->updateOrCreate(['institution_id' => $anu->id, 'student_number' => $au['num']], ['user_id' => $u->id, 'status' => 'active']);
            } else {
                Employee::query()->updateOrCreate(['institution_id' => $anu->id, 'employee_number' => $au['num']], ['user_id' => $u->id, 'title' => 'ANU Faculty', 'status' => 'active']);
            }
            if (isset($roles[$au['role']])) {
                UserRoleAssignment::query()->updateOrCreate(
                    ['user_id' => $u->id, 'role_id' => $roles[$au['role']]->id, 'institution_id' => $anu->id, 'scope_type' => 'institution', 'scope_id' => $anu->id],
                    ['is_active' => true]
                );
            }
        }
        unset($anuDept);
    }
}
