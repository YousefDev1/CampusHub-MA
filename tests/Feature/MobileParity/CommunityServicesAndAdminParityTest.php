<?php

declare(strict_types=1);

namespace Tests\Feature\MobileParity;

use App\Modules\Community\Domain\Models\SocialGroup;
use App\Modules\Community\Domain\Models\SocialPost;
use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Role;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Organization\Domain\Models\Department;
use App\Modules\Organization\Domain\Models\Faculty;
use App\Modules\ServicesSupport\Domain\Models\ServiceCatalogue;
use App\Modules\ServicesSupport\Domain\Models\ServiceRequest;
use App\Modules\ServicesSupport\Domain\Models\SupportTicket;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Tests\Support\GrantsRoles;
use Tests\TestCase;

class CommunityServicesAndAdminParityTest extends TestCase
{
    use RefreshDatabase;
    use GrantsRoles;

    private User $user;
    private Institution $institution;
    private string $token;

    protected function setUp(): void
    {
        parent::setUp();

        $this->institution = Institution::query()->create([
            'name' => 'Campus University',
            'slug' => 'campus-uni',
            'code' => 'CAMPUS01',
            'status' => 'active',
            'timezone' => 'UTC',
        ]);

        $this->user = User::query()->create([
            'institution_id' => $this->institution->id,
            'name' => 'Student User',
            'email' => 'student@campus.edu',
            'password' => bcrypt('Password123!'),
            'status' => 'active',
            'is_active' => true,
        ]);

        $tokenService = app(JwtTokenService::class);
        $pair = $tokenService->issueTokenPair($this->user, null, '127.0.0.1', 'UnitTester');
        $this->token = $pair['access_token'];
    }

    private function authHeaders(): array
    {
        return [
            'Authorization' => "Bearer {$this->token}",
            'Accept' => 'application/json',
        ];
    }

    public function test_community_groups_and_posts_parity(): void
    {
        // 1. Create and list groups
        $createGroupResp = $this->withHeaders($this->authHeaders())->postJson('/api/v1/community/groups', [
            'name' => 'Mobile Dev Club',
            'is_private' => false,
        ]);
        $createGroupResp->assertStatus(201);
        $groupData = $createGroupResp->json('data');

        $listGroupsResp = $this->withHeaders($this->authHeaders())->getJson('/api/v1/community/groups');
        $listGroupsResp->assertStatus(200);

        $listClubsResp = $this->withHeaders($this->authHeaders())->getJson('/api/v1/community/clubs');
        $listClubsResp->assertStatus(200);

        // 2. Create post
        $post = SocialPost::query()->create([
            'institution_id' => $this->institution->id,
            'author_id' => $this->user->id,
            'body' => 'Welcome to mobile dev!',
            'status' => 'published',
        ]);

        // 3. Like post
        $likeResp = $this->withHeaders($this->authHeaders())->postJson("/api/v1/community/posts/{$post->public_id}/like");
        $likeResp->assertStatus(200)->assertJsonPath('data.liked', true);

        // Unlike
        $unlikeResp = $this->withHeaders($this->authHeaders())->postJson("/api/v1/community/posts/{$post->public_id}/like");
        $unlikeResp->assertStatus(200)->assertJsonPath('data.liked', false);

        // 4. Add comment and list comments
        $commentResp = $this->withHeaders($this->authHeaders())->postJson("/api/v1/community/posts/{$post->public_id}/comments", [
            'body' => 'Awesome post!',
        ]);
        $commentResp->assertStatus(201);

        $listCommentsResp = $this->withHeaders($this->authHeaders())->getJson("/api/v1/community/posts/{$post->public_id}/comments");
        $listCommentsResp->assertStatus(200);
    }

