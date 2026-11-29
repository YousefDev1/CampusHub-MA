<?php

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('processed_events', function (Blueprint $table) {
            $table->id();
            $table->char('event_id', 26);
            $table->string('consumer', 120);
            $table->timestamp('processed_at')->useCurrent();

            $table->unique(['event_id', 'consumer'], 'processed_events_unique');
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('processed_events');
    }
};
