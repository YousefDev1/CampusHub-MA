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
            $table->char('public_id', 26)->unique()->after('id');
            $table->foreignId('institution_id')->nullable()->after('public_id')->constrained('institutions')->nullOnDelete();
            $table->string('phone', 32)->nullable()->after('email');
            $table->string('status', 24)->default('active')->after('password');
            $table->timestamp('tokens_invalid_before')->nullable()->after('status');
            $table->timestamp('last_login_at')->nullable()->after('tokens_invalid_before');
        });
    }

    public function down(): void
    {
        Schema::table('users', function (Blueprint $table): void {
            $table->dropForeign(['institution_id']);
            $table->dropColumn([
                'public_id',
                'institution_id',
                'phone',
                'status',
                'tokens_invalid_before',
                'last_login_at',
            ]);
        });
    }
};
