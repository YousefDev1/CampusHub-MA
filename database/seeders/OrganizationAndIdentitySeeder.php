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

        // 1. Single University: Al-Saleheya Al-Gadida University (SGU)
        $sgu = Institution::query()->updateOrCreate(
            ['code' => 'SGU'],
            [
                'name' => 'Al-Saleheya Al-Gadida University',
                'status' => 'active',
                'timezone' => 'Africa/Cairo',
                'default_locale' => 'ar',
                'settings_json' => [
                    'max_term_credits' => 21,
                    'min_gpa_good_standing' => 2.0,
                    'attendance_warning_pct' => 15,
                    'attendance_deprivation_pct' => 25,
                    'website' => 'https://sgu.edu.eg',
                    'address' => 'Southern Zone, Block 8, Al-Salhiya Al-Jadida, Sharqia',
                ],
            ]
        );

        // 2. Campuses
        $mainCampus = Campus::query()->updateOrCreate(
            ['institution_id' => $sgu->id, 'code' => 'MAIN'],
            ['name' => 'SGU Main Campus (Al-Salhiya Al-Jadida)', 'timezone' => 'Africa/Cairo', 'status' => 'active']
        );
        $medCampus = Campus::query()->updateOrCreate(
            ['institution_id' => $sgu->id, 'code' => 'MED'],
            ['name' => 'SGU Medical & Dental Complex', 'timezone' => 'Africa/Cairo', 'status' => 'active']
        );

        // 3. Real SGU Faculties (from sgu.edu.eg)
        $facultiesData = [
            ['code' => 'FCI', 'name' => 'Faculty of Computers & Information', 'campus_id' => $mainCampus->id],
            ['code' => 'DENT', 'name' => 'Faculty of Dentistry', 'campus_id' => $medCampus->id],
            ['code' => 'PHARM', 'name' => 'Faculty of Pharmacy', 'campus_id' => $medCampus->id],
            ['code' => 'PT', 'name' => 'Faculty of Physical Therapy', 'campus_id' => $medCampus->id],
            ['code' => 'MIE', 'name' => 'Faculty of Management & International Economics', 'campus_id' => $mainCampus->id],
        ];
        $faculties = [];
        foreach ($facultiesData as $f) {
            $faculties[$f['code']] = Faculty::query()->updateOrCreate(
                ['institution_id' => $sgu->id, 'code' => $f['code']],
                ['campus_id' => $f['campus_id'], 'name' => $f['name'], 'is_active' => true]
            );
        }

        // 4. Departments (15 across all 5 SGU faculties)
        $departmentsData = [
            ['code' => 'CS', 'faculty' => 'FCI', 'name' => 'Computer Science', 'phone' => '+20553200101', 'email' => 'cs-dept@sgu.edu.eg', 'office' => 'FCI Building, Floor 2, Room 201', 'head' => 'Prof. Sherif Nabil'],
            ['code' => 'AI', 'faculty' => 'FCI', 'name' => 'Artificial Intelligence & Data Science', 'phone' => '+20553200102', 'email' => 'ai-dept@sgu.edu.eg', 'office' => 'FCI Building, Floor 3, Room 301', 'head' => 'Prof. Dina Soliman'],
            ['code' => 'IS', 'faculty' => 'FCI', 'name' => 'Information Systems', 'phone' => '+20553200103', 'email' => 'is-dept@sgu.edu.eg', 'office' => 'FCI Building, Floor 2, Room 210', 'head' => 'Prof. Amr El-Masry'],
            ['code' => 'SE', 'faculty' => 'FCI', 'name' => 'Software Engineering', 'phone' => '+20553200104', 'email' => 'se-dept@sgu.edu.eg', 'office' => 'FCI Building, Floor 4, Room 402', 'head' => 'Prof. Nadia Kamal'],
            ['code' => 'ORAL', 'faculty' => 'DENT', 'name' => 'Oral & Maxillofacial Surgery', 'phone' => '+20553200201', 'email' => 'oral-dept@sgu.edu.eg', 'office' => 'Dental Complex, Floor 1, Room 105', 'head' => 'Prof. Ahmed El-Gendy'],
            ['code' => 'REST', 'faculty' => 'DENT', 'name' => 'Restorative & Conservative Dentistry', 'phone' => '+20553200202', 'email' => 'rest-dept@sgu.edu.eg', 'office' => 'Dental Complex, Floor 2, Room 204', 'head' => 'Prof. Salwa Reda'],
            ['code' => 'ORTHO', 'faculty' => 'DENT', 'name' => 'Orthodontics & Pediatric Dentistry', 'phone' => '+20553200203', 'email' => 'ortho-dept@sgu.edu.eg', 'office' => 'Dental Complex, Floor 3, Room 302', 'head' => 'Prof. Tarek Abdelaziz'],
            ['code' => 'PHARMACY', 'faculty' => 'PHARM', 'name' => 'Pharmaceutics & Industrial Pharmacy', 'phone' => '+20553200301', 'email' => 'pharm-dept@sgu.edu.eg', 'office' => 'Pharmacy Building, Floor 1, Room 108', 'head' => 'Prof. Hisham Farid'],
            ['code' => 'CLINP', 'faculty' => 'PHARM', 'name' => 'Clinical Pharmacy & Pharmacology', 'phone' => '+20553200302', 'email' => 'clinpharm-dept@sgu.edu.eg', 'office' => 'Pharmacy Building, Floor 2, Room 206', 'head' => 'Prof. Mona El-Shenawy'],
            ['code' => 'PTORTH', 'faculty' => 'PT', 'name' => 'Musculoskeletal & Orthopedic Physical Therapy', 'phone' => '+20553200401', 'email' => 'pt-ortho@sgu.edu.eg', 'office' => 'PT Building, Floor 1, Room 102', 'head' => 'Prof. Yasser Mahmoud'],
            ['code' => 'PTNEUR', 'faculty' => 'PT', 'name' => 'Neuromuscular & Pediatric Physical Therapy', 'phone' => '+20553200402', 'email' => 'pt-neuro@sgu.edu.eg', 'office' => 'PT Building, Floor 2, Room 205', 'head' => 'Prof. Karim Fouad'],
            ['code' => 'ACC', 'faculty' => 'MIE', 'name' => 'Accounting & Auditing', 'phone' => '+20553200501', 'email' => 'acc-dept@sgu.edu.eg', 'office' => 'MIE Wing, Floor 1, Room 104', 'head' => 'Prof. Laila Mansour'],
            ['code' => 'MGT', 'faculty' => 'MIE', 'name' => 'International Management & Marketing', 'phone' => '+20553200502', 'email' => 'mgt-dept@sgu.edu.eg', 'office' => 'MIE Wing, Floor 2, Room 206', 'head' => 'Prof. Magdy Helmy'],
            ['code' => 'ECON', 'faculty' => 'MIE', 'name' => 'International Economics & Foreign Trade', 'phone' => '+20553200503', 'email' => 'econ-dept@sgu.edu.eg', 'office' => 'MIE Wing, Floor 2, Room 212', 'head' => 'Prof. Adel Fawzy'],
            ['code' => 'BIS', 'faculty' => 'MIE', 'name' => 'Business Information Systems', 'phone' => '+20553200504', 'email' => 'bis-dept@sgu.edu.eg', 'office' => 'MIE Wing, Floor 3, Room 304', 'head' => 'Prof. Hossam El-Din'],
        ];
        $departments = [];
        foreach ($departmentsData as $d) {
            $departments[$d['code']] = Department::query()->updateOrCreate(
                ['institution_id' => $sgu->id, 'code' => $d['code']],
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

        // 5. Programs (15 matching SGU faculties & degree types)
        $programsData = [
            ['code' => 'BSC-CS', 'dept' => 'CS', 'name' => 'B.Sc. Computer Science', 'degree_type' => 'bachelor', 'credits' => '136.00'],
            ['code' => 'BSC-AI', 'dept' => 'AI', 'name' => 'B.Sc. Artificial Intelligence', 'degree_type' => 'bachelor', 'credits' => '136.00'],
            ['code' => 'BSC-IS', 'dept' => 'IS', 'name' => 'B.Sc. Information Systems', 'degree_type' => 'bachelor', 'credits' => '136.00'],
            ['code' => 'BSC-SE', 'dept' => 'SE', 'name' => 'B.Sc. Software Engineering', 'degree_type' => 'bachelor', 'credits' => '140.00'],
            ['code' => 'BDS-DENT', 'dept' => 'ORAL', 'name' => 'Bachelor of Dental Surgery (BDS)', 'degree_type' => 'bachelor', 'credits' => '180.00'],
            ['code' => 'PHARMD', 'dept' => 'PHARMACY', 'name' => 'Doctor of Pharmacy (Pharm D)', 'degree_type' => 'bachelor', 'credits' => '175.00'],
            ['code' => 'PHARMD-C', 'dept' => 'CLINP', 'name' => 'Pharm D (Clinical Pharmacy)', 'degree_type' => 'bachelor', 'credits' => '178.00'],
            ['code' => 'BPT-PT', 'dept' => 'PTORTH', 'name' => 'Bachelor of Physical Therapy (BPT)', 'degree_type' => 'bachelor', 'credits' => '185.00'],
            ['code' => 'BBA-ACC', 'dept' => 'ACC', 'name' => 'B.Sc. Accounting (English/Arabic)', 'degree_type' => 'bachelor', 'credits' => '132.00'],
            ['code' => 'BBA-MGT', 'dept' => 'MGT', 'name' => 'B.Sc. International Management & Marketing', 'degree_type' => 'bachelor', 'credits' => '132.00'],
            ['code' => 'BBA-ECON', 'dept' => 'ECON', 'name' => 'B.Sc. International Economics & Foreign Trade', 'degree_type' => 'bachelor', 'credits' => '132.00'],
            ['code' => 'BBA-BIS', 'dept' => 'BIS', 'name' => 'B.Sc. Business Information Systems (BIS)', 'degree_type' => 'bachelor', 'credits' => '132.00'],
            ['code' => 'MSC-CS', 'dept' => 'CS', 'name' => 'M.Sc. Computer Science', 'degree_type' => 'master', 'credits' => '36.00'],
            ['code' => 'MSC-CLIN', 'dept' => 'CLINP', 'name' => 'M.Sc. Clinical Pharmacy', 'degree_type' => 'master', 'credits' => '40.00'],
            ['code' => 'PHD-AI', 'dept' => 'AI', 'name' => 'Ph.D. Artificial Intelligence', 'degree_type' => 'phd', 'credits' => '48.00'],
        ];
        $programs = [];
        foreach ($programsData as $p) {
            $programs[$p['code']] = Program::query()->updateOrCreate(
                ['institution_id' => $sgu->id, 'code' => $p['code']],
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
            ['code' => 'L5', 'name' => 'Level 5 (Internship / Clinical)', 'sort_order' => 5],
            ['code' => 'PG', 'name' => 'Postgraduate', 'sort_order' => 6],
        ];
        foreach ($levelsData as $lv) {
            AcademicLevel::query()->updateOrCreate(
                ['institution_id' => $sgu->id, 'code' => $lv['code']],
                ['name' => $lv['name'], 'sort_order' => $lv['sort_order']]
            );
        }

        foreach (['BSC-CS', 'BSC-AI', 'BDS-DENT', 'PHARMD', 'BPT-PT', 'BBA-BIS'] as $pCode) {
            foreach ([2023, 2024, 2025, 2026] as $year) {
                AcademicCohort::query()->firstOrCreate(
                    ['institution_id' => $sgu->id, 'program_id' => $programs[$pCode]->id, 'entry_year' => $year],
                    ['name' => "{$pCode} Class of " . ($year + 4)]
                );
            }
        }

        // 7. Academic Years & Terms
        $y24 = AcademicYear::query()->updateOrCreate(
            ['institution_id' => $sgu->id, 'name' => '2024-2025'],
            ['starts_on' => '2024-09-01', 'ends_on' => '2025-06-30', 'is_current' => false]
        );
        $y25 = AcademicYear::query()->updateOrCreate(
            ['institution_id' => $sgu->id, 'name' => '2025-2026'],
            ['starts_on' => '2025-09-01', 'ends_on' => '2026-06-30', 'is_current' => false]
        );
        $y26 = AcademicYear::query()->updateOrCreate(
            ['institution_id' => $sgu->id, 'name' => '2026-2027'],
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
                ['institution_id' => $sgu->id, 'code' => $t['code']],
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

        // 8. Rooms (30 rooms across SGU campuses)
        $roomsData = [
            ['code' => 'SGU-AUD-01', 'campus' => $mainCampus->id, 'building' => 'SGU Grand Auditorium', 'cap' => 350, 'type' => 'auditorium'],
            ['code' => 'SGU-H101', 'campus' => $mainCampus->id, 'building' => 'Main Academic Building', 'cap' => 180, 'type' => 'lecture_hall'],
            ['code' => 'SGU-H102', 'campus' => $mainCampus->id, 'building' => 'Main Academic Building', 'cap' => 150, 'type' => 'lecture_hall'],
            ['code' => 'FCI-L1', 'campus' => $mainCampus->id, 'building' => 'FCI Building', 'cap' => 45, 'type' => 'lab'],
            ['code' => 'FCI-L2', 'campus' => $mainCampus->id, 'building' => 'FCI Building', 'cap' => 45, 'type' => 'lab'],
            ['code' => 'FCI-L3', 'campus' => $mainCampus->id, 'building' => 'FCI Building', 'cap' => 40, 'type' => 'lab'],
            ['code' => 'FCI-L4', 'campus' => $mainCampus->id, 'building' => 'FCI Building', 'cap' => 40, 'type' => 'lab'],
            ['code' => 'FCI-R201', 'campus' => $mainCampus->id, 'building' => 'FCI Building', 'cap' => 90, 'type' => 'classroom'],
            ['code' => 'FCI-R202', 'campus' => $mainCampus->id, 'building' => 'FCI Building', 'cap' => 90, 'type' => 'classroom'],
            ['code' => 'FCI-SEM1', 'campus' => $mainCampus->id, 'building' => 'FCI Building', 'cap' => 30, 'type' => 'seminar_room'],
            ['code' => 'DENT-C1', 'campus' => $medCampus->id, 'building' => 'Dental Clinics', 'cap' => 60, 'type' => 'lab'],
            ['code' => 'DENT-C2', 'campus' => $medCampus->id, 'building' => 'Dental Clinics', 'cap' => 60, 'type' => 'lab'],
            ['code' => 'DENT-H1', 'campus' => $medCampus->id, 'building' => 'Dental Complex', 'cap' => 180, 'type' => 'lecture_hall'],
            ['code' => 'PHARM-L1', 'campus' => $medCampus->id, 'building' => 'Pharmacy Labs', 'cap' => 50, 'type' => 'lab'],
            ['code' => 'PHARM-L2', 'campus' => $medCampus->id, 'building' => 'Pharmacy Labs', 'cap' => 50, 'type' => 'lab'],
            ['code' => 'PHARM-H1', 'campus' => $medCampus->id, 'building' => 'Pharmacy Building', 'cap' => 160, 'type' => 'lecture_hall'],
            ['code' => 'PT-L1', 'campus' => $medCampus->id, 'building' => 'PT Rehabilitation Labs', 'cap' => 45, 'type' => 'lab'],
            ['code' => 'PT-H1', 'campus' => $medCampus->id, 'building' => 'PT Building', 'cap' => 150, 'type' => 'lecture_hall'],
            ['code' => 'MIE-A101', 'campus' => $mainCampus->id, 'building' => 'MIE Wing', 'cap' => 100, 'type' => 'classroom'],
            ['code' => 'MIE-A102', 'campus' => $mainCampus->id, 'building' => 'MIE Wing', 'cap' => 100, 'type' => 'classroom'],
            ['code' => 'MIE-TRD1', 'campus' => $mainCampus->id, 'building' => 'MIE Trading Lab', 'cap' => 35, 'type' => 'lab'],
        ];
        foreach ($roomsData as $r) {
            Room::query()->updateOrCreate(
                ['institution_id' => $sgu->id, 'code' => $r['code']],
                [
                    'campus_id' => $r['campus'],
                    'building' => $r['building'],
                    'capacity' => $r['cap'],
                    'room_type' => $r['type'],
                    'is_active' => true,
                ]
            );
        }

        // 9. Staff, Leadership, Instructors & Admins (50 accounts covering all 13 roles)
        $roles = Role::query()->get()->keyBy('slug');

        $staffAccounts = [
            ['email' => 'superadmin@sgu.edu.eg', 'name' => 'Eng. Tarek El-Masry', 'name_ar' => 'م. طارق المصري', 'role' => 'super_admin', 'scope' => 'global', 'scope_id' => null, 'emp_no' => 'EMP-0001', 'title' => 'Platform Super Administrator', 'locale' => 'en'],
            ['email' => 'admin@sgu.edu.eg', 'name' => 'Dr. Khaled Mansour', 'name_ar' => 'د. خالد منصور', 'role' => 'university_admin', 'scope' => 'institution', 'scope_id' => $sgu->id, 'emp_no' => 'EMP-0002', 'title' => 'University President / Admin', 'locale' => 'ar'],
            ['email' => 'campusadmin@sgu.edu.eg', 'name' => 'Hossam Abdelrahman', 'name_ar' => 'حسام عبد الرحمن', 'role' => 'campus_admin', 'scope' => 'campus', 'scope_id' => $mainCampus->id, 'emp_no' => 'EMP-0003', 'title' => 'Main Campus Director', 'locale' => 'ar'],
            ['email' => 'fci-dean@sgu.edu.eg', 'name' => 'Prof. Mona El-Shenawy', 'name_ar' => 'أ.د منى الشناوي', 'role' => 'faculty_admin', 'scope' => 'faculty', 'scope_id' => $faculties['FCI']->id, 'emp_no' => 'EMP-0004', 'title' => 'Dean of FCI', 'locale' => 'ar'],
            ['email' => 'dent-dean@sgu.edu.eg', 'name' => 'Prof. Adel Fawzy', 'name_ar' => 'أ.د عادل فوزي', 'role' => 'faculty_admin', 'scope' => 'faculty', 'scope_id' => $faculties['DENT']->id, 'emp_no' => 'EMP-0005', 'title' => 'Dean of Dentistry', 'locale' => 'en'],
            ['email' => 'pharm-dean@sgu.edu.eg', 'name' => 'Prof. Hisham Farid', 'name_ar' => 'أ.د هشام فريد', 'role' => 'faculty_admin', 'scope' => 'faculty', 'scope_id' => $faculties['PHARM']->id, 'emp_no' => 'EMP-0006', 'title' => 'Dean of Pharmacy', 'locale' => 'ar'],
            ['email' => 'pt-dean@sgu.edu.eg', 'name' => 'Prof. Yasser Mahmoud', 'name_ar' => 'أ.د ياسر محمود', 'role' => 'faculty_admin', 'scope' => 'faculty', 'scope_id' => $faculties['PT']->id, 'emp_no' => 'EMP-0007', 'title' => 'Dean of Physical Therapy', 'locale' => 'ar'],
            ['email' => 'mie-dean@sgu.edu.eg', 'name' => 'Prof. Laila Mansour', 'name_ar' => 'أ.د ليلى منصور', 'role' => 'faculty_admin', 'scope' => 'faculty', 'scope_id' => $faculties['MIE']->id, 'emp_no' => 'EMP-0008', 'title' => 'Dean of MIE', 'locale' => 'en'],
            ['email' => 'cs-head@sgu.edu.eg', 'name' => 'Prof. Sherif Nabil', 'name_ar' => 'أ.د شريف نبيل', 'role' => 'department_head', 'scope' => 'department', 'scope_id' => $departments['CS']->id, 'emp_no' => 'EMP-0009', 'title' => 'Head of Computer Science', 'locale' => 'en'],
            ['email' => 'ai-head@sgu.edu.eg', 'name' => 'Prof. Dina Soliman', 'name_ar' => 'أ.د دينا سليمان', 'role' => 'department_head', 'scope' => 'department', 'scope_id' => $departments['AI']->id, 'emp_no' => 'EMP-0010', 'title' => 'Head of AI & Data Science', 'locale' => 'ar'],
            ['email' => 'instructor@sgu.edu.eg', 'name' => 'Dr. Sara Hassan', 'name_ar' => 'د. سارة حسن', 'role' => 'instructor', 'scope' => 'institution', 'scope_id' => $sgu->id, 'emp_no' => 'EMP-1001', 'title' => 'Associate Professor of CS', 'locale' => 'en'],
            ['email' => 'advisor.hany@sgu.edu.eg', 'name' => 'Dr. Hany Ibrahim', 'name_ar' => 'د. هاني إبراهيم', 'role' => 'academic_advisor', 'scope' => 'department', 'scope_id' => $departments['CS']->id, 'emp_no' => 'EMP-3001', 'title' => 'Senior Academic Advisor', 'locale' => 'ar'],
            ['email' => 'registrar@sgu.edu.eg', 'name' => 'Samira El-Gamal', 'name_ar' => 'سميرة الجمل', 'role' => 'registrar', 'scope' => 'institution', 'scope_id' => $sgu->id, 'emp_no' => 'EMP-4001', 'title' => 'University Registrar', 'locale' => 'ar'],
            ['email' => 'finance@sgu.edu.eg', 'name' => 'Wael El-Shazly', 'name_ar' => 'وائل الشاذلي', 'role' => 'finance_officer', 'scope' => 'institution', 'scope_id' => $sgu->id, 'emp_no' => 'EMP-5001', 'title' => 'Chief Finance Officer', 'locale' => 'ar'],
            ['email' => 'affairs@sgu.edu.eg', 'name' => 'Noha El-Banna', 'name_ar' => 'نهى البنا', 'role' => 'student_affairs_staff', 'scope' => 'campus', 'scope_id' => $mainCampus->id, 'emp_no' => 'EMP-6001', 'title' => 'Student Affairs Specialist', 'locale' => 'ar'],
            ['email' => 'support@sgu.edu.eg', 'name' => 'Amr El-Kholy', 'name_ar' => 'عمرو الخولي', 'role' => 'support_agent', 'scope' => 'institution', 'scope_id' => $sgu->id, 'emp_no' => 'EMP-7001', 'title' => 'IT & Student Support Lead', 'locale' => 'en'],
        ];

        for ($i = 2; $i <= 35; $i++) {
            $roleSlug = match (true) {
                $i <= 20 => 'instructor',
                $i <= 28 => 'teaching_assistant',
                default => 'academic_advisor',
            };
            $staffAccounts[] = [
                'email' => "staff{$i}@sgu.edu.eg",
                'name' => "Dr. SGU Faculty {$i}",
                'name_ar' => "د. عضو هيئة تدريس {$i}",
                'role' => $roleSlug,
                'scope' => 'institution',
                'scope_id' => $sgu->id,
                'emp_no' => sprintf('EMP-%04d', 1000 + $i),
                'title' => ucfirst(str_replace('_', ' ', $roleSlug)),
                'locale' => $i % 2 === 0 ? 'ar' : 'en',
            ];
        }

        foreach ($staffAccounts as $idx => $s) {
            $user = User::query()->updateOrCreate(
                ['email' => $s['email']],
                [
                    'institution_id' => $sgu->id,
                    'user_code' => sprintf('26%04d', 9001 + $idx),
                    'name' => $s['name'],
                    'name_ar' => $s['name_ar'],
                    'phone' => sprintf('+20100%07d', 1000000 + $idx),
                    'password' => $passwordHash,
                    'status' => 'active',
                    'last_login_at' => now()->subHours(($idx % 48) + 1),
                ]
            );

            Profile::query()->updateOrCreate(
                ['user_id' => $user->id],
                [
                    'preferred_locale' => $s['locale'],
                    'timezone' => 'Africa/Cairo',
                    'bio' => "{$s['title']} at Al-Saleheya Al-Gadida University (SGU).",
                    'privacy_settings' => ['show_email' => true, 'show_phone' => false],
                ]
            );

            Employee::query()->updateOrCreate(
                ['institution_id' => $sgu->id, 'employee_number' => $s['emp_no']],
                ['user_id' => $user->id, 'title' => $s['title'], 'status' => 'active']
            );

            if (isset($roles[$s['role']])) {
                UserRoleAssignment::query()->updateOrCreate(
                    [
                        'user_id' => $user->id,
                        'role_id' => $roles[$s['role']]->id,
                        'institution_id' => $sgu->id,
                        'scope_type' => $s['scope'],
                        'scope_id' => $s['scope_id'],
                    ],
                    ['is_active' => true]
                );
            }
        }

        // 10. 500 SGU Students (260001 = youesfabuaysa.dev@gmail.com + 260002..260500)
        $studentRole = $roles['student'] ?? null;
        $programKeys = array_keys($programs);

        for ($i = 1; $i <= 500; $i++) {
            $isPrimary = $i === 1;
            $email = $isPrimary ? 'youesfabuaysa.dev@gmail.com' : sprintf('student%04d@sgu.edu.eg', $i);
            $userCode = sprintf('26%04d', $i);
            $studentNumber = $userCode;
            $pCode = $isPrimary ? 'BSC-CS' : $programKeys[($i - 1) % count($programKeys)];
            $program = $programs[$pCode];

            $user = User::query()->updateOrCreate(
                ['email' => $email],
                [
                    'institution_id' => $sgu->id,
                    'user_code' => $userCode,
                    'name' => $isPrimary ? 'Omar Ahmed' : "SGU Student {$i}",
                    'name_ar' => $isPrimary ? 'عمر أحمد' : "طالب الصالحية {$i}",
                    'phone' => sprintf('+2011%08d', 10000000 + $i),
                    'password' => $passwordHash,
                    'status' => match (true) {
                        $i === 49 => 'inactive',
                        $i % 50 === 0 => 'suspended',
                        default => 'active',
                    },
                    'last_login_at' => now()->subMinutes($i * 7),
                ]
            );

            Profile::query()->updateOrCreate(
                ['user_id' => $user->id],
                [
                    'preferred_locale' => $i % 2 === 0 ? 'en' : 'ar',
                    'timezone' => 'Africa/Cairo',
                    'bio' => "Undergraduate student in {$program->name} at SGU.",
                    'privacy_settings' => ['show_email' => true, 'show_phone' => false],
                ]
            );

            Student::query()->updateOrCreate(
                ['institution_id' => $sgu->id, 'user_id' => $user->id],
                [
                    'student_number' => $studentNumber,
                    'program_id' => $program->id,
                    'status' => $i % 50 === 0 ? 'probation' : 'active',
                ]
            );

            if ($studentRole) {
                UserRoleAssignment::query()->updateOrCreate(
                    [
                        'user_id' => $user->id,
                        'role_id' => $studentRole->id,
                        'institution_id' => $sgu->id,
                        'scope_type' => 'institution',
                        'scope_id' => $sgu->id,
                    ],
                    ['is_active' => true]
                );
            }

            if ($i <= 15) {
                UserDevice::query()->updateOrCreate(
                    ['user_id' => $user->id, 'device_uuid' => sprintf('sgu-device-%04d', $i)],
                    [
                        'platform' => match ($i % 3) {
                            0 => 'web',
                            1 => 'android',
                            default => 'ios',
                        },
                        'push_token' => "fcm-sgu-token-{$i}",
                        'is_active' => true,
                        'last_seen_at' => now()->subMinutes($i * 5),
                    ]
                );
            }
        }

        // 11. Login Audits & Sample Refresh Token
        $primaryUserId = User::query()->where('email', 'youesfabuaysa.dev@gmail.com')->value('id');
        DB::table('login_audits')->updateOrInsert(
            ['institution_id' => $sgu->id, 'email' => 'youesfabuaysa.dev@gmail.com', 'event_type' => 'login_success'],
            [
                'user_id' => $primaryUserId,
                'ip_address' => '197.54.12.10',
                'user_agent' => 'CampusHubMobile/2.0 (Android)',
                'occurred_at' => now()->subHours(2),
            ]
        );
        if ($primaryUserId) {
            DB::table('refresh_tokens')->updateOrInsert(
                ['jti' => '01SGU000000000000000000001'],
                [
                    'user_id' => $primaryUserId,
                    'family_id' => '01SGU000000000000000000000',
                    'token_hash' => hash('sha256', 'sgu-seed-refresh-token-1'),
                    'expires_at' => now()->addDays(30),
                    'created_at' => now(),
                ]
            );
        }

        // 12. Sample Student Personal Details & Document (Dossier)
        $firstStudent = \App\Modules\Identity\Domain\Models\Student::query()
            ->where('institution_id', $sgu->id)
            ->first();

        if ($firstStudent) {
            \App\Modules\Identity\Domain\Models\StudentPersonalDetail::query()->updateOrCreate(
                ['student_id' => $firstStudent->id],
                [
                    'institution_id' => $sgu->id,
                    'national_id' => '30305121200451',
                    'gender' => 'male',
                    'nationality' => 'Egyptian',
                    'governorate' => 'Sharqia',
                    'city' => '10th of Ramadan',
                    'housing_type' => 'campus_dorm',
                    'emergency_contact_name' => 'Hassan Mahmoud',
                    'emergency_contact_relation' => 'Father',
                    'emergency_contact_phone' => '+201001234567',
                    'blood_type' => 'O+',
                    'military_status' => 'postponed',
                    'military_education_status' => 'passed',
                    'military_education_batch' => 'SGU-2026-01',
                    'military_education_grade' => 'Excellent',
                    'military_education_certificate_number' => 'ME-SGU-001',
                ]
            );

            \App\Modules\Identity\Domain\Models\StudentDocument::query()->updateOrCreate(
                ['student_id' => $firstStudent->id, 'document_type' => 'military_education'],
                [
                    'institution_id' => $sgu->id,
                    'title' => 'Military Education Completion Certificate',
                    'disk' => 'local',
                    'file_path' => "student-documents/{$sgu->id}/{$firstStudent->id}/military-education-seed.pdf",
                    'mime_type' => 'application/pdf',
                    'file_size' => 102400,
                    'status' => 'verified',
                    'verified_by' => $primaryUserId,
                    'verified_at' => now(),
                ]
            );
        }
    }
}
