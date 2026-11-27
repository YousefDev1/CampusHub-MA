<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('social_reactions', function (Blueprint $table): void {
            $table->id();
            $table->foreignId('social_post_id')->constrained('social_posts')->cascadeOnDelete();
            $table->unsignedBigInteger('user_id');
            $table->string('type', 16);
            $table->timestamp('created_at')->useCurrent();

            $table->unique(['social_post_id', 'user_id']);
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('social_reactions');
    }
};
