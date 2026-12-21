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
use App\Modules\Identity\Domain\Models\UserRoleAssignment;
use App\Modules\Organization\Domain\Models\AcademicYear;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Faculty;
use App\Modules\Organization\Domain\Models\Program;
use App\Modules\Organization\Domain\Models\Room;
use App\Modules\Organization\Domain\Models\Term;
use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\Hash;

class OrganizationAndIdentitySeeder extends Seeder
{
    public function run(): void
    {
        $sgu = Institution::query()->updateOrCreate(
            ['code' => 'SGU'],
            [
                'name' => 'Salheya Gadida University',
                'status' => 'active',
            ]
        );

        $campus = Campus::query()->updateOrCreate(
            ['institution_id' => $sgu->id, 'code' => 'MAIN'],
            ['name' => 'Main Campus', 'timezone' => 'Africa/Cairo', 'status' => 'active']
        );

        // 5 Faculties with 1-2 Departments each (8 Departments total)
        $facultySpecs = [
            'FCAI' => [
                'name' => 'Faculty of Computers & Artificial Intelligence',
                'depts' => [
                    ['code' => 'CS', 'name' => 'Computer Science', 'prog_code' => 'BSC-CS', 'prog_name' => 'B.Sc. in Computer Science'],
                    ['code' => 'AI', 'name' => 'Artificial Intelligence', 'prog_code' => 'BSC-AI', 'prog_name' => 'B.Sc. in Artificial Intelligence'],
                ],
            ],
            'ENG' => [
                'name' => 'Faculty of Engineering',
                'depts' => [
                    ['code' => 'CE', 'name' => 'Computer Engineering', 'prog_code' => 'BSC-CE', 'prog_name' => 'B.Sc. in Computer Engineering'],
                    ['code' => 'EE', 'name' => 'Electrical Engineering', 'prog_code' => 'BSC-EE', 'prog_name' => 'B.Sc. in Electrical Engineering'],
                ],
            ],
            'BUS' => [
                'name' => 'Faculty of Business Administration',
                'depts' => [
                    ['code' => 'BIS', 'name' => 'Business Information Systems', 'prog_code' => 'BBA-BIS', 'prog_name' => 'B.B.A. in Business Information Systems'],
                    ['code' => 'ACC', 'name' => 'Accounting & Finance', 'prog_code' => 'BBA-ACC', 'prog_name' => 'B.B.A. in Accounting & Finance'],
                ],
            ],
            'MED' => [
                'name' => 'Faculty of Medicine',
                'depts' => [
                    ['code' => 'GM', 'name' => 'General Medicine', 'prog_code' => 'MBBS-GM', 'prog_name' => 'M.B.B.S. in General Medicine'],
                ],
            ],
            'PHARM' => [
                'name' => 'Faculty of Pharmacy',
                'depts' => [
                    ['code' => 'PH', 'name' => 'Clinical Pharmacy', 'prog_code' => 'PHARMD', 'prog_name' => 'Pharm.D. in Clinical Pharmacy'],
                ],
            ],
        ];

        $departmentsByFaculty = [];
        $programsByDept = [];

        foreach ($facultySpecs as $fCode => $spec) {
            $faculty = Faculty::query()->updateOrCreate(
                ['institution_id' => $sgu->id, 'code' => $fCode],
                ['campus_id' => $campus->id, 'name' => $spec['name'], 'is_active' => true]
            );

            $departmentsByFaculty[$fCode] = [];
            foreach ($spec['depts'] as $dSpec) {
                $dept = Department::query()->updateOrCreate(
                    ['institution_id' => $sgu->id, 'code' => $dSpec['code']],
                    ['faculty_id' => $faculty->id, 'name' => $dSpec['name'], 'is_active' => true]
                );
                $prog = Program::query()->updateOrCreate(
                    ['institution_id' => $sgu->id, 'code' => $dSpec['prog_code']],
                    [
                        'department_id' => $dept->id,
                        'name' => $dSpec['prog_name'],
                        'degree_type' => 'bachelor',
                        'total_credits' => 144.00,
                        'is_active' => true,
                    ]
                );
                $departmentsByFaculty[$fCode][] = $dept;
                $programsByDept[$dept->id] = $prog;
            }
        }

        $year = AcademicYear::query()->updateOrCreate(
            ['institution_id' => $sgu->id, 'name' => 'Academic Year 2026-2027'],
            ['starts_on' => '2026-09-01', 'ends_on' => '2027-06-30', 'is_current' => true]
        );

        Term::query()->updateOrCreate(
            ['institution_id' => $sgu->id, 'code' => 'FALL26'],
            ['academic_year_id' => $year->id, 'name' => 'Fall 2026', 'starts_on' => '2026-09-15', 'ends_on' => '2027-01-15', 'is_current' => true]
        );

        foreach ([
            ['code' => 'H101', 'building' => 'Building A', 'capacity' => 120, 'type' => 'lecture_hall'],
            ['code' => 'H102', 'building' => 'Building A', 'capacity' => 100, 'type' => 'lecture_hall'],
            ['code' => 'LAB201', 'building' => 'Building B', 'capacity' => 40, 'type' => 'lab'],
            ['code' => 'LAB202', 'building' => 'Building B', 'capacity' => 40, 'type' => 'lab'],
            ['code' => 'R305', 'building' => 'Building C', 'capacity' => 60, 'type' => 'classroom'],
            ['code' => 'MED-A1', 'building' => 'Medical Wing', 'capacity' => 90, 'type' => 'lecture_hall'],
            ['code' => 'PH-LAB1', 'building' => 'Pharmacy Building', 'capacity' => 35, 'type' => 'lab'],
        ] as $room) {
            Room::query()->updateOrCreate(
                ['institution_id' => $sgu->id, 'code' => $room['code']],
                ['campus_id' => $campus->id, 'building' => $room['building'], 'capacity' => $room['capacity'], 'room_type' => $room['type'], 'is_active' => true]
            );
        }

        $roles = Role::query()->get()->keyBy('slug');
        $password = Hash::make('Password123!');

        // 2 Admins
        $admins = [
            ['email' => 'admin@sgu.edu.eg', 'user_code' => '100001', 'name' => 'Dr. Tarek El-Masry', 'name_ar' => 'د. طارق المصري', 'phone' => '+201000000001'],
            ['email' => 'admin2@sgu.edu.eg', 'user_code' => '100002', 'name' => 'Eng. Salma Hassan', 'name_ar' => 'م. سلمى حسن', 'phone' => '+201000000002'],
        ];

        foreach ($admins as $a) {
            $this->upsertUser($sgu->id, $roles['admin']->id, $password, $a['email'], $a['user_code'], $a['name'], $a['name_ar'], $a['phone']);
        }

        // 25 Instructors (5 per faculty)
        $instructorNames = [
            'FCAI' => [
                ['Dr. Sara Hassan', 'د. سارة حسن', 'Associate Professor'],
                ['Dr. Ahmed Mansour', 'د. أحمد منصور', 'Lecturer'],
                ['Eng. Mostafa Adel', 'م. مصطفى عادل', 'Teaching Assistant'],
                ['Eng. Reem Nabil', 'م. ريم نبيل', 'Teaching Assistant'],
                ['Dr. Khaled Samir', 'د. خالد سمير', 'Assistant Professor'],
            ],
            'ENG' => [
                ['Dr. Hossam El-Din', 'د. حسام الدين', 'Professor'],
                ['Dr. Mona Farouk', 'د. منى فاروق', 'Associate Professor'],
                ['Eng. Karim Fathy', 'م. كريم فتحي', 'Teaching Assistant'],
                ['Eng. Nada Magdy', 'م. ندى مجدي', 'Teaching Assistant'],
                ['Dr. Sherif Gamal', 'د. شريف جمال', 'Lecturer'],
            ],
            'BUS' => [
                ['Dr. Hany Abdelrahman', 'د. هاني عبد الرحمن', 'Associate Professor'],
                ['Dr. Heba El-Sayed', 'د. هبة السيد', 'Lecturer'],
                ['Mr. Amr Taha', 'أ. عمرو طه', 'Teaching Assistant'],
                ['Ms. Dina Ashraf', 'أ. دينا أشرف', 'Teaching Assistant'],
                ['Dr. Walid Kamel', 'د. وليد كامل', 'Professor'],
            ],
            'MED' => [
                ['Dr. Mohamed El-Shazly', 'د. محمد الشاذلي', 'Professor'],
                ['Dr. Amira Fouad', 'د. أميرة فؤاد', 'Associate Professor'],
                ['Dr. Yasser Lotfy', 'د. ياسر لطفي', 'Lecturer'],
                ['Dr. Mai Zaki', 'د. مي زكي', 'Teaching Assistant'],
                ['Dr. Ashraf Nassar', 'د. أشرف نصار', 'Assistant Professor'],
            ],
            'PHARM' => [
                ['Dr. Noha Abdelaziz', 'د. نهى عبد العزيز', 'Professor'],
                ['Dr. Magdy Shaker', 'د. مجدي شاكر', 'Associate Professor'],
                ['Dr. Rania Sabry', 'د. رانيا صبري', 'Lecturer'],
                ['Dr. Bassem Helmy', 'د. باسم حلمي', 'Teaching Assistant'],
                ['Dr. Eman Ragab', 'د. إيمان رجب', 'Assistant Professor'],
            ],
        ];

        $empIndex = 1;
        $firstAdvisorByFaculty = [];
        foreach ($instructorNames as $fCode => $list) {
            foreach ($list as [$nameEn, $nameAr, $title]) {
                $email = $empIndex === 1 ? 'instructor@sgu.edu.eg' : "instructor{$empIndex}@sgu.edu.eg";
                $code = (string) (200000 + $empIndex);
                $phone = '+20102000'.str_pad((string) $empIndex, 4, '0', STR_PAD_LEFT);
                $user = $this->upsertUser($sgu->id, $roles['instructor']->id, $password, $email, $code, $nameEn, $nameAr, $phone);

                $emp = Employee::query()->updateOrCreate(
                    ['institution_id' => $sgu->id, 'user_id' => $user->id],
                    [
                        'employee_number' => 'EMP-'.str_pad((string) $empIndex, 3, '0', STR_PAD_LEFT),
                        'title' => $title,
                        'status' => 'active',
                    ]
                );
                if (! isset($firstAdvisorByFaculty[$fCode])) {
                    $firstAdvisorByFaculty[$fCode] = $emp->id;
                }
                $empIndex++;
            }
        }

        // 25 Students (5 per faculty)
        $studentNames = [
            'FCAI' => [
                ['Omar Ahmed', 'عمر أحمد', 'Level 2', 3.650, 42.00],
                ['Nour Ibrahim', 'نور إبراهيم', 'Level 2', 3.820, 45.00],
                ['Youssef Khaled', 'يوسف خالد', 'Level 3', 3.450, 72.00],
                ['Mariam Tarek', 'مريم طارق', 'Level 2', 3.740, 48.00],
                ['Ziad Mahmoud', 'زياد محمود', 'Level 1', 3.310, 18.00],
            ],
            'ENG' => [
                ['Ali Mohamed', 'علي محمد', 'Level 3', 3.520, 78.00],
                ['Hana Wael', 'هنا وائل', 'Level 2', 3.680, 46.00],
                ['Seif El-Din Adel', 'سيف الدين عادل', 'Level 2', 3.210, 40.00],
                ['Farida Sherif', 'فريدة شريف', 'Level 4', 3.890, 112.00],
                ['Marwan Hesham', 'مروان هشام', 'Level 1', 3.150, 15.00],
            ],
            'BUS' => [
                ['Yara Essam', 'يارا عصام', 'Level 2', 3.440, 44.00],
                ['Tamer Reda', 'تامر رضا', 'Level 3', 3.180, 69.00],
                ['Laila Samy', 'ليلى سامي', 'Level 2', 3.760, 48.00],
                ['Kareem Osama', 'كريم أسامة', 'Level 1', 3.290, 18.00],
                ['Jana Ayman', 'جنى أيمن', 'Level 3', 3.610, 75.00],
            ],
            'MED' => [
                ['Salma Yasser', 'سلمى ياسر', 'Level 2', 3.910, 50.00],
                ['Abdelrahman Nasser', 'عبد الرحمن ناصر', 'Level 3', 3.720, 82.00],
                ['Malak Amr', 'ملك عمرو', 'Level 1', 3.580, 20.00],
                ['Hazem Alaa', 'حازم علاء', 'Level 2', 3.490, 46.00],
                ['Habiba Walid', 'حبيبة وليد', 'Level 3', 3.840, 84.00],
            ],
            'PHARM' => [
                ['Rana Magdy', 'رنا مجدي', 'Level 2', 3.630, 45.00],
                ['Mostafa Ashraf', 'مصطفى أشرف', 'Level 3', 3.380, 72.00],
                ['Shrouk Hatem', 'شروق حاتم', 'Level 2', 3.790, 48.00],
                ['Eyad Tamer', 'إياد تامر', 'Level 1', 3.240, 18.00],
                ['Menna Gamal', 'منة جمال', 'Level 4', 3.860, 110.00],
            ],
        ];

        $stuIndex = 1;
        foreach ($studentNames as $fCode => $list) {
            $depts = $departmentsByFaculty[$fCode];
            foreach ($list as $i => [$nameEn, $nameAr, $level, $gpa, $credits]) {
                $dept = $depts[$i % count($depts)];
                $prog = $programsByDept[$dept->id];
                $email = $stuIndex === 1 ? 'student@sgu.edu.eg' : "student{$stuIndex}@sgu.edu.eg";
                $code = (string) (260000 + $stuIndex);
                $phone = '+20101234'.str_pad((string) $stuIndex, 4, '0', STR_PAD_LEFT);
                $user = $this->upsertUser($sgu->id, $roles['student']->id, $password, $email, $code, $nameEn, $nameAr, $phone);

                Student::query()->updateOrCreate(
                    ['institution_id' => $sgu->id, 'user_id' => $user->id],
                    [
                        'student_number' => 'STU-'.$code,
                        'department_id' => $dept->id,
                        'program_id' => $prog->id,
                        'advisor_employee_id' => $firstAdvisorByFaculty[$fCode] ?? null,
                        'academic_level' => $level,
                        'gpa' => $gpa,
                        'completed_credits' => $credits,
                        'total_required_credits' => 144.00,
                        'status' => 'active',
                    ]
                );
                $stuIndex++;
            }
        }
    }

    private function upsertUser(
        int $institutionId,
        int $roleId,
        string $passwordHash,
        string $email,
        string $userCode,
        string $nameEn,
        string $nameAr,
        string $phone,
    ): User {
        $user = User::withoutGlobalScopes()->updateOrCreate(
            ['email' => $email],
            [
                'institution_id' => $institutionId,
                'user_code' => $userCode,
                'name' => $nameEn,
                'name_ar' => $nameAr,
                'phone' => $phone,
                'password' => $passwordHash,
                'status' => 'active',
            ]
        );

        Profile::query()->updateOrCreate(
            ['user_id' => $user->id],
            ['preferred_locale' => 'ar', 'timezone' => 'Africa/Cairo']
        );

        UserRoleAssignment::query()->updateOrCreate(
            [
                'institution_id' => $institutionId,
                'user_id' => $user->id,
                'role_id' => $roleId,
                'scope_type' => 'institution',
                'scope_id' => $institutionId,
            ],
            ['is_active' => true]
        );

        return $user;
    }
}
