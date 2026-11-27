<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('student_course_grades', function (Blueprint $table): void {
            $table->id();
            $table->char('public_id', 26)->unique();
            $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
            $table->foreignId('enrollment_id')->unique()->constrained('enrollments')->restrictOnDelete();
            $table->foreignId('grading_scheme_id')->constrained('grading_schemes')->restrictOnDelete();
            $table->decimal('total_score', 6, 2)->default(0.00);
            $table->string('letter_grade', 8)->nullable();
            $table->decimal('grade_points', 4, 3)->nullable();
            $table->string('status', 24)->default('draft');
            $table->timestamp('published_at')->nullable();
            $table->timestamps();
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('student_course_grades');
    }
};
