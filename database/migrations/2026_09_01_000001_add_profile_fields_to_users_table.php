<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::table('users', function (Blueprint $table): void {
            if (! Schema::hasColumn('users', 'name_ar')) {
                $table->string('name_ar', 120)->nullable()->after('name');
            }
            if (! Schema::hasColumn('users', 'avatar_media_id')) {
                $table->char('avatar_media_id', 26)->nullable()->after('phone');
            }
            if (! Schema::hasColumn('users', 'two_factor_enabled')) {
                $table->boolean('two_factor_enabled')->default(false)->after('status');
            }
            if (! Schema::hasColumn('users', 'two_factor_secret')) {
                $table->string('two_factor_secret', 128)->nullable()->after('two_factor_enabled');
            }
        });
    }

    public function down(): void
    {
        Schema::table('users', function (Blueprint $table): void {
            $cols = [];
            foreach (['name_ar', 'avatar_media_id', 'two_factor_enabled', 'two_factor_secret'] as $col) {
                if (Schema::hasColumn('users', $col)) {
                    $cols[] = $col;
                }
            }
            if (! empty($cols)) {
                $table->dropColumn($cols);
            }
        });
    }
};
