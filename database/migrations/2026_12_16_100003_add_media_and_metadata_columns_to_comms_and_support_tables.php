<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        if (Schema::hasTable('social_posts')) {
            Schema::table('social_posts', function (Blueprint $table): void {
                if (! Schema::hasColumn('social_posts', 'media_ids')) {
                    $table->json('media_ids')->nullable()->after('body');
                }
                if (! Schema::hasColumn('social_posts', 'visibility')) {
                    $table->string('visibility', 32)->nullable()->default('public')->after('status');
                }
            });
        }

        if (Schema::hasTable('announcements')) {
            Schema::table('announcements', function (Blueprint $table): void {
                if (! Schema::hasColumn('announcements', 'title_ar')) {
                    $table->string('title_ar')->nullable()->after('title');
                }
                if (! Schema::hasColumn('announcements', 'body_ar')) {
                    $table->text('body_ar')->nullable()->after('body');
                }
                if (! Schema::hasColumn('announcements', 'scope')) {
                    $table->string('scope', 64)->nullable()->after('priority');
                }
                if (! Schema::hasColumn('announcements', 'course_offering_id')) {
                    $table->foreignId('course_offering_id')
                        ->nullable()
                        ->after('scope')
                        ->constrained('course_offerings')
                        ->nullOnDelete();
                }
            });
        }

        if (Schema::hasTable('support_tickets')) {
            Schema::table('support_tickets', function (Blueprint $table): void {
                if (! Schema::hasColumn('support_tickets', 'assigned_to')) {
                    $table->foreignId('assigned_to')
                        ->nullable()
                        ->after('user_id')
                        ->constrained('users')
                        ->nullOnDelete();
                }
            });
        }
    }

    public function down(): void
    {
        if (Schema::hasTable('support_tickets') && Schema::hasColumn('support_tickets', 'assigned_to')) {
            Schema::table('support_tickets', function (Blueprint $table): void {
                $table->dropConstrainedForeignId('assigned_to');
            });
        }

        if (Schema::hasTable('announcements')) {
            Schema::table('announcements', function (Blueprint $table): void {
                if (Schema::hasColumn('announcements', 'course_offering_id')) {
                    $table->dropConstrainedForeignId('course_offering_id');
                }
                foreach (['scope', 'body_ar', 'title_ar'] as $col) {
                    if (Schema::hasColumn('announcements', $col)) {
                        $table->dropColumn($col);
                    }
                }
            });
        }

        if (Schema::hasTable('social_posts')) {
            Schema::table('social_posts', function (Blueprint $table): void {
                foreach (['visibility', 'media_ids'] as $col) {
                    if (Schema::hasColumn('social_posts', $col)) {
                        $table->dropColumn($col);
                    }
                }
            });
        }
    }
};
