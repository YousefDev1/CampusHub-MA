<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::table('service_requests', function (Blueprint $table): void {
            if (! Schema::hasColumn('service_requests', 'title')) {
                $table->string('title')->nullable()->after('status');
            }
            if (! Schema::hasColumn('service_requests', 'notes')) {
                $table->text('notes')->nullable()->after('payload_json');
            }
            if (! Schema::hasColumn('service_requests', 'staff_note')) {
                $table->text('staff_note')->nullable()->after('notes');
            }
        });

        Schema::table('complaints', function (Blueprint $table): void {
            if (! Schema::hasColumn('complaints', 'resolution_note')) {
                $table->text('resolution_note')->nullable()->after('status');
            }
            if (! Schema::hasColumn('complaints', 'resolved_by')) {
                $table->unsignedBigInteger('resolved_by')->nullable()->after('resolution_note');
            }
            if (! Schema::hasColumn('complaints', 'resolved_at')) {
                $table->timestamp('resolved_at')->nullable()->after('resolved_by');
            }
        });

        Schema::table('support_tickets', function (Blueprint $table): void {
            if (! Schema::hasColumn('support_tickets', 'rating')) {
                $table->unsignedTinyInteger('rating')->nullable()->after('status');
            }
            if (! Schema::hasColumn('support_tickets', 'feedback')) {
                $table->text('feedback')->nullable()->after('rating');
            }
        });

        Schema::table('faqs', function (Blueprint $table): void {
            if (! Schema::hasColumn('faqs', 'helpful_count')) {
                $table->unsignedInteger('helpful_count')->default(0)->after('is_published');
            }
            if (! Schema::hasColumn('faqs', 'not_helpful_count')) {
                $table->unsignedInteger('not_helpful_count')->default(0)->after('helpful_count');
            }
        });

        Schema::table('departments', function (Blueprint $table): void {
            if (! Schema::hasColumn('departments', 'phone')) {
                $table->string('phone', 64)->nullable()->after('code');
            }
            if (! Schema::hasColumn('departments', 'email')) {
                $table->string('email')->nullable()->after('phone');
            }
            if (! Schema::hasColumn('departments', 'office_location')) {
                $table->string('office_location')->nullable()->after('email');
            }
            if (! Schema::hasColumn('departments', 'head_name')) {
                $table->string('head_name')->nullable()->after('office_location');
            }
        });

        Schema::table('students', function (Blueprint $table): void {
            if (! Schema::hasColumn('students', 'department_id')) {
                $table->unsignedBigInteger('department_id')->nullable()->after('user_id');
            }
            if (! Schema::hasColumn('students', 'program_id')) {
                $table->unsignedBigInteger('program_id')->nullable()->after('department_id');
            }
            if (! Schema::hasColumn('students', 'advisor_employee_id')) {
                $table->unsignedBigInteger('advisor_employee_id')->nullable()->after('program_id');
            }
            if (! Schema::hasColumn('students', 'academic_level')) {
                $table->string('academic_level', 64)->nullable()->after('advisor_employee_id');
            }
            if (! Schema::hasColumn('students', 'gpa')) {
                $table->decimal('gpa', 4, 3)->nullable()->after('academic_level');
            }
            if (! Schema::hasColumn('students', 'completed_credits')) {
                $table->decimal('completed_credits', 6, 2)->nullable()->after('gpa');
            }
            if (! Schema::hasColumn('students', 'total_required_credits')) {
                $table->decimal('total_required_credits', 6, 2)->nullable()->after('completed_credits');
            }
        });
    }

    public function down(): void
    {
        Schema::table('service_requests', function (Blueprint $table): void {
            $cols = array_filter(['title', 'notes', 'staff_note'], fn (string $c): bool => Schema::hasColumn('service_requests', $c));
            if ($cols !== []) {
                $table->dropColumn($cols);
            }
        });

        Schema::table('complaints', function (Blueprint $table): void {
            $cols = array_filter(['resolution_note', 'resolved_by', 'resolved_at'], fn (string $c): bool => Schema::hasColumn('complaints', $c));
            if ($cols !== []) {
                $table->dropColumn($cols);
            }
        });

        Schema::table('support_tickets', function (Blueprint $table): void {
            $cols = array_filter(['rating', 'feedback'], fn (string $c): bool => Schema::hasColumn('support_tickets', $c));
            if ($cols !== []) {
                $table->dropColumn($cols);
            }
        });

        Schema::table('faqs', function (Blueprint $table): void {
            $cols = array_filter(['helpful_count', 'not_helpful_count'], fn (string $c): bool => Schema::hasColumn('faqs', $c));
            if ($cols !== []) {
                $table->dropColumn($cols);
            }
        });

        Schema::table('departments', function (Blueprint $table): void {
            $cols = array_filter(['phone', 'email', 'office_location', 'head_name'], fn (string $c): bool => Schema::hasColumn('departments', $c));
            if ($cols !== []) {
                $table->dropColumn($cols);
            }
        });

        Schema::table('students', function (Blueprint $table): void {
            $cols = array_filter([
                'department_id',
                'program_id',
                'advisor_employee_id',
                'academic_level',
                'gpa',
                'completed_credits',
                'total_required_credits',
            ], fn (string $c): bool => Schema::hasColumn('students', $c));
            if ($cols !== []) {
                $table->dropColumn($cols);
            }
        });
    }
};
