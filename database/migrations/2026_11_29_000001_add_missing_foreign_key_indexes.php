<?php

declare(strict_types=1);

use Illuminate\Database\Migrations\Migration;
use Illuminate\Database\Schema\Blueprint;
use Illuminate\Support\Facades\Schema;

return new class extends Migration
{
    /**
     * @var array<string, list<string>>
     */
    private array $indexes = [
        'students' => ['department_id', 'program_id', 'advisor_employee_id'],
        'book_loans' => ['user_id'],
        'student_fee_assessments' => ['student_id'],
        'financial_holds' => ['student_id'],
        'payment_intents' => ['user_id'],
        'announcements' => ['author_id'],
        'social_posts' => ['author_id'],
        'conversations' => ['last_message_id'],
        'messages' => ['reply_to_message_id'],
    ];

    public function up(): void
    {
        foreach ($this->indexes as $table => $columns) {
            if (! Schema::hasTable($table)) {
                continue;
            }

            foreach ($columns as $column) {
                if (! Schema::hasColumn($table, $column)) {
                    continue;
                }

                try {
                    Schema::table($table, function (Blueprint $tableBlueprint) use ($column): void {
                        $tableBlueprint->index($column);
                    });
                } catch (\Throwable) {
                    // Index already exists on this column
                }
            }
        }
    }

    public function down(): void
    {
        foreach ($this->indexes as $table => $columns) {
            if (! Schema::hasTable($table)) {
                continue;
            }

            foreach ($columns as $column) {
                if (! Schema::hasColumn($table, $column)) {
                    continue;
                }

                try {
                    Schema::table($table, function (Blueprint $tableBlueprint) use ($column): void {
                        $tableBlueprint->dropIndex([$column]);
                    });
                } catch (\Throwable) {
                    // Index does not exist
                }
            }
        }
    }
};
