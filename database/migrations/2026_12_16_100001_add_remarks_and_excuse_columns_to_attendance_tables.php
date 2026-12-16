<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        if (Schema::hasTable('attendance_records')) {
            Schema::table('attendance_records', function (Blueprint $table): void {
                if (! Schema::hasColumn('attendance_records', 'remarks')) {
                    $table->text('remarks')->nullable()->after('status');
                }
            });
        }

        if (Schema::hasTable('attendance_excuse_requests')) {
            Schema::table('attendance_excuse_requests', function (Blueprint $table): void {
                if (! Schema::hasColumn('attendance_excuse_requests', 'attachment_media_id')) {
                    $table->foreignId('attachment_media_id')
                        ->nullable()
                        ->after('reason')
                        ->constrained('media_files')
                        ->nullOnDelete();
                }

                if (! Schema::hasColumn('attendance_excuse_requests', 'review_note')) {
                    $table->text('review_note')->nullable()->after('reviewed_by');
                }

                if (! Schema::hasColumn('attendance_excuse_requests', 'reviewed_at')) {
                    $table->timestamp('reviewed_at')->nullable()->after('review_note');
                }
            });
        }
    }

    public function down(): void
    {
        if (Schema::hasTable('attendance_excuse_requests')) {
            Schema::table('attendance_excuse_requests', function (Blueprint $table): void {
                if (Schema::hasColumn('attendance_excuse_requests', 'attachment_media_id')) {
                    $table->dropConstrainedForeignId('attachment_media_id');
                }

                foreach (['reviewed_at', 'review_note'] as $col) {
                    if (Schema::hasColumn('attendance_excuse_requests', $col)) {
                        $table->dropColumn($col);
                    }
                }
            });
        }

        if (Schema::hasTable('attendance_records') && Schema::hasColumn('attendance_records', 'remarks')) {
            Schema::table('attendance_records', function (Blueprint $table): void {
                $table->dropColumn('remarks');
            });
        }
    }
};
