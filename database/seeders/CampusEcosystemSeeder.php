<?php

declare(strict_types=1);

namespace Database\Seeders;

use App\Modules\Community\Domain\Models\SocialComment;
use App\Modules\Community\Domain\Models\SocialGroup;
use App\Modules\Community\Domain\Models\SocialPost;
use App\Modules\Finance\Domain\Models\FeeType;
use App\Modules\Finance\Domain\Models\FinancialHold;
use App\Modules\Finance\Domain\Models\PaymentIntent;
use App\Modules\Finance\Domain\Models\PaymentTransaction;
use App\Modules\Finance\Domain\Models\PaymentWebhookEvent;
use App\Modules\Finance\Domain\Models\Refund;
use App\Modules\Finance\Domain\Models\StudentFeeAssessment;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Library\Domain\Models\Author;
use App\Modules\Library\Domain\Models\Book;
use App\Modules\Library\Domain\Models\BookCopy;
use App\Modules\Library\Domain\Models\BookLoan;
use App\Modules\Library\Domain\Models\BookReservation;
use Carbon\CarbonImmutable;
use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

/**
 * Seeds the Community social platform (groups, memberships, posts, comments, likes, saves),
 * Library catalog & circulation (authors, books, copies, active/overdue/returned loans, reservations),
 * and Finance & Billing (fee types, EGP/USD assessments, payment intents across Stripe/Paymob/Fawry,
 * transactions, webhook logs, refunds, and active/released financial holds).
 */
