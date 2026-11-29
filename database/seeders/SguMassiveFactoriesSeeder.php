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
        });
    }
}
