<?php

declare(strict_types=1);

namespace Database\Seeders;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\User;
use App\Shared\Infrastructure\Models\MediaFile;
use Illuminate\Database\Seeder;
use Illuminate\Support\Facades\DB;
use Illuminate\Support\Str;

class PlatformAndMediaSeeder extends Seeder
{
    public function run(): void
    {
        $cu = Institution::query()->where('code', 'SGU')->firstOrFail();
        $anu = Institution::query()->where('code', 'ANU')->first();
        $admin = User::query()->where('email', 'admin@sgu.edu.eg')->firstOrFail();
        $instructor = User::query()->where('email', 'instructor@sgu.edu.eg')->firstOrFail();
        $student = User::query()
            ->where('email', 'youesfabuaysa.dev@gmail.com')
            ->orWhere('user_code', '260001')
            ->firstOrFail();

        // 1. Platform Settings (Global + CU Institution-Scoped)
        $settings = [
            ['inst' => null, 'key' => 'maintenance_mode', 'val' => ['enabled' => false, 'banner' => 'All Campus Hub services operational.'], 'public' => true],
            ['inst' => null, 'key' => 'mobile_min_version', 'val' => ['android' => '1.2.0', 'ios' => '1.2.0', 'force_update' => false], 'public' => true],
            ['inst' => null, 'key' => 'supported_locales', 'val' => ['en', 'ar'], 'public' => true],
            ['inst' => $cu->id, 'key' => 'academic_registration_open', 'val' => ['enabled' => true, 'term_code' => 'FALL26'], 'public' => true],
            ['inst' => $cu->id, 'key' => 'library_policy', 'val' => ['max_active_loans' => 5, 'loan_days' => 14, 'reservation_days' => 3], 'public' => true],
            ['inst' => $cu->id, 'key' => 'finance_gateway_config', 'val' => ['providers' => ['stripe', 'stripe_like'], 'default_currency' => 'EGP', 'late_fee_pct' => 5], 'public' => false],
            ['inst' => $cu->id, 'key' => 'chat_limits', 'val' => ['edit_window_minutes' => 15, 'max_media_attachments' => 10], 'public' => true],
        ];

        foreach ($settings as $idx => $s) {
            $existing = DB::table('platform_settings')
                ->where('key', $s['key'])
                ->when($s['inst'] !== null, fn ($q) => $q->where('institution_id', $s['inst']), fn ($q) => $q->whereNull('institution_id'))
                ->first();

            $payload = [
                'value_json' => json_encode($s['val'], JSON_THROW_ON_ERROR),
                'is_public' => $s['public'],
                'updated_at' => now(),
            ];
            if ($existing) {
                DB::table('platform_settings')->where('id', $existing->id)->update($payload);
            } else {
                DB::table('platform_settings')->insert(array_merge($payload, [
                    'public_id' => sprintf('01SEEDSETTING%013d', $idx + 1),
                    'institution_id' => $s['inst'],
                    'key' => $s['key'],
                    'created_at' => now(),
                ]));
            }
        }

        // 2. Media Files (across all categories & scan_status states: clean, pending, infected)
        $mediaItems = [
            ['pub' => '01SEEDMEDIA000000000000001', 'user' => $student->id, 'cat' => 'avatars', 'name' => 'omar_avatar.jpg', 'mime' => 'image/jpeg', 'size' => 245760, 'scan' => 'clean'],
            ['pub' => '01SEEDMEDIA000000000000002', 'user' => $instructor->id, 'cat' => 'avatars', 'name' => 'dr_sara_avatar.png', 'mime' => 'image/png', 'size' => 312400, 'scan' => 'clean'],
            ['pub' => '01SEEDMEDIA000000000000003', 'user' => $instructor->id, 'cat' => 'courses', 'name' => 'CS101_Week01_Intro.pdf', 'mime' => 'application/pdf', 'size' => 1843200, 'scan' => 'clean'],
            ['pub' => '01SEEDMEDIA000000000000004', 'user' => $instructor->id, 'cat' => 'courses', 'name' => 'CS101_Week02_Complexity.pdf', 'mime' => 'application/pdf', 'size' => 2150400, 'scan' => 'clean'],
            ['pub' => '01SEEDMEDIA000000000000005', 'user' => $instructor->id, 'cat' => 'courses', 'name' => 'CS201_Trees_Graphs.pdf', 'mime' => 'application/pdf', 'size' => 3100000, 'scan' => 'clean'],
            ['pub' => '01SEEDMEDIA000000000000006', 'user' => $instructor->id, 'cat' => 'assignments', 'name' => 'Lab01_Specification.pdf', 'mime' => 'application/pdf', 'size' => 520192, 'scan' => 'clean'],
            ['pub' => '01SEEDMEDIA000000000000007', 'user' => $student->id, 'cat' => 'assignment_submission', 'name' => 'Omar_Lab01_Solution.pdf', 'mime' => 'application/pdf', 'size' => 890112, 'scan' => 'clean'],
            ['pub' => '01SEEDMEDIA000000000000008', 'user' => $admin->id, 'cat' => 'announcements', 'name' => 'Fall2026_Calendar.pdf', 'mime' => 'application/pdf', 'size' => 640000, 'scan' => 'clean'],
            ['pub' => '01SEEDMEDIA000000000000009', 'user' => $admin->id, 'cat' => 'events', 'name' => 'Tech_Summit_Banner.png', 'mime' => 'image/png', 'size' => 1240000, 'scan' => 'clean'],
            ['pub' => '01SEEDMEDIA000000000000010', 'user' => $student->id, 'cat' => 'administrative-documents', 'name' => 'National_ID_Scan.pdf', 'mime' => 'application/pdf', 'size' => 410000, 'scan' => 'clean'],
            ['pub' => '01SEEDMEDIA000000000000011', 'user' => $student->id, 'cat' => 'community', 'name' => 'Campus_Library_Sunset.jpg', 'mime' => 'image/jpeg', 'size' => 980000, 'scan' => 'clean'],
            ['pub' => '01SEEDMEDIA000000000000012', 'user' => $student->id, 'cat' => 'support', 'name' => 'Error_Screenshot.png', 'mime' => 'image/png', 'size' => 315000, 'scan' => 'clean'],
            ['pub' => '01SEEDMEDIA000000000000013', 'user' => $student->id, 'cat' => 'general', 'name' => 'Pending_Upload_Sample.pdf', 'mime' => 'application/pdf', 'size' => 128000, 'scan' => 'pending'],
            ['pub' => '01SEEDMEDIA000000000000014', 'user' => $student->id, 'cat' => 'general', 'name' => 'Quarantined_Sample.bin', 'mime' => 'application/octet-stream', 'size' => 4096, 'scan' => 'infected'],
        ];

        foreach ($mediaItems as $m) {
            MediaFile::withoutGlobalScope('institution')->updateOrCreate(
                ['public_id' => $m['pub']],
                [
                    'institution_id' => $cu->id,
                    'uploaded_by' => $m['user'],
                    'disk' => 's3',
                    'object_key' => "campus-hub/universities/{$cu->id}/{$m['cat']}/{$m['pub']}_".$m['name'],
                    'original_name' => $m['name'],
                    'mime_type' => $m['mime'],
                    'size_bytes' => $m['size'],
                    'scan_status' => $m['scan'],
                ]
            );
        }

        // Attach avatar to primary student & instructor
        $student->forceFill(['avatar_media_id' => '01SEEDMEDIA000000000000001'])->save();
        $instructor->forceFill(['avatar_media_id' => '01SEEDMEDIA000000000000002'])->save();

        // 3. Audit Logs, Outbox Events (published + pending + dead-letter), Security Incidents & Revoked Tokens
        $auditLogs = [
            ['pub' => '01SEEDAUDIT000000000000001', 'actor' => $admin->id, 'action' => 'academic.term_activated', 'type' => 'term', 'sub' => 'FALL26', 'meta' => ['term_code' => 'FALL26']],
            ['pub' => '01SEEDAUDIT000000000000002', 'actor' => $instructor->id, 'action' => 'grades.published', 'type' => 'course_offering', 'sub' => 'CS101-FALL26', 'meta' => ['count' => 15]],
            ['pub' => '01SEEDAUDIT000000000000003', 'actor' => $student->id, 'action' => 'auth.login_success', 'type' => 'user', 'sub' => $student->public_id, 'meta' => ['platform' => 'android']],
            ['pub' => '01SEEDAUDIT000000000000004', 'actor' => $admin->id, 'action' => 'finance.fee_assessment_generated', 'type' => 'institution', 'sub' => $cu->public_id, 'meta' => ['term' => 'FALL26']],
        ];
        foreach ($auditLogs as $idx => $a) {
            DB::table('audit_logs')->updateOrInsert(
                ['public_id' => $a['pub']],
                [
                    'institution_id' => $cu->id,
                    'actor_id' => $a['actor'],
                    'action' => $a['action'],
                    'subject_type' => $a['type'],
                    'subject_id' => $a['sub'],
                    'metadata_json' => json_encode($a['meta'], JSON_THROW_ON_ERROR),
                    'ip_address' => '197.45.12.'.(20 + $idx),
                    'created_at' => now()->subHours($idx + 2),
                ]
            );
        }

        $outboxEvents = [
            ['id' => '01SEEDOUTBOX00000000000001', 'agg' => 'enrollment', 'agg_id' => 'seed-enroll-1', 'type' => 'enrollment.confirmed', 'pub_at' => now()->subHours(5), 'fail_at' => null, 'att' => 1, 'err' => null],
            ['id' => '01SEEDOUTBOX00000000000002', 'agg' => 'student_course_grade', 'agg_id' => 'seed-grade-1', 'type' => 'grades.published', 'pub_at' => now()->subHours(3), 'fail_at' => null, 'att' => 1, 'err' => null],
            ['id' => '01SEEDOUTBOX00000000000003', 'agg' => 'announcement', 'agg_id' => 'seed-ann-1', 'type' => 'announcement.published', 'pub_at' => null, 'fail_at' => null, 'att' => 0, 'err' => null],
            ['id' => '01SEEDOUTBOX00000000000004', 'agg' => 'payment_transaction', 'agg_id' => 'seed-pay-1', 'type' => 'payment.succeeded', 'pub_at' => null, 'fail_at' => now()->subHours(2), 'att' => 5, 'err' => 'Simulated RabbitMQ dead-letter timeout for replay testing'],
            ['id' => '01SEEDOUTBOX00000000000005', 'agg' => 'notification', 'agg_id' => 'seed-notif-1', 'type' => 'notification.push_failed', 'pub_at' => null, 'fail_at' => now()->subHour(), 'att' => 3, 'err' => 'FCM temporary 503 upstream error'],
        ];
        foreach ($outboxEvents as $o) {
            DB::table('outbox_events')->updateOrInsert(
                ['event_id' => $o['id']],
                [
                    'aggregate_type' => $o['agg'],
                    'aggregate_id' => $o['agg_id'],
                    'event_type' => $o['type'],
                    'payload' => json_encode(['institution_id' => $cu->id, 'seeded' => true], JSON_THROW_ON_ERROR),
                    'available_at' => now()->subHours(6),
                    'published_at' => $o['pub_at'],
                    'failed_at' => $o['fail_at'],
                    'attempts' => $o['att'],
                    'last_error' => $o['err'],
                    'created_at' => now()->subHours(6),
                    'updated_at' => now(),
                ]
            );
        }

        $incidents = [
            ['pub' => '01SEEDINCIDENT000000000001', 'inst' => $cu->id, 'user' => $student->id, 'type' => 'refresh_token_reuse', 'sev' => 'critical', 'ip' => '41.33.100.55'],
            ['pub' => '01SEEDINCIDENT000000000002', 'inst' => $cu->id, 'user' => null, 'type' => 'brute_force_detected', 'sev' => 'high', 'ip' => '185.220.101.4'],
            ['pub' => '01SEEDINCIDENT000000000003', 'inst' => $cu->id, 'user' => $admin->id, 'type' => 'new_device_admin_login', 'sev' => 'medium', 'ip' => '197.45.12.10'],
        ];
        if ($anu) {
            $incidents[] = ['pub' => '01SEEDINCIDENT000000000004', 'inst' => $anu->id, 'user' => null, 'type' => 'rate_limit_exceeded', 'sev' => 'low', 'ip' => '10.10.1.5'];
        }
        foreach ($incidents as $inc) {
            DB::table('security_incidents')->updateOrInsert(
                ['public_id' => $inc['pub']],
                [
                    'institution_id' => $inc['inst'],
                    'user_id' => $inc['user'],
                    'incident_type' => $inc['type'],
                    'severity' => $inc['sev'],
                    'metadata_json' => json_encode(['source' => 'seeder', 'detected_by' => 'jwt_guard'], JSON_THROW_ON_ERROR),
                    'ip_address' => $inc['ip'],
                    'created_at' => now()->subHours(4),
                ]
            );
        }

        DB::table('jwt_revoked_tokens')->updateOrInsert(
            ['jti' => '01SEEDREVOKEDJTI0000000001'],
            ['reason' => 'logout', 'expires_at' => now()->addMinutes(15), 'created_at' => now()]
        );

        DB::table('idempotency_keys')->updateOrInsert(
            ['key_hash' => hash('sha256', 'seed-idempotency-demo-key-1')],
            [
                'request_fingerprint' => hash('sha256', 'POST|api/v1/enrollments|{}'),
                'response_status' => 201,
                'response_body' => json_encode(['data' => ['status' => 'enrolled']], JSON_THROW_ON_ERROR),
                'expires_at' => now()->addHours(24),
                'created_at' => now(),
                'updated_at' => now(),
            ]
        );

        // 4. Domain Events & Event Deliveries
        $domainEvents = [
            [
                'event_id' => '01SEEDDOMEVT00000000000001',
                'stream_name' => 'enrollment',
                'stream_id' => 'seed-enroll-1',
                'event_type' => 'enrollment.confirmed',
                'version' => 1,
                'institution_id' => $cu->id,
                'actor_id' => $student->id,
                'actor_type' => 'student',
                'request_id' => 'seed-req-001',
                'message' => 'Student enrolled in CS101-FALL26',
                'payload' => ['course_code' => 'CS101', 'term' => 'FALL26'],
            ],
            [
                'event_id' => '01SEEDDOMEVT00000000000002',
                'stream_name' => 'grades',
                'stream_id' => 'seed-grade-1',
                'event_type' => 'grades.published',
                'version' => 1,
                'institution_id' => $cu->id,
                'actor_id' => $instructor->id,
                'actor_type' => 'instructor',
                'request_id' => 'seed-req-002',
                'message' => 'Midterm grades published for CS101',
                'payload' => ['course_code' => 'CS101', 'count' => 15],
            ],
        ];
        foreach ($domainEvents as $de) {
            DB::table('domain_events')->updateOrInsert(
                ['event_id' => $de['event_id']],
                [
                    'stream_name' => $de['stream_name'],
                    'stream_id' => $de['stream_id'],
                    'event_type' => $de['event_type'],
                    'version' => $de['version'],
                    'institution_id' => $de['institution_id'],
                    'actor_id' => $de['actor_id'],
                    'actor_type' => $de['actor_type'],
                    'request_id' => $de['request_id'],
                    'message' => $de['message'],
                    'payload' => json_encode($de['payload'], JSON_THROW_ON_ERROR),
                    'metadata' => json_encode(['source' => 'seeder'], JSON_THROW_ON_ERROR),
                    'occurred_at' => now()->subHours(4),
                ]
            );
        }

        $eventDeliveries = [
            ['event_id' => '01SEEDDOMEVT00000000000001', 'consumer' => 'notifications.enrollment_confirmed', 'status' => 'processed', 'attempts' => 1, 'processed_at' => now()->subHours(3), 'last_error' => null],
            ['event_id' => '01SEEDDOMEVT00000000000002', 'consumer' => 'analytics.grade_aggregator', 'status' => 'pending', 'attempts' => 0, 'processed_at' => null, 'last_error' => null],
        ];
        foreach ($eventDeliveries as $ed) {
            DB::table('event_deliveries')->updateOrInsert(
                ['event_id' => $ed['event_id'], 'consumer' => $ed['consumer']],
                [
                    'status' => $ed['status'],
                    'attempts' => $ed['attempts'],
                    'available_at' => now()->subHours(4),
                    'processed_at' => $ed['processed_at'],
                    'last_error' => $ed['last_error'],
                    'created_at' => now()->subHours(4),
                    'updated_at' => now(),
                ]
            );
        }
        unset($Str);
    }
}
