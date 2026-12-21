<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('institutions', function (Blueprint $table): void {
            $table->id();
            $table->string('public_id', 36)->unique();
            $table->string('name');
            $table->string('code', 32)->unique();
            $table->string('status', 24)->default('active');
            $table->string('timezone', 64)->default('UTC');
            $table->string('default_locale', 16)->default('en');
            $table->json('settings_json')->nullable();
            $table->timestamps();
        });

        Schema::create('campuses', function (Blueprint $table): void {
            $table->id();
            $table->string('public_id', 36)->unique();
            $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
            $table->string('name');
            $table->string('code', 32);
            $table->string('timezone', 64)->nullable();
            $table->string('status', 24)->default('active');
            $table->timestamps();

            $table->unique(['institution_id', 'code']);
        });

        Schema::create('users', function (Blueprint $table): void {
            $table->id();
            $table->string('public_id', 36)->unique();
            $table->foreignId('institution_id')->nullable()->constrained('institutions')->nullOnDelete();
            $table->string('user_code', 32)->nullable()->unique();
            $table->string('name');
            $table->string('name_ar')->nullable();
            $table->string('email')->unique();
            $table->string('phone', 32)->nullable();
            $table->string('avatar_media_id', 36)->nullable();
            $table->timestamp('email_verified_at')->nullable();
            $table->string('password');
            $table->string('status', 24)->default('active')->index();
            $table->timestamp('tokens_invalid_before')->nullable();
            $table->timestamp('last_login_at')->nullable();
            $table->rememberToken();
            $table->timestamps();
            $table->softDeletes()->index();
        });

        Schema::create('profiles', function (Blueprint $table): void {
            $table->foreignId('user_id')->primary()->constrained('users')->cascadeOnDelete();
            $table->string('preferred_locale', 16)->default('en');
            $table->string('timezone', 64)->nullable();
            $table->text('bio')->nullable();
            $table->timestamps();
        });

        Schema::create('roles', function (Blueprint $table): void {
            $table->id();
            $table->string('slug', 64)->unique();
            $table->string('name');
            $table->string('scope_level', 32)->default('institution');
            $table->boolean('is_system')->default(true);
            $table->timestamps();
        });

        Schema::create('user_role_assignments', function (Blueprint $table): void {
            $table->id();
            $table->foreignId('user_id')->constrained('users')->cascadeOnDelete();
            $table->foreignId('role_id')->constrained('roles')->restrictOnDelete();
            $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
            $table->string('scope_type', 32)->default('institution');
            $table->unsignedBigInteger('scope_id')->nullable();
            $table->boolean('is_active')->default(true);
            $table->timestamps();

            $table->index(['user_id', 'is_active']);
        });

        Schema::create('refresh_tokens', function (Blueprint $table): void {
            $table->id();
            $table->foreignId('user_id')->constrained('users')->cascadeOnDelete();
            $table->string('family_id', 64)->index();
            $table->string('jti', 64)->unique();
            $table->string('token_hash', 128)->unique();
            $table->unsignedBigInteger('parent_id')->nullable();
            $table->unsignedBigInteger('replaced_by_id')->nullable();
            $table->unsignedBigInteger('device_id')->nullable();
            $table->string('ip_address', 45)->nullable();
            $table->timestamp('last_used_at')->nullable();
            $table->timestamp('revoked_at')->nullable();
            $table->string('revoked_reason', 64)->nullable();
            $table->timestamp('expires_at')->useCurrent()->index();
            $table->timestamps();
        });

        Schema::create('user_devices', function (Blueprint $table): void {
            $table->id();
            $table->string('public_id', 36)->unique();
            $table->foreignId('user_id')->constrained('users')->cascadeOnDelete();
            $table->string('device_uuid', 128);
            $table->string('device_name')->nullable();
            $table->string('platform', 32);
            $table->string('push_token', 512)->nullable();
            $table->boolean('is_active')->default(true);
            $table->timestamp('last_seen_at')->nullable();
            $table->timestamps();

            $table->unique(['user_id', 'device_uuid']);
        });

        Schema::create('employees', function (Blueprint $table): void {
            $table->id();
            $table->string('public_id', 36)->unique();
            $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
            $table->foreignId('user_id')->constrained('users')->restrictOnDelete();
            $table->string('employee_number', 64);
            $table->string('title')->nullable();
            $table->string('status', 24)->default('active');
            $table->timestamps();
            $table->softDeletes()->index();

            $table->unique(['institution_id', 'employee_number']);
        });

        Schema::create('students', function (Blueprint $table): void {
            $table->id();
            $table->string('public_id', 36)->unique();
            $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
            $table->foreignId('user_id')->constrained('users')->restrictOnDelete();
            $table->unsignedBigInteger('department_id')->nullable()->index();
            $table->unsignedBigInteger('program_id')->nullable()->index();
            $table->unsignedBigInteger('advisor_employee_id')->nullable()->index();
            $table->string('student_number', 64);
            $table->string('academic_level', 64)->nullable();
            $table->decimal('gpa', 4, 3)->nullable();
            $table->decimal('completed_credits', 6, 2)->nullable();
            $table->decimal('total_required_credits', 6, 2)->nullable();
            $table->string('status', 24)->default('active');
            $table->timestamps();
            $table->softDeletes()->index();

            $table->unique(['institution_id', 'student_number']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('students');
        Schema::dropIfExists('employees');
        Schema::dropIfExists('user_devices');
        Schema::dropIfExists('refresh_tokens');
        Schema::dropIfExists('user_role_assignments');
        Schema::dropIfExists('roles');
        Schema::dropIfExists('profiles');
        Schema::dropIfExists('users');
        Schema::dropIfExists('campuses');
        Schema::dropIfExists('institutions');
    }
};
