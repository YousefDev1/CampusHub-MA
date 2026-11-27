<?php

namespace Tests\Feature\Phase8;

use App\Modules\Finance\Domain\Models\FeeType;
use App\Modules\Finance\Domain\Models\StudentFeeAssessment;
use App\Modules\Identity\Application\Services\JwtTokenService;
use App\Modules\Identity\Domain\Models\Institution;
use App\Modules\Identity\Domain\Models\Student;
use App\Modules\Identity\Domain\Models\User;
use App\Modules\Library\Domain\Models\Book;
use App\Modules\Library\Domain\Models\BookCopy;
use Illuminate\Foundation\Testing\RefreshDatabase;
use Illuminate\Support\Facades\Hash;
use phpseclib4\Crypt\RSA;
use Tests\TestCase;

class Release3EcosystemTest extends TestCase
{
    use RefreshDatabase;

    private string $token;

    private int $institutionId;

    private int $studentId;

    private int $bookCopyId;

    private int $assessmentId;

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
            'services.stripe.webhook_secret' => 'whsec_test_secret',
        ]);

        $inst = Institution::create(['name' => 'CU', 'code' => 'CU', 'status' => 'active']);
        $this->institutionId = $inst->id;

        $user = User::create([
            'institution_id' => $inst->id,
            'name' => 'Student',
            'email' => 's@cu.edu.eg',
            'password' => Hash::make('Secret123!'),
            'status' => 'active',
        ]);
        $this->token = app(JwtTokenService::class)->issueTokenPair($user, null, '127.0.0.1', 'PHPUnit')['access_token'];
        $this->studentId = Student::create(['institution_id' => $inst->id, 'user_id' => $user->id, 'student_number' => '2026001'])->id;

        $book = Book::create(['institution_id' => $inst->id, 'title' => 'Clean Architecture', 'total_copies' => 2, 'available_copies' => 2]);
        $this->bookCopyId = BookCopy::create(['book_id' => $book->id, 'barcode' => 'BC-1001', 'status' => 'available'])->id;

        $fee = FeeType::create(['institution_id' => $inst->id, 'code' => 'TUITION', 'name' => 'Tuition', 'default_amount' => '1500.00']);
        $this->assessmentId = StudentFeeAssessment::create([
            'institution_id' => $inst->id,
            'student_id' => $this->studentId,
            'fee_type_id' => $fee->id,
            'total_amount' => '1500.00',
            'paid_amount' => '0.00',
            'currency' => 'EGP',
            'status' => 'unpaid',
        ])->id;
    }

    public function test_payment_intent_hmac_webhook_idempotency_library_loan_and_community(): void
    {
        // 1. Create PaymentIntent
        $intent = $this->withHeaders([
            'Authorization' => "Bearer {$this->token}",
            'Idempotency-Key' => 'pay-intent-1',
        ])->postJson('/api/v1/finance/payment-intents', [
            'assessment_id' => $this->assessmentId,
            'amount_cents' => 150000,
            'provider' => 'stripe',
        ]);

        $intent->assertStatus(201)->assertJsonPath('data.status', 'requires_payment_method');
        $intentPublicId = $intent->json('data.id');
        $providerIntentId = \App\Modules\Finance\Domain\Models\PaymentIntent::where('public_id', $intentPublicId)->value('provider_intent_id');

        // 2. Invalid HMAC webhook must fail 401
        $payload = json_encode([
            'id' => 'evt_12345',
            'type' => 'payment_intent.succeeded',
            'data' => [
                'provider_intent_id' => $providerIntentId,
                'provider_transaction_id' => 'ch_12345',
                'amount' => '1500.00',
            ],
        ], JSON_THROW_ON_ERROR);

        $this->call('POST', '/api/v1/webhooks/payments/stripe', [], [], [], [
            'CONTENT_TYPE' => 'application/json',
            'HTTP_X_WEBHOOK_SIGNATURE' => 'invalid_sig',
        ], $payload)->assertStatus(401);

        // 3. Valid HMAC webhook succeeds & settles assessment
        $validSig = hash_hmac('sha256', $payload, 'whsec_test_secret');
        $this->call('POST', '/api/v1/webhooks/payments/stripe', [], [], [], [
            'CONTENT_TYPE' => 'application/json',
            'HTTP_X_WEBHOOK_SIGNATURE' => $validSig,
        ], $payload)->assertStatus(200);

        $this->assertDatabaseHas('student_fee_assessments', [
            'id' => $this->assessmentId,
            'paid_amount' => '1500.00',
            'status' => 'paid',
        ]);
        $this->assertDatabaseHas('outbox_events', ['event_type' => 'payment.succeeded']);

        // 4. Duplicate webhook replay is idempotent (no duplicate transaction)
        $this->call('POST', '/api/v1/webhooks/payments/stripe', [], [], [], [
            'CONTENT_TYPE' => 'application/json',
            'HTTP_X_WEBHOOK_SIGNATURE' => $validSig,
        ], $payload)->assertStatus(200);
        $this->assertDatabaseCount('payment_transactions', 1);

        // 5. Library loan & Community post
        $this->withHeader('Authorization', "Bearer {$this->token}")
            ->postJson('/api/v1/library/loans', ['book_id' => \App\Modules\Library\Domain\Models\Book::first()->public_id])
            ->assertStatus(201);

        $this->withHeader('Authorization', "Bearer {$this->token}")
            ->postJson('/api/v1/community/posts', ['content' => 'Welcome to Campus Hub R3!'])
            ->assertStatus(201);
    }
}
