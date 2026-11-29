<?php

declare(strict_types=1);

namespace Database\Seeders;

use App\Modules\Academic\Domain\Models\CourseOffering;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Faculty;
use App\Modules\Organization\Domain\Models\Term;
use App\Modules\Communications\Domain\Models\Announcement;
use App\Modules\Communications\Domain\Models\AnnouncementAudience;
use App\Modules\Communications\Domain\Models\AnnouncementDeliveryBatch;
use App\Modules\Communications\Domain\Models\Event;
use App\Modules\Communications\Domain\Models\EventFeedback;
use App\Modules\Communications\Domain\Models\EventRegistration;
use App\Modules\Communications\Domain\Models\Notification;
use App\Modules\Communications\Domain\Models\NotificationDelivery;
use App\Modules\Communications\Domain\Models\NotificationPreference;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\User;
use App\Shared\Infrastructure\Models\MediaFile;
use Carbon\CarbonImmutable;
use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

/**
 * Seeds announcements (with audiences, attachments, revisions, delivery batches, reads),
 * notifications (with deliveries & user preferences), and events (with registrations,
 * waitlists, and post-event feedback).
 */
class CommunicationsSeeder extends Seeder
{
    public function run(): void
    {
        $now = CarbonImmutable::now();

        $cu = Institution::query()->where('code', 'SGU')->firstOrFail();
        $anu = Institution::query()->where('code', 'ANU')->first();

        $users = User::query()
            ->where('institution_id', $cu->id)
            ->get()
            ->keyBy('email');

        $admin = $users->get('admin@sgu.edu.eg');
        $deanFcai = $users->get('fci-dean@sgu.edu.eg') ?? $admin;
        $deanEng = $users->get('dent-dean@sgu.edu.eg') ?? $admin;
        $registrar = $users->get('registrar@sgu.edu.eg') ?? $admin;
        $instructor = $users->get('instructor@sgu.edu.eg') ?? $admin;
        $advisor = $users->get('advisor.hany@sgu.edu.eg') ?? $admin;
        $affairs = $users->get('affairs@sgu.edu.eg') ?? $admin;
        $primaryStudent = $users->get('youesfabuaysa.dev@gmail.com') ?? $users->firstWhere('user_code', '260001') ?? $users->get('student@sgu.edu.eg');

        $students = $users->filter(
            static fn (User $u): bool => $u->email === 'youesfabuaysa.dev@gmail.com'
                || $u->user_code === '260001'
                || Str::startsWith($u->email, 'student')
        )->values();

        $fcai = Faculty::query()->where('institution_id', $cu->id)->where('code', 'FCAI')->first();
        $eng = Faculty::query()->where('institution_id', $cu->id)->where('code', 'ENG')->first();
        $csDept = Department::query()->where('institution_id', $cu->id)->where('code', 'CS')->first();
        $fall26 = Term::query()->where('institution_id', $cu->id)->where('code', 'FALL26')->first();
        $cs101Offering = $fall26
            ? CourseOffering::query()
                ->where('institution_id', $cu->id)
                ->where('term_id', $fall26->id)
                ->first()
            : null;

        $cleanMedia = MediaFile::query()
            ->where('institution_id', $cu->id)
            ->where('scan_status', 'clean')
            ->get();

        // 1. Announcements
        $announcementDefs = [
            [
                'author' => $admin,
                'title' => 'Fall 2026 Academic Calendar & Registration Deadlines',
                'body' => 'Welcome to Fall 2026! Add/drop closes on Week 2 Thursday at 23:59. Please verify your registered sections and clear any financial holds early.',
                'priority' => 'urgent',
                'status' => 'published',
                'is_pinned' => true,
                'published_at' => $now->subDays(18),
                'target_type' => 'institution',
                'target_id' => null,
                'attach_media' => true,
                'revision_note' => 'Updated add/drop deadline time from 17:00 to 23:59.',
            ],
            [
                'author' => $deanFcai,
                'title' => 'FCAI Innovation Week & Capstone Project Showcase',
                'body' => 'All FCAI Computer Science and AI teams must submit abstracts and hardware requirements by end of Month 2.',
                'priority' => 'high',
                'status' => 'published',
                'is_pinned' => true,
                'published_at' => $now->subDays(12),
                'target_type' => 'faculty',
                'target_id' => $fcai?->id,
                'attach_media' => true,
                'revision_note' => null,
            ],
            [
                'author' => $registrar,
                'title' => 'Midterm Examination Seating & ID Verification Policy',
                'body' => 'Printed or mobile digital university IDs must be presented at the entrance of every examination hall 15 minutes prior to start time.',
                'priority' => 'high',
                'status' => 'published',
                'is_pinned' => false,
                'published_at' => $now->subDays(9),
                'target_type' => 'institution',
                'target_id' => null,
                'attach_media' => true,
                'revision_note' => 'Clarified digital mobile ID acceptance policy.',
            ],
            [
                'author' => $instructor,
                'title' => 'CS101 Lab Environment Setup & Git Classroom Invitation',
                'body' => 'Make sure Docker Desktop, PHP 8.3 / GCC, and VS Code are configured before your first lab session this week.',
                'priority' => 'normal',
                'status' => 'published',
                'is_pinned' => false,
                'published_at' => $now->subDays(7),
                'target_type' => $cs101Offering ? 'course_offering' : 'department',
                'target_id' => $cs101Offering?->id ?? $csDept?->id,
                'attach_media' => false,
                'revision_note' => null,
            ],
            [
                'author' => $affairs,
                'title' => 'Campus Shuttle Night Schedule Extended for Exam Weeks',
                'body' => 'Route B and Route C shuttles now operate every 20 minutes until 22:30 from Main Gate to Engineering Annex.',
                'priority' => 'normal',
                'status' => 'published',
                'is_pinned' => false,
                'published_at' => $now->subDays(5),
                'target_type' => 'institution',
                'target_id' => null,
                'attach_media' => false,
                'revision_note' => null,
            ],
            [
                'author' => $deanEng,
                'title' => 'Engineering Structural Lab Safety Orientation Mandatory Notice',
                'body' => 'Closed-toe safety footwear and lab coats are strictly required for all CE and EE lab sessions.',
                'priority' => 'high',
                'status' => 'published',
                'is_pinned' => false,
                'published_at' => $now->subDays(4),
                'target_type' => 'faculty',
                'target_id' => $eng?->id,
                'attach_media' => true,
                'revision_note' => null,
            ],
            [
                'author' => $advisor,
                'title' => 'Academic Advising Walk-In Hours for Sophomore & Junior Cohorts',
                'body' => 'CS Department advisors are holding daily drop-in office hours (Sun–Wed 11:00–14:00) in Building B Room 204.',
                'priority' => 'low',
                'status' => 'published',
                'is_pinned' => false,
                'published_at' => $now->subDays(3),
                'target_type' => 'department',
                'target_id' => $csDept?->id,
                'attach_media' => false,
                'revision_note' => null,
            ],
            [
                'author' => $admin,
                'title' => 'Scheduled Portal Maintenance Window — Saturday 02:00–04:00',
                'body' => 'Mobile push notifications and transcript downloads may be briefly interrupted during scheduled database vacuuming.',
                'priority' => 'urgent',
                'status' => 'published',
                'is_pinned' => true,
                'published_at' => $now->subDays(1),
                'target_type' => 'institution',
                'target_id' => null,
                'attach_media' => false,
                'revision_note' => 'Shifted maintenance window from Friday to Saturday.',
            ],
            [
                'author' => $affairs,
                'title' => 'Student Wellness & Peer Counseling Center Open Registration',
                'body' => 'Confidential 1-on-1 counseling sessions can now be booked directly through the Campus Hub Services tab.',
                'priority' => 'low',
                'status' => 'published',
                'is_pinned' => false,
                'published_at' => $now->subHours(16),
                'target_type' => 'institution',
                'target_id' => null,
                'attach_media' => true,
                'revision_note' => null,
            ],
            [
                'author' => $registrar,
                'title' => 'Draft: Spring 2027 Early Course Pre-Registration Preview',
                'body' => 'Internal draft awaiting Dean Council sign-off before campus-wide publication.',
                'priority' => 'normal',
                'status' => 'draft',
                'is_pinned' => false,
                'published_at' => null,
                'target_type' => 'institution',
                'target_id' => null,
                'attach_media' => false,
                'revision_note' => 'Initial draft prepared by Registrar.',
            ],
            [
                'author' => $admin,
                'title' => 'Upcoming Winter Break Library Operating Hours',
                'body' => 'Scheduled announcement for finals transition: central library stays open until 21:00 daily.',
                'priority' => 'normal',
                'status' => 'scheduled',
                'is_pinned' => false,
                'published_at' => $now->addDays(10),
                'target_type' => 'institution',
                'target_id' => null,
                'attach_media' => false,
                'revision_note' => null,
            ],
            [
                'author' => $deanFcai,
                'title' => 'Archived: Summer 2026 Research Internship Placement Results',
                'body' => 'Archived notice summarizing Summer 2026 research lab placements across partner industry labs.',
                'priority' => 'low',
                'status' => 'archived',
                'is_pinned' => false,
                'published_at' => $now->subDays(95),
                'target_type' => 'faculty',
                'target_id' => $fcai?->id,
                'attach_media' => false,
                'revision_note' => null,
            ],
        ];

        $seededAnnouncements = [];
        foreach ($announcementDefs as $idx => $def) {
            $announcement = Announcement::query()->firstOrCreate(
                ['institution_id' => $cu->id, 'title' => $def['title']],
                [
                    'author_id' => $def['author']?->id,
                    'body' => $def['body'],
                    'priority' => $def['priority'],
                    'status' => $def['status'],
                    'is_pinned' => $def['is_pinned'],
                    'published_at' => $def['published_at'],
                ]
            );
            $seededAnnouncements[] = $announcement;

            AnnouncementAudience::query()->firstOrCreate(
                [
                    'announcement_id' => $announcement->id,
                    'target_type' => $def['target_type'],
                    'target_id' => $def['target_id'],
                ]
            );

            if ($def['attach_media'] && $cleanMedia->isNotEmpty()) {
                $media = $cleanMedia[$idx % $cleanMedia->count()];
                DB::table('announcement_attachments')->updateOrInsert(
                    ['announcement_id' => $announcement->id, 'media_file_id' => $media->id],
                    ['updated_at' => $now, 'created_at' => $now]
                );
            }

            if ($def['revision_note'] !== null) {
                $existsRev = DB::table('announcement_revisions')
                    ->where('announcement_id', $announcement->id)
                    ->where('title', $announcement->title)
                    ->exists();
                if (! $existsRev) {
                    DB::table('announcement_revisions')->insert([
                        'announcement_id' => $announcement->id,
                        'edited_by' => $def['author']?->id,
                        'title' => $announcement->title . ' (v1)',
                        'body' => $def['body'] . "\n[Revision note: {$def['revision_note']}]",
                        'created_at' => $now->subDays(1),
                    ]);
                }
            }

            $batchStatus = match ($def['status']) {
                'published', 'archived' => 'completed',
                'scheduled' => 'pending',
                default => 'pending',
            };
            $totalRec = $def['target_type'] === 'institution' ? 35 : 14;
            AnnouncementDeliveryBatch::query()->firstOrCreate(
                ['announcement_id' => $announcement->id, 'status' => $batchStatus],
                [
                    'total_recipients' => $totalRec,
                    'processed_count' => $batchStatus === 'completed' ? $totalRec : 0,
                ]
            );

            // Reads: primary student reads the first 4 published ones, leaving newer ones unread
            if ($def['status'] === 'published') {
                if ($primaryStudent && $idx < 4) {
                    DB::table('announcement_reads')->updateOrInsert(
                        ['announcement_id' => $announcement->id, 'user_id' => $primaryStudent->id],
                        ['read_at' => $now->subDays(max(1, 10 - $idx))]
                    );
                }

                foreach ($students->slice(1, 6) as $sIdx => $peer) {
                    if (($idx + $sIdx) % 2 === 0) {
                        DB::table('announcement_reads')->updateOrInsert(
                            ['announcement_id' => $announcement->id, 'user_id' => $peer->id],
                            ['read_at' => $now->subHours(3 + $idx + $sIdx)]
                        );
                    }
                }
            }
        }

        if ($anu) {
            $anuAdmin = User::query()->where('institution_id', $anu->id)->first();
            $anuAnn = Announcement::query()->firstOrCreate(
                ['institution_id' => $anu->id, 'title' => 'ANU Fall 2026 Convocation Welcome'],
                [
                    'author_id' => $anuAdmin?->id,
                    'body' => 'Tenant-isolated announcement visible strictly to Alexandria National University members.',
                    'priority' => 'normal',
                    'status' => 'published',
                    'is_pinned' => true,
                    'published_at' => $now->subDays(5),
                ]
            );
            AnnouncementAudience::query()->firstOrCreate([
                'announcement_id' => $anuAnn->id,
                'target_type' => 'institution',
                'target_id' => null,
            ]);
        }

        // 2. Notification Preferences
        $channels = ['push', 'email', 'in_app'];
        $categories = ['academic', 'announcements', 'finance', 'events', 'chat', 'library', 'services'];
        $prefUsers = collect([$primaryStudent, $instructor, $admin, $advisor])
            ->merge($students->slice(1, 8))
            ->filter();

        foreach ($prefUsers as $pUser) {
            foreach ($channels as $cIdx => $channel) {
                foreach ($categories as $catIdx => $category) {
                    NotificationPreference::query()->updateOrCreate(
                        [
                            'user_id' => $pUser->id,
                            'channel' => $channel,
                            'category' => $category,
                        ],
                        [
                            'is_enabled' => ! ($channel === 'email' && $catIdx === 4),
                            'quiet_hours_start' => $channel === 'push' ? '22:30:00' : null,
                            'quiet_hours_end' => $channel === 'push' ? '07:00:00' : null,
                        ]
                    );
                }
            }
        }

        // 3. Notifications & Deliveries
        $primaryNotifSpecs = [
            ['type' => 'announcement.published', 'title' => 'Urgent: Fall 2026 Academic Calendar Updated', 'body' => 'Add/drop deadline extended to Thursday 23:59.', 'read' => true, 'ageHours' => 140],
            ['type' => 'enrollment.confirmed', 'title' => 'Course Registration Confirmed — CS101', 'body' => 'You are enrolled in CS101 Section A with Dr. Tarek Mansour.', 'read' => true, 'ageHours' => 120],
            ['type' => 'assignment.published', 'title' => 'New Assignment Posted in CS101', 'body' => 'Assignment 1: Asymptotic Complexity Analysis is due in 5 days.', 'read' => false, 'ageHours' => 48],
            ['type' => 'grade.published', 'title' => 'Spring 2026 Final Grades Published', 'body' => 'Your final transcript and GPA for Spring 2026 are now available.', 'read' => true, 'ageHours' => 96],
            ['type' => 'finance.invoice_issued', 'title' => 'Partial Tuition Balance Due — Fall 2026', 'body' => '10,000.00 EGP remaining on your Fall 2026 tuition assessment.', 'read' => false, 'ageHours' => 36],
            ['type' => 'finance.payment_received', 'title' => 'Payment Receipt #PAY-5000', 'body' => 'Received 5,000.00 EGP installment via Stripe.', 'read' => true, 'ageHours' => 72],
            ['type' => 'event.reminder', 'title' => 'Tomorrow: CU Tech Career Fair 2026', 'body' => 'Starts at 10:00 AM in Exhibition Hall B. Bring your QR ticket.', 'read' => false, 'ageHours' => 18],
            ['type' => 'service_request.updated', 'title' => 'Transcript Request Status: Completed', 'body' => 'Your Official Academic Transcript PDF is ready for download.', 'read' => true, 'ageHours' => 60],
            ['type' => 'chat.message', 'title' => 'New Message in CS101 Study Group', 'body' => 'Hossam: Anyone finished problem 3 on recursion trees yet?', 'read' => false, 'ageHours' => 8],
            ['type' => 'library.due_soon', 'title' => 'Library Loan Due in 3 Days', 'body' => 'Clean Architecture copy CU-LIB-0001 is due soon. Renew or return to Central Library.', 'read' => false, 'ageHours' => 4],
            ['type' => 'attendance.recorded', 'title' => 'Attendance Marked Present — CS201', 'body' => 'Session 4 lecture attendance logged on your record.', 'read' => true, 'ageHours' => 24],
            ['type' => 'support_ticket.replied', 'title' => 'Support Agent Replied to Ticket', 'body' => 'We reset your 2FA backup tokens as requested.', 'read' => false, 'ageHours' => 2],
        ];

        $deliveryTargets = [];
        if ($primaryStudent) {
            foreach ($primaryNotifSpecs as $nIdx => $spec) {
                $notif = Notification::query()->firstOrCreate(
                    [
                        'institution_id' => $cu->id,
                        'user_id' => $primaryStudent->id,
                        'title' => $spec['title'],
                    ],
                    [
                        'type' => $spec['type'],
                        'body' => $spec['body'],
                        'data_json' => [
                            'category' => explode('.', $spec['type'])[0],
                            'deep_link' => 'campushub://' . str_replace('.', '/', $spec['type']),
                            'seed_seq' => $nIdx + 1,
                        ],
                        'read_at' => $spec['read'] ? $now->subHours($spec['ageHours'] - 1) : null,
                        'created_at' => $now->subHours($spec['ageHours']),
                    ]
                );
                $deliveryTargets[] = ['notif' => $notif, 'idx' => $nIdx];
            }
        }

        // Notifications for peer students, instructor, advisor, admin
        $otherUsersNotif = collect([$instructor, $admin, $advisor, $registrar])
            ->merge($students->slice(1, 10))
            ->filter();
        foreach ($otherUsersNotif as $uIdx => $targetUser) {
            for ($k = 1; $k <= 3; $k++) {
                $nType = match (($uIdx + $k) % 4) {
                    0 => 'announcement.published',
                    1 => 'grade.approval_requested',
                    2 => 'service_request.assigned',
                    default => 'event.reminder',
                };
                $title = match ($nType) {
                    'announcement.published' => 'Campus Notice: Maintenance & Portal Sync',
                    'grade.approval_requested' => "Gradebook Batch Ready for Review #{$k}",
                    'service_request.assigned' => "New Service Ticket Assigned #{$k}",
                    default => "Upcoming Event Digest #{$k}",
                };
                $notif = Notification::query()->firstOrCreate(
                    [
                        'institution_id' => $cu->id,
                        'user_id' => $targetUser->id,
                        'title' => $title,
                    ],
                    [
                        'type' => $nType,
                        'body' => 'Automated campus activity notification for role-based testing.',
                        'data_json' => ['category' => explode('.', $nType)[0], 'seq' => $k],
                        'read_at' => $k === 1 ? $now->subHours(10 + $uIdx) : null,
                        'created_at' => $now->subHours(15 + $uIdx + $k),
                    ]
                );
                $deliveryTargets[] = ['notif' => $notif, 'idx' => $uIdx + $k];
            }
        }

        foreach ($deliveryTargets as $entry) {
            /** @var Notification $notif */
            $notif = $entry['notif'];
            $idx = $entry['idx'];
            NotificationDelivery::query()->firstOrCreate(
                ['notification_id' => $notif->id, 'channel' => 'in_app'],
                ['status' => 'sent', 'sent_at' => $notif->created_at]
            );
            NotificationDelivery::query()->firstOrCreate(
                ['notification_id' => $notif->id, 'channel' => 'push'],
                [
                    'status' => $idx % 11 === 10 ? 'failed' : ($idx % 5 === 0 ? 'queued' : 'sent'),
                    'sent_at' => ($idx % 11 === 10 || $idx % 5 === 0) ? null : $notif->created_at?->addSeconds(3),
                    'error_message' => $idx % 11 === 10 ? 'FCM_UNREGISTERED_DEVICE_TOKEN' : null,
                ]
            );
        }

        // 4. Events, Registrations, Waitlist & Feedback
        $eventDefs = [
            [
                'title' => 'Freshers Orientation & Campus Tour 2026',
                'description' => 'Guided campus tour, faculty dean welcome speech, and student club booths.',
                'location' => 'Main Grand Auditorium',
                'capacity' => 500,
                'starts_at' => $now->subDays(25)->setTime(9, 0),
                'ends_at' => $now->subDays(25)->setTime(15, 0),
                'status' => 'completed',
                'mode' => 'past',
            ],
            [
                'title' => 'Summer Competitive Coding Bootcamp Showcase',
                'description' => 'Final contest awards and algorithmic problem solving retrospective.',
                'location' => 'FCAI Lecture Hall A',
                'capacity' => 180,
                'starts_at' => $now->subDays(10)->setTime(13, 0),
                'ends_at' => $now->subDays(10)->setTime(18, 0),
                'status' => 'completed',
                'mode' => 'past',
            ],
            [
                'title' => 'CU Annual Tech Career Fair 2026',
                'description' => 'Connect with 45+ engineering, fintech, telecom, and AI employers offering internships and graduate tracks.',
                'location' => 'Central Exhibition Hall B',
                'capacity' => 600,
                'starts_at' => $now->addDays(1)->setTime(10, 0),
                'ends_at' => $now->addDays(1)->setTime(17, 0),
                'status' => 'published',
                'mode' => 'upcoming_registered',
            ],
            [
                'title' => 'FCAI Generative AI Hackathon (36 Hours)',
                'description' => 'Build campus-impacting LLM, vision, and edge mobile solutions in teams of 3–4.',
                'location' => 'Innovation & Entrepreneurship Center',
                'capacity' => 120,
                'starts_at' => $now->addDays(8)->setTime(9, 0),
                'ends_at' => $now->addDays(9)->setTime(21, 0),
                'status' => 'published',
                'mode' => 'upcoming_open',
            ],
            [
                'title' => 'IEEE Research Paper Writing Intensive Workshop',
                'description' => 'Hands-on LaTeX, peer-review, and experimental design clinic limited to 3 seats per cohort.',
                'location' => 'FCAI Seminar Room 302',
                'capacity' => 3,
                'starts_at' => $now->addDays(12)->setTime(11, 0),
                'ends_at' => $now->addDays(12)->setTime(14, 0),
                'status' => 'published',
                'mode' => 'full_waitlist',
            ],
            [
                'title' => 'Cybersecurity Capture The Flag (CTF) Night',
                'description' => 'Web exploitation, reverse engineering, cryptography, and network forensics challenges.',
                'location' => 'Engineering Systems Lab 4',
                'capacity' => 80,
                'starts_at' => $now->addDays(18)->setTime(16, 0),
                'ends_at' => $now->addDays(18)->setTime(22, 0),
                'status' => 'published',
                'mode' => 'upcoming_open',
            ],
            [
                'title' => 'Outdoor Astronomy Night (Postponed Due to Weather)',
                'description' => 'Cancelled telescope observation event — will be rescheduled next month.',
                'location' => 'Observatory Lawn',
                'capacity' => 90,
                'starts_at' => $now->addDays(5)->setTime(20, 0),
                'ends_at' => $now->addDays(5)->setTime(23, 0),
                'status' => 'cancelled',
                'mode' => 'cancelled',
            ],
            [
                'title' => 'Spring 2027 Alumni Entrepreneurship Panel (Draft)',
                'description' => 'Internal draft awaiting final keynote confirmation.',
                'location' => 'Main Auditorium',
                'capacity' => 350,
                'starts_at' => $now->addDays(45)->setTime(14, 0),
                'ends_at' => $now->addDays(45)->setTime(16, 30),
                'status' => 'draft',
                'mode' => 'draft',
            ],
        ];

        foreach ($eventDefs as $eIdx => $def) {
            $event = Event::query()->firstOrCreate(
                ['institution_id' => $cu->id, 'title' => $def['title']],
                [
                    'description' => $def['description'],
                    'location' => $def['location'],
                    'capacity' => $def['capacity'],
                    'registered_count' => 0,
                    'starts_at' => $def['starts_at'],
                    'ends_at' => $def['ends_at'],
                    'status' => $def['status'],
                ]
            );

            $regCount = 0;
            if ($def['mode'] === 'past') {
                $attendees = $students->take(8);
                foreach ($attendees as $aIdx => $st) {
                    $attended = $aIdx < 6;
                    EventRegistration::query()->firstOrCreate(
                        ['event_id' => $event->id, 'user_id' => $st->id],
                        [
                            'institution_id' => $cu->id,
                            'status' => $attended ? 'attended' : 'registered',
                            'checked_in_at' => $attended ? $def['starts_at']->addMinutes(10 + $aIdx * 3) : null,
                        ]
                    );
                    if ($attended && $aIdx < 5) {
                        EventFeedback::query()->firstOrCreate(
                            ['event_id' => $event->id, 'user_id' => $st->id],
                            [
                                'institution_id' => $cu->id,
                                'rating' => $aIdx === 4 ? 4 : 5,
                                'comment' => $aIdx === 0
                                    ? 'Very well organized and helpful campus walkthrough for new students!'
                                    : "Great speakers and clear schedule organization (participant #{$aIdx}).",
                            ]
                        );
                    }
                }
                $regCount = $attendees->count();
            } elseif ($def['mode'] === 'upcoming_registered') {
                $registrants = $students->take(10);
                foreach ($registrants as $st) {
                    EventRegistration::query()->firstOrCreate(
                        ['event_id' => $event->id, 'user_id' => $st->id],
                        [
                            'institution_id' => $cu->id,
                            'status' => 'registered',
                            'checked_in_at' => null,
                        ]
                    );
                }
                $regCount = $registrants->count();
            } elseif ($def['mode'] === 'upcoming_open') {
                // Leave primaryStudent UNREGISTERED so client tests can test POST /events/{id}/register
                $peers = $students->slice(2, 5);
                foreach ($peers as $st) {
                    EventRegistration::query()->firstOrCreate(
                        ['event_id' => $event->id, 'user_id' => $st->id],
                        [
                            'institution_id' => $cu->id,
                            'status' => 'registered',
                            'checked_in_at' => null,
                        ]
                    );
                }
                $regCount = $peers->count();
            } elseif ($def['mode'] === 'full_waitlist') {
                // Capacity is 3: seat students 1..3, waitlist students 4..6 (also leave primaryStudent free to test waitlist join!)
                $seated = $students->slice(1, 3)->values();
                foreach ($seated as $st) {
                    EventRegistration::query()->firstOrCreate(
                        ['event_id' => $event->id, 'user_id' => $st->id],
                        [
                            'institution_id' => $cu->id,
                            'status' => 'registered',
                            'checked_in_at' => null,
                        ]
                    );
                }
                $regCount = $seated->count();

                $waitlisted = $students->slice(4, 3)->values();
                foreach ($waitlisted as $wIdx => $st) {
                    DB::table('event_waitlist')->updateOrInsert(
                        ['event_id' => $event->id, 'user_id' => $st->id],
                        ['position' => $wIdx + 1, 'created_at' => $now->subHours(6 - $wIdx)]
                    );
                }
            }

            if ($regCount > 0 && (int) $event->registered_count !== $regCount) {
                $event->forceFill(['registered_count' => $regCount])->save();
            }
        }

        if ($anu) {
            Event::query()->firstOrCreate(
                ['institution_id' => $anu->id, 'title' => 'ANU Maritime Engineering Expo'],
                [
                    'description' => 'Alexandria National University isolated tenant event.',
                    'location' => 'ANU Waterfront Hall',
                    'capacity' => 100,
                    'registered_count' => 0,
                    'starts_at' => $now->addDays(15)->setTime(10, 0),
                    'ends_at' => $now->addDays(15)->setTime(16, 0),
                    'status' => 'published',
                ]
            );
        }
    }
}
