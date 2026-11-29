<?php

declare(strict_types=1);

namespace Database\Seeders;

use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\User;
use App\Shared\Infrastructure\Models\MediaFile;
use App\Modules\ServicesSupport\Domain\Models\Complaint;
use App\Modules\ServicesSupport\Domain\Models\ContentReport;
use App\Modules\ServicesSupport\Domain\Models\Conversation;
use App\Modules\ServicesSupport\Domain\Models\ConversationMember;
use App\Modules\ServicesSupport\Domain\Models\Faq;
use App\Modules\ServicesSupport\Domain\Models\Message;
use App\Modules\ServicesSupport\Domain\Models\RequestComment;
use App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue;
use App\Modules\ServicesSupport\Domain\Models\ServiceRequest;
use App\Modules\ServicesSupport\Domain\Models\ServiceWorkflow;
use App\Modules\ServicesSupport\Domain\Models\SupportTicket;
use App\Modules\ServicesSupport\Domain\Models\SupportTicketMessage;
use App\Modules\ServicesSupport\Domain\Models\UserBlock;
use Carbon\CarbonImmutable;
use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

/**
 * Seeds student service catalogue & requests, complaints, support tickets, FAQs,
 * real-time chat conversations (with 40+ messages, replies, attachments, receipts, reactions),
 * user blocks, and moderation content reports.
 */
