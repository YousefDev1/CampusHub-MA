<?php

declare(strict_types=1);

namespace Database\Seeders;

use Illuminate\Database\Seeder;

/**
 * Orchestrates the full multi-module, multi-tenant Campus Hub dataset in strict FK dependency order.
 * Keeps Eloquent model events active so traits such as HasPublicId generate ULID public_ids automatically.
 */
class DatabaseSeeder extends Seeder
{
    /**
     * Seed the application's database.
     */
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
            SguMassiveFactoriesSeeder::class,
        ]);

        app(\App\Shared\EventSourcing\EventRecorder::class)->record(
            streamName: 'system',
            streamId: 'database',
            eventType: 'system.seeded',
            message: 'DatabaseSeeder completed seeding all Campus Hub modules',
        );
    }
}
