# قائمة المهام التفصيلية (Master Tasks Checklist)

استخدم هذا الملف كـ Checklist حي أثناء التنفيذ. كل مهمة مرتبطة برقم المشكلة والملف المستهدف ومعيار التحقق.

---

## Phase 0 — بوابات الجودة والاختبارات الفورية
- [ ] **T-001** `[Phase 0 | High | ISSUE-39]` نقل/تجهيز عينات JSON حقيقية منقحة إلى `app/src/test/resources/contracts/` وتعديل [`LivePayloadContractAuditTest.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/test/java/com/sgu/app/LivePayloadContractAuditTest.kt#L27-L28) ليستخدم Resources المسار النسبي، واستبدال `return` بـ `Assume.assumeTrue` في أي فحص بيئي اختياري.
  - *DoD:* تشغيل `testDebugUnitTest` على Windows يفك ويفحص كل ملفات العقد فعلياً ولا يمر بصمت.
- [ ] **T-002** `[Phase 0 | High | ISSUE-24]` تفعيل `lint { checkReleaseBuilds = true; abortOnError = true }` في [`app/build.gradle.kts`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/build.gradle.kts#L38-L41) وتشغيل `.\gradlew.bat lintDebug lintRelease`.
  - *DoD:* `lintDebug` و`lintRelease` يمران بـ 0 Fatal و 0 Errors.
- [ ] **T-003** `[Phase 0 | High | ISSUE-39]` إضافة GitHub Actions Workflow (`.github/workflows/android-ci.yml`) لتشغيل `testDebugUnitTest`, `lintDebug`, `assembleDebug` على كل Push/PR.
  - *DoD:* نجاح الـ Workflow تلقائياً على CI.

---

## Phase 1 — الأمان ومنع الانهيارات والـ ANR
- [ ] **T-004** `[Phase 1 | Critical | ISSUE-18]` إزالة `FALLBACK_PREFS_NAME` غير المشفر للـ tokens في [`TokenStorage.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/network/TokenStorage.kt#L94-L209) ومعالجة تلف Keystore بحذف الملف المشفر وإعادة إنشائه مع إعادة المصادقة.
  - *DoD:* لا يتم كتابة أي `access_token` أو `refresh_token` في Plaintext XML على القرص أبداً + اختبار وحدة يغطي سيناريو تلف Keystore.
- [ ] **T-005** `[Phase 1 | Critical | ISSUE-03]` تعديل `logout()` في [`CampusAppState.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CampusAppState.kt#L1559-L1585) لمسح `tokenStorage.clear()` و`sessionLoadedRouteKeys.clear()` فوراً قبل استدعاء الشبكة مع حماية `sessionGeneration`.
  - *DoD:* اختبار سباق MockWebServer يثبت أن تسجيل دخول سريع بعد `logout` متأخر لا يمسح الجلسة الجديدة.
- [ ] **T-006** `[Phase 1 | Critical | ISSUE-04]` إصلاح `execChangePassword` في [`ProfileAndSettingsActions.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/ProfileAndSettingsActions.kt#L162-L186) لدعم `TWO_FACTOR_REQUIRED` بالتوجيه إلى 2FA بدل `logout()`، وتحديث `currentUser` عند النجاح.
  - *DoD:* اختبار MockWebServer يغطي تغيير كلمة المرور مع 2FA وبدون 2FA.
- [ ] **T-007** `[Phase 1 | High | ISSUE-15]` إصلاح تسرب `inFlightGetLocks` في [`CampusApiClient.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/network/CampusApiClient.kt#L61-L326) لتنظيف كل lock بعد انتهاء آخر طلب منتظر.
  - *DoD:* اختبار يرسل 100 GET بمفاتيح مختلفة ويتحقق من بقاء حجم الخريطة `0` بعد الاكتمال.
- [ ] **T-008** `[Phase 1 | High | ISSUE-16]` معالجة `401` بعد refresh في مسار `initialToken.isNullOrBlank()` عبر `expireSessionLocked`، ومنع إرجاع `""` عند `304` في مسارات JSON العامة داخل [`CampusApiClient.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/network/CampusApiClient.kt#L374-L543).
  - *DoD:* اختبارات unit تغطي السيناريوهين في `NetworkAndApiClientTest`.
- [ ] **T-009** `[Phase 1 | Critical | ISSUE-19]` إنشاء أداة قراءة آمنة للملفات على `Dispatchers.IO` مع فحص `OpenableColumns.SIZE` وحد أقصى للحجم، وتطبيقها في:
  - [`AssignmentDetailScreen.kt#L120`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/academic/AssignmentDetailScreen.kt#L120)
  - [`ProfileHubScreens.kt#L1324`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/auth/ProfileHubScreens.kt#L1324)
  - [`CreatePostScreen.kt#L124, L177`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/social/CreatePostScreen.kt#L124)
  - [`ChatRoomScreen.kt#L211`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/chat/ChatRoomScreen.kt#L211) (إضافة حد الحجم)
  - *DoD:* صفر استدعاءات `readBytes()` على Main Thread ورفض الملفات المتجاوزة للحد برسالة واضحة.
- [ ] **T-010** `[Phase 1 | Critical | ISSUE-20]` إضافة `FileProvider` في [`AndroidManifest.xml`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/AndroidManifest.xml) + `res/xml/file_paths.xml`، وإصلاح `saveBitmapToGallery` وShare URI في [`TimetableImageExporter.kt#L324-L358`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/timetable/TimetableImageExporter.kt#L324-L358) وتوحيد يوم الإثنين ([L109](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/timetable/TimetableImageExporter.kt#L109)).
  - *DoD:* لا يوجد `Uri.fromFile` في المشروع، ومشاركة صورة الجدول تعمل على API 24–36.
- [ ] **T-011** `[Phase 1 | Medium | ISSUE-23]` تصحيح تنسيق `currentGpa` عند `null` في [`TranscriptAndGpaScreens.kt#L555`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/academic/TranscriptAndGpaScreens.kt#L555) وحذف `avatarLocalPath` القديم عند استبدال الصورة في [`ProfileAndSettingsActions.kt#L123`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/ProfileAndSettingsActions.kt#L123).
  - *DoD:* لا يظهر النص `"null"` في حاسبة المعدل وتُحذف الصور القديمة من `filesDir/avatars`.

---

## Phase 2 — إصلاح تزامن الـ State والبيانات والـ Mapper
- [ ] **T-012** `[Phase 2 | Critical | ISSUE-01]` إضافة `_uiState.update { it.copy(data = snap) }` (أو دالة `updateDataSnapshot` الموحدة) في كل من:
  - [`ServicesAndAdminActions.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/ServicesAndAdminActions.kt#L109-L369): `execUpdateRequestStatus`, `execUpdateComplaintStatus`, `execUpdateTicketStatus`, `execRateSupportTicket`, `execToggleFaqHelpful`
  - [`CommunicationAndCommunityActions.kt#L975-L980`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CommunicationAndCommunityActions.kt#L975-L980): `execDeleteNotification`
  - ومواءمة `"payment_pending"` vs `"info_requested"` في `ServicesAndAdminActions.kt#L101` و`BackendMapper.kt#L1034`.
  - *DoD:* اختبارات MockWebServer تثبت انعكاس كل عملية فوراً على `_uiState.value.data`.
- [ ] **T-013** `[Phase 2 | High | ISSUE-02]` توحيد مصدر الحقيقة بحيث تصدر `CampusRepository` تدفق `StateFlow<CampusDataSnapshot>` واحد تُجمع منه `CampusUiState.data`.
  - *DoD:* لا يمكن لـ `repository.current()` و`uiState.value.data` أن يختلفا أبداً.
- [ ] **T-014** `[Phase 2 | High | ISSUE-05]` إصلاح `fetchGradesOnly`, `fetchCoursesOnly`, `fetchTimetableOnly`, `fetchExamsOnly`, `fetchAttendanceOnly` في [`RemoteCampusSyncService.kt#L1711-L1757`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/RemoteCampusSyncService.kt#L1711-L1757) لتمرير قواميس الربط الحقيقية وعدم طبع `currentUser` وتصفير درجات المقررات.
  - *DoD:* تحديث الدرجات أو المواد لا يمسح `isEnrolled` ولا يزوّر `studentId`/`midtermScore`.
- [ ] **T-015** `[Phase 2 | High | ISSUE-06]` استبدال قيد `isStudent` في [`RemoteCampusSyncService.kt#L1119-L1201`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/RemoteCampusSyncService.kt#L1119-L1201) بخطة جلب حسب صلاحيات كل دور وتعبئة `studentGradeRows` في الـ hydration الأولي.
  - *DoD:* المعيد/الموظف/الأدمن يرى مقرراته وجدوله وقاعاته ودرجاته فور تسجيل الدخول.
- [ ] **T-016** `[Phase 2 | High | ISSUE-07]` إزالة `.ifEmpty { existing }` عند نجاح الاستجابات في [`CampusAppState.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CampusAppState.kt#L840-L896) و[`L1890-L1911`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CampusAppState.kt#L1890-L1911) واستخدام غلاف `SyncField` للتفريق بين عدم الجلب والـ `[]` الفارغة.
  - *DoD:* اختبار يثبت تفريغ الجدول/القوائم محلياً عندما يعيد السيرفر `200 OK []`.
- [ ] **T-017** `[Phase 2 | Medium | ISSUE-08]` إزالة شرط `if (!silent)` من `CampusRoute.CoursesList` في [`CampusAppState.kt#L1028`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CampusAppState.kt#L1028).
  - *DoD:* الدخول الصامت إلى قائمة المواد يجلبها عند الحاجة.
- [ ] **T-018** `[Phase 2 | High | ISSUE-09]` إزالة `(index + 1).toString()` من `buildIndexedMap` في [`MapperUtils.kt#L35`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/mapper/MapperUtils.kt#L35)، وإزالة كل شروط `.size == 1` من [`BackendMapper.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/BackendMapper.kt#L228-L1085)، وتصحيح `requesterNameEn` في الشكاوى والطلبات.
  - *DoD:* لا يتم ربط عنصر غير مطابق بعنصر وحيد بالخطأ، وتظهر أسماء مقدمي الطلبات الحقيقية للموظفين.
- [ ] **T-019** `[Phase 2 | High | ISSUE-10]` إصلاح `formatTimestamp` في [`BackendMapper.kt#L1309-L1319`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/BackendMapper.kt#L1309-L1319) للتحويل من UTC إلى `TimeZone.getDefault()` وتطبيقه في `subscribeConversationRealtime` مع دعم المرفقات اللحظية في [`CampusAppState.kt#L1714`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CampusAppState.kt#L1714).
  - *DoD:* أوقات المحادثات والإشعارات تطابق التوقيت المحلي وتظهر المرفقات الفورية بدون Refresh.
- [ ] **T-020** `[Phase 2 | Medium | ISSUE-11]` توحيد `perPage` في جلب الإشعارات بين التحميل الأولي و`execLoadMoreNotifications` ([`CommunicationAndCommunityActions.kt#L994`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CommunicationAndCommunityActions.kt#L994)) وحفظ رقم الصفحة الصحيح.
  - *DoD:* تحميل الصفحة التالية يجلب العناصر الصحيحة بدون فجوة أو تكرار.
- [ ] **T-021** `[Phase 2 | High | ISSUE-12]` منع سقوط `enrollmentId` إلى `courseId`/`offeringId` في `execDropCourse` و`execCreateGrade` ([`AcademicAndFinanceActions.kt#L68, L305`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/AcademicAndFinanceActions.kt#L68)) وجلب تسجيلات المقرر للمدرس.
  - *DoD:* إظهار خطأ منضبط أو جلب `enrollmentId` الحقيقي قبل إرسال الحذف/الدرجة.
- [ ] **T-022** `[Phase 2 | Medium | ISSUE-13]` تبديل فحص `canManageGrades` إلى `requirePermission(CampusPermission.MANAGE_ATTENDANCE)` في `execSaveAttendanceSession` ([`AcademicAndFinanceActions.kt#L218`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/AcademicAndFinanceActions.kt#L218)).
- [ ] **T-023** `[Phase 2 | Medium | ISSUE-14]` تمرير المعاملات المهملة (`mediaPublicId`, `amount`/`currency`, `facultyId`/`departmentId`, `courseId`/`scope` + العربي للإعلانات)، واستبدال `"Just now"` بنص محلي/وقت فعلي، واستدعاء `persistCachedSnapshot` في `syncDelta()`, وتوحيد `sessionDeviceId` مع `SguPushTokenManager`.
- [ ] **T-024** `[Phase 2 | High | ISSUE-17]` إضافة Reconnect (Exponential Backoff) في `PusherChatClient.onFailure`، وإغلاق `CoroutineScope` في `close()`، وإخراج `PUSHER_APP_KEY`/`CLUSTER` إلى `BuildConfig`/الإعدادات ([`PusherChatClient.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/network/PusherChatClient.kt)).
- [ ] **T-025** `[Phase 2 | Medium | ISSUE-22]` استبدال `R.mipmap.ic_launcher` بـ Vector `smallIcon` شفاف أحادي اللون في [`SguFirebaseMessagingService.kt#L112`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/notifications/SguFirebaseMessagingService.kt#L112) وجمع `SguServerUpdateBus.updates` داخل `CampusAppState`.

---

## Phase 3 — إزالة الوهميات وإصلاح المنطق المعطوب في الواجهات
- [ ] **T-026** `[Phase 3 | Critical | ISSUE-25]` استبدال `DeterministicQrCanvas` في [`EventPassAndActionsScreens.kt#L345-L398`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/events/EventPassAndActionsScreens.kt#L345-L398) بتوليد QR حقيقي (`com.google.zxing:core`).
- [ ] **T-027** `[Phase 3 | Critical | ISSUE-25]` حل تناقض Self Check-in للطلاب وربط شاشة المنظم بـ `getEventAttendees` و`checkInEvent` + ماسح QR فعلي (أو إزالة `CAMERA` من Manifest إن أُلغي المسح بالكاميرا).
- [ ] **T-028** `[Phase 3 | High | ISSUE-26]` حسم قرار Glassmorphism: إما حذف مكتبات `haze*` والـ 167 سطر الميتة في [`GradientBackground`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/components/glass/GlassModifiersAndBackdrop.kt#L277-L462) و`ambientGlow`، أو تفعيلها وتنظيف الأفرع غير القابلة للوصول.
- [ ] **T-029** `[Phase 3 | High | ISSUE-27]` إصلاح زر Share في [`CommunityFeedScreen.kt#L424-L434`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/social/CommunityFeedScreen.kt#L424-L434) بالنسخ الحقيقي + `Intent.ACTION_SEND`، وتوصيل `category`/`tags` في `CreatePostScreen` و`BackendMapper.mapCommunityPost` (أو إزالة الفلاتر والمدخلات غير المدعومة).
- [ ] **T-030** `[Phase 3 | Medium | ISSUE-21]` إصلاح [`RemoteImageLoader.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/components/media/RemoteImageLoader.kt): دعم `ARGB_8888`، تقنين `normalizeCacheKey` للاحتفاظ بالمعاملات غير التوقيعية، وإضافة حد LRU/TTL (أو التحول إلى `coil-compose`).
- [ ] **T-031** `[Phase 3 | Medium | ISSUE-28]` ربط `isMuted` و`isTyping` في [`ChatRoomScreen.kt#L300, L427`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/chat/ChatRoomScreen.kt#L300) بآلية حقيقية (تخزين + Pusher events) أو إزالة المظهر الوهمي.
- [ ] **T-032** `[Phase 3 | Medium | ISSUE-29]` تفعيل `exportRequested` و`deactivationSubmitted` واستلام ملف Export في [`SettingsSecurityScreens.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/auth/SettingsSecurityScreens.kt#L466-L631).
- [ ] **T-033** `[Phase 3 | Medium | ISSUE-29]` إصلاح `AccountPendingScreen` (فصل بريد التسجيل عن `pendingResetEmail` وإزالة الخط الزمني الثابت الوهمي) وحذف/تنظيف `RoleSelectionScreen` و`QuickRoleDemoRow`.
- [ ] **T-034** `[Phase 3 | Medium | ISSUE-30]` معالجة القوائم/الحقول الفارغة دائماً (`courseStudents`, `examNotifications`, `instructorFeedbacks`, `shelfLocation`, `financeTransactions`) إما بتعبئتها من APIs أو إخفاء عناصرها غير المدعومة.
- [ ] **T-035** `[Phase 3 | Low | ISSUE-31]` إزالة `onClick` المكرر عن `Surface` حول `IconButton` في [`SupportTicketsScreens.kt#L455-L491`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/support/SupportTicketsScreens.kt#L455-L491).
- [ ] **T-036** `[Phase 3 | Medium | ISSUE-32]` استكمال واجهة الدفع والاسترداد لربط `execCreatePaymentIntent` و`execRequestRefund` بتدفق Checkout فعلي.
- [ ] **T-037** `[Phase 3 | Low | ISSUE-33]` إزالة `UiSimulationMode` غير المستخدم من كود الإنتاج (أو حصره بالمعاينات Debug فقط).
- [ ] **T-038** `[Phase 3 | Low | ISSUE-34]` ربط أو حذف الـ 8 Endpoints غير المستدعاة في [`CampusServicesApi.kt#L795-L966`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/network/CampusServicesApi.kt#L795-L966) وتفعيل/إزالة `rolesMatrix`/`auditLogs`/`settings` المصفّرة.

---

## Phase 4 — التفكيك المعماري وتقليل التضخم
- [ ] **T-039** `[Phase 4 | Medium | ISSUE-38]` إضافة `@Serializable` لـ `CampusDataSnapshot` وموديلاتها واستبدال الـ 545 سطر في [`SnapshotDiskCacheCodec.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/SnapshotDiskCacheCodec.kt) بـ `kotlinx.serialization` مع ترحيل آمن.
- [ ] **T-040** `[Phase 4 | Medium | ISSUE-38]` تضييق [`proguard-rules.pro`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/proguard-rules.pro#L32-L33) لإزالة `-keep class com.sgu.app.model.** { *; }` الواسع والاختبار على `assembleRelease`.
- [ ] **T-041** `[Phase 4 | Medium | ISSUE-37]` توحيد `salheya_loader` في صيغة واحدة مضغوطة (حذف `salheya_loader.mp4` أو WebP)، وضغط PNGs الكبيرة، وتبسيط `MainActivity`.
- [ ] **T-042** `[Phase 4 | High | ISSUE-35]` تفكيك `CampusAppState` (~4,355 سطر مع Extensions) إلى Stores/ViewModels مستقلة حسب الموديول (`Auth`, `Academic`, `Services`, `Comms`, `Community`, `Admin`).
- [ ] **T-043** `[Phase 4 | High | ISSUE-35]` تقسيم `RemoteCampusSyncService` (1,864 سطر) و`BackendMapper` (1,385 سطر) والشاشات >1,000 سطر إلى ملفات متماسكة أصغر.
- [ ] **T-044** `[Phase 4 | Medium | ISSUE-36]` ترحيل النصوص من `bi("en", "ar")` تدريجياً إلى `values/strings.xml` و`values-ar/strings.xml` عبر حزم الموديولات.

---

## Phase 5 — التغطية الشاملة وتجهيز الإنتاج وتحديث التقارير
- [ ] **T-045** `[Phase 5 | High | ISSUE-40]` إضافة اختبارات Compose UI (`ui-test-junit4`) لأهم 10 تدفقات (Auth+2FA, Course Register/Drop, Assignment Upload, Timetable Export, QR Pass, Support Ticket, Community Post, Chat Room).
- [ ] **T-046** `[Phase 5 | High | ISSUE-24]` إعداد Release Signing Keystore حقيقي من CI Secrets / `local.properties` وفصل `production` flavor (`IS_BETA = false`).
- [ ] **T-047** `[Phase 5 | Medium | ISSUE-40]` التحقق من الأداء والذاكرة بـ Android Studio Profiler / Macrobenchmark على جهاز حقيقي/Emulator (خصوصاً تقليل APK وبدء التشغيل والشات).
- [ ] **T-048** `[Phase 5 | Medium | ISSUE-40]` تحديث [`QA_REPORT.md`](file:///C:/Users/yousef/Desktop/SGU-Mobile/QA_REPORT.md), [`TEST_COVERAGE.md`](file:///C:/Users/yousef/Desktop/SGU-Mobile/TEST_COVERAGE.md), [`SECURITY_AUDIT.md`](file:///C:/Users/yousef/Desktop/SGU-Mobile/SECURITY_AUDIT.md), [`PERFORMANCE_REPORT.md`](file:///C:/Users/yousef/Desktop/SGU-Mobile/PERFORMANCE_REPORT.md), و[`API_INTEGRATION_REPORT.md`](file:///C:/Users/yousef/Desktop/SGU-Mobile/API_INTEGRATION_REPORT.md) بناءً على قياسات JaCoCo و`lintRelease` والنتائج المحدّثة.