class ServicesAndChatSeeder extends Seeder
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
        $registrar = $users->get('registrar@sgu.edu.eg') ?? $admin;
        $advisor = $users->get('advisor.hany@sgu.edu.eg') ?? $admin;
        $instructor = $users->get('instructor@sgu.edu.eg') ?? $admin;
        $ta1 = $users->get('staff21@sgu.edu.eg') ?? $instructor;
        $supportAgent = $users->get('support@sgu.edu.eg') ?? $admin;
        $affairs = $users->get('affairs@sgu.edu.eg') ?? $admin;
        $primaryStudent = $users->get('youesfabuaysa.dev@gmail.com') ?? $users->firstWhere('user_code', '260001') ?? $users->get('student@sgu.edu.eg');

        $students = $users->filter(
            static fn (User $u): bool => $u->email === 'youesfabuaysa.dev@gmail.com'
                || $u->user_code === '260001'
                || Str::startsWith($u->email, 'student')
        )->values();

        $csDept = Department::query()->where('institution_id', $cu->id)->where('code', 'CS')->first();
        $cleanMedia = MediaFile::query()
            ->where('institution_id', $cu->id)
            ->where('scan_status', 'clean')
            ->get();

        // 1. Service Catalogue & Workflows
        $catalogueDefs = [
            ['code' => 'TRANSCRIPT', 'name' => 'Official Academic Transcript', 'fee_amount' => 150.00, 'is_active' => true],
            ['code' => 'ENROLLMENT_CERT', 'name' => 'Proof of Enrollment Certificate', 'fee_amount' => 50.00, 'is_active' => true],
            ['code' => 'ID_REPLACEMENT', 'name' => 'Lost Student ID Card Replacement', 'fee_amount' => 100.00, 'is_active' => true],
            ['code' => 'GRADUATION_CLEARANCE', 'name' => 'Graduation Clearance Form', 'fee_amount' => 0.00, 'is_active' => true],
            ['code' => 'COURSE_EQUIVALENCY', 'name' => 'Transfer Credit Equivalency Review', 'fee_amount' => 200.00, 'is_active' => true],
            ['code' => 'DEFERMENT', 'name' => 'Semester Academic Deferment Request', 'fee_amount' => 0.00, 'is_active' => true],
            ['code' => 'MILITARY_DEFER', 'name' => 'Military Deferment Official Letter', 'fee_amount' => 25.00, 'is_active' => true],
            ['code' => 'RECOMMENDATION', 'name' => 'Sealed Faculty Recommendation Letter', 'fee_amount' => 0.00, 'is_active' => true],
            ['code' => 'DORM_APPLICATION', 'name' => 'University Housing Placement Application', 'fee_amount' => 75.00, 'is_active' => true],
            ['code' => 'LOCKER_RENTAL', 'name' => 'Seasonal Lab Locker Assignment', 'fee_amount' => 30.00, 'is_active' => false],
        ];

        $servicesByCode = [];
        foreach ($catalogueDefs as $sDef) {
            $service = ServiceCatalogue::query()->updateOrCreate(
                ['institution_id' => $cu->id, 'code' => $sDef['code']],
                [
                    'name' => $sDef['name'],
                    'fee_amount' => $sDef['fee_amount'],
                    'is_active' => $sDef['is_active'],
                ]
            );
            $servicesByCode[$sDef['code']] = $service;

            ServiceWorkflow::query()->firstOrCreate(
                ['service_catalogue_id' => $service->id, 'version' => 1],
                [
                    'steps_json' => [
                        ['step' => 'submitted', 'actor_role' => 'student', 'sla_hours' => 0],
                        ['step' => 'in_review', 'actor_role' => $sDef['fee_amount'] > 0 ? 'registrar' : 'academic_advisor', 'sla_hours' => 24],
                        ['step' => $sDef['fee_amount'] > 0 ? 'approved' : 'completed', 'actor_role' => 'registrar', 'sla_hours' => 48],
                    ],
                    'is_active' => true,
                ]
            );
        }

        // 2. Service Requests, Documents, Status History & Comments
        $requestSpecs = [
            ['code' => 'TRANSCRIPT', 'studentIdx' => 0, 'status' => 'completed', 'purpose' => 'Summer internship visa application', 'copies' => 2, 'note' => 'Sealed copy picked up + PDF delivered.'],
            ['code' => 'ENROLLMENT_CERT', 'studentIdx' => 0, 'status' => 'in_review', 'purpose' => 'Bank youth account verification', 'copies' => 1, 'note' => 'Under registrar seal verification.'],
            ['code' => 'RECOMMENDATION', 'studentIdx' => 0, 'status' => 'submitted', 'purpose' => 'ETH Zurich exchange scholarship', 'copies' => 1, 'note' => null],
            ['code' => 'COURSE_EQUIVALENCY', 'studentIdx' => 0, 'status' => 'rejected', 'purpose' => 'Online MOOC transfer credit', 'copies' => 1, 'note' => 'Accredited university syllabus transcript required.'],
            ['code' => 'ID_REPLACEMENT', 'studentIdx' => 1, 'status' => 'approved', 'purpose' => 'Damaged RFID chip on card', 'copies' => 1, 'note' => 'Approved; ready for printing desk pickup.'],
            ['code' => 'TRANSCRIPT', 'studentIdx' => 2, 'status' => 'payment_pending', 'purpose' => 'Graduate program admission', 'copies' => 3, 'note' => 'Awaiting EGP 150 invoice settlement.'],
            ['code' => 'DEFERMENT', 'studentIdx' => 3, 'status' => 'in_review', 'purpose' => 'Medical recovery semester pause', 'copies' => 1, 'note' => 'Advisor endorsed; forwarded to Dean.'],
            ['code' => 'DORM_APPLICATION', 'studentIdx' => 4, 'status' => 'approved', 'purpose' => 'Upper Egypt governorate relocation', 'copies' => 1, 'note' => 'Assigned Building 4 Room 212.'],
            ['code' => 'GRADUATION_CLEARANCE', 'studentIdx' => 5, 'status' => 'completed', 'purpose' => 'Final clearance checklist', 'copies' => 1, 'note' => 'Library and lab clearances verified.'],
            ['code' => 'MILITARY_DEFER', 'studentIdx' => 6, 'status' => 'cancelled', 'purpose' => 'Duplicate submission', 'copies' => 1, 'note' => 'Student withdrew duplicate request.'],
            ['code' => 'ENROLLMENT_CERT', 'studentIdx' => 7, 'status' => 'completed', 'purpose' => 'Tax relief dependency letter', 'copies' => 1, 'note' => 'Issued digitally.'],
            ['code' => 'ID_REPLACEMENT', 'studentIdx' => 8, 'status' => 'submitted', 'purpose' => 'Wallet misplaced on commute', 'copies' => 1, 'note' => null],
        ];

        foreach ($requestSpecs as $rIdx => $spec) {
            $requester = $students->get($spec['studentIdx']) ?? $primaryStudent;
            $catalogue = $servicesByCode[$spec['code']] ?? reset($servicesByCode);
            if (! $requester || ! $catalogue) {
                continue;
            }

            $existingReq = ServiceRequest::query()
                ->where('institution_id', $cu->id)
                ->where('service_catalogue_id', $catalogue->id)
                ->where('requester_user_id', $requester->id)
                ->where('status', $spec['status'])
                ->first();

            $serviceReq = $existingReq ?? ServiceRequest::query()->create([
                'institution_id' => $cu->id,
                'service_catalogue_id' => $catalogue->id,
                'requester_user_id' => $requester->id,
                'status' => $spec['status'],
                'payload_json' => [
                    'purpose' => $spec['purpose'],
                    'copies' => $spec['copies'],
                    'delivery_method' => $rIdx % 2 === 0 ? 'digital_and_pickup' : 'pickup',
                    'seed_ref' => 'SR-' . str_pad((string) ($rIdx + 1), 4, '0', STR_PAD_LEFT),
                ],
            ]);

            if ($cleanMedia->isNotEmpty()) {
                $doc = $cleanMedia[($rIdx + 2) % $cleanMedia->count()];
                DB::table('service_request_documents')->updateOrInsert(
                    ['service_request_id' => $serviceReq->id, 'media_file_id' => $doc->id],
                    ['updated_at' => $now, 'created_at' => $now]
                );
            }

            $transitions = match ($spec['status']) {
                'completed' => [
                    [null, 'submitted', $requester->id, 'Request created by student'],
                    ['submitted', 'in_review', $registrar->id, 'Assigned to Registrar Verification Desk'],
                    ['in_review', 'approved', $registrar->id, 'Documents validated'],
                    ['approved', 'completed', $registrar->id, $spec['note']],
                ],
                'approved' => [
                    [null, 'submitted', $requester->id, 'Request submitted'],
                    ['submitted', 'in_review', $registrar->id, 'Picked up by clerk'],
                    ['in_review', 'approved', $registrar->id, $spec['note']],
                ],
                'rejected' => [
                    [null, 'submitted', $requester->id, 'Submitted online'],
                    ['submitted', 'in_review', $advisor->id, 'Credit evaluation initiated'],
                    ['in_review', 'rejected', $advisor->id, $spec['note']],
                ],
                'in_review', 'payment_pending' => [
                    [null, 'submitted', $requester->id, 'Submitted via mobile'],
                    ['submitted', $spec['status'], $registrar->id, $spec['note'] ?? 'Under review'],
                ],
                'cancelled' => [
                    [null, 'submitted', $requester->id, 'Submitted'],
                    ['submitted', 'cancelled', $requester->id, $spec['note']],
                ],
                default => [
                    [null, 'submitted', $requester->id, 'Queued for triage'],
                ],
            };

            foreach ($transitions as $tIdx => [$from, $to, $actorId, $note]) {
                $existsHist = DB::table('request_status_history')
                    ->where('service_request_id', $serviceReq->id)
                    ->where('to_status', $to)
                    ->exists();
                if (! $existsHist) {
                    DB::table('request_status_history')->insert([
                        'service_request_id' => $serviceReq->id,
                        'from_status' => $from,
                        'to_status' => $to,
                        'changed_by' => $actorId,
                        'note' => $note,
                        'created_at' => $now->subDays(max(1, 10 - $tIdx)),
                    ]);
                }
            }

            RequestComment::query()->firstOrCreate(
                [
                    'service_request_id' => $serviceReq->id,
                    'user_id' => $requester->id,
                    'is_internal' => false,
                ],
                ['body' => "Could you confirm the turnaround time for: {$spec['purpose']}?"]
            );

            if ($spec['status'] !== 'submitted') {
                RequestComment::query()->firstOrCreate(
                    [
                        'service_request_id' => $serviceReq->id,
                        'user_id' => $registrar->id,
                        'is_internal' => false,
                    ],
                    ['body' => $spec['note'] ?? 'Your request is currently being processed.']
                );
                RequestComment::query()->firstOrCreate(
                    [
                        'service_request_id' => $serviceReq->id,
                        'user_id' => $registrar->id,
                        'is_internal' => true,
                    ],
                    ['body' => 'Internal note: student enrollment clearance verified in SIS.']
                );
            }
        }

        if ($anu) {
            $anuUser = User::query()->where('institution_id', $anu->id)->first();
            $anuCat = ServiceCatalogue::query()->updateOrCreate(
                ['institution_id' => $anu->id, 'code' => 'TRANSCRIPT'],
                ['name' => 'ANU Official Transcript', 'fee_amount' => 120.00, 'is_active' => true]
            );
            if ($anuUser) {
                ServiceRequest::query()->firstOrCreate(
                    ['institution_id' => $anu->id, 'service_catalogue_id' => $anuCat->id, 'requester_user_id' => $anuUser->id],
                    ['status' => 'submitted', 'payload_json' => ['purpose' => 'ANU tenant verification', 'copies' => 1]]
                );
            }
        }

        // 3. Complaints (anonymous & identified)
        $complaintDefs = [
            ['studentIdx' => 0, 'anon' => false, 'cat' => 'facilities', 'subject' => 'Hall 102 Projector Flickering During Morning Lectures', 'desc' => 'HDMI input drops signal every 10 minutes during CS201 slides.', 'status' => 'resolved'],
            ['studentIdx' => null, 'anon' => true, 'cat' => 'academic', 'subject' => 'Anonymous: Lab TA Grading Rubric Inconsistency', 'desc' => 'Section B and Section C received different penalty deductions for late submissions.', 'status' => 'investigating'],
            ['studentIdx' => 2, 'anon' => false, 'cat' => 'administrative', 'subject' => 'Long Queue at Bursar Window Before Add/Drop Deadline', 'desc' => 'Only one cashier window was open between 12:00 and 14:00.', 'status' => 'open'],
            ['studentIdx' => null, 'anon' => true, 'cat' => 'dining', 'subject' => 'Cafeteria Annex Ventilation & Seating Shortage', 'desc' => 'Peak lunch hours need additional shaded tables outside Building C.', 'status' => 'open'],
            ['studentIdx' => 4, 'anon' => false, 'cat' => 'grading', 'subject' => 'Midterm Appeal Response Overdue Beyond 14 Days', 'desc' => 'Appeal submitted last month has not yet received a rubric breakdown.', 'status' => 'investigating'],
            ['studentIdx' => 6, 'anon' => false, 'cat' => 'facilities', 'subject' => 'Library 3rd Floor Power Outlets Not Working', 'desc' => 'Row D study carrels have two tripped breakers.', 'status' => 'resolved'],
            ['studentIdx' => null, 'anon' => true, 'cat' => 'safety', 'subject' => 'Dim Lighting Along North Walkway After 19:00', 'desc' => 'Two lamp posts near the Engineering gate are burnt out.', 'status' => 'resolved'],
            ['studentIdx' => 9, 'anon' => false, 'cat' => 'administrative', 'subject' => 'Duplicate Hold Notice Appearing After Bank Transfer', 'desc' => 'Cleared fee still showed banner until manual sync.', 'status' => 'dismissed'],
        ];

        foreach ($complaintDefs as $cDef) {
            $u = $cDef['studentIdx'] !== null ? ($students->get($cDef['studentIdx']) ?? $primaryStudent) : null;
            Complaint::query()->firstOrCreate(
                ['institution_id' => $cu->id, 'subject' => $cDef['subject']],
                [
                    'user_id' => $cDef['anon'] ? null : $u?->id,
                    'is_anonymous' => $cDef['anon'],
                    'category' => $cDef['cat'],
                    'description' => $cDef['desc'],
                    'status' => $cDef['status'],
                ]
            );
        }

        // 4. Support Tickets & Messages
        $ticketDefs = [
            ['studentIdx' => 0, 'cat' => 'account', 'subject' => 'Need Recovery Backup Codes for Authenticator App', 'priority' => 'high', 'status' => 'resolved', 'desc' => 'Switched phones and want to confirm my backup recovery codes work.'],
            ['studentIdx' => 0, 'cat' => 'enrollment', 'subject' => 'Waitlist Position Question for CS499 Distributed Systems', 'priority' => 'normal', 'status' => 'open', 'desc' => 'If a seat opens up during Week 2, am I notified automatically by push?'],
            ['studentIdx' => 1, 'cat' => 'technical', 'subject' => 'Mobile App PDF Export Font Rendering in Arabic Transcripts', 'priority' => 'urgent', 'status' => 'in_progress', 'desc' => 'Arabic diacritics clip slightly on iOS PDF viewer preview.'],
            ['studentIdx' => 2, 'cat' => 'finance', 'subject' => 'Double Pending Pre-Authorization on Stripe Checkout', 'priority' => 'urgent', 'status' => 'resolved', 'desc' => 'Saw two holds on my bank SMS when checkout timed out once.'],
            ['studentIdx' => 3, 'cat' => 'library', 'subject' => 'Cannot Reserve Clean Architecture From Mobile Tab', 'priority' => 'low', 'status' => 'closed', 'desc' => 'Was offline on campus basement Wi-Fi when tapping reserve.'],
            ['studentIdx' => 5, 'cat' => 'technical', 'subject' => 'Campus Wi-Fi eduroam Certificate Renewal Guide', 'priority' => 'normal', 'status' => 'open', 'desc' => 'Android 15 asks for domain field during eduroam PEAP setup.'],
            ['studentIdx' => 7, 'cat' => 'general', 'subject' => 'Update Preferred Locale Notification Templates', 'priority' => 'low', 'status' => 'closed', 'desc' => 'Switched locale to Arabic and verified emails updated cleanly.'],
            ['studentIdx' => 8, 'cat' => 'finance', 'subject' => 'Installment Plan Eligibility Check for Lab Fees', 'priority' => 'normal', 'status' => 'in_progress', 'desc' => 'Requesting confirmation whether Lab Fees can be split into two payments.'],
        ];

        foreach ($ticketDefs as $tIdx => $tDef) {
            $owner = $students->get($tDef['studentIdx']) ?? $primaryStudent;
            if (! $owner) {
                continue;
            }
            $ticket = SupportTicket::query()->firstOrCreate(
                ['institution_id' => $cu->id, 'user_id' => $owner->id, 'subject' => $tDef['subject']],
                [
                    'category' => $tDef['cat'],
                    'description' => $tDef['desc'],
                    'priority' => $tDef['priority'],
                    'status' => $tDef['status'],
                ]
            );

            SupportTicketMessage::query()->firstOrCreate(
                ['support_ticket_id' => $ticket->id, 'user_id' => $owner->id, 'body' => $tDef['desc']]
            );
            if ($tDef['status'] !== 'open') {
                SupportTicketMessage::query()->firstOrCreate(
                    [
                        'support_ticket_id' => $ticket->id,
                        'user_id' => $supportAgent->id,
                        'body' => 'Hello! Thank you for contacting Campus Hub Support. We have reviewed your case and applied the fix/clarification above.',
                    ]
                );
                if (in_array($tDef['status'], ['resolved', 'closed'], true)) {
                    SupportTicketMessage::query()->firstOrCreate(
                        [
                            'support_ticket_id' => $ticket->id,
                            'user_id' => $owner->id,
                            'body' => 'Confirmed working on my device now, thanks!',
                        ]
                    );
                }
            }
        }

        // 5. FAQs
        $faqDefs = [
            ['cat' => 'registration', 'order' => 1, 'pub' => true, 'q' => 'How do I add or drop a course during Fall 2026?', 'a' => 'Open Academic -> Offerings in the app, verify prerequisite eligibility, and tap Enroll before the Week 2 deadline.'],
            ['cat' => 'registration', 'order' => 2, 'pub' => true, 'q' => 'How does course waitlist promotion work?', 'a' => 'When an enrolled student drops a full section, the first student in the waitlist queue is automatically notified and promoted in FIFO order.'],
            ['cat' => 'finance', 'order' => 3, 'pub' => true, 'q' => 'Which payment methods are supported for tuition and fees?', 'a' => 'You can pay online via Stripe card checkout, Paymob mobile wallets/cards, or Fawry reference codes, and track receipts in Finance -> Transactions.'],
            ['cat' => 'finance', 'order' => 4, 'pub' => true, 'q' => 'How do I clear a financial hold on my account?', 'a' => 'Settle any overdue assessments in the Finance screen. Holds clear automatically upon confirmed payment webhook receipt.'],
            ['cat' => 'exams', 'order' => 5, 'pub' => true, 'q' => 'What is required to enter an exam hall?', 'a' => 'Arrive 15 minutes early with your physical or in-app Digital Student ID and check your assigned room and seat number in Exams.'],
            ['cat' => 'library', 'order' => 6, 'pub' => true, 'q' => 'How many books can I borrow simultaneously and for how long?', 'a' => 'Undergraduate students may borrow up to 5 physical titles for 14 days each, with up to two 7-day renewals if no reservation exists.'],
            ['cat' => 'services', 'order' => 7, 'pub' => true, 'q' => 'How long does an Official Academic Transcript take?', 'a' => 'Digital signed PDF transcripts are issued within 24–48 business hours after fee confirmation.'],
            ['cat' => 'it_support', 'order' => 8, 'pub' => true, 'q' => 'How do I enable Two-Factor Authentication (2FA)?', 'a' => 'Navigate to Settings -> Security -> Enable 2FA, scan the TOTP QR code with Google Authenticator or Authy, and confirm with a 6-digit OTP.'],
            ['cat' => 'it_support', 'order' => 9, 'pub' => true, 'q' => 'How do I connect to eduroam campus Wi-Fi?', 'a' => 'Select eduroam, choose PEAP/MSCHAPv2, sign in with your full @sgu.edu.eg email and password, and set domain to sgu.edu.eg.'],
            ['cat' => 'graduation', 'order' => 10, 'pub' => true, 'q' => 'When can I submit my Graduation Clearance Form?', 'a' => 'Senior-standing students (Level 4+) may initiate clearance once final semester grades are published and library loans are returned.'],
            ['cat' => 'general', 'order' => 11, 'pub' => true, 'q' => 'How can I submit anonymous campus feedback?', 'a' => 'Open Services -> Complaints and toggle Submit Anonymously before choosing a category.'],
            ['cat' => 'general', 'order' => 12, 'pub' => false, 'q' => 'Draft: Summer 2027 Overseas Exchange Partner FAQ', 'a' => 'Internal draft awaiting International Office partner list confirmation.',],
        ];

        foreach ($faqDefs as $fDef) {
            Faq::query()->updateOrCreate(
                ['institution_id' => $cu->id, 'question' => $fDef['q']],
                [
                    'category' => $fDef['cat'],
                    'answer' => $fDef['a'],
                    'display_order' => $fDef['order'],
                    'is_published' => $fDef['pub'],
                ]
            );
        }

        // 6. Real-Time Chat Conversations, Members, 45+ Messages, Attachments, Receipts & Reactions
        if ($primaryStudent) {
            $this->seedConversations(
                $cu,
                $primaryStudent,
                $advisor,
                $instructor,
                $ta1,
                $students,
                $csDept,
                $cleanMedia,
                $now
            );
        }

        // 7. User Blocks & Moderation Content Reports
        $s1 = $students->get(1);
        $s18 = $students->get(18);
        $s19 = $students->get(19);
        $s20 = $students->get(20);
        if ($s1 && $s18) {
            UserBlock::query()->firstOrCreate(
                ['blocker_user_id' => $s1->id, 'blocked_user_id' => $s18->id],
                ['institution_id' => $cu->id, 'created_at' => $now->subDays(4)]
            );
        }
        if ($s19 && $s20) {
            UserBlock::query()->firstOrCreate(
                ['blocker_user_id' => $s19->id, 'blocked_user_id' => $s20->id],
                ['institution_id' => $cu->id, 'created_at' => $now->subDays(2)]
            );
        }

        $reportSpecs = [
            [
                'reporter' => $primaryStudent,
                'target_type' => 'social_post',
                'target_id' => 'seed-post-01',
                'reason' => 'spam_promotional_link',
                'details' => 'External commercial tutoring promo link posted in study feed.',
                'status' => 'resolved',
                'action' => 'content_removed',
                'reviewer' => $affairs,
                'review_note' => 'Verified spam solicitation; post hidden and author warned.',
            ],
            [
                'reporter' => $students->get(2) ?? $primaryStudent,
                'target_type' => 'social_comment',
                'target_id' => 'seed-comment-04',
                'reason' => 'academic_dishonesty',
                'details' => 'Comment offered paid solution sharing for graded Assignment 1.',
                'status' => 'under_review',
                'action' => 'none',
                'reviewer' => $deanReviewer = $instructor,
                'review_note' => 'Escalated to CS Academic Integrity Committee.',
            ],
            [
                'reporter' => $students->get(3) ?? $primaryStudent,
                'target_type' => 'message',
                'target_id' => 'seed-msg-22',
                'reason' => 'harassment',
                'details' => 'Unwanted repeated off-topic DMs.',
                'status' => 'pending',
                'action' => null,
                'reviewer' => null,
                'review_note' => null,
            ],
            [
                'reporter' => $students->get(5) ?? $primaryStudent,
                'target_type' => 'social_post',
                'target_id' => 'seed-post-11',
                'reason' => 'misinformation',
                'details' => 'Post stated wrong midterm date for CS201.',
                'status' => 'dismissed',
                'action' => 'none',
                'reviewer' => $affairs,
                'review_note' => 'Author corrected post; no policy violation.',
            ],
        ];

        foreach ($reportSpecs as $rep) {
            if (! $rep['reporter']) {
                continue;
            }
            ContentReport::query()->firstOrCreate(
                [
                    'institution_id' => $cu->id,
                    'reporter_user_id' => $rep['reporter']->id,
                    'target_type' => $rep['target_type'],
                    'target_id' => $rep['target_id'],
                ],
                [
                    'reason' => $rep['reason'],
                    'details' => $rep['details'],
                    'target_snapshot_json' => [
                        'target_type' => $rep['target_type'],
                        'target_id' => $rep['target_id'],
                        'captured_at' => $now->subDays(3)->toIso8601ZuluString(),
                    ],
                    'status' => $rep['status'],
                    'moderation_action' => $rep['action'],
                    'reviewed_by' => $rep['reviewer']?->id,
                    'reviewed_at' => $rep['reviewer'] ? $now->subDay() : null,
                    'review_note' => $rep['review_note'],
                ]
            );
        }
    }

    private function seedConversations(
        Institution $cu,
        User $primaryStudent,
        User $advisor,
        User $instructor,
        User $ta1,
        \Illuminate\Support\Collection $students,
        ?Department $csDept,
        \Illuminate\Support\Collection $cleanMedia,
        CarbonImmutable $now
    ): void {
        // Direct conversations with deterministic direct_pair_hash matching ConversationService
        $directPairs = [
            [
                'peer' => $advisor,
                'title' => null,
                'messages' => [
                    [$primaryStudent, 'Hello Dr. Mostafa, could I review my Fall 2026 credit load before add/drop closes?', 180],
                    [$advisor, 'Hi Ahmed! I checked your transcript — taking 15 credits (CS101, CS201, AI301, MATH201, ENG102) keeps a balanced workload.', 170],
                    [$primaryStudent, 'Great, thank you! Should I keep CS499 on waitlist or swap it next term?', 160],
                    [$advisor, 'Keep CS499 for Junior/Senior standing next Spring; I logged an advising approval note for you.', 150],
                ],
            ],
            [
                'peer' => $instructor,
                'title' => null,
                'messages' => [
                    [$primaryStudent, 'Dr. Tarek, I uploaded Assignment 1 early — is test harness input size up to 10^5?', 90],
                    [$instructor, 'Yes, stress-test up to n = 100,000 in under 1.5s. Office hours are tomorrow 13:00 if needed.', 75],
                ],
            ],
            [
                'peer' => $students->get(1),
                'title' => null,
                'messages' => [
                    [$students->get(1), 'Hey! Are you joining the study session at Library floor 2?', 40],
                    [$primaryStudent, 'Heading there right after the CS201 lecture finishes!', 30],
                ],
            ],
        ];

        foreach ($directPairs as $dIdx => $pair) {
            /** @var User|null $peer */
            $peer = $pair['peer'];
            if (! $peer || $peer->id === $primaryStudent->id) {
                continue;
            }
            $minId = min($primaryStudent->id, $peer->id);
            $maxId = max($primaryStudent->id, $peer->id);
            $pairHash = hash('sha256', "{$cu->id}:{$minId}:{$maxId}");

            $conv = Conversation::query()->firstOrCreate(
                ['direct_pair_hash' => $pairHash],
                [
                    'institution_id' => $cu->id,
                    'type' => 'direct',
                    'title' => $pair['title'],
                    'created_by' => $primaryStudent->id,
                ]
            );

            $lastMsg = null;
            foreach ($pair['messages'] as $mIdx => [$sender, $body, $minsAgo]) {
                if (! $sender) {
                    continue;
                }
                $clientMsgId = "seed-dm-{$conv->id}-{$mIdx}";
                $msg = Message::query()->firstOrCreate(
                    ['conversation_id' => $conv->id, 'client_message_id' => $clientMsgId],
                    [
                        'institution_id' => $cu->id,
                        'sender_id' => $sender->id,
                        'message_type' => 'text',
                        'body' => $body,
                        'created_at' => $now->subMinutes($minsAgo),
                    ]
                );
                $lastMsg = $msg;
            }

            foreach ([$primaryStudent, $peer] as $member) {
                ConversationMember::query()->firstOrCreate(
                    ['conversation_id' => $conv->id, 'user_id' => $member->id],
                    [
                        'role' => $member->id === $primaryStudent->id ? 'owner' : 'member',
                        'joined_at' => $now->subDays(10),
                        'last_read_message_id' => $lastMsg?->id,
                    ]
                );
            }

            if ($lastMsg) {
                $conv->forceFill([
                    'last_message_id' => $lastMsg->id,
                    'last_message_at' => $lastMsg->created_at,
                ])->save();
            }
        }

        // Large Group Chat: CS101 Fall 2026 Study Group (45 messages for cursor pagination + media + replies + edits + deletes + reactions)
        $studyGroup = Conversation::query()->firstOrCreate(
            ['institution_id' => $cu->id, 'type' => 'group', 'title' => 'CS101 Fall 2026 Study Group'],
            ['created_by' => $instructor->id]
        );

        $groupParticipants = collect([$instructor, $ta1, $primaryStudent])
            ->merge($students->slice(1, 9))
            ->filter()
            ->values();

        $studyMessages = [];
        for ($i = 1; $i <= 45; $i++) {
            $sender = $groupParticipants[($i - 1) % $groupParticipants->count()];
            $clientMsgId = "seed-group-cs101-{$i}";
            $isMedia = ($i % 15 === 0) && $cleanMedia->isNotEmpty();
            $isSystem = ($i === 1);
            $isReply = ($i > 3 && $i % 7 === 0);
            $isEdited = ($i % 12 === 0 && ! $isSystem);
            $isDeleted = ($i === 19);

            $body = match (true) {
                $isSystem => 'Dr. Tarek Mansour created the CS101 Fall 2026 Study Group.',
                $isDeleted => '[message deleted]',
                $isMedia => 'Uploaded Lab Worksheet & Asymptotic Recurrence Cheat Sheet.',
                default => "Study discussion message #{$i}: " . match ($i % 5) {
                    0 => 'Make sure your Master Theorem cases cover log factors properly.',
                    1 => 'Does anyone want to review binary search invariants before Tuesday lab?',
                    2 => 'The docker container runs PHP 8.3 and GCC 13 out of the box.',
                    3 => 'Check slide 28 for the space complexity proof on recursive merge sort.',
                    default => 'Pinned reminder: office hours in FCAI B-204 from 12:00 to 14:00.',
                },
            };

            $replyId = ($isReply && isset($studyMessages[$i - 3])) ? $studyMessages[$i - 3]->id : null;
            $createdAt = $now->subMinutes((50 - $i) * 20);

            $msg = Message::query()->firstOrCreate(
                ['conversation_id' => $studyGroup->id, 'client_message_id' => $clientMsgId],
                [
                    'institution_id' => $cu->id,
                    'sender_id' => $sender->id,
                    'message_type' => $isSystem ? 'system' : ($isMedia ? 'media' : 'text'),
                    'body' => $body,
                    'reply_to_message_id' => $replyId,
                    'edited_at' => $isEdited ? $createdAt->addMinutes(4) : null,
                    'deleted_at' => $isDeleted ? $createdAt->addMinutes(2) : null,
                    'created_at' => $createdAt,
                ]
            );
            $studyMessages[$i] = $msg;

            if ($isMedia && $cleanMedia->isNotEmpty()) {
                $media = $cleanMedia[$i % $cleanMedia->count()];
                DB::table('message_attachments')->updateOrInsert(
                    ['message_id' => $msg->id, 'media_file_id' => $media->id],
                    ['sort_order' => 0, 'updated_at' => $now, 'created_at' => $now]
                );
            }
        }

        $lastStudyMsg = $studyMessages[45] ?? null;
        $readWatermarkMsg = $studyMessages[40] ?? $lastStudyMsg;
        foreach ($groupParticipants as $gIdx => $member) {
            ConversationMember::query()->firstOrCreate(
                ['conversation_id' => $studyGroup->id, 'user_id' => $member->id],
                [
                    'role' => $gIdx === 0 ? 'owner' : ($gIdx === 1 ? 'admin' : 'member'),
                    'joined_at' => $now->subDays(20),
                    'last_read_message_id' => $member->id === $primaryStudent->id ? $readWatermarkMsg?->id : $lastStudyMsg?->id,
                    'muted_until' => $gIdx === 6 ? $now->addHours(8) : null,
                ]
            );
        }
        if ($lastStudyMsg) {
            $studyGroup->forceFill([
                'last_message_id' => $lastStudyMsg->id,
                'last_message_at' => $lastStudyMsg->created_at,
            ])->save();
        }

        // Message Receipts & Emoji Reactions on recent study group messages
        foreach ([41, 42, 43, 44, 45] as $idx) {
            if (! isset($studyMessages[$idx])) {
                continue;
            }
            $m = $studyMessages[$idx];
            foreach ($groupParticipants->take(5) as $rUser) {
                DB::table('message_receipts')->updateOrInsert(
                    ['message_id' => $m->id, 'user_id' => $rUser->id],
                    [
                        'delivered_at' => $m->created_at?->addSeconds(5),
                        'read_at' => ($rUser->id === $primaryStudent->id && $idx > 42) ? null : $m->created_at?->addMinutes(1),
                    ]
                );
            }
            $emojis = ['👍', '❤️', '🔥'];
            foreach ($groupParticipants->take(3) as $eIdx => $rUser) {
                DB::table('message_reactions')->updateOrInsert(
                    ['message_id' => $m->id, 'user_id' => $rUser->id, 'emoji' => $emojis[$eIdx]],
                    ['created_at' => $now->subMinutes(10)]
                );
            }
        }

        // Senior Capstone Team Group (includes a departed member with left_at)
        $teamChat = Conversation::query()->firstOrCreate(
            ['institution_id' => $cu->id, 'type' => 'group', 'title' => 'Graduation Project Team Alpha'],
            ['created_by' => $primaryStudent->id]
        );
        $teamUsers = collect([$primaryStudent, $students->get(1), $students->get(2), $students->get(3), $students->get(4)])->filter()->values();
        $lastTeamMsg = null;
        foreach (['Sprint 1 architecture diagram is ready!', 'I wired the Sanctum/JWT auth interceptor cleanly.', 'Uploading CI test results now.'] as $idx => $txt) {
            $sender = $teamUsers[$idx % $teamUsers->count()];
            $lastTeamMsg = Message::query()->firstOrCreate(
                ['conversation_id' => $teamChat->id, 'client_message_id' => "seed-team-{$idx}"],
                [
                    'institution_id' => $cu->id,
                    'sender_id' => $sender->id,
                    'message_type' => 'text',
                    'body' => $txt,
                    'created_at' => $now->subHours(6 - $idx),
                ]
            );
        }
        foreach ($teamUsers as $tIdx => $member) {
            ConversationMember::query()->firstOrCreate(
                ['conversation_id' => $teamChat->id, 'user_id' => $member->id],
                [
                    'role' => $tIdx === 0 ? 'owner' : 'member',
                    'joined_at' => $now->subDays(30),
                    'left_at' => $tIdx === $teamUsers->count() - 1 ? $now->subDays(3) : null,
                    'last_read_message_id' => $lastTeamMsg?->id,
                ]
            );
        }
        if ($lastTeamMsg) {
            $teamChat->forceFill(['last_message_id' => $lastTeamMsg->id, 'last_message_at' => $lastTeamMsg->created_at])->save();
        }

        // Department Support Conversation
        if ($csDept) {
            $deptConv = Conversation::query()->firstOrCreate(
                ['institution_id' => $cu->id, 'type' => 'department_support', 'department_id' => $csDept->id],
                ['title' => 'CS Department Student Support Desk', 'created_by' => $advisor->id]
            );
            $deptMsg = Message::query()->firstOrCreate(
                ['conversation_id' => $deptConv->id, 'client_message_id' => 'seed-dept-cs-1'],
                [
                    'institution_id' => $cu->id,
                    'sender_id' => $advisor->id,
                    'message_type' => 'text',
                    'body' => 'Welcome to the CS Department Help Channel. Drop registration or prerequisite override inquiries here.',
                    'created_at' => $now->subDays(2),
                ]
            );
            foreach ([$advisor, $primaryStudent, $ta1] as $mIdx => $member) {
                ConversationMember::query()->firstOrCreate(
                    ['conversation_id' => $deptConv->id, 'user_id' => $member->id],
                    [
                        'role' => $mIdx === 0 ? 'owner' : 'member',
                        'joined_at' => $now->subDays(15),
                        'last_read_message_id' => $deptMsg->id,
                    ]
                );
            }
            $deptConv->forceFill(['last_message_id' => $deptMsg->id, 'last_message_at' => $deptMsg->created_at])->save();
        }
    }
}
