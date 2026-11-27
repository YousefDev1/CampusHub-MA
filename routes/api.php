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
use App\Modules\Identity\Http\Controllers\RoleController;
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
use App\Modules\ServicesSupport\Http\Controllers\ConversationController;
use App\Modules\ServicesSupport\Http\Controllers\FaqController;
use App\Modules\ServicesSupport\Http\Controllers\MessagingController;
use App\Modules\ServicesSupport\Http\Controllers\ModerationController;
use App\Modules\ServicesSupport\Http\Controllers\ServiceRequestController;
use App\Modules\ServicesSupport\Http\Controllers\SupportTicketController;
use App\Modules\ServicesSupport\Http\Controllers\UserBlockController;
use Illuminate\Support\Facades\Broadcast;
use Illuminate\Support\Facades\Route;

// Health endpoints
Route::get('/health', [HealthController::class, 'liveness']);
Route::get('/health/ready', [HealthController::class, 'readiness']);

// Platform settings
Route::get('/platform/settings', [PlatformSettingController::class, 'index']);
Route::put('/platform/settings/{key}', [PlatformSettingController::class, 'update']);

// Media endpoints
Route::post('/media/upload-init', [MediaController::class, 'initUpload']);
Route::put('/media/{mediaId}/upload', [MediaController::class, 'uploadContent']);
Route::post('/media/confirm', [MediaController::class, 'confirm']);
Route::get('/media/{mediaId}/download', [MediaController::class, 'download']);
Route::delete('/media/{mediaId}', [MediaController::class, 'destroy']);

// Global search
Route::get('/search', [SearchController::class, 'index']);

// Phase 1: Identity & Auth (public)
Route::post('/auth/login', [AuthController::class, 'login']);
Route::post('/auth/register', [AuthController::class, 'register']);
Route::post('/auth/refresh', [AuthController::class, 'refresh']);
Route::post('/auth/forgot-password', [AuthController::class, 'forgotPassword']);
Route::post('/auth/verify-otp', [AuthController::class, 'verifyOtp']);
Route::post('/auth/reset-password', [AuthController::class, 'resetPassword']);

// Phase 8: Public HMAC-signed payment webhooks
Route::post('/webhooks/payments/{provider}', [PaymentWebhookController::class, 'handle']);

