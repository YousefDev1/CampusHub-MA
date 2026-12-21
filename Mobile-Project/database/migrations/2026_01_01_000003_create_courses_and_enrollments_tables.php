<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('courses', function (Blueprint $table): void {
            $table->id();
            $table->string('public_id', 36)->unique();
            $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
            $table->foreignId('department_id')->constrained('departments')->restrictOnDelete();
            $table->string('code', 32);
            $table->string('title');
            $table->decimal('credits', 4, 2)->default(3.00);
            $table->boolean('is_active')->default(true);
            $table->timestamps();
            $table->softDeletes()->index();

            $table->unique(['institution_id', 'code']);
        });

        Schema::create('course_offerings', function (Blueprint $table): void {
            $table->id();
            $table->string('public_id', 36)->unique();
            $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
            $table->foreignId('course_id')->constrained('courses')->restrictOnDelete();
            $table->foreignId('term_id')->constrained('terms')->restrictOnDelete();
            $table->unsignedInteger('capacity')->default(60);
            $table->unsignedInteger('enrolled_count')->default(0);
            $table->string('status', 24)->default('open');
            $table->timestamps();
            $table->softDeletes()->index();
        });

        Schema::create('course_sections', function (Blueprint $table): void {
            $table->id();
            $table->string('public_id', 36)->unique();
            $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
            $table->foreignId('course_offering_id')->constrained('course_offerings')->restrictOnDelete();
            $table->string('section_code', 32);
            $table->unsignedInteger('capacity')->default(60);
            $table->unsignedInteger('enrolled_count')->default(0);
            $table->timestamps();
        });

        Schema::create('course_instructors', function (Blueprint $table): void {
            $table->id();
            $table->foreignId('course_section_id')->constrained('course_sections')->cascadeOnDelete();
            $table->foreignId('employee_id')->constrained('employees')->restrictOnDelete();
            $table->string('role', 32)->default('primary');
            $table->timestamps();
        });

        Schema::create('enrollments', function (Blueprint $table): void {
            $table->id();
            $table->string('public_id', 36)->unique();
            $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
            $table->foreignId('student_id')->constrained('students')->restrictOnDelete();
            $table->foreignId('course_offering_id')->constrained('course_offerings')->restrictOnDelete();
            $table->foreignId('course_section_id')->nullable()->constrained('course_sections')->restrictOnDelete();
            $table->string('status', 24)->default('enrolled');
            $table->timestamp('enrolled_at')->nullable();
            $table->timestamp('dropped_at')->nullable();
            $table->timestamps();
            $table->softDeletes()->index();

            $table->unique(['student_id', 'course_offering_id']);
            $table->index(['institution_id', 'status', 'course_offering_id'], 'idx_enrollments_inst_status_offering');
        });

        Schema::create('course_materials', function (Blueprint $table): void {
            $table->id();
            $table->string('public_id', 36)->unique();
            $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
            $table->foreignId('course_offering_id')->constrained('course_offerings')->restrictOnDelete();
            $table->unsignedBigInteger('media_file_id')->nullable()->index();
            $table->string('external_url', 2048)->nullable();
            $table->string('title');
            $table->boolean('is_published')->default(true);
            $table->timestamps();
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('course_materials');
        Schema::dropIfExists('enrollments');
        Schema::dropIfExists('course_instructors');
        Schema::dropIfExists('course_sections');
        Schema::dropIfExists('course_offerings');
        Schema::dropIfExists('courses');
    }
};
