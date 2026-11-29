<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        if (Schema::hasTable('notifications') && ! Schema::hasColumn('notifications', 'operation_key')) {
            Schema::table('notifications', function (Blueprint $table) {
                $table->string('operation_key', 64)->nullable()->unique('notifications_operation_key_unique')->after('id');
            });
        }
    }

    public function down(): void
    {
        if (Schema::hasTable('notifications') && Schema::hasColumn('notifications', 'operation_key')) {
            Schema::table('notifications', function (Blueprint $table) {
                $table->dropUnique('notifications_operation_key_unique');
                $table->dropColumn('operation_key');
            });
        }
    }
};
