<?php

use App\Modules\Academic\Http\Controllers\CourseController;
use App\Modules\Academic\Http\Controllers\CourseSectionController;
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
use App\Modules\Identity\Http\Controllers\StudentDossierController;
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

// Public settings (is_public = true only when unauthenticated)
Route::get('/platform/settings', [PlatformSettingController::class, 'index']);


// Phase 1: Identity & Auth (public)
Route::middleware('throttle:auth')->group(function (): void {
    Route::post('/auth/login', [AuthController::class, 'login']);
    Route::post('/auth/2fa/login', [AuthController::class, 'login2fa']);
    Route::post('/auth/register', [AuthController::class, 'register']);
    Route::post('/auth/refresh', [AuthController::class, 'refresh']);
});
Route::middleware('throttle:otp')->group(function (): void {
    Route::post('/auth/forgot-password', [AuthController::class, 'forgotPassword']);
    Route::post('/auth/verify-otp', [AuthController::class, 'verifyOtp']);
    Route::post('/auth/reset-password', [AuthController::class, 'resetPassword']);
});

// Phase 8: Public HMAC-signed payment webhooks
Route::post('/webhooks/payments/{provider}', [PaymentWebhookController::class, 'handle']);

// Signed local media download stream
Route::get('/media/{mediaId}/file', [MediaController::class, 'streamSigned'])
    ->middleware('signed')
    ->name('media.signed-download');

