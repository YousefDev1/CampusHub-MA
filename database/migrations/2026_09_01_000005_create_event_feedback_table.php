<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        if (! Schema::hasTable('event_feedback')) {
            Schema::create('event_feedback', function (Blueprint $table): void {
                $table->id();
                $table->char('public_id', 26)->unique();
                $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
                $table->foreignId('event_id')->constrained('events')->cascadeOnDelete();
                $table->unsignedBigInteger('user_id');
                $table->unsignedTinyInteger('rating');
                $table->text('comment')->nullable();
                $table->timestamps();

                $table->unique(['event_id', 'user_id']);
            });
        }
    }

    public function down(): void
    {
        Schema::dropIfExists('event_feedback');
    }
};
