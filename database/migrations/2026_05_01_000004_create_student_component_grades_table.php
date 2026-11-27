<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('student_component_grades', function (Blueprint $table): void {
            $table->id();
            $table->foreignId('student_course_grade_id')->constrained('student_course_grades')->restrictOnDelete();
            $table->foreignId('grading_component_id')->constrained('grading_components')->restrictOnDelete();
            $table->decimal('score', 6, 2);
            $table->unsignedBigInteger('graded_by')->nullable();
            $table->timestamps();

            $table->unique(['student_course_grade_id', 'grading_component_id'], 'scg_component_unique');
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('student_component_grades');
    }
};
