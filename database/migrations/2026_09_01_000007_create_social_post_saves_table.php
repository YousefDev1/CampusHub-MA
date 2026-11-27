<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        if (! Schema::hasTable('social_post_saves')) {
            Schema::create('social_post_saves', function (Blueprint $table): void {
                $table->id();
                $table->foreignId('social_post_id')->constrained('social_posts')->cascadeOnDelete();
                $table->unsignedBigInteger('user_id');
                $table->timestamp('created_at')->useCurrent();

                $table->unique(['social_post_id', 'user_id']);
            });
        }
    }

    public function down(): void
    {
        Schema::dropIfExists('social_post_saves');
    }
};
