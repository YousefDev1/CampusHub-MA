<?php

declare(strict_types=1);

namespace Database\Seeders;

use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Communications\Domain\Models\Notification;
use App\Modules\Community\Domain\Models\SocialComment;
use App\Modules\Community\Domain\Models\SocialGroup;
use App\Modules\Community\Domain\Models\SocialPost;
use App\Modules\Identity\Domain\Models\Employee;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Profile;
use App\Modules\Identity\Domain\Models\Role;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Domain\Models\UserRoleAssignment;
use App\Modules\Organization\Domain\Models\Program;
use App\Modules\ServicesSupport\Domain\Models\Complaint;
use App\Modules\ServicesSupport\Domain\Models\Conversation;
use App\Modules\ServicesSupport\Domain\Models\ConversationMember;
use App\Modules\ServicesSupport\Domain\Models\Message;
use App\Modules\ServicesSupport\Domain\Models\SupportTicket;
use Illuminate\Database\Eloquent\Factories\Factory;
use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\DB;

/**
 * Generates massive, interconnected, realistic stress-test data for Al-Saleheya Al-Gadida University (SGU)
 * using Eloquent Factories while preserving all landmark seeders and foreign-key integrity.
 */
class SguMassiveFactoriesSeeder extends Seeder
{
    public function run(): void
    {
        Factory::guessFactoryNamesUsing(fn (string $modelName): string => 'Database\\Factories\\'.class_basename($modelName).'Factory');

        $sgu = Institution::query()->where('code', 'SGU')->firstOrFail();
        if (Student::query()->where('institution_id', $sgu->id)->count() >= 1500) {
            User::query()->where('institution_id', $sgu->id)->whereNull('user_code')->eachById(function (User $user): void {
                $user->update(['user_code' => 'SGU-USR-'.str_pad((string) $user->id, 6, '0', STR_PAD_LEFT)]);
            });

            return;
        }
        $programs = Program::query()->where('institution_id', $sgu->id)->get();
        $roles = Role::query()->get()->keyBy('slug');
        $admin = User::query()->where('email', 'admin@sgu.edu.eg')->firstOrFail();

        $studentRole = $roles['student'] ?? null;
        $taRole = $roles['teaching_assistant'] ?? null;
        $instructorRole = $roles['instructor'] ?? null;

        DB::transaction(function () use ($sgu, $programs, $admin, $studentRole, $taRole, $instructorRole): void {
            // 1. 40 Extra Teaching Assistants & Instructors via UserFactory
            $staffUsers = User::factory()
                ->count(40)
                ->forInstitution($sgu->id)
                ->create();

            foreach ($staffUsers as $idx => $staff) {
                $isTa = $idx % 2 === 0;
                $role = $isTa ? $taRole : $instructorRole;
                $title = $isTa ? 'Teaching Assistant (SGU)' : 'Assistant Professor (SGU)';

                Profile::query()->create([
                    'user_id' => $staff->id,
                    'preferred_locale' => $idx % 2 === 0 ? 'ar' : 'en',
                    'timezone' => 'Africa/Cairo',
                    'bio' => "{$title} at Al-Saleheya Al-Gadida University.",
                ]);

                Employee::query()->create([
                    'institution_id' => $sgu->id,
                    'user_id' => $staff->id,
                    'employee_number' => 'EMP-F-'.str_pad((string) $staff->id, 5, '0', STR_PAD_LEFT),
                    'title' => $title,
                    'status' => 'active',
                ]);

                if ($role) {
                    UserRoleAssignment::query()->create([
                        'user_id' => $staff->id,
                        'role_id' => $role->id,
                        'institution_id' => $sgu->id,
                        'scope_type' => 'institution',
                        'scope_id' => $sgu->id,
                        'is_active' => true,
                    ]);
                }
            }

            // 2. 1,000 Extra SGU Students via UserFactory
            $studentUsers = User::factory()
                ->count(1000)
                ->forInstitution($sgu->id)
                ->create();

            foreach ($studentUsers as $idx => $studentUser) {
                $program = $programs[$idx % $programs->count()];

                Profile::query()->create([
                    'user_id' => $studentUser->id,
                    'preferred_locale' => $idx % 2 === 0 ? 'ar' : 'en',
                    'timezone' => 'Africa/Cairo',
                    'bio' => "SGU Student in {$program->name}.",
                ]);

                Student::query()->create([
                    'institution_id' => $sgu->id,
                    'user_id' => $studentUser->id,
                    'program_id' => $program->id,
                    'student_number' => '2026F'.str_pad((string) $studentUser->id, 5, '0', STR_PAD_LEFT),
                    'status' => 'active',
                ]);

                if ($studentRole) {
                    UserRoleAssignment::query()->create([
                        'user_id' => $studentUser->id,
                        'role_id' => $studentRole->id,
                        'institution_id' => $sgu->id,
                        'scope_type' => 'institution',
                        'scope_id' => $sgu->id,
                        'is_active' => true,
                    ]);
                }
            }

            $allUserIds = $studentUsers->pluck('id')->merge($staffUsers->pluck('id'))->values();

            // 3. 80 Announcements & 30 Events
            \Database\Factories\AnnouncementFactory::new()->count(80)->create([
                'institution_id' => $sgu->id,
                'author_id' => $admin->id,
            ]);

            \Database\Factories\EventFactory::new()->count(30)->create([
                'institution_id' => $sgu->id,
            ]);

            // 4. 100 Group Conversations + 1,500 Messages
            $conversations = \Database\Factories\ConversationFactory::new()->count(100)->create([
                'institution_id' => $sgu->id,
                'created_by' => $admin->id,
            ]);

            foreach ($conversations as $conv) {
                $memberIds = $allUserIds->random(5)->push($admin->id)->unique()->values();
                foreach ($memberIds as $mIdx => $memberId) {
                    ConversationMember::query()->create([
                        'conversation_id' => $conv->id,
                        'user_id' => $memberId,
                        'role' => $mIdx === 0 ? 'admin' : 'member',
                        'joined_at' => now()->subDays(10),
                    ]);
                }

                \Database\Factories\MessageFactory::new()->count(15)->create([
                    'institution_id' => $sgu->id,
                    'conversation_id' => $conv->id,
                    'sender_id' => fn () => $memberIds->random(),
                ]);
            }

            // 5. 150 Social Posts + 600 Social Comments
            $groupId = SocialGroup::query()->where('institution_id', $sgu->id)->value('id');
            $posts = \Database\Factories\SocialPostFactory::new()->count(150)->create([
                'institution_id' => $sgu->id,
                'social_group_id' => $groupId,
                'author_id' => fn () => $allUserIds->random(),
            ]);

            foreach ($posts as $post) {
                \Database\Factories\SocialCommentFactory::new()->count(4)->create([
                    'social_post_id' => $post->id,
                    'author_id' => fn () => $allUserIds->random(),
                ]);
            }

            // 6. 1,500 Notifications
            \Database\Factories\NotificationFactory::new()->count(1500)->create([
                'institution_id' => $sgu->id,
                'user_id' => fn () => $allUserIds->random(),
            ]);

            // 7. 120 Support Tickets & 80 Complaints
            \Database\Factories\SupportTicketFactory::new()->count(120)->create([
                'institution_id' => $sgu->id,
                'user_id' => fn () => $studentUsers->random()->id,
            ]);

            \Database\Factories\ComplaintFactory::new()->count(80)->create([
                'institution_id' => $sgu->id,
                'user_id' => fn () => $studentUsers->random()->id,
            ]);

            // 8. 50 Extra Courses, Offerings & 80 Course Sections
            $departments = \App\Modules\Organization\Domain\Models\Department::query()->where('institution_id', $sgu->id)->get();
            $term = \App\Modules\Organization\Domain\Models\Term::query()->where('institution_id', $sgu->id)->where('is_current', true)->first()
                ?? \App\Modules\Organization\Domain\Models\Term::query()->where('institution_id', $sgu->id)->firstOrFail();
            $gradingScheme = \App\Modules\AcademicOperations\Domain\Models\GradingScheme::query()->where('institution_id', $sgu->id)->first();
            $employees = Employee::query()->where('institution_id', $sgu->id)->get();
            $rooms = \App\Modules\Organization\Domain\Models\Room::query()->where('institution_id', $sgu->id)->get();
            $allStudents = Student::query()->where('institution_id', $sgu->id)->get();

            $extraSections = collect();
            if ($departments->isNotEmpty() && $employees->isNotEmpty()) {
                for ($i = 1; $i <= 50; $i++) {
                    $dept = $departments[$i % $departments->count()];
                    $course = \App\Modules\Academic\Domain\Models\Course::query()->firstOrCreate(
                        ['institution_id' => $sgu->id, 'code' => 'MASS'.str_pad((string) $i, 3, '0', STR_PAD_LEFT)],
                        [
                            'department_id' => $dept->id,
                            'title' => "Applied Topic {$i} ({$dept->code})",
                            'credits' => ($i % 3) + 2,
                            'is_active' => true,
                        ]
                    );
                    $offering = \App\Modules\Academic\Domain\Models\CourseOffering::query()->firstOrCreate(
                        ['institution_id' => $sgu->id, 'course_id' => $course->id, 'term_id' => $term->id],
                        [
                            'capacity' => 120,
                            'status' => 'open',
                        ]
                    );
                    for ($s = 1; $s <= 2; $s++) {
                        if ($extraSections->count() >= 80) {
                            break;
                        }
                        $sec = \App\Modules\Academic\Domain\Models\CourseSection::query()->firstOrCreate(
                            ['institution_id' => $sgu->id, 'course_offering_id' => $offering->id, 'section_code' => 'S'.$s],
                            [
                                'capacity' => 60,
                                'enrolled_count' => 0,
                            ]
                        );
                        $extraSections->push(['section' => $sec, 'offering' => $offering]);
                    }
                }
            }

            // 9. ~2,900 Enrollments, ~120 Assignments, ~1,440 Submissions, ~2,900 Attendance Records, ~1,940 Grades
            if ($extraSections->isNotEmpty() && $allStudents->isNotEmpty()) {
                $now = now();
                $enrollmentRows = [];
                $gradeRows = [];
                $attendanceRows = [];
                $classSessionIds = DB::table('class_sessions')->where('institution_id', $sgu->id)->pluck('id')->all();
                $assignmentIds = [];

                foreach ($extraSections as $idx => $pair) {
                    $sec = $pair['section'];
                    $off = $pair['offering'];

                    // ~1.5 assignments per section => ~120 assignments
                    $assignCount = $idx % 2 === 0 ? 2 : 1;
                    for ($a = 1; $a <= $assignCount; $a++) {
                        $assign = \App\Modules\AcademicOperations\Domain\Models\Assignment::query()->create([
                            'institution_id' => $sgu->id,
                            'course_offering_id' => $off->id,
                            'title' => "Assignment {$a} - {$sec->section_code}",
                            'max_score' => 100,
                            'due_at' => $now->copy()->addDays(7 + $a),
                        ]);
                        $assignmentIds[] = ['id' => $assign->id, 'section_id' => $sec->id];
                    }

                    // ~36 students per section => ~2,880 enrollments
                    $pickedStudents = $allStudents->random(min(36, $allStudents->count()));
                    foreach ($pickedStudents as $st) {
                        $enrollmentRows[] = [
                            'public_id' => (string) \Illuminate\Support\Str::ulid(),
                            'institution_id' => $sgu->id,
                            'student_id' => $st->id,
                            'course_section_id' => $sec->id,
                            'course_offering_id' => $off->id,
                            'status' => 'enrolled',
                            'enrolled_at' => $now->copy()->subDays(20),
                            'created_at' => $now,
                            'updated_at' => $now,
                        ];

                        if (count($attendanceRows) < 2900 && !empty($classSessionIds)) {
                            $attendanceRows[] = [
                                'public_id' => (string) \Illuminate\Support\Str::ulid(),
                                'institution_id' => $sgu->id,
                                'class_session_id' => $classSessionIds[array_rand($classSessionIds)],
                                'student_id' => $st->id,
                                'status' => ['present', 'present', 'present', 'late', 'absent'][rand(0, 4)],
                                'recorded_at' => $now->copy()->subDays(rand(1, 30)),
                                'created_at' => $now,
                                'updated_at' => $now,
                            ];
                        }
                    }
                }

                foreach (array_chunk($enrollmentRows, 500) as $chunk) {
                    DB::table('enrollments')->insertOrIgnore($chunk);
                }
                if ($gradingScheme) {
                    $recentEnrollments = DB::table('enrollments')
                        ->where('institution_id', $sgu->id)
                        ->orderByDesc('id')
                        ->limit(1940)
                        ->get(['id', 'student_id']);
                    foreach ($recentEnrollments as $enr) {
                        $score = rand(60, 99);
                        $gradeRows[] = [
                            'public_id' => (string) \Illuminate\Support\Str::ulid(),
                            'institution_id' => $sgu->id,
                            'enrollment_id' => $enr->id,
                            'grading_scheme_id' => $gradingScheme->id,
                            'total_score' => $score,
                            'letter_grade' => $score >= 90 ? 'A' : ($score >= 80 ? 'B' : ($score >= 70 ? 'C' : 'D')),
                            'grade_points' => $score >= 90 ? 4.0 : ($score >= 80 ? 3.3 : ($score >= 70 ? 2.7 : 2.0)),
                            'status' => 'published',
                            'published_at' => $now->copy()->subDays(2),
                            'created_at' => $now,
                            'updated_at' => $now,
                        ];
                    }
                    foreach (array_chunk($gradeRows, 500) as $chunk) {
                        DB::table('student_course_grades')->insertOrIgnore($chunk);
                    }
                }
                foreach (array_chunk($attendanceRows, 500) as $chunk) {
                    DB::table('attendance_records')->insertOrIgnore($chunk);
                }

                // ~1,440 Submissions
                $submissionRows = [];
                foreach ($assignmentIds as $aInfo) {
                    $subStudents = $allStudents->random(min(12, $allStudents->count()));
                    foreach ($subStudents as $st) {
                        if (count($submissionRows) >= 1440) {
                            break 2;
                        }
                        $submissionRows[] = [
                            'public_id' => (string) \Illuminate\Support\Str::ulid(),
                            'institution_id' => $sgu->id,
                            'assignment_id' => $aInfo['id'],
                            'student_id' => $st->id,
                            'score' => rand(65, 100),
                            'status' => 'graded',
                            'feedback' => 'Well structured solution.',
                            'graded_by' => $admin->id,
                            'graded_at' => $now->copy()->subDay(),
                            'submitted_at' => $now->copy()->subDays(3),
                            'created_at' => $now,
                            'updated_at' => $now,
                        ];
                    }
                }
                foreach (array_chunk($submissionRows, 500) as $chunk) {
                    DB::table('submissions')->insertOrIgnore($chunk);
                }
            }

            // 10. ~270 Event Registrations & 6 Extra Social Groups
            $events = Event::query()->where('institution_id', $sgu->id)->get();
            if ($events->isNotEmpty()) {
                $regRows = [];
                foreach ($events as $ev) {
                    $picked = $allUserIds->random(min(10, $allUserIds->count()));
                    foreach ($picked as $uid) {
                        if (count($regRows) >= 270) {
                            break 2;
                        }
                        $regRows[] = [
                            'public_id' => (string) \Illuminate\Support\Str::ulid(),
                            'institution_id' => $sgu->id,
                            'event_id' => $ev->id,
                            'user_id' => $uid,
                            'status' => 'registered',
                            'created_at' => now(),
                            'updated_at' => now(),
                        ];
                    }
                }
                foreach (array_chunk($regRows, 200) as $chunk) {
                    DB::table('event_registrations')->insertOrIgnore($chunk);
                }
            }

            for ($g = 1; $g <= 6; $g++) {
                SocialGroup::query()->create([
                    'institution_id' => $sgu->id,
                    'name' => "SGU Club #{$g}",
                    'slug' => "sgu-club-{$g}-".\Illuminate\Support\Str::random(4),
                ]);
            }

            // 11. ~90 Service Requests
            $catalogue = \App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue::query()->where('institution_id', $sgu->id)->first();
            if ($catalogue && $allStudents->isNotEmpty()) {
                $reqRows = [];
                for ($r = 1; $r <= 90; $r++) {
                    $st = $allStudents->random();
                    $reqRows[] = [
                        'public_id' => (string) \Illuminate\Support\Str::ulid(),
                        'institution_id' => $sgu->id,
                        'service_catalogue_id' => $catalogue->id,
                        'requester_user_id' => $st->user_id,
                        'status' => ['submitted', 'in_review', 'approved', 'completed'][rand(0, 3)],
                        'payload_json' => json_encode([
                            'notes' => "Mass-seeded service request #{$r}.",
                            'submitted_at' => now()->subDays(rand(1, 15))->toIso8601String(),
                        ]),
                        'created_at' => now(),
                        'updated_at' => now(),
                    ];
                }
                foreach (array_chunk($reqRows, 200) as $chunk) {
                    DB::table('service_requests')->insertOrIgnore($chunk);
                }
            }

            // 12. ~85 Books, ~200 Book Copies, ~180 Book Loans
            $bookRows = [];
            for ($b = 1; $b <= 85; $b++) {
                $book = \App\Modules\Library\Domain\Models\Book::query()->create([
                    'institution_id' => $sgu->id,
                    'isbn' => '978-977-'.str_pad((string) (100000 + $b), 6, '0', STR_PAD_LEFT).'-0',
                    'title' => "University Reference Volume {$b}",
                    'total_copies' => 2,
                    'available_copies' => 2,
                ]);
                $bookRows[] = $book->id;
            }
            $copyIds = [];
            foreach ($bookRows as $bIdx => $bookId) {
                for ($c = 1; $c <= 2; $c++) {
                    $barcode = 'SGU-BC-'.str_pad((string) ($bIdx * 10 + $c), 6, '0', STR_PAD_LEFT);
                    $copy = \App\Modules\Library\Domain\Models\BookCopy::query()->firstOrCreate(
                        ['barcode' => $barcode],
                        [
                            'book_id' => $bookId,
                            'status' => 'available',
                        ]
                    );
                    $copyIds[] = $copy->id;
                }
            }
            if (!empty($copyIds) && $allStudents->isNotEmpty()) {
                $loanRows = [];
                foreach (array_slice($copyIds, 0, 170) as $cId) {
                    $st = $allStudents->random();
                    $loanRows[] = [
                        'public_id' => (string) \Illuminate\Support\Str::ulid(),
                        'institution_id' => $sgu->id,
                        'book_copy_id' => $cId,
                        'user_id' => $st->user_id,
                        'borrowed_at' => now()->subDays(rand(1, 14)),
                        'due_at' => now()->addDays(rand(1, 14)),
                        'status' => ['active', 'returned'][rand(0, 1)],
                        'created_at' => now(),
                        'updated_at' => now(),
                    ];
                }
                foreach (array_chunk($loanRows, 200) as $chunk) {
                    DB::table('book_loans')->insertOrIgnore($chunk);
                }
            }

            // 13. ~970 Fee Assessments & ~590 Payment Intents/Transactions
            $feeType = \App\Modules\Finance\Domain\Models\FeeType::query()->where('institution_id', $sgu->id)->first();
            if ($feeType && $allStudents->isNotEmpty()) {
                $now = now();
                $assessRows = [];
                $intentRows = [];
                $txRows = [];
                for ($f = 0; $f < 970; $f++) {
                    $st = $allStudents[$f % $allStudents->count()];
                    $amount = 15000.00;
                    $assessId = \App\Modules\Finance\Domain\Models\StudentFeeAssessment::query()->insertGetId([
                        'public_id' => (string) \Illuminate\Support\Str::ulid(),
                        'institution_id' => $sgu->id,
                        'student_id' => $st->id,
                        'fee_type_id' => $feeType->id,
                        'total_amount' => $amount,
                        'paid_amount' => $f < 590 ? $amount : 0,
                        'status' => $f < 590 ? 'paid' : 'unpaid',
                        'due_date' => $now->copy()->addDays(30)->toDateString(),
                        'created_at' => $now,
                        'updated_at' => $now,
                    ]);
                    if ($f < 590) {
                        $intentId = \App\Modules\Finance\Domain\Models\PaymentIntent::query()->insertGetId([
                            'public_id' => (string) \Illuminate\Support\Str::ulid(),
                            'institution_id' => $sgu->id,
                            'assessment_id' => $assessId,
                            'user_id' => $st->user_id,
                            'provider' => 'stripe',
                            'idempotency_key' => 'seed_pi_'.\Illuminate\Support\Str::ulid(),
                            'amount' => $amount,
                            'currency' => 'EGP',
                            'status' => 'succeeded',
                            'created_at' => $now,
                            'updated_at' => $now,
                        ]);
                        $txRows[] = [
                            'public_id' => (string) \Illuminate\Support\Str::ulid(),
                            'institution_id' => $sgu->id,
                            'payment_intent_id' => $intentId,
                            'provider_transaction_id' => 'pi_seed_'.\Illuminate\Support\Str::random(16),
                            'amount' => $amount,
                            'currency' => 'EGP',
                            'type' => 'charge',
                            'status' => 'succeeded',
                            'created_at' => $now->copy()->subDays(rand(1, 10)),
                        ];
                    }
                }
                foreach (array_chunk($txRows, 300) as $chunk) {
                    DB::table('payment_transactions')->insertOrIgnore($chunk);
                }
            }
        });
    }
}
