<?php

declare(strict_types=1);

namespace Database\Seeders;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\User;
use App\Shared\Infrastructure\Models\MediaFile;
use Illuminate\Database\Seeder;

class PlatformAndMediaSeeder extends Seeder
{
    public function run(): void
    {
        $sgu = Institution::query()->where('code', 'SGU')->firstOrFail();
        $instructor = User::withoutGlobalScopes()->where('email', 'instructor@sgu.edu.eg')->firstOrFail();

        $mediaItems = [
            ['pub' => '01SEEDMEDIA000000000000001', 'user' => $instructor->id, 'cat' => 'courses', 'name' => 'CS101_Week01_Intro.pdf', 'mime' => 'application/pdf', 'size' => 1843200],
            ['pub' => '01SEEDMEDIA000000000000002', 'user' => $instructor->id, 'cat' => 'courses', 'name' => 'CS201_DataStructures.pdf', 'mime' => 'application/pdf', 'size' => 2150400],
        ];

        foreach ($mediaItems as $m) {
            MediaFile::withoutGlobalScope('institution')->updateOrCreate(
                ['public_id' => $m['pub']],
                [
                    'institution_id' => $sgu->id,
                    'uploaded_by' => $m['user'],
                    'disk' => 'local',
                    'object_key' => "campus-hub/universities/{$sgu->id}/{$m['cat']}/{$m['pub']}_{$m['name']}",
                    'original_name' => $m['name'],
                    'mime_type' => $m['mime'],
                    'size_bytes' => $m['size'],
                    'scan_status' => 'clean',
                ]
            );
        }
    }
}
