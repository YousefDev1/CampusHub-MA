<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::table('assignments', function (Blueprint $table): void {
            if (! Schema::hasColumn('assignments', 'description')) {
                $table->text('description')->nullable()->after('title');
            }
            if (! Schema::hasColumn('assignments', 'weight')) {
                $table->decimal('weight', 5, 2)->nullable()->after('max_score');
            }
            if (! Schema::hasColumn('assignments', 'is_published')) {
                $table->boolean('is_published')->default(true)->after('due_at');
            }
        });

        Schema::table('submissions', function (Blueprint $table): void {
            if (! Schema::hasColumn('submissions', 'content')) {
                $table->text('content')->nullable()->after('student_id');
            }
        });

        Schema::table('platform_settings', function (Blueprint $table): void {
            if (! Schema::hasColumn('platform_settings', 'description')) {
                $table->string('description', 500)->nullable()->after('is_public');
            }
        });
    }

    public function down(): void
    {
        Schema::table('assignments', function (Blueprint $table): void {
            foreach (['description', 'weight', 'is_published'] as $col) {
                if (Schema::hasColumn('assignments', $col)) {
                    $table->dropColumn($col);
                }
            }
        });

        Schema::table('submissions', function (Blueprint $table): void {
            if (Schema::hasColumn('submissions', 'content')) {
                $table->dropColumn('content');
            }
        });

        Schema::table('platform_settings', function (Blueprint $table): void {
            if (Schema::hasColumn('platform_settings', 'description')) {
                $table->dropColumn('description');
            }
        });
    }
};
