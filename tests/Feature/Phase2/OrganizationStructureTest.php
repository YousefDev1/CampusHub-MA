<?php

namespace Tests\Feature\Phase2;

use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Identity\Application\Services\JwtTokenService;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Hash;
use phpseclib4\Crypt\RSA;
use Tests\Support\GrantsRoles;
use Tests\TestCase;

class OrganizationStructureTest extends TestCase
{
    use RefreshDatabase;
    use GrantsRoles;

    private string $accessToken;

    private int $institutionId;

    protected function setUp(): void
    {
        parent::setUp();

        $private = RSA::createKey(2048);
        config([
            'jwt.active_kid' => 'k1',
            'jwt.keys' => [
                'k1' => [
                    'private' => $private->toString('PKCS8'),
                    'public' => $private->getPublicKey()->toString('PKCS8'),
                ],
            ],
        ]);

        $institution = Institution::create([
            'name' => 'Cairo University',
            'code' => 'CU',
            'status' => 'active',
        ]);
        $this->institutionId = $institution->id;

        $user = User::create([
            'institution_id' => $institution->id,
            'name' => 'Admin User',
            'email' => 'admin@cu.edu.eg',
            'password' => Hash::make('Secret123!'),
            'status' => 'active',
        ]);

        $this->grantRole($user);
        $pair = app(JwtTokenService::class)->issueTokenPair($user, null, '127.0.0.1', 'PHPUnit');
        $this->accessToken = $pair['access_token'];
    }

    public function test_can_create_and_list_faculty_department_and_room(): void
    {
        $faculty = $this->withHeader('Authorization', "Bearer {$this->accessToken}")
            ->postJson('/api/v1/faculties', [
                'institution_id' => $this->institutionId,
                'name' => 'Faculty of Computers & AI',
                'code' => 'FCAI',
            ]);

        $faculty->assertStatus(201)
            ->assertJsonPath('data.code', 'FCAI');

        $list = $this->withHeader('Authorization', "Bearer {$this->accessToken}")
            ->getJson('/api/v1/faculties');

        $list->assertStatus(200)
            ->assertJsonCount(1, 'data');

        $room = $this->withHeader('Authorization', "Bearer {$this->accessToken}")
            ->postJson('/api/v1/rooms', [
                'institution_id' => $this->institutionId,
                'building' => 'Main Building',
                'code' => 'HALL-101',
                'capacity' => 120,
                'room_type' => 'lecture_hall',
            ]);

        $room->assertStatus(201)
            ->assertJsonPath('data.code', 'HALL-101');
    }
}
