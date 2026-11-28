<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::table('enrollments', function (Blueprint $table): void {
            $table->index(['institution_id', 'status', 'course_offering_id'], 'idx_enrollments_inst_status_offering');
        });

        Schema::table('student_fee_assessments', function (Blueprint $table): void {
            $table->index(['institution_id', 'student_id', 'status'], 'idx_fee_assessments_inst_student_status');
        });

        Schema::table('support_tickets', function (Blueprint $table): void {
            $table->index(['institution_id', 'status', 'created_at'], 'idx_support_tickets_inst_status_created');
        });

        Schema::table('service_requests', function (Blueprint $table): void {
            $table->index(['institution_id', 'status', 'created_at'], 'idx_service_requests_inst_status_created');
        });

        Schema::table('announcements', function (Blueprint $table): void {
            $table->index(['institution_id', 'status', 'published_at'], 'idx_announcements_inst_status_published');
        });

        Schema::table('audit_logs', function (Blueprint $table): void {
            $table->index(['institution_id', 'created_at'], 'idx_audit_logs_inst_created');
            $table->index(['actor_id', 'created_at'], 'idx_audit_logs_actor_created');
        });

        Schema::table('outbox_events', function (Blueprint $table): void {
            $table->index(['published_at', 'failed_at', 'created_at'], 'idx_outbox_events_relay');
        });
    }

    public function down(): void
    {
        Schema::table('enrollments', fn (Blueprint $table) => $table->dropIndex('idx_enrollments_inst_status_offering'));
        Schema::table('student_fee_assessments', fn (Blueprint $table) => $table->dropIndex('idx_fee_assessments_inst_student_status'));
        Schema::table('support_tickets', fn (Blueprint $table) => $table->dropIndex('idx_support_tickets_inst_status_created'));
        Schema::table('service_requests', fn (Blueprint $table) => $table->dropIndex('idx_service_requests_inst_status_created'));
        Schema::table('announcements', fn (Blueprint $table) => $table->dropIndex('idx_announcements_inst_status_published'));
        Schema::table('audit_logs', function (Blueprint $table): void {
            $table->dropIndex('idx_audit_logs_inst_created');
            $table->dropIndex('idx_audit_logs_actor_created');
        });
        Schema::table('outbox_events', fn (Blueprint $table) => $table->dropIndex('idx_outbox_events_relay'));
    }
};