// Phase 1: Identity & Auth (protected)
Route::middleware(['jwt.auth'])->group(function (): void {
    Route::post('/auth/logout', [AuthController::class, 'logout']);
    Route::post('/auth/logout-all', [AuthController::class, 'logoutAll']);
    Route::get('/auth/me', [AuthController::class, 'me']);
    Route::patch('/auth/me', [AuthController::class, 'updateProfile']);
    Route::post('/auth/change-password', [AuthController::class, 'changePassword']);
    Route::post('/auth/2fa/setup', [AuthController::class, 'setup2fa']);
    Route::post('/auth/2fa/verify', [AuthController::class, 'verify2fa']);
    Route::post('/auth/2fa/disable', [AuthController::class, 'disable2fa']);
    Route::put('/auth/privacy', [AuthController::class, 'updatePrivacy']);
    Route::post('/auth/export-data', [AuthController::class, 'exportData']);
    Route::post('/auth/deactivate', [AuthController::class, 'deactivate']);

    Route::apiResource('institutions', InstitutionController::class)->only(['index', 'store', 'show']);
    Route::apiResource('users', UserController::class)->only(['index', 'store', 'show', 'update', 'destroy']);
    Route::post('/users/{user}/roles', [UserController::class, 'assignRole']);
    Route::get('/roles', [RoleController::class, 'index']);
    Route::get('/roles/matrix', [RoleController::class, 'matrix']);
    Route::get('/permissions', [RoleController::class, 'matrix']);
    Route::apiResource('devices', DeviceController::class)->only(['index', 'store', 'destroy']);

    // Phase 2: Organization
    Route::apiResource('faculties', FacultyController::class)->only(['index', 'store', 'show', 'destroy']);
    Route::apiResource('departments', DepartmentController::class)->only(['index', 'store', 'show', 'destroy']);
    Route::apiResource('programs', ProgramController::class)->only(['index', 'store', 'show']);
    Route::apiResource('academic-years', AcademicYearController::class)->only(['index', 'store', 'show']);
    Route::apiResource('terms', TermController::class)->only(['index', 'store', 'show']);
    Route::apiResource('rooms', RoomController::class)->only(['index', 'store', 'show']);

    // Phase 3: Academic Core
    Route::apiResource('courses', CourseController::class)->only(['index', 'store', 'show', 'destroy']);
    Route::get('/courses/{course}/materials', [CourseController::class, 'materials']);
    Route::post('/courses/{course}/materials', [CourseController::class, 'storeMaterial']);
    Route::delete('/courses/{course}/materials/{material}', [CourseController::class, 'destroyMaterial']);
    Route::apiResource('offerings', OfferingController::class)->only(['index', 'store', 'show']);
    Route::get('/enrollments', [EnrollmentController::class, 'index']);
    Route::post('/enrollments', [EnrollmentController::class, 'store'])->middleware('idempotency');
    Route::delete('/enrollments/{id}', [EnrollmentController::class, 'destroy']);
    Route::get('/class-sessions', [TimetableController::class, 'index']);
    Route::post('/class-sessions', [TimetableController::class, 'store']);
    Route::get('/exam-sessions', [ExamSessionController::class, 'index']);
    Route::post('/exam-sessions', [ExamSessionController::class, 'store']);

    // Phase 4: Academic Operations
    Route::get('/grades', [GradebookController::class, 'index']);
    Route::post('/grades', [GradebookController::class, 'recordGrade']);
    Route::put('/grades/{grade}', [GradebookController::class, 'update']);
    Route::post('/grades/batch', [GradebookController::class, 'batch']);
    Route::post('/grades/{grade}/publish', [GradebookController::class, 'publish']);
    Route::post('/grades/{grade}/amendments', [GradebookController::class, 'requestAmendment']);

    Route::get('/assignments', [AssignmentController::class, 'index']);
    Route::post('/assignments', [AssignmentController::class, 'store']);
    Route::post('/assignments/{assignment}/submit', [AssignmentController::class, 'submit']);
    Route::post('/assignments/{assignment}/submissions/{submission}/grade', [AssignmentController::class, 'gradeSubmission']);

    Route::get('/attendance', [AttendanceController::class, 'index']);
    Route::post('/attendance', [AttendanceController::class, 'record']);
    Route::post('/attendance/sessions', [AttendanceController::class, 'saveSession']);
    Route::post('/attendance/excuses', [AttendanceController::class, 'submitExcuse']);

    // Phase 5: Communications
    Route::get('/announcements', [AnnouncementController::class, 'index']);
    Route::post('/announcements', [AnnouncementController::class, 'store']);
    Route::put('/announcements/{announcement}', [AnnouncementController::class, 'update']);
    Route::delete('/announcements/{announcement}', [AnnouncementController::class, 'destroy']);
    Route::post('/announcements/{announcement}/publish', [AnnouncementController::class, 'publish']);
    Route::post('/announcements/{announcement}/read', [AnnouncementController::class, 'markRead']);
    Route::post('/announcements/{announcement}/pin', [AnnouncementController::class, 'togglePin']);

    Route::get('/notifications', [NotificationController::class, 'index']);
    Route::post('/notifications/read-all', [NotificationController::class, 'markAllRead']);
    Route::post('/notifications/{notification}/read', [NotificationController::class, 'markRead']);
    Route::put('/notifications/preferences', [NotificationController::class, 'updatePreferences']);

    Route::get('/events', [EventController::class, 'index']);
    Route::post('/events', [EventController::class, 'store']);
    Route::post('/events/{event}/register', [EventController::class, 'register']);
    Route::post('/events/{event}/check-in', [EventController::class, 'checkIn']);
    Route::post('/events/{event}/feedback', [EventController::class, 'feedback']);
    Route::get('/events/{event}/attendees', [EventController::class, 'attendees']);

    // Phase 6: Services & Support
    Route::get('/service-catalogue', [ServiceRequestController::class, 'catalogue']);
    Route::get('/services/catalogue', [ServiceRequestController::class, 'catalogue']);
    Route::get('/service-requests', [ServiceRequestController::class, 'index']);
    Route::post('/service-requests', [ServiceRequestController::class, 'store']);
    Route::post('/service-requests/{serviceRequest}/documents', [ServiceRequestController::class, 'uploadDocument']);

    Route::get('/complaints', [ComplaintController::class, 'index']);
    Route::post('/complaints', [ComplaintController::class, 'store']);

    Route::get('/support-tickets', [SupportTicketController::class, 'index']);
    Route::post('/support-tickets', [SupportTicketController::class, 'store']);
    Route::post('/support-tickets/{ticket}/reply', [SupportTicketController::class, 'reply']);
    Route::get('/faqs', [FaqController::class, 'index']);

    // Phase 6 & Master Spec 11.15: Chat & Conversations
    Broadcast::routes(['middleware' => ['jwt.auth']]);
    Route::get('/conversations', [ConversationController::class, 'index']);
    Route::post('/conversations', [ConversationController::class, 'store']);
    Route::get('/conversations/{conversation}', [ConversationController::class, 'show']);
    Route::post('/conversations/{conversation}/read', [ConversationController::class, 'markRead']);
    Route::post('/conversations/{conversation}/members', [ConversationController::class, 'addMember']);
    Route::delete('/conversations/{conversation}/members/{user}', [ConversationController::class, 'removeMember']);

    Route::get('/conversations/{conversation}/messages', [MessagingController::class, 'index']);
    Route::post('/conversations/{conversation}/messages', [MessagingController::class, 'store']);
    Route::patch('/messages/{message}', [MessagingController::class, 'update']);
    Route::delete('/messages/{message}', [MessagingController::class, 'destroy']);
    Route::post('/messages/{message}/reactions', [MessagingController::class, 'react']);
    Route::delete('/messages/{message}/reactions/{reactionCode}', [MessagingController::class, 'removeReaction']);

    // User Blocking
    Route::get('/me/blocks', [UserBlockController::class, 'index']);
    Route::post('/users/{user}/block', [UserBlockController::class, 'store']);
    Route::delete('/users/{user}/block', [UserBlockController::class, 'destroy']);

    Route::post('/content-reports', [ModerationController::class, 'store']);

    // Phase 7: Hardening, Observability, Sync & Dashboards
    Route::get('/me/dashboard', [DashboardController::class, 'me']);
    Route::get('/instructor/dashboard', [DashboardController::class, 'instructor']);
    Route::get('/staff/dashboard', [DashboardController::class, 'staff']);
    Route::get('/admin/dashboard', [DashboardController::class, 'admin']);

    Route::get('/sync/delta', [SyncController::class, 'delta']);

    Route::get('/analytics', [ObservabilityController::class, 'analytics']);
    Route::get('/system-settings', [PlatformSettingController::class, 'index']);
    Route::put('/system-settings/{key}', [PlatformSettingController::class, 'update']);
    Route::get('/metrics', [ObservabilityController::class, 'metrics']);
    Route::get('/audit-logs', [ObservabilityController::class, 'auditLogs']);
    Route::post('/audit-logs', [ObservabilityController::class, 'storeAuditLog']);
    Route::get('/outbox-events/dead-letter', [ObservabilityController::class, 'deadLetterOutbox']);
    Route::post('/outbox-events/{eventId}/replay', [ObservabilityController::class, 'replayOutbox']);
    Route::get('/security/incidents', [ObservabilityController::class, 'securityIncidents']);

    // Phase 8: Community, Library & Finance
    Route::get('/community/posts', [CommunityController::class, 'index']);
    Route::post('/community/posts', [CommunityController::class, 'store']);
    Route::post('/community/posts/{post}/like', [CommunityController::class, 'toggleLike']);
    Route::get('/community/posts/{post}/comments', [CommunityController::class, 'comments']);
    Route::post('/community/posts/{post}/comments', [CommunityController::class, 'storeComment']);
    Route::get('/community/groups', [CommunityController::class, 'groups']);
    Route::post('/community/groups', [CommunityController::class, 'storeGroup']);
    Route::get('/community/clubs', [CommunityController::class, 'clubs']);

    Route::get('/library/books', [LibraryController::class, 'books']);
    Route::post('/library/loans', [LibraryController::class, 'borrow']);
    Route::post('/library/borrow', [LibraryController::class, 'borrow']);
    Route::post('/library/loans/{id}/return', [LibraryController::class, 'returnBook']);
    Route::post('/library/returns', [LibraryController::class, 'returnBook']);
    Route::post('/library/reservations', [LibraryController::class, 'reserve']);
    Route::get('/library/history', [LibraryController::class, 'history']);

    Route::get('/finance/assessments', [FinanceController::class, 'assessments']);
    Route::post('/finance/payment-intents', [FinanceController::class, 'createIntent'])->middleware('idempotency');
    Route::post('/finance/refunds', [FinanceController::class, 'requestRefund']);
});
