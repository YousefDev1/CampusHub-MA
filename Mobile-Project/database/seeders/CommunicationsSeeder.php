<?php

declare(strict_types=1);

namespace Database\Seeders;

use App\Modules\Academic\Domain\Models\Course;
use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Domain\Models\AnnouncementAudience;
use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Communications\Domain\Models\EventRegistration;
use App\Modules\Communications\Domain\Models\Notification;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Organization\Domain\Models\Faculty;
use Illuminate\Database\Seeder;

class CommunicationsSeeder extends Seeder
{
    public function run(): void
    {
        $sgu = Institution::query()->where('code', 'SGU')->firstOrFail();
        $admin = User::withoutGlobalScopes()->where('email', 'admin@sgu.edu.eg')->firstOrFail();
        $instructor = User::withoutGlobalScopes()->where('email', 'instructor@sgu.edu.eg')->firstOrFail();
        $student = User::withoutGlobalScopes()->where('email', 'student@sgu.edu.eg')->firstOrFail();

        $fcai = Faculty::query()->where('institution_id', $sgu->id)->where('code', 'FCAI')->first();
        $eng = Faculty::query()->where('institution_id', $sgu->id)->where('code', 'ENG')->first();
        $med = Faculty::query()->where('institution_id', $sgu->id)->where('code', 'MED')->first();

        $cs101 = Course::query()->where('institution_id', $sgu->id)->where('code', 'CS101')->first();
        $cs201 = Course::query()->where('institution_id', $sgu->id)->where('code', 'CS201')->first();
        $cs101Offering = $cs101 ? CourseOffering::query()->where('course_id', $cs101->id)->first() : null;
        $cs201Offering = $cs201 ? CourseOffering::query()->where('course_id', $cs201->id)->first() : null;

        $ann1 = Announcement::query()->updateOrCreate(
            ['institution_id' => $sgu->id, 'title' => 'Fall 2026 Academic Calendar & Timetable'],
            [
                'author_id' => $admin->id,
                'title_ar' => 'التقويم الأكاديمي وجدول فصل خريف 2026',
                'body' => 'Welcome to Fall 2026! Your weekly timetable is available offline in the Campus Hub app.',
                'body_ar' => 'مرحباً بكم في فصل خريف 2026! جدول المحاضرات الأسبوعي متاح الآن بدون إنترنت في التطبيق.',
                'priority' => 'urgent',
                'scope' => 'university',
                'status' => 'published',
                'is_pinned' => true,
                'published_at' => now()->subDays(3),
            ]
        );

        $ann2 = Announcement::query()->updateOrCreate(
            ['institution_id' => $sgu->id, 'title' => 'FCAI Project Showcase Registration Open'],
            [
                'author_id' => $admin->id,
                'title_ar' => 'فتح التسجيل لمعرض مشاريع كلية الحاسبات',
                'body' => 'All Faculty of Computers & AI students can now register their teams for the semester showcase.',
                'body_ar' => 'يمكن لجميع طلاب كلية الحاسبات والذكاء الاصطناعي تسجيل فرقهم الآن في معرض المشاريع.',
                'priority' => 'high',
                'scope' => 'faculty',
                'status' => 'published',
                'is_pinned' => false,
                'published_at' => now()->subDays(2),
            ]
        );
        if ($fcai) {
            AnnouncementAudience::query()->firstOrCreate([
                'announcement_id' => $ann2->id,
                'target_type' => 'faculty',
                'target_id' => $fcai->id,
            ]);
        }

        $ann3 = Announcement::query()->updateOrCreate(
            ['institution_id' => $sgu->id, 'title' => 'Engineering Lab Safety Briefing'],
            [
                'author_id' => $admin->id,
                'title_ar' => 'تعليمات السلامة لمعامل كلية الهندسة',
                'body' => 'Attendance at the first-week lab safety orientation is mandatory for all Engineering students.',
                'body_ar' => 'حضور جلسة السلامة المهنية في الأسبوع الأول إلزامي لجميع طلاب كلية الهندسة.',
                'priority' => 'normal',
                'scope' => 'faculty',
                'status' => 'published',
                'is_pinned' => false,
                'published_at' => now()->subDays(2),
            ]
        );
        if ($eng) {
            AnnouncementAudience::query()->firstOrCreate([
                'announcement_id' => $ann3->id,
                'target_type' => 'faculty',
                'target_id' => $eng->id,
            ]);
        }

        $annMed = Announcement::query()->updateOrCreate(
            ['institution_id' => $sgu->id, 'title' => 'Medical Clinical Rotation Schedule'],
            [
                'author_id' => $admin->id,
                'title_ar' => 'جدول التدريب السريري لكلية الطب',
                'body' => 'Clinical rotation groups for Fall 2026 have been posted at the Medical Wing.',
                'body_ar' => 'تم إعلان مجموعات التدريب السريري لفصل خريف 2026 في مبنى كلية الطب.',
                'priority' => 'high',
                'scope' => 'faculty',
                'status' => 'published',
                'is_pinned' => false,
                'published_at' => now()->subDay(),
            ]
        );
        if ($med) {
            AnnouncementAudience::query()->firstOrCreate([
                'announcement_id' => $annMed->id,
                'target_type' => 'faculty',
                'target_id' => $med->id,
            ]);
        }

        Announcement::query()->updateOrCreate(
            ['institution_id' => $sgu->id, 'title' => 'CS101 Week 1 & 2 Materials Uploaded'],
            [
                'author_id' => $instructor->id,
                'course_offering_id' => $cs101Offering?->id,
                'title_ar' => 'تم رفع محاضرات الأسبوع الأول والثاني لمقرر CS101',
                'body' => 'Lecture slides and official reference links for Weeks 1 and 2 are now available on the CS101 course page.',
                'body_ar' => 'تم رفع ملفات المحاضرات والروابط المرجعية للأسبوعين الأول والثاني على صفحة مقرر CS101.',
                'priority' => 'normal',
                'scope' => 'course',
                'status' => 'published',
                'is_pinned' => false,
                'published_at' => now()->subDay(),
            ]
        );

        Announcement::query()->updateOrCreate(
            ['institution_id' => $sgu->id, 'title' => 'CS201 Midterm Topics & Coursework Breakdown'],
            [
                'author_id' => $instructor->id,
                'course_offering_id' => $cs201Offering?->id,
                'title_ar' => 'موضوعات ميدتيرم مقرر CS201 وتوزيع أعمال السنة',
                'body' => 'Coursework accounts for 40 marks (labs & quizzes) and the final exam accounts for 60 marks.',
                'body_ar' => 'تبلغ درجات أعمال السنة 40 درجة والامتحان النهائي 60 درجة بمجموع كلي 100 درجة.',
                'priority' => 'high',
                'scope' => 'course',
                'status' => 'published',
                'is_pinned' => false,
                'published_at' => now()->subHours(12),
            ]
        );

        Notification::query()->updateOrCreate(
            ['institution_id' => $sgu->id, 'user_id' => $student->id, 'title' => 'New Announcement: Fall 2026 Academic Calendar'],
            [
                'type' => 'announcement',
                'body' => 'Welcome to Fall 2026! Your weekly timetable is available offline in the Campus Hub app.',
                'data_json' => ['announcement_id' => $ann1->public_id],
            ]
        );
        Notification::query()->updateOrCreate(
            ['institution_id' => $sgu->id, 'user_id' => $student->id, 'title' => 'New Announcement: FCAI Project Showcase'],
            [
                'type' => 'announcement',
                'body' => 'All Faculty of Computers & AI students can now register their teams for the semester showcase.',
                'data_json' => ['announcement_id' => $ann2->public_id],
            ]
        );

        $events = [
            ['title' => 'Campus Tech Day 2026', 'description' => 'Annual student projects showcase, keynote talks, and networking across all 5 faculties.', 'location' => 'Main Auditorium', 'capacity' => 250, 'days' => 5, 'rsvp' => true],
            ['title' => 'AI & Mobile Dev Workshop', 'description' => 'Hands-on session on Android Jetpack Compose and Laravel REST APIs.', 'location' => 'Building B - LAB201', 'capacity' => 60, 'days' => 9, 'rsvp' => false],
            ['title' => 'University Career Fair 2026', 'description' => 'Meet top employers in tech, engineering, business, and healthcare for summer internships.', 'location' => 'Campus Plaza', 'capacity' => 400, 'days' => 14, 'rsvp' => false],
            ['title' => 'Medical & Pharmacy Research Symposium', 'description' => 'Joint symposium highlighting undergraduate clinical and pharmaceutical research.', 'location' => 'Medical Wing - MED-A1', 'capacity' => 120, 'days' => 18, 'rsvp' => false],
            ['title' => 'Entrepreneurship & FinTech Pitch Night', 'description' => 'Business & CS students pitch startup ideas to alumni mentors.', 'location' => 'Building A - H101', 'capacity' => 150, 'days' => 22, 'rsvp' => false],
        ];

        foreach ($events as $e) {
            $event = Event::query()->updateOrCreate(
                ['institution_id' => $sgu->id, 'title' => $e['title']],
                [
                    'description' => $e['description'],
                    'location' => $e['location'],
                    'capacity' => $e['capacity'],
                    'registered_count' => $e['rsvp'] ? 1 : 0,
                    'starts_at' => now()->addDays($e['days']),
                    'ends_at' => now()->addDays($e['days'])->addHours(3),
                    'status' => 'published',
                ]
            );

            if ($e['rsvp']) {
                EventRegistration::query()->updateOrCreate(
                    ['event_id' => $event->id, 'user_id' => $student->id],
                    ['institution_id' => $sgu->id, 'status' => 'confirmed']
                );
            }
        }
    }
}