class CampusEcosystemSeeder extends Seeder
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
        $financeOfficer = $users->get('finance@sgu.edu.eg') ?? $admin;
        $instructor = $users->get('instructor@sgu.edu.eg') ?? $admin;
        $primaryUser = $users->get('youesfabuaysa.dev@gmail.com') ?? $users->firstWhere('user_code', '260001') ?? $users->get('student@sgu.edu.eg');

        $studentsUsers = $users->filter(
            static fn (User $u): bool => $u->email === 'youesfabuaysa.dev@gmail.com'
                || $u->user_code === '260001'
                || Str::startsWith($u->email, 'student')
        )->values();

        $studentProfiles = Student::query()
            ->where('institution_id', $cu->id)
            ->with('user')
            ->get()
            ->sortBy('id')
            ->values();

        // =========================================================================
        // 1. COMMUNITY: GROUPS, MEMBERS, POSTS, COMMENTS, LIKES, SAVES
        // =========================================================================
        $groupDefs = [
            ['slug' => 'fcai-students', 'name' => 'FCAI Students Club', 'is_private' => false],
            ['slug' => 'cs-competitive-programming', 'name' => 'CU Competitive Programming', 'is_private' => false],
            ['slug' => 'ai-research-circle', 'name' => 'AI & ML Research Circle', 'is_private' => true],
            ['slug' => 'cu-robotics-society', 'name' => 'Cairo Robotics Society', 'is_private' => false],
            ['slug' => 'class-of-2027-seniors', 'name' => 'Class of 2027 Graduation Hub', 'is_private' => true],
            ['slug' => 'campus-photography', 'name' => 'Campus Lens & Media Club', 'is_private' => false],
        ];

        $groupsBySlug = [];
        foreach ($groupDefs as $gIdx => $gDef) {
            $group = SocialGroup::query()->updateOrCreate(
                ['institution_id' => $cu->id, 'slug' => $gDef['slug']],
                ['name' => $gDef['name'], 'is_private' => $gDef['is_private']]
            );
            $groupsBySlug[$gDef['slug']] = $group;

            // social_group_members has created_at (NOT joined_at)
            foreach ($studentsUsers->take(10) as $mIdx => $member) {
                if ($gIdx >= 4 && $mIdx > 5) {
                    continue;
                }
                DB::table('social_group_members')->updateOrInsert(
                    ['social_group_id' => $group->id, 'user_id' => $member->id],
                    [
                        'role' => $mIdx === 0 ? 'admin' : ($mIdx === 1 ? 'moderator' : 'member'),
                        'created_at' => $now->subDays(30 - $mIdx),
                    ]
                );
            }
            if ($gIdx === 2 && $instructor) {
                DB::table('social_group_members')->updateOrInsert(
                    ['social_group_id' => $group->id, 'user_id' => $instructor->id],
                    ['role' => 'admin', 'created_at' => $now->subDays(35)]
                );
            }
        }

        $postSpecs = [
            ['slug' => 'fcai-students', 'authorIdx' => 0, 'status' => 'published', 'body' => 'Looking for 1 backend teammate (Laravel / PostgreSQL) for the FCAI Generative AI Hackathon next Friday!'],
            ['slug' => 'fcai-students', 'authorIdx' => 1, 'status' => 'published', 'body' => 'Summary notes for CS101 Week 1-4 Big-O, Recurrence Trees & Graph BFS/DFS posted in our shared drive!'],
            ['slug' => 'cs-competitive-programming', 'authorIdx' => 2, 'status' => 'published', 'body' => 'ECPC warm-up mashup contest starts tonight at 20:00 — 6 problems ranging from 1100 to 1900 rating.'],
            ['slug' => 'cs-competitive-programming', 'authorIdx' => 0, 'status' => 'published', 'body' => 'Pro tip for DP bitmask transitions: iterate masks sequentially and precompute popcount tables.'],
            ['slug' => 'ai-research-circle', 'authorIdx' => 3, 'status' => 'published', 'body' => 'Weekly paper reading group this Wednesday: Attention Is All You Need vs FlashAttention-2 memory hierarchy.'],
            ['slug' => 'cu-robotics-society', 'authorIdx' => 4, 'status' => 'published', 'body' => '3D printer #2 in Engineering Lab B is calibrated and accepting PETG filament jobs again.'],
            ['slug' => 'class-of-2027-seniors', 'authorIdx' => 5, 'status' => 'published', 'body' => 'Anyone completed graduation clearance Step 3 with the Central Library? Took less than 15 minutes today.'],
            ['slug' => 'campus-photography', 'authorIdx' => 6, 'status' => 'published', 'body' => 'Golden hour shots of the Main Clock Tower after yesterday\'s rain — sharing presets in comments!'],
            ['slug' => null, 'authorIdx' => 0, 'status' => 'published', 'body' => 'Found a silver USB-C hub near Hall 101 podium after CS101 lecture. Left it with the security desk!'],
            ['slug' => null, 'authorIdx' => 7, 'status' => 'published', 'body' => 'Big shoutout to the cafeteria espresso bar staying open until 20:00 during midterm week.'],
            ['slug' => null, 'authorIdx' => 8, 'status' => 'published', 'body' => 'Internships tip: practice clean REST pagination & idempotency keys — came up twice in my fintech interviews!'],
            ['slug' => 'fcai-students', 'authorIdx' => 9, 'status' => 'published', 'body' => 'Which Linux distro do you prefer for kernel and OS lab projects — Ubuntu 24.04 LTS or Fedora Workstation?'],
            ['slug' => null, 'authorIdx' => 10, 'status' => 'published', 'body' => 'Anyone heading to the CU Tech Career Fair tomorrow morning around 10 AM?'],
            ['slug' => 'cs-competitive-programming', 'authorIdx' => 11, 'status' => 'published', 'body' => 'Segment tree lazy propagation cheat sheet with range-add & range-min query templates.'],
            ['slug' => 'ai-research-circle', 'authorIdx' => 12, 'status' => 'published', 'body' => 'Dataset annotation guidelines for Egyptian Arabic OCR benchmark updated.'],
            ['slug' => null, 'authorIdx' => 13, 'status' => 'hidden', 'body' => 'External promotional voucher code post hidden by moderation team.'],
        ];

        $seededPosts = [];
        foreach ($postSpecs as $pIdx => $spec) {
            $author = $studentsUsers->get($spec['authorIdx']) ?? $primaryUser;
            if (! $author) {
                continue;
            }
            $groupId = $spec['slug'] ? ($groupsBySlug[$spec['slug']]->id ?? null) : null;

            $post = SocialPost::query()->firstOrCreate(
                ['institution_id' => $cu->id, 'author_id' => $author->id, 'body' => $spec['body']],
                ['social_group_id' => $groupId, 'status' => $spec['status']]
            );
            $seededPosts[] = $post;

            if ($spec['status'] === 'published') {
                // 2-3 comments on most published posts
                foreach ($studentsUsers->slice(1, 3) as $cIdx => $commenter) {
                    if (($pIdx + $cIdx) % 2 === 0 || $pIdx < 5) {
                        SocialComment::query()->firstOrCreate(
                            [
                                'social_post_id' => $post->id,
                                'author_id' => $commenter->id,
                                'body' => match ($cIdx) {
                                    0 => 'Count me in — sending you a DM now!',
                                    1 => 'Thanks for sharing this, super helpful for exam prep.',
                                    default => 'Bookmarked for later review!',
                                },
                            ]
                        );
                    }
                }

                // Likes (`type = 'like'`)
                foreach ($studentsUsers->take(4 + ($pIdx % 6)) as $liker) {
                    DB::table('social_reactions')->updateOrInsert(
                        ['social_post_id' => $post->id, 'user_id' => $liker->id],
                        ['type' => 'like', 'created_at' => $now->subHours(2 + $pIdx)]
                    );
                }

                // Bookmarks (`social_post_saves`)
                if ($primaryUser && $pIdx % 3 === 0) {
                    DB::table('social_post_saves')->updateOrInsert(
                        ['social_post_id' => $post->id, 'user_id' => $primaryUser->id],
                        ['created_at' => $now->subHours(1 + $pIdx)]
                    );
                }
            }
        }

        // =========================================================================
        // 2. LIBRARY: AUTHORS, BOOKS, COPIES, LOANS & RESERVATIONS
        // =========================================================================
        $bookDefs = [
            ['isbn' => '9780134494166', 'title' => 'Clean Architecture', 'authors' => ['Robert C. Martin'], 'copies' => 5, 'borrowed' => 2, 'maint' => 0],
            ['isbn' => '9780262046305', 'title' => 'Introduction to Algorithms (CLRS 4th Ed.)', 'authors' => ['Thomas H. Cormen', 'Charles E. Leiserson', 'Ronald L. Rivest', 'Clifford Stein'], 'copies' => 6, 'borrowed' => 3, 'maint' => 1],
            ['isbn' => '9781449373320', 'title' => 'Designing Data-Intensive Applications', 'authors' => ['Martin Kleppmann'], 'copies' => 4, 'borrowed' => 2, 'maint' => 0],
            ['isbn' => '9780262035613', 'title' => 'Deep Learning', 'authors' => ['Ian Goodfellow', 'Yoshua Bengio', 'Aaron Courville'], 'copies' => 4, 'borrowed' => 4, 'maint' => 0], // Zero available -> tests waitlist/reserve!
            ['isbn' => '9780136042594', 'title' => 'Artificial Intelligence: A Modern Approach', 'authors' => ['Stuart Russell', 'Peter Norvig'], 'copies' => 4, 'borrowed' => 1, 'maint' => 0],
            ['isbn' => '9781119800361', 'title' => 'Operating System Concepts', 'authors' => ['Abraham Silberschatz', 'Greg Gagne'], 'copies' => 4, 'borrowed' => 1, 'maint' => 1],
            ['isbn' => '9780132126953', 'title' => 'Computer Networks', 'authors' => ['Andrew S. Tanenbaum'], 'copies' => 3, 'borrowed' => 1, 'maint' => 0],
            ['isbn' => '9780078022159', 'title' => 'Database System Concepts', 'authors' => ['Abraham Silberschatz', 'Henry F. Korth'], 'copies' => 4, 'borrowed' => 1, 'maint' => 0],
            ['isbn' => '9780134685991', 'title' => 'Effective Java', 'authors' => ['Joshua Bloch'], 'copies' => 3, 'borrowed' => 0, 'maint' => 0],
            ['isbn' => '9780201633610', 'title' => 'Design Patterns: Elements of Reusable OO Software', 'authors' => ['Erich Gamma', 'Richard Helm', 'Ralph Johnson', 'John Vlissides'], 'copies' => 3, 'borrowed' => 1, 'maint' => 0],
            ['isbn' => '9780984782857', 'title' => 'Cracking the Coding Interview', 'authors' => ['Gayle Laakmann McDowell'], 'copies' => 5, 'borrowed' => 2, 'maint' => 0],
            ['isbn' => '9780135957059', 'title' => 'The Pragmatic Programmer', 'authors' => ['David Thomas', 'Andrew Hunt'], 'copies' => 3, 'borrowed' => 0, 'maint' => 0],
            ['isbn' => '9780702052996', 'title' => 'Gray\'s Anatomy for Students', 'authors' => ['Richard L. Drake'], 'copies' => 3, 'borrowed' => 1, 'maint' => 0],
            ['isbn' => '9780134814971', 'title' => 'Engineering Mechanics: Statics & Dynamics', 'authors' => ['Russell C. Hibbeler'], 'copies' => 3, 'borrowed' => 0, 'maint' => 0],
            ['isbn' => '9781260565553', 'title' => 'Principles of Corporate Finance', 'authors' => ['Richard A. Brealey', 'Stewart C. Myers'], 'copies' => 3, 'borrowed' => 0, 'maint' => 0],
        ];

        $barcodeSeq = 1;
        $seededBooks = [];
        foreach ($bookDefs as $bIdx => $bDef) {
            $availableCount = $bDef['copies'] - $bDef['borrowed'] - $bDef['maint'];
            $book = Book::query()->updateOrCreate(
                ['institution_id' => $cu->id, 'isbn' => $bDef['isbn']],
                [
                    'title' => $bDef['title'],
                    'total_copies' => $bDef['copies'],
                    'available_copies' => max(0, $availableCount),
                ]
            );
            $seededBooks[] = $book;

            foreach ($bDef['authors'] as $authorName) {
                $author = Author::query()->firstOrCreate(['name' => $authorName]);
                DB::table('book_authors')->insertOrIgnore([
                    'book_id' => $book->id,
                    'author_id' => $author->id,
                ]);
            }

            $borrowedCreated = 0;
            $maintCreated = 0;
            $bookCopies = [];
            for ($c = 1; $c <= $bDef['copies']; $c++) {
                $barcode = 'CU-LIB-' . str_pad((string) $barcodeSeq++, 4, '0', STR_PAD_LEFT);
                $status = 'available';
                if ($borrowedCreated < $bDef['borrowed']) {
                    $status = 'borrowed';
                    $borrowedCreated++;
                } elseif ($maintCreated < $bDef['maint']) {
                    $status = 'maintenance';
                    $maintCreated++;
                }

                $copy = BookCopy::query()->updateOrCreate(
                    ['barcode' => $barcode],
                    ['book_id' => $book->id, 'status' => $status]
                );
                $bookCopies[] = $copy;

                if ($status === 'borrowed') {
                    $borrower = ($bIdx === 0 && $borrowedCreated === 1 && $primaryUser)
                        ? $primaryUser
                        : ($studentsUsers->get(($bIdx + $borrowedCreated) % $studentsUsers->count()) ?? $primaryUser);
                    $isOverdue = ($bIdx >= 2 && $borrowedCreated === 1);
                    if ($borrower) {
                        BookLoan::query()->firstOrCreate(
                            ['book_copy_id' => $copy->id, 'user_id' => $borrower->id, 'status' => $isOverdue ? 'overdue' : 'active'],
                            [
                                'institution_id' => $cu->id,
                                'borrowed_at' => $now->subDays($isOverdue ? 24 : 5),
                                'due_at' => $isOverdue ? $now->subDays(4) : $now->addDays(9),
                                'returned_at' => null,
                            ]
                        );
                    }
                }
            }

            // Historical returned loan on first available copy for audit history
            if (isset($bookCopies[0]) && $bookCopies[0]->status === 'available' && $primaryUser && $bIdx < 4) {
                $histUser = $bIdx === 0 ? $primaryUser : ($studentsUsers->get($bIdx + 3) ?? $primaryUser);
                BookLoan::query()->firstOrCreate(
                    ['book_copy_id' => $bookCopies[0]->id, 'user_id' => $histUser->id, 'status' => 'returned'],
                    [
                        'institution_id' => $cu->id,
                        'borrowed_at' => $now->subDays(50),
                        'due_at' => $now->subDays(36),
                        'returned_at' => $now->subDays(38),
                    ]
                );
            }
        }

        // Reservations across reserved / fulfilled / cancelled / expired states
        $reservationSpecs = [
            ['bookIdx' => 3, 'studentIdx' => 0, 'status' => 'reserved', 'expiresDays' => 3], // Deep Learning (0 available)
            ['bookIdx' => 3, 'studentIdx' => 2, 'status' => 'reserved', 'expiresDays' => 2],
            ['bookIdx' => 1, 'studentIdx' => 4, 'status' => 'reserved', 'expiresDays' => 4],
            ['bookIdx' => 0, 'studentIdx' => 5, 'status' => 'fulfilled', 'expiresDays' => -2],
            ['bookIdx' => 2, 'studentIdx' => 6, 'status' => 'cancelled', 'expiresDays' => 1],
            ['bookIdx' => 4, 'studentIdx' => 7, 'status' => 'expired', 'expiresDays' => -5],
        ];
        foreach ($reservationSpecs as $rSpec) {
            $b = $seededBooks[$rSpec['bookIdx']] ?? null;
            $u = $studentsUsers->get($rSpec['studentIdx']) ?? $primaryUser;
            if (! $b || ! $u) {
                continue;
            }
            BookReservation::query()->firstOrCreate(
                ['institution_id' => $cu->id, 'book_id' => $b->id, 'user_id' => $u->id, 'status' => $rSpec['status']],
                ['expires_at' => $now->addDays($rSpec['expiresDays'])]
            );
        }

        // =========================================================================
        // 3. FINANCE: FEE TYPES, ASSESSMENTS, INTENTS, TRANSACTIONS, WEBHOOKS, REFUNDS, HOLDS
        // =========================================================================
        $feeTypeDefs = [
            ['code' => 'TUITION_FALL26', 'name' => 'Fall 2026 Tuition', 'amount' => 15000.00],
            ['code' => 'LAB_FEE', 'name' => 'Engineering & CS Laboratory Fee', 'amount' => 1200.00],
            ['code' => 'REGISTRATION_FEE', 'name' => 'Semester Registration & Digital ID Fee', 'amount' => 650.00],
            ['code' => 'HOUSING_FALL26', 'name' => 'University Dormitory Fall 2026', 'amount' => 4500.00],
            ['code' => 'LIBRARY_FINE', 'name' => 'Overdue Book Administrative Fine', 'amount' => 150.00],
            ['code' => 'EXAM_RETAKE', 'name' => 'Supplementary Exam Sitting Fee', 'amount' => 500.00],
            ['code' => 'INTL_TUITION_USD', 'name' => 'International Track Tuition (USD)', 'amount' => 1800.00],
            ['code' => 'GRADUATION_FEE', 'name' => 'Degree Certificate & Regalia Fee', 'amount' => 950.00],
        ];

        $feesByCode = [];
        foreach ($feeTypeDefs as $fDef) {
            $feesByCode[$fDef['code']] = FeeType::query()->updateOrCreate(
                ['institution_id' => $cu->id, 'code' => $fDef['code']],
                ['name' => $fDef['name'], 'default_amount' => $fDef['amount']]
            );
        }

        // Seed 4 clear assessments for primary student (student@sgu.edu.eg -> first Student profile)
        $primaryProfile = $primaryUser
            ? $studentProfiles->firstWhere('user_id', $primaryUser->id)
            : $studentProfiles->first();

        $assessmentsForPayments = [];
        if ($primaryProfile) {
            $primaryAssessments = [
                ['code' => 'REGISTRATION_FEE', 'total' => '650.00', 'paid' => '650.00', 'curr' => 'EGP', 'status' => 'paid', 'dueDays' => -20],
                ['code' => 'TUITION_FALL26', 'total' => '15000.00', 'paid' => '5000.00', 'curr' => 'EGP', 'status' => 'partially_paid', 'dueDays' => 15],
                ['code' => 'LAB_FEE', 'total' => '1200.00', 'paid' => '0.00', 'curr' => 'EGP', 'status' => 'unpaid', 'dueDays' => 25],
                ['code' => 'LIBRARY_FINE', 'total' => '150.00', 'paid' => '0.00', 'curr' => 'EGP', 'status' => 'overdue', 'dueDays' => -6],
            ];
            foreach ($primaryAssessments as $pa) {
                $ft = $feesByCode[$pa['code']];
                $assessmentsForPayments[] = StudentFeeAssessment::query()->updateOrCreate(
                    ['institution_id' => $cu->id, 'student_id' => $primaryProfile->id, 'fee_type_id' => $ft->id],
                    [
                        'total_amount' => $pa['total'],
                        'paid_amount' => $pa['paid'],
                        'currency' => $pa['curr'],
                        'status' => $pa['status'],
                        'due_date' => $now->addDays($pa['dueDays'])->toDateString(),
                    ]
                );
            }

            // Historical released hold for primary student (keeps happy path unblocked while showing hold history)
            FinancialHold::query()->updateOrCreate(
                ['institution_id' => $cu->id, 'student_id' => $primaryProfile->id, 'reason' => 'Spring 2026 Late Tuition Installment (Cleared)'],
                ['is_active' => false]
            );
        }

        // Seed diverse assessments & holds across 20 peer students (EGP + USD, paid / partially_paid / unpaid / overdue / waived)
        foreach ($studentProfiles->slice(1, 20)->values() as $sIdx => $stProfile) {
            $tuitionFee = $feesByCode[$sIdx >= 17 ? 'INTL_TUITION_USD' : 'TUITION_FALL26'];
            $curr = $sIdx >= 17 ? 'USD' : 'EGP';
            $totalAmt = $tuitionFee->default_amount;

            [$status, $paidAmt, $dueOffset] = match ($sIdx % 5) {
                0 => ['paid', $totalAmt, -10],
                1 => ['partially_paid', number_format(((float) $totalAmt) * 0.4, 2, '.', ''), 14],
                2 => ['unpaid', '0.00', 21],
                3 => ['overdue', '0.00', -12],
                default => ['waived', $totalAmt, -5],
            };

            $assmt = StudentFeeAssessment::query()->updateOrCreate(
                ['institution_id' => $cu->id, 'student_id' => $stProfile->id, 'fee_type_id' => $tuitionFee->id],
                [
                    'total_amount' => $totalAmt,
                    'paid_amount' => $paidAmt,
                    'currency' => $curr,
                    'status' => $status,
                    'due_date' => $now->addDays($dueOffset)->toDateString(),
                ]
            );
            $assessmentsForPayments[] = $assmt;

            // Extra lab fee for engineering/CS peers
            if ($sIdx < 10) {
                $labFee = $feesByCode['LAB_FEE'];
                StudentFeeAssessment::query()->updateOrCreate(
                    ['institution_id' => $cu->id, 'student_id' => $stProfile->id, 'fee_type_id' => $labFee->id],
                    [
                        'total_amount' => $labFee->default_amount,
                        'paid_amount' => $sIdx % 2 === 0 ? $labFee->default_amount : '0.00',
                        'currency' => 'EGP',
                        'status' => $sIdx % 2 === 0 ? 'paid' : 'unpaid',
                        'due_date' => $now->addDays(10)->toDateString(),
                    ]
                );
            }

            // Active financial holds on overdue students 7, 11, 14, 18
            if ($status === 'overdue') {
                FinancialHold::query()->updateOrCreate(
                    ['institution_id' => $cu->id, 'student_id' => $stProfile->id, 'reason' => 'Overdue Fall 2026 Tuition Balance'],
                    ['is_active' => true]
                );
            }
        }

        // Payment Intents, Transactions, Webhooks & Refunds
        $providers = ['stripe', 'paymob', 'fawry'];
        $seededTxns = [];
        foreach (collect($assessmentsForPayments)->take(12)->values() as $idx => $assmt) {
            /** @var Student|null $ownerStudent */
            $ownerStudent = $studentProfiles->firstWhere('id', $assmt->student_id);
            $payerUserId = $ownerStudent?->user_id ?? $primaryUser?->id ?? $admin->id;
            $provider = $providers[$idx % count($providers)];
            $idemKey = 'seed-pi-' . str_pad((string) ($idx + 1), 4, '0', STR_PAD_LEFT);

            $intentStatus = match (true) {
                in_array($assmt->status, ['paid', 'partially_paid'], true) => 'succeeded',
                $idx % 4 === 2 => 'failed',
                default => 'pending',
            };
            $intentAmount = ((float) $assmt->paid_amount) > 0 ? $assmt->paid_amount : $assmt->total_amount;

            $intent = PaymentIntent::query()->updateOrCreate(
                ['idempotency_key' => $idemKey],
                [
                    'institution_id' => $cu->id,
                    'assessment_id' => $assmt->id,
                    'user_id' => $payerUserId,
                    'provider' => $provider,
                    'provider_intent_id' => "{$provider}_pi_seed_{$assmt->id}",
                    'amount' => $intentAmount,
                    'currency' => $assmt->currency,
                    'status' => $intentStatus,
                    'client_secret' => $intentStatus === 'pending' ? "cs_test_seed_{$assmt->id}" : null,
                ]
            );

            if ($intentStatus !== 'pending') {
                $txnStatus = $intentStatus === 'succeeded' ? 'succeeded' : 'failed';
                $providerTxnId = "{$provider}_ch_seed_{$assmt->id}";
                $txn = PaymentTransaction::query()->firstOrCreate(
                    ['provider_transaction_id' => $providerTxnId],
                    [
                        'institution_id' => $cu->id,
                        'payment_intent_id' => $intent->id,
                        'amount' => $intentAmount,
                        'currency' => $assmt->currency,
                        'type' => 'charge',
                        'status' => $txnStatus,
                        'created_at' => $now->subDays(max(1, 15 - $idx)),
                    ]
                );
                if ($txnStatus === 'succeeded') {
                    $seededTxns[] = $txn;
                }

                $evtId = "{$provider}_evt_seed_{$assmt->id}";
                PaymentWebhookEvent::query()->firstOrCreate(
                    ['provider' => $provider, 'provider_event_id' => $evtId],
                    [
                        'payload_json' => [
                            'event_id' => $evtId,
                            'type' => $txnStatus === 'succeeded' ? 'payment_intent.succeeded' : 'payment_intent.payment_failed',
                            'provider_intent_id' => $intent->provider_intent_id,
                            'amount' => (float) $intentAmount,
                            'currency' => $assmt->currency,
                        ],
                        'processed_at' => $now->subDays(max(1, 15 - $idx)),
                    ]
                );
            }
        }

        // Refunds across pending, succeeded, rejected states
        $refundSpecs = [
            ['idx' => 1, 'amount' => '250.00', 'reason' => 'Duplicate registration surcharge refund', 'status' => 'succeeded'],
            ['idx' => 2, 'amount' => '150.00', 'reason' => 'Lab course dropped within refund window', 'status' => 'pending'],
            ['idx' => 3, 'amount' => '100.00', 'reason' => 'Post-deadline withdrawal credit adjustment', 'status' => 'rejected'],
        ];
        foreach ($refundSpecs as $rSpec) {
            $txn = $seededTxns[$rSpec['idx']] ?? ($seededTxns[0] ?? null);
            if (! $txn) {
                continue;
            }
            Refund::query()->firstOrCreate(
                [
                    'institution_id' => $cu->id,
                    'payment_transaction_id' => $txn->id,
                    'reason' => $rSpec['reason'],
                ],
                [
                    'amount' => $rSpec['amount'],
                    'status' => $rSpec['status'],
                    'requested_by' => $financeOfficer->id,
                ]
            );
        }

        // ANU isolated finance & library baseline
        if ($anu) {
            $anuBook = Book::query()->updateOrCreate(
                ['institution_id' => $anu->id, 'isbn' => '9780134494166'],
                ['title' => 'Clean Architecture (ANU Copy)', 'total_copies' => 1, 'available_copies' => 1]
            );
            $anuAuthor = Author::query()->firstOrCreate(['name' => 'Robert C. Martin']);
            DB::table('book_authors')->insertOrIgnore(['book_id' => $anuBook->id, 'author_id' => $anuAuthor->id]);
            BookCopy::query()->updateOrCreate(['barcode' => 'ANU-LIB-0001'], ['book_id' => $anuBook->id, 'status' => 'available']);
            FeeType::query()->updateOrCreate(
                ['institution_id' => $anu->id, 'code' => 'ANU_TUITION'],
                ['name' => 'ANU Tuition Fee', 'default_amount' => 12000.00]
            );
            SocialGroup::query()->updateOrCreate(
                ['institution_id' => $anu->id, 'slug' => 'anu-campus-hub'],
                ['name' => 'ANU Campus Circle', 'is_private' => false]
            );
        }
    }
}
