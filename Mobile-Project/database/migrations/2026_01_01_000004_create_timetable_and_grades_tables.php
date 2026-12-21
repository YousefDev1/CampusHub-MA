<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('class_sessions', function (Blueprint $table): void {
            $table->id();
            $table->string('public_id', 36)->unique();
            $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
            $table->foreignId('course_section_id')->constrained('course_sections')->restrictOnDelete();
            $table->foreignId('room_id')->nullable()->constrained('rooms')->restrictOnDelete();
            $table->foreignId('instructor_employee_id')->nullable()->constrained('employees')->restrictOnDelete();
            $table->unsignedTinyInteger('day_of_week');
            $table->time('starts_at');
            $table->time('ends_at');
            $table->timestamps();

            $table->index(['institution_id', 'day_of_week', 'starts_at']);
        });

        Schema::create('grading_schemes', function (Blueprint $table): void {
            $table->id();
            $table->string('public_id', 36)->unique();
            $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
            $table->string('name');
            $table->json('scale_json');
            $table->boolean('is_default')->default(false);
            $table->timestamps();
        });

        Schema::create('student_course_grades', function (Blueprint $table): void {
            $table->id();
            $table->string('public_id', 36)->unique();
            $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
            $table->foreignId('enrollment_id')->constrained('enrollments')->restrictOnDelete();
            $table->foreignId('grading_scheme_id')->constrained('grading_schemes')->restrictOnDelete();
            $table->decimal('coursework_score', 6, 2)->default(0);
            $table->decimal('final_score', 6, 2)->default(0);
            $table->decimal('total_score', 6, 2)->default(0);
            $table->string('letter_grade', 8)->nullable();
            $table->decimal('grade_points', 4, 3)->nullable();
            $table->string('status', 24)->default('draft')->index();
            $table->timestamp('published_at')->nullable();
            $table->timestamps();
            $table->softDeletes()->index();

            $table->unique('enrollment_id');
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('student_course_grades');
        Schema::dropIfExists('grading_schemes');
        Schema::dropIfExists('class_sessions');
    }
};
