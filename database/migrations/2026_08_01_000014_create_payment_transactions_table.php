<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    public function up(): void
    {
        Schema::create('payment_transactions', function (Blueprint $table): void {
            $table->id();
            $table->char('public_id', 26)->unique();
            $table->foreignId('institution_id')->constrained('institutions')->restrictOnDelete();
            $table->foreignId('payment_intent_id')->constrained('payment_intents')->restrictOnDelete();
            $table->string('provider_transaction_id', 128)->unique();
            $table->decimal('amount', 12, 2);
            $table->char('currency', 3)->default('EGP');
            $table->string('type', 24)->default('charge');
            $table->string('status', 24)->default('succeeded');
            $table->timestamp('created_at')->useCurrent();
        });
    }

    public function down(): void
    {
        Schema::dropIfExists('payment_transactions');
    }
};
