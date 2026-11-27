<?php

use App\Modules\Academic\Http\Controllers\CourseController;
use App\Modules\Academic\Http\Controllers\EnrollmentController;
use App\Modules\Academic\Http\Controllers\ExamSessionController;
use App\Modules\Academic\Http\Controllers\OfferingController;
use App\Modules\Academic\Http\Controllers\TimetableController;
use App\Modules\AcademicOperations\Http\Controllers\AssignmentController;
use App\Modules\AcademicOperations\Http\Controllers\AttendanceController;
use App\Modules\AcademicOperations\Http\Controllers\GradebookController;
use App\Modules\Communications\Http\Controllers\AnnouncementController;
use App\Modules\Communications\Http\Controllers\EventController;
use App\Modules\Communications\Http\Controllers\NotificationController;
use App\Modules\Community\Http\Controllers\CommunityController;
use App\Modules\Files\Http\Controllers\MediaController;
use App\Modules\Finance\Http\Controllers\FinanceController;
use App\Modules\Finance\Http\Controllers\PaymentWebhookController;
use App\Modules\Identity\Http\Controllers\AuthController;
use App\Modules\Identity\Http\Controllers\DeviceController;
use App\Modules\Identity\Http\Controllers\InstitutionController;
use App\Modules\Identity\Http\Controllers\UserController;
use App\Modules\Library\Http\Controllers\LibraryController;
use App\Modules\Organization\Http\Controllers\AcademicYearController;
use App\Modules\Organization\Http\Controllers\DepartmentController;
use App\Modules\Organization\Http\Controllers\FacultyController;
use App\Modules\Organization\Http\Controllers\ProgramController;
use App\Modules\Organization\Http\Controllers\RoomController;
use App\Modules\Organization\Http\Controllers\TermController;
use App\Modules\Platform\Http\Controllers\DashboardController;
use App\Modules\Platform\Http\Controllers\HealthController;
use App\Modules\Platform\Http\Controllers\ObservabilityController;
use App\Modules\Platform\Http\Controllers\PlatformSettingController;
use App\Modules\Platform\Http\Controllers\SyncController;
use App\Modules\Search\Http\Controllers\SearchController;
use App\Modules\ServicesSupport\Http\Controllers\ComplaintController;
use App\Modules\ServicesSupport\Http\Controllers\MessagingController;
use App\Modules\ServicesSupport\Http\Controllers\ModerationController;
use App\Modules\ServicesSupport\Http\Controllers\ServiceRequestController;
use App\Modules\ServicesSupport\Http\Controllers\SupportTicketController;
use Illuminate\Support\Facades\Route;

// Health endpoints
Route::get('/health', [HealthController::class, 'liveness']);
Route::get('/health/ready', [HealthController::class, 'readiness']);

// Platform settings
Route::get('/platform/settings', [PlatformSettingController::class, 'index']);
Route::put('/platform/settings/{key}', [PlatformSettingController::class, 'update']);

// Media endpoints
Route::post('/media/upload-init', [MediaController::class, 'initUpload']);
Route::post('/media/confirm', [MediaController::class, 'confirm']);
Route::get('/media/{mediaId}/download', [MediaController::class, 'download']);
Route::delete('/media/{mediaId}', [MediaController::class, 'destroy']);

// Global search
Route::get('/search', [SearchController::class, 'index']);

// Phase 1: Identity & Auth (public)
Route::post('/auth/login', [AuthController::class, 'login']);
Route::post('/auth/refresh', [AuthController::class, 'refresh']);

// Phase 8: Public HMAC-signed payment webhooks
Route::post('/webhooks/payments/{provider}', [PaymentWebhookController::class, 'handle']);

