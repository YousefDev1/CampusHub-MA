<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::table('support_tickets', function (Blueprint $table): void {
            if (! Schema::hasColumn('support_tickets', 'category')) {
                $table->string('category', 100)->default('general')->after('user_id');
            }
            if (! Schema::hasColumn('support_tickets', 'description')) {
                $table->text('description')->nullable()->after('subject');
            }
        });
    }

    public function down(): void
    {
        Schema::table('support_tickets', function (Blueprint $table): void {
            if (Schema::hasColumn('support_tickets', 'category')) {
                $table->dropColumn('category');
            }
            if (Schema::hasColumn('support_tickets', 'description')) {
                $table->dropColumn('description');
            }
        });
    }
};