    public function test_services_support_and_faqs_parity(): void
    {
        // 1. Service Catalogue
        $catItem = ServiceCatalogue::query()->create([
            'institution_id' => $this->institution->id,
            'name' => 'Transcript Request',
            'code' => 'TRANSCRIPT_REQ',
            'fee_amount' => 15.00,
            'is_active' => true,
        ]);

        $catResp = $this->withHeaders($this->authHeaders())->getJson('/api/v1/service-catalogue');
        $catResp->assertStatus(200);

        // 2. Service Request Document upload
        $serviceReq = ServiceRequest::query()->create([
            'institution_id' => $this->institution->id,
            'service_catalogue_id' => $catItem->id,
            'requester_user_id' => $this->user->id,
            'form_payload' => ['reason' => 'Job application'],
            'status' => 'submitted',
        ]);

        $media = \App\Shared\Infrastructure\Models\MediaFile::query()->create([
            'institution_id' => $this->institution->id,
            'uploaded_by' => $this->user->id,
            'disk' => 'local',
            'object_key' => 'uploads/test-doc.pdf',
            'original_name' => 'test-doc.pdf',
            'mime_type' => 'application/pdf',
            'size_bytes' => 1024,
            'status' => 'confirmed',
        ]);

        $docResp = $this->withHeaders($this->authHeaders())->postJson("/api/v1/service-requests/{$serviceReq->public_id}/documents", [
            'media_file_id' => $media->public_id,
        ]);
        $docResp->assertStatus(201);

        // 3. Support ticket reply
        $ticket = SupportTicket::query()->create([
            'institution_id' => $this->institution->id,
            'user_id' => $this->user->id,
            'subject' => 'Need help with enrollment',
            'status' => 'open',
            'priority' => 'normal',
        ]);

        $replyResp = $this->withHeaders($this->authHeaders())->postJson("/api/v1/support-tickets/{$ticket->public_id}/reply", [
            'body' => 'Please provide more details on the error message.',
        ]);
        $replyResp->assertStatus(201);

        // 4. FAQs
        $faqResp = $this->withHeaders($this->authHeaders())->getJson('/api/v1/faqs');
        $faqResp->assertStatus(200);
    }

    public function test_admin_roles_analytics_and_audit_parity(): void
    {
        $this->grantRole($this->user);
        // 1. Faculty and Department soft-delete / delete
        $faculty = Faculty::query()->create([
            'institution_id' => $this->institution->id,
            'name' => 'Engineering',
            'code' => 'ENG',
            'is_active' => true,
        ]);

        $department = Department::query()->create([
            'institution_id' => $this->institution->id,
            'faculty_id' => $faculty->id,
            'name' => 'Computer Science',
            'code' => 'CS',
            'is_active' => true,
        ]);

        $delDeptResp = $this->withHeaders($this->authHeaders())->deleteJson("/api/v1/departments/{$department->public_id}");
        $delDeptResp->assertStatus(200);

        $delFacultyResp = $this->withHeaders($this->authHeaders())->deleteJson("/api/v1/faculties/{$faculty->public_id}");
        $delFacultyResp->assertStatus(200);

        // 2. Roles & Permissions matrix
        Role::query()->firstOrCreate(['slug' => 'student'], ['name' => 'Student', 'scope_level' => 'institution', 'is_system' => true]);

        $rolesResp = $this->withHeaders($this->authHeaders())->getJson('/api/v1/roles');
        $rolesResp->assertStatus(200);

        $matrixResp = $this->withHeaders($this->authHeaders())->getJson('/api/v1/roles/matrix');
        $matrixResp->assertStatus(200);

        // 3. Analytics
        $analyticsResp = $this->withHeaders($this->authHeaders())->getJson('/api/v1/analytics');
        $analyticsResp->assertStatus(200)->assertJsonStructure(['data' => ['total_users', 'total_courses', 'system_timestamp']]);

        // 4. System Settings
        $settingsResp = $this->withHeaders($this->authHeaders())->getJson('/api/v1/system-settings');
        $settingsResp->assertStatus(200);

        // 5. Ingest Audit Log
        $auditResp = $this->withHeaders($this->authHeaders())->postJson('/api/v1/audit-logs', [
            'action' => 'user.login_attempt',
            'subject_type' => 'user',
            'subject_id' => (string) $this->user->id,
            'metadata' => ['device' => 'Android Galaxy S23'],
        ]);
        $auditResp->assertStatus(201);
    }
}
