<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::table('social_groups', function (Blueprint $table): void {
            if (! Schema::hasColumn('social_groups', 'type')) {
                $table->string('type', 24)->default('group')->after('slug');
            }
            $table->index(['institution_id', 'type'], 'idx_social_groups_inst_type');
        });

        Schema::table('announcements', function (Blueprint $table): void {
            $table->index(['institution_id', 'is_pinned', 'id'], 'idx_announcements_inst_pinned_id');
        });

        Schema::table('assignments', function (Blueprint $table): void {
            $table->index(['institution_id', 'course_offering_id'], 'idx_assignments_inst_offering');
        });
    }

    public function down(): void
    {
        Schema::table('social_groups', function (Blueprint $table): void {
            $table->dropIndex('idx_social_groups_inst_type');
            if (Schema::hasColumn('social_groups', 'type')) {
                $table->dropColumn('type');
            }
        });

        Schema::table('announcements', function (Blueprint $table): void {
            $table->dropIndex('idx_announcements_inst_pinned_id');
        });

        Schema::table('assignments', function (Blueprint $table): void {
            $table->dropIndex('idx_assignments_inst_offering');
        });
    }
};