// Phase 1: Identity & Auth (protected)
Route::middleware(['jwt.auth'])->group(function (): void {
    Route::post('/auth/logout', [AuthController::class, 'logout']);
    Route::post('/auth/logout-all', [AuthController::class, 'logoutAll']);
    Route::get('/auth/me', [AuthController::class, 'me']);

    Route::apiResource('institutions', InstitutionController::class)->only(['index', 'store', 'show']);
    Route::apiResource('users', UserController::class)->only(['index', 'store', 'show']);
    Route::post('/users/{user}/roles', [UserController::class, 'assignRole']);
    Route::apiResource('devices', DeviceController::class)->only(['index', 'store', 'destroy']);

    // Phase 2: Organization
    Route::apiResource('faculties', FacultyController::class)->only(['index', 'store', 'show']);
    Route::apiResource('departments', DepartmentController::class)->only(['index', 'store', 'show']);
    Route::apiResource('programs', ProgramController::class)->only(['index', 'store', 'show']);
    Route::apiResource('academic-years', AcademicYearController::class)->only(['index', 'store', 'show']);
    Route::apiResource('terms', TermController::class)->only(['index', 'store', 'show']);
    Route::apiResource('rooms', RoomController::class)->only(['index', 'store', 'show']);

    // Phase 3: Academic Core
    Route::apiResource('courses', CourseController::class)->only(['index', 'store', 'show']);
    Route::apiResource('offerings', OfferingController::class)->only(['index', 'store', 'show']);
    Route::get('/enrollments', [EnrollmentController::class, 'index']);
    Route::post('/enrollments', [EnrollmentController::class, 'store'])->middleware('idempotency');
    Route::get('/class-sessions', [TimetableController::class, 'index']);
    Route::post('/class-sessions', [TimetableController::class, 'store']);
    Route::get('/exam-sessions', [ExamSessionController::class, 'index']);
    Route::post('/exam-sessions', [ExamSessionController::class, 'store']);

    // Phase 4: Academic Operations
    Route::get('/grades', [GradebookController::class, 'index']);
    Route::post('/grades', [GradebookController::class, 'recordGrade']);
    Route::post('/grades/{grade}/publish', [GradebookController::class, 'publish']);
    Route::post('/grades/{grade}/amendments', [GradebookController::class, 'requestAmendment']);

    Route::get('/assignments', [AssignmentController::class, 'index']);
    Route::post('/assignments', [AssignmentController::class, 'store']);
    Route::post('/assignments/{assignment}/submit', [AssignmentController::class, 'submit']);

    Route::get('/attendance', [AttendanceController::class, 'index']);
    Route::post('/attendance', [AttendanceController::class, 'record']);

    // Phase 5: Communications
    Route::get('/announcements', [AnnouncementController::class, 'index']);
    Route::post('/announcements', [AnnouncementController::class, 'store']);
    Route::post('/announcements/{announcement}/publish', [AnnouncementController::class, 'publish']);

    Route::get('/notifications', [NotificationController::class, 'index']);
    Route::post('/notifications/{notification}/read', [NotificationController::class, 'markRead']);
    Route::put('/notifications/preferences', [NotificationController::class, 'updatePreferences']);

    Route::get('/events', [EventController::class, 'index']);
    Route::post('/events', [EventController::class, 'store']);
    Route::post('/events/{event}/register', [EventController::class, 'register']);

    // Phase 6: Services & Support
    Route::get('/service-requests', [ServiceRequestController::class, 'index']);
    Route::post('/service-requests', [ServiceRequestController::class, 'store']);

    Route::get('/complaints', [ComplaintController::class, 'index']);
    Route::post('/complaints', [ComplaintController::class, 'store']);

    Route::get('/support-tickets', [SupportTicketController::class, 'index']);
    Route::post('/support-tickets', [SupportTicketController::class, 'store']);

    Route::get('/conversations/{conversation}/messages', [MessagingController::class, 'index']);
    Route::post('/conversations/{conversation}/messages', [MessagingController::class, 'store']);

    Route::post('/content-reports', [ModerationController::class, 'store']);

    // Phase 7: Hardening, Observability, Sync & Dashboards
    Route::get('/me/dashboard', [DashboardController::class, 'me']);
    Route::get('/instructor/dashboard', [DashboardController::class, 'instructor']);
    Route::get('/staff/dashboard', [DashboardController::class, 'staff']);
    Route::get('/admin/dashboard', [DashboardController::class, 'admin']);

    Route::get('/sync/delta', [SyncController::class, 'delta']);

    Route::get('/metrics', [ObservabilityController::class, 'metrics']);
    Route::get('/audit-logs', [ObservabilityController::class, 'auditLogs']);
    Route::get('/outbox-events/dead-letter', [ObservabilityController::class, 'deadLetterOutbox']);
    Route::post('/outbox-events/{eventId}/replay', [ObservabilityController::class, 'replayOutbox']);
    Route::get('/security/incidents', [ObservabilityController::class, 'securityIncidents']);

    // Phase 8: Community, Library & Finance
    Route::get('/community/posts', [CommunityController::class, 'index']);
    Route::post('/community/posts', [CommunityController::class, 'store']);

    Route::get('/library/books', [LibraryController::class, 'books']);
    Route::post('/library/loans', [LibraryController::class, 'borrow']);

    Route::get('/finance/assessments', [FinanceController::class, 'assessments']);
    Route::post('/finance/payment-intents', [FinanceController::class, 'createIntent'])->middleware('idempotency');
    Route::post('/finance/refunds', [FinanceController::class, 'requestRefund']);
});
