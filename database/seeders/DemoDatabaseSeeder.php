<?php

declare(strict_types=1);

namespace Database\Seeders;

use Illuminate\Database\Seeder;

/**
 * Backward-compatible entrypoint that runs the full idempotent Campus Hub seeder pipeline
 * while preserving every landmark credential/code expected by demo clients (`admin@cu.edu.eg`,
 * `instructor@cu.edu.eg`, `student@cu.edu.eg`, `CS101`, `FALL26`, `TUITION_FALL26`, etc.).
 */
class DemoDatabaseSeeder extends Seeder
{
    public function run(): void
    {
        $this->call([
            RolesAndPermissionsSeeder::class,
            OrganizationAndIdentitySeeder::class,
            PlatformAndMediaSeeder::class,
            AcademicAndOperationsSeeder::class,
            CommunicationsSeeder::class,
            ServicesAndChatSeeder::class,
            CampusEcosystemSeeder::class,
        ]);
    }
}