// Protected Routes (RS256 JWT Required)
Route::middleware(['jwt.auth'])->group(function (): void {
    // Global search (tenant-scoped, authenticated)
    Route::get('/search', [SearchController::class, 'index']);

    // Media endpoints (authenticated only; ownership enforced in controller)
    Route::middleware('throttle:uploads')->group(function (): void {
        Route::post('/media/upload-init', [MediaController::class, 'initUpload']);
        Route::put('/media/{mediaId}/upload', [MediaController::class, 'uploadContent']);
        Route::post('/media/confirm', [MediaController::class, 'confirm']);
    });
    Route::get('/media/{mediaId}', [MediaController::class, 'show']);
    Route::get('/media/{mediaId}/download', [MediaController::class, 'download']);
    Route::post('/media/{mediaId}/download-url', [MediaController::class, 'download']);
    Route::delete('/media/{mediaId}', [MediaController::class, 'destroy']);

    // Phase 1: Identity & Auth (protected)
    Route::post('/auth/logout', [AuthController::class, 'logout']);
    Route::post('/auth/logout-all', [AuthController::class, 'logoutAll']);
    Route::get('/auth/me', [AuthController::class, 'me']);
    Route::get('/me/academic-profile', [AuthController::class, 'academicProfile']);
    // Student Affairs / Admin-only Digital Document Archive & Personal Details (no student access)
    Route::middleware('role:super_admin,university_admin,student_affairs_staff')->group(function (): void {
        Route::get('/students/{studentId}/personal-details', [StudentDossierController::class, 'showPersonalDetails']);
        Route::put('/students/{studentId}/personal-details', [StudentDossierController::class, 'upsertPersonalDetails']);
        Route::get('/students/{studentId}/documents', [StudentDossierController::class, 'listDocuments']);
        Route::post('/students/{studentId}/documents', [StudentDossierController::class, 'uploadDocument'])->middleware('throttle:uploads');
        Route::get('/students/{studentId}/documents/{documentId}/download', [StudentDossierController::class, 'downloadDocument']);
        Route::patch('/students/{studentId}/documents/{documentId}/status', [StudentDossierController::class, 'updateDocumentStatus']);
        Route::delete('/students/{studentId}/documents/{documentId}', [StudentDossierController::class, 'deleteDocument']);
    });
    Route::patch('/auth/me', [AuthController::class, 'updateProfile']);
    Route::post('/auth/change-password', [AuthController::class, 'changePassword']);
    Route::get('/auth/sessions', [AuthController::class, 'sessions']);
    Route::delete('/auth/sessions/{sessionId}', [AuthController::class, 'revokeSession']);
    Route::get('/auth/2fa', [AuthController::class, 'status2fa']);
    Route::post('/auth/2fa', [AuthController::class, 'setup2fa']);
    Route::post('/auth/2fa/setup', [AuthController::class, 'setup2fa']);
    Route::post('/auth/2fa/verify', [AuthController::class, 'verify2fa']);
    Route::post('/auth/2fa/disable', [AuthController::class, 'disable2fa']);
    Route::put('/auth/privacy', [AuthController::class, 'updatePrivacy']);
    Route::post('/auth/export-data', [AuthController::class, 'exportData']);
    Route::post('/auth/deactivate', [AuthController::class, 'deactivate']);

    Route::apiResource('institutions', InstitutionController::class)->only(['index', 'show']);
    Route::post('/institutions', [InstitutionController::class, 'store'])->middleware('role:super_admin');
    Route::apiResource('users', UserController::class)->only(['index', 'store', 'show', 'update', 'destroy']);
    Route::post('/users/{user}/roles', [UserController::class, 'assignRole'])->middleware('role:super_admin,university_admin');
    Route::middleware('role:super_admin,university_admin,campus_admin')->group(function (): void {
        Route::get('/roles', [RoleController::class, 'index']);
        Route::get('/roles/matrix', [RoleController::class, 'matrix']);
        Route::get('/permissions', [RoleController::class, 'permissions']);
    });
    Route::put('/roles/{role}/permissions', [RoleController::class, 'updatePermissions'])->middleware('role:super_admin');
    Route::apiResource('devices', DeviceController::class)->only(['index', 'store', 'destroy']);

    // Phase 2: Organization
    Route::apiResource('faculties', FacultyController::class)->only(['index', 'show']);
    Route::get('/departments/contacts', [DepartmentController::class, 'contacts']);
    Route::apiResource('departments', DepartmentController::class)->only(['index', 'show']);
    Route::apiResource('programs', ProgramController::class)->only(['index', 'show']);
    Route::apiResource('academic-years', AcademicYearController::class)->only(['index', 'show']);
    Route::apiResource('terms', TermController::class)->only(['index', 'show']);
    Route::apiResource('rooms', RoomController::class)->only(['index', 'show']);

    // Organization structure management: administrators / registrar only
    Route::middleware('role:super_admin,university_admin,campus_admin,faculty_admin,registrar')->group(function (): void {
        Route::apiResource('faculties', FacultyController::class)->only(['store', 'update', 'destroy']);
        Route::apiResource('departments', DepartmentController::class)->only(['store', 'update', 'destroy']);
        Route::apiResource('programs', ProgramController::class)->only(['store', 'update', 'destroy']);
        Route::apiResource('academic-years', AcademicYearController::class)->only(['store', 'update', 'destroy']);
        Route::apiResource('terms', TermController::class)->only(['store', 'update', 'destroy']);
        Route::apiResource('rooms', RoomController::class)->only(['store', 'update', 'destroy']);
    });

    // Phase 3: Academic Core
    Route::apiResource('courses', CourseController::class)->only(['index', 'show']);
    Route::middleware('role:super_admin,university_admin,campus_admin,faculty_admin,department_head,registrar')->group(function (): void {
        Route::apiResource('courses', CourseController::class)->only(['store', 'update', 'destroy']);
    });
    Route::get('/courses/{course}/materials', [CourseController::class, 'materials']);
    Route::get('/courses/{course}/materials/{material}/download', [CourseController::class, 'downloadMaterial']);
    Route::get('/offerings/{course}/materials', [CourseController::class, 'materials']);
    Route::middleware('role:super_admin,university_admin,campus_admin,faculty_admin,department_head,registrar,instructor,teaching_assistant')->group(function (): void {
        Route::post('/courses/{course}/materials', [CourseController::class, 'storeMaterial']);
        Route::delete('/courses/{course}/materials/{material}', [CourseController::class, 'destroyMaterial']);
        Route::post('/offerings/{course}/materials', [CourseController::class, 'storeMaterial']);
    });

    Route::apiResource('offerings', OfferingController::class)->only(['index', 'show']);
    Route::get('/offerings/{offering}/roster', [OfferingController::class, 'roster']);
    Route::get('/course-sections/{courseSection}/roster', [OfferingController::class, 'sectionRoster']);
    Route::get('/course-sections', [CourseSectionController::class, 'index']);
    Route::middleware('role:super_admin,university_admin,campus_admin,faculty_admin,department_head,registrar')->group(function (): void {
        Route::apiResource('offerings', OfferingController::class)->only(['store', 'update', 'destroy']);
        Route::post('/course-sections', [CourseSectionController::class, 'store']);
        Route::match(['put', 'patch'], '/course-sections/{courseSection}', [CourseSectionController::class, 'update']);
        Route::delete('/course-sections/{courseSection}', [CourseSectionController::class, 'destroy']);
    });

    Route::get('/enrollments', [EnrollmentController::class, 'index']);
    Route::post('/enrollments', [EnrollmentController::class, 'store'])->middleware('idempotency');
    Route::delete('/enrollments/{id}', [EnrollmentController::class, 'destroy']);
    Route::get('/class-sessions', [TimetableController::class, 'index']);
    Route::middleware('role:super_admin,university_admin,campus_admin,faculty_admin,department_head,registrar,instructor')->group(function (): void {
        Route::post('/class-sessions', [TimetableController::class, 'store']);
        Route::match(['put', 'patch'], '/class-sessions/{classSession}', [TimetableController::class, 'update']);
        Route::delete('/class-sessions/{classSession}', [TimetableController::class, 'destroy']);
        Route::post('/exam-sessions', [ExamSessionController::class, 'store']);
        Route::match(['put', 'patch'], '/exam-sessions/{examSession}', [ExamSessionController::class, 'update']);
        Route::delete('/exam-sessions/{examSession}', [ExamSessionController::class, 'destroy']);
    });
    Route::get('/exam-sessions', [ExamSessionController::class, 'index']);

    // Phase 4: Academic Operations
    Route::get('/grades', [GradebookController::class, 'index']);
    Route::get('/me/transcript', [GradebookController::class, 'myTranscript']);
    Route::get('/students/{studentId}/transcript', [GradebookController::class, 'studentTranscript'])
        ->middleware('role:super_admin,university_admin,campus_admin,faculty_admin,department_head,registrar,academic_advisor,student_affairs_staff');
    Route::middleware('role:super_admin,university_admin,campus_admin,faculty_admin,department_head,registrar,instructor,teaching_assistant')->group(function (): void {
        Route::post('/grades', [GradebookController::class, 'recordGrade']);
        Route::post('/grades/batch', [GradebookController::class, 'batch']);
        Route::put('/grades/{grade}', [GradebookController::class, 'update']);
        Route::post('/grades/{grade}/amendments', [GradebookController::class, 'requestAmendment']);
    });
    Route::post('/grades/{grade}/publish', [GradebookController::class, 'publish'])
        ->middleware('role:super_admin,university_admin,campus_admin,faculty_admin,department_head,registrar,instructor');
    Route::get('/grades/amendments', [GradebookController::class, 'amendments'])
        ->middleware('role:super_admin,university_admin,campus_admin,faculty_admin,department_head,registrar,instructor');
    Route::middleware('role:super_admin,university_admin,campus_admin,faculty_admin,department_head,registrar')->group(function (): void {
        Route::post('/grades/amendments/{amendment}/approve', [GradebookController::class, 'approveAmendment']);
        Route::post('/grades/amendments/{amendment}/reject', [GradebookController::class, 'rejectAmendment']);
    });

    Route::get('/assignments', [AssignmentController::class, 'index']);
    Route::get('/assignments/{assignment}', [AssignmentController::class, 'show']);
    Route::post('/assignments/{assignment}/submit', [AssignmentController::class, 'submit']);
    Route::middleware('role:super_admin,university_admin,campus_admin,faculty_admin,department_head,registrar,instructor,teaching_assistant')->group(function (): void {
        Route::post('/assignments', [AssignmentController::class, 'store']);
        Route::match(['put', 'patch'], '/assignments/{assignment}', [AssignmentController::class, 'update']);
        Route::delete('/assignments/{assignment}', [AssignmentController::class, 'destroy']);
        Route::get('/assignments/{assignment}/submissions', [AssignmentController::class, 'submissions']);
        Route::post('/assignments/{assignment}/submissions/{submission}/grade', [AssignmentController::class, 'gradeSubmission']);
    });

    Route::get('/attendance', [AttendanceController::class, 'index']);
    Route::get('/attendance/excuses', [AttendanceController::class, 'excuses']);
    Route::post('/attendance/excuses', [AttendanceController::class, 'submitExcuse']);
    Route::middleware('role:super_admin,university_admin,campus_admin,faculty_admin,department_head,registrar,instructor,teaching_assistant')->group(function (): void {
        Route::post('/attendance', [AttendanceController::class, 'record']);
        Route::post('/attendance/sessions', [AttendanceController::class, 'saveSession']);
    });
    Route::middleware('role:super_admin,university_admin,campus_admin,faculty_admin,department_head,registrar,instructor,teaching_assistant')->group(function (): void {
        Route::post('/attendance/excuses/{excuse}/approve', [AttendanceController::class, 'approveExcuse']);
        Route::post('/attendance/excuses/{excuse}/reject', [AttendanceController::class, 'rejectExcuse']);
    });

    // Phase 5: Communications
    Route::get('/announcements', [AnnouncementController::class, 'index']);
    Route::get('/announcements/{announcement}', [AnnouncementController::class, 'show']);
    Route::post('/announcements/{announcement}/read', [AnnouncementController::class, 'markRead']);
    Route::middleware('role:super_admin,university_admin,campus_admin,faculty_admin,department_head,registrar,instructor,student_affairs_staff')->group(function (): void {
        Route::post('/announcements', [AnnouncementController::class, 'store']);
        Route::put('/announcements/{announcement}', [AnnouncementController::class, 'update']);
        Route::delete('/announcements/{announcement}', [AnnouncementController::class, 'destroy']);
        Route::post('/announcements/{announcement}/publish', [AnnouncementController::class, 'publish']);
        Route::post('/announcements/{announcement}/pin', [AnnouncementController::class, 'togglePin']);
    });

    Route::get('/notifications', [NotificationController::class, 'index']);
    Route::get('/notifications/unread-count', [NotificationController::class, 'unreadCount']);
    Route::post('/notifications/read-all', [NotificationController::class, 'markAllRead']);
    Route::post('/notifications/{notification}/read', [NotificationController::class, 'markRead']);
    Route::delete('/notifications/{notification}', [NotificationController::class, 'destroy']);
    Route::get('/notifications/preferences', [NotificationController::class, 'preferences']);
    Route::put('/notifications/preferences', [NotificationController::class, 'updatePreferences']);

    Route::get('/me/events', [EventController::class, 'myEvents']);
    Route::get('/events', [EventController::class, 'index']);
    Route::get('/events/{event}', [EventController::class, 'show']);
    Route::post('/events/{event}/register', [EventController::class, 'register']);
    Route::delete('/events/{event}/register', [EventController::class, 'cancelRegistration']);
    Route::post('/events/{event}/check-in', [EventController::class, 'checkIn']);
    Route::post('/events/{event}/feedback', [EventController::class, 'feedback']);
    Route::middleware('role:super_admin,university_admin,campus_admin,faculty_admin,student_affairs_staff')->group(function (): void {
        Route::post('/events', [EventController::class, 'store']);
        Route::match(['put', 'patch'], '/events/{event}', [EventController::class, 'update']);
        Route::delete('/events/{event}', [EventController::class, 'destroy']);
        Route::get('/events/{event}/attendees', [EventController::class, 'attendees']);
    });

    // Phase 6: Services & Support
    Route::get('/service-catalogue', [ServiceRequestController::class, 'catalogue']);
    Route::middleware('role:super_admin,university_admin,campus_admin,registrar,student_affairs_staff')->group(function (): void {
        Route::post('/service-catalogue', [ServiceRequestController::class, 'storeCatalogue']);
        Route::match(['put', 'patch'], '/service-catalogue/{serviceCatalogue}', [ServiceRequestController::class, 'updateCatalogue']);
        Route::delete('/service-catalogue/{serviceCatalogue}', [ServiceRequestController::class, 'destroyCatalogue']);
    });
    Route::get('/service-requests', [ServiceRequestController::class, 'index']);
    Route::post('/service-requests', [ServiceRequestController::class, 'store']);
    Route::get('/service-requests/{serviceRequest}', [ServiceRequestController::class, 'show']);
    Route::match(['put', 'patch'], '/service-requests/{serviceRequest}', [ServiceRequestController::class, 'update']);
    Route::patch('/service-requests/{serviceRequest}/status', [ServiceRequestController::class, 'updateStatus'])
        ->middleware('role:super_admin,university_admin,student_affairs_staff,registrar');
    Route::post('/service-requests/{serviceRequest}/documents', [ServiceRequestController::class, 'uploadDocument']);

    // Prompt 10 mobile compatibility paths for service requests
    Route::get('/requests', [ServiceRequestController::class, 'index']);
    Route::post('/requests', [ServiceRequestController::class, 'store']);
    Route::get('/requests/{serviceRequest}', [ServiceRequestController::class, 'show']);
    Route::match(['put', 'patch'], '/requests/{serviceRequest}', [ServiceRequestController::class, 'update']);
    Route::patch('/requests/{serviceRequest}/status', [ServiceRequestController::class, 'updateStatus'])
        ->middleware('role:super_admin,university_admin,student_affairs_staff,registrar');
    Route::post('/requests/{serviceRequest}/documents', [ServiceRequestController::class, 'uploadDocument']);

    Route::get('/complaints', [ComplaintController::class, 'index']);
    Route::post('/complaints', [ComplaintController::class, 'store']);
    Route::get('/complaints/{complaint}', [ComplaintController::class, 'show']);
    Route::patch('/complaints/{complaint}/status', [ComplaintController::class, 'updateStatus'])
        ->middleware('role:super_admin,university_admin,student_affairs_staff');

    Route::get('/support-tickets', [SupportTicketController::class, 'index']);
    Route::post('/support-tickets', [SupportTicketController::class, 'store']);
    Route::get('/support-tickets/{ticket}', [SupportTicketController::class, 'show']);
    Route::patch('/support-tickets/{ticket}/status', [SupportTicketController::class, 'updateStatus'])
        ->middleware('role:super_admin,university_admin,support_agent');
    Route::post('/support-tickets/{ticket}/reply', [SupportTicketController::class, 'reply']);
    Route::post('/support-tickets/{ticket}/rate', [SupportTicketController::class, 'rate']);
    Route::get('/faqs', [FaqController::class, 'index']);
    Route::post('/faqs/{faq}/helpful', [FaqController::class, 'helpful']);
    Route::middleware('role:super_admin,university_admin,campus_admin,student_affairs_staff,support_agent')->group(function (): void {
        Route::post('/faqs', [FaqController::class, 'store']);
        Route::put('/faqs/{faq}', [FaqController::class, 'update']);
        Route::delete('/faqs/{faq}', [FaqController::class, 'destroy']);
    });

    // Phase 6 & Master Spec 11.15: Chat & Conversations (DO NOT ALTER)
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

    // User Blocking & Moderation
    Route::get('/me/blocks', [UserBlockController::class, 'index']);
    Route::post('/users/{user}/block', [UserBlockController::class, 'store']);
    Route::delete('/users/{user}/block', [UserBlockController::class, 'destroy']);
    Route::post('/content-reports', [ModerationController::class, 'store']);
    Route::middleware('role:super_admin,university_admin,campus_admin,student_affairs_staff,support_agent')->group(function (): void {
        Route::get('/content-reports', [ModerationController::class, 'index']);
        Route::patch('/content-reports/{report}', [ModerationController::class, 'update']);
    });

    // Phase 7: Hardening, Observability, Sync & Dashboards
    Route::get('/me/dashboard', [DashboardController::class, 'me']);
    Route::get('/instructor/dashboard', [DashboardController::class, 'instructor'])
        ->middleware('role:super_admin,university_admin,campus_admin,faculty_admin,department_head,registrar,instructor,teaching_assistant,academic_advisor');
    Route::get('/staff/dashboard', [DashboardController::class, 'staff'])
        ->middleware('role:super_admin,university_admin,campus_admin,faculty_admin,department_head,registrar,student_affairs_staff,support_agent,finance_officer,academic_advisor');
    Route::get('/admin/dashboard', [DashboardController::class, 'admin'])
        ->middleware('role:super_admin,university_admin,campus_admin');

    Route::get('/sync/delta', [SyncController::class, 'delta']);

    Route::get('/system-settings', [PlatformSettingController::class, 'index']);

    // Platform administration & observability: administrators only
    Route::middleware('role:super_admin,university_admin')->group(function (): void {
        Route::get('/analytics', [ObservabilityController::class, 'analytics']);
        Route::put('/system-settings/{key}', [PlatformSettingController::class, 'update']);
        Route::put('/platform/settings/{key}', [PlatformSettingController::class, 'update']);
        Route::get('/metrics', [ObservabilityController::class, 'metrics']);
        Route::get('/audit-logs', [ObservabilityController::class, 'auditLogs']);
        Route::post('/audit-logs', [ObservabilityController::class, 'storeAuditLog'])->middleware('throttle:uploads');
        Route::get('/outbox-events/dead-letter', [ObservabilityController::class, 'deadLetterOutbox']);
        Route::post('/outbox-events/{eventId}/replay', [ObservabilityController::class, 'replayOutbox']);
        Route::get('/security/incidents', [ObservabilityController::class, 'securityIncidents']);
    });
    // Phase 8: Community, Library & Finance
    Route::get('/community/posts', [CommunityController::class, 'index']);
    Route::post('/community/posts', [CommunityController::class, 'store']);
    Route::get('/community/posts/{post}', [CommunityController::class, 'show']);
    Route::match(['put', 'patch'], '/community/posts/{post}', [CommunityController::class, 'update']);
    Route::delete('/community/posts/{post}', [CommunityController::class, 'destroy']);
    Route::post('/community/posts/{post}/like', [CommunityController::class, 'toggleLike']);
    Route::post('/community/posts/{post}/save', [CommunityController::class, 'toggleSave']);
    Route::get('/community/saved', [CommunityController::class, 'savedPosts']);
    Route::get('/community/posts/{post}/comments', [CommunityController::class, 'comments']);
    Route::post('/community/posts/{post}/comments', [CommunityController::class, 'storeComment']);
    Route::get('/community/groups', [CommunityController::class, 'groups']);
    Route::post('/community/groups', [CommunityController::class, 'storeGroup']);
    Route::match(['put', 'patch'], '/community/groups/{group}', [CommunityController::class, 'updateGroup']);
    Route::delete('/community/groups/{group}', [CommunityController::class, 'destroyGroup']);
    Route::post('/community/groups/{group}/join', [CommunityController::class, 'joinGroup']);
    Route::post('/community/groups/{group}/leave', [CommunityController::class, 'leaveGroup']);
    Route::get('/community/groups/{group}/posts', [CommunityController::class, 'groupPosts']);
    Route::post('/community/groups/{group}/posts', [CommunityController::class, 'storeGroupPost']);
    Route::get('/community/clubs', [CommunityController::class, 'clubs']);
    Route::post('/community/clubs', [CommunityController::class, 'storeClub']);
    Route::match(['put', 'patch'], '/community/clubs/{club}', [CommunityController::class, 'updateClub']);
    Route::delete('/community/clubs/{club}', [CommunityController::class, 'destroyClub']);
    Route::post('/community/clubs/{club}/join', [CommunityController::class, 'joinClub']);
    Route::post('/community/clubs/{club}/leave', [CommunityController::class, 'leaveClub']);

    Route::get('/library/books', [LibraryController::class, 'books']);
    Route::get('/library/books/{book}', [LibraryController::class, 'showBook']);
    Route::middleware('role:super_admin,university_admin,campus_admin,librarian')->group(function (): void {
        Route::post('/library/books', [LibraryController::class, 'storeBook']);
        Route::match(['put', 'patch'], '/library/books/{book}', [LibraryController::class, 'updateBook']);
        Route::delete('/library/books/{book}', [LibraryController::class, 'destroyBook']);
    });
    Route::post('/library/loans', [LibraryController::class, 'borrow']);
    Route::post('/library/loans/{id}/return', [LibraryController::class, 'returnBook']);
    Route::post('/library/returns', [LibraryController::class, 'returnBook']);
    Route::get('/library/reservations', [LibraryController::class, 'reservations']);
    Route::post('/library/reservations', [LibraryController::class, 'reserve']);
    Route::delete('/library/reservations/{reservation}', [LibraryController::class, 'cancelReservation']);
    Route::get('/library/history', [LibraryController::class, 'history']);

    Route::get('/finance/assessments', [FinanceController::class, 'assessments']);
    Route::get('/finance/transactions', [FinanceController::class, 'transactions']);
    Route::post('/finance/payment-intents', [FinanceController::class, 'createIntent'])->middleware('idempotency');
    Route::get('/finance/refunds', [FinanceController::class, 'refunds']);
    Route::post('/finance/refunds', [FinanceController::class, 'requestRefund'])->middleware('idempotency');
    Route::middleware('role:super_admin,university_admin,finance_officer')->group(function (): void {
        Route::post('/finance/assessments', [FinanceController::class, 'storeAssessment']);
        Route::patch('/finance/refunds/{refund}/status', [FinanceController::class, 'updateRefundStatus']);
    });
});
