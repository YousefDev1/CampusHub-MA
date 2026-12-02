# خطة الإصلاح الشاملة والمُحكمة — SGU Mobile

هذه الخطة تضع مساراً عملياً منظماً لإصلاح جميع المشاكل الـ 40 الموثقة في [`README.md`](./README.md) دون كسر الميزات العاملة أو نسيان أي تفصيل.

---

## المبادئ الحاكمة للتنفيذ (Engineering Guardrails)

1. **Test-First Bug Fixing:** كل عيب منطقي (`ISSUE-01`..`ISSUE-23`) يُكتب له اختبار فاشل (Fail) أولاً في `app/src/test/java` يثبت وجود الخلل، ثم يُنفذ الإصلاح حتى ينجح الاختبار.
2. **صفر تغييرات متشابكة في PR واحد:** كل مرحلة (`Phase`) تُقسم إلى PRs صغيرة قابلة للمراجعة والـ Rollback، مع تشغيل بوابة التحقق بعد كل PR.
3. **تنسيق مع الباك إند قبل تغيير العقود:** القضايا المعتمدة على Laravel (`ISSUE-01`, `ISSUE-10`, `ISSUE-14`, `ISSUE-25`, `ISSUE-27`, `ISSUE-32`, `ISSUE-34`) يُتحقق فيها من عقد [`MOBILE_API_INTEGRATION_GUIDE.md`](file:///C:/Users/yousef/Desktop/SGU-Mobile/integration%20with%20backend/MOBILE_API_INTEGRATION_GUIDE.md) قبل تعديل DTOs.
4. **بوابة الجودة بعد كل خطوة (Verification Gate):**
   ```powershell
   .\gradlew.bat testDebugUnitTest lintDebug assembleRelease
   ```
   (وبعد `Phase 0` يُضاف `lintRelease` إجبارياً ضمن البوابة).

---

## خريطة المراحل والاعتماديات (Phased Roadmap)

```
[Phase 0: بوابات الجودة والاختبارات الفورية]  (أولوية قصوى - يوم 1)
        │
        ▼
[Phase 1: الأمان ومنع الانهيارات والـ ANR]     (Critical Stability & Security)
        │
        ▼
[Phase 2: تزامن الـ State والبيانات والـ Mapper] (Data Correctness & Sync)
        │
        ├────────────────────────────────────┐
        ▼                                    ▼
[Phase 3A: تنظيف الواجهات الوهمية]   [Phase 3B: وسائط، QR، Pusher، FCM]
        │                                    │
        └────────────────┬───────────────────┘
                         ▼
[Phase 4: التفكيك المعماري وتقليل التضخم]     (Architecture & Bloat Reduction)
                         │
                         ▼
[Phase 5: التغطية الشاملة وتجهيز الإنتاج]      (QA Docs, Lint Release & Signing)
```

---

## تفاصيل كل مرحلة

### Phase 0 — إغلاق الثغرات في بوابات الجودة (Quality Gates First)
- **المشاكل المغطاة:** `ISSUE-39`, جزئياً `ISSUE-24`
- **الهدف:** منع نجاح الاختبارات أو البناء بشكل خادع قبل البدء في أي تعديل كود.
- **الخطوات:**
  1. إصلاح [`LivePayloadContractAuditTest.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/test/java/com/sgu/app/LivePayloadContractAuditTest.kt) لنقل عينات JSON المعقمة إلى `app/src/test/resources/contracts/` (بمسار يعمل على Windows وLinux وCI) واستبدال `return` الصامت بـ `Assume.assumeTrue`.
  2. تعديل [`app/build.gradle.kts`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/build.gradle.kts#L38-L41) لتفعيل `lint { checkReleaseBuilds = true; abortOnError = true }` وحل أي تحذير Error يظهر فوراً.
  3. إنشاء GitHub Actions Workflow لـ Android CI يشغل `testDebugUnitTest` و`lintDebug` على كل Pull Request (بالإضافة لـ [`sync-to-full-system.yml`](file:///C:/Users/yousef/Desktop/SGU-Mobile/.github/workflows/sync-to-full-system.yml)).
- **معيار الانتهاء (Gate):** فشل البناء تلقائياً عند وجود أي Lint Error، وتشغيل الـ 40 عقدة JSON فعلياً في `testDebugUnitTest`.

---

### Phase 1 — الأمان ومنع الانهيارات والـ ANR (Critical Stability & Security)
- **المشاكل المغطاة:** `ISSUE-03`, `ISSUE-04`, `ISSUE-15`, `ISSUE-16`, `ISSUE-18`, `ISSUE-19`, `ISSUE-20`, `ISSUE-23`
- **الهدف:** إزالة كل أسباب فقدان الجلسة الخاطئ، حفظ التوكن بدون تشفير، تجميد الشاشة، وانهيارات Android.
- **الخطوات:**
  1. **الأمان وحفظ التوكن (`ISSUE-18`):** إزالة `sgu_fallback_auth_prefs` غير المشفر في `TokenStorage.kt`؛ ومعالجة تلف Keystore بحذف الملف التالف وإعادة الإنشاء + إجبار تسجيل دخول نظيف.
  2. **المصادقة والـ Logout (`ISSUE-03`, `ISSUE-04`):**
     - مسح `tokenStorage.clear()`, `sessionLoadedRouteKeys.clear()`, `repository.clear()` فوراً ومتزامناً داخل `logout()` قبل إرسال طلب الإلغاء للشبكة باستخدام التوكن الملتقط + حماية `sessionGeneration`.
     - معالجة استجابة `TWO_FACTOR_REQUIRED` داخل `execChangePassword` بالتحويل لشاشة 2FA بدل استدعاء `logout()`، وتحديث `currentUser` عند نجاح التغيير.
  3. **استقرار الشبكة (`ISSUE-15`, `ISSUE-16`):**
     - إزالة تسرب `inFlightGetLocks` في `CampusApiClient.kt` باستخدام عدّاد مرجعي + `finally { remove }` أو `CompletableDeferred` يحذف نفسه عند الاكتمال.
     - معالجة فشل refresh/401 في مسار `initialToken.isNullOrBlank()` عبر `expireSessionLocked`، ومنع إرجاع `""` كنجاح عند HTTP `304` في مسارات JSON العادية.
  4. **ملفات Media والـ ANR (`ISSUE-19`, `ISSUE-23`):**
     - إنشاء أداة مساعدة موحدة (`SafeFileReader` مع `Dispatchers.IO` وفحص `OpenableColumns.SIZE` بحد أقصى مثل 15 MB) وتطبيقها على `AssignmentDetailScreen`, `ProfileHubScreens`, `CreatePostScreen`, و`ChatRoomScreen`.
     - تنظيف `avatarLocalPath` القديم عند تغيير الصورة، وتصحيح تنسيق `currentGpa` في `TranscriptAndGpaScreens.kt#L555` (`?: "—"`).
  5. **مشاركة صورة الجدول (`ISSUE-20`):**
     - إضافة `FileProvider` في `AndroidManifest.xml` + `res/xml/file_paths.xml`.
     - استبدال `Uri.fromFile` بـ `FileProvider.getUriForFile`، ومعالجة الحفظ على Android < 10 بدون `SecurityException`، وتوحيد تطبيع اسم يوم الإثنين.
- **معيار الانتهاء (Gate):** نجاح اختبارات MockWebServer لـ logout race و2FA change password وlock map cleanup، واختبار تصدير الجدول ورفع ملف كبير على Emulator Android 7/8 وAndroid 14.

---

### Phase 2 — إصلاح تزامن الـ State والبيانات والـ Mapper (Data Integrity)
- **المشاكل المغطاة:** `ISSUE-01`, `ISSUE-02`, `ISSUE-05`, `ISSUE-06`, `ISSUE-07`, `ISSUE-08`, `ISSUE-09`, `ISSUE-10`, `ISSUE-11`, `ISSUE-12`, `ISSUE-13`, `ISSUE-14`, `ISSUE-17`, `ISSUE-22`
- **الهدف:** ضمان أن ما يراه المستخدم في كل الأدوار هو الحقيقة الدقيقة من السيرفر وفي وقتها الصحيح.
- **الخطوات:**
  1. **توحيد State Sync (`ISSUE-01`, `ISSUE-02`, `ISSUE-07`, `ISSUE-08`, `ISSUE-14`):**
     - إنشاء `updateDataSnapshot` وربط `CampusUiState.data` بـ `CampusRepository.snapshot` كـ Single Source of Truth لإزالة الـ 6 دوال المكسورة (`ServicesAndAdminActions` + `execDeleteNotification`).
     - توحيد status `"info_requested"` مقابل `"payment_pending"`.
     - إزالة `.ifEmpty { existing }` في دمج استجابات `ApiResult.Success` والاعتماد على تمييز `Fetched` vs `NotFetched`.
     - إزالة `if (!silent)` عن `CoursesList`، واستدعاء `persistCachedSnapshot` بعد `syncDelta()`.
  2. **إصلاح المابر والـ Sync (`ISSUE-05`, `ISSUE-06`, `ISSUE-09`, `ISSUE-10`):**
     - حذف `fetchGradesOnly` التي تنسب الدرجات لـ `currentUser`، وتمرير Lookup Maps الحية لدوال `fetch*Only` (أو جلب المراجع اللازمة معها).
     - استبدال بوابة `isStudent` في `RemoteCampusSyncService` بخطة جلب حسب الدور (`TA` / `Staff` / `Admin`), وتعبئة `studentGradeRows` في الـ hydration الأولي.
     - حذف `(index + 1).toString()` من `MapperUtils.buildIndexedMap`، وحذف كل تخمينات `size == 1` من `BackendMapper.kt`، وتصحيح `requesterNameEn` في الشكاوى والطلبات.
     - توحيد تحويل التوقيت UTC -> `TimeZone.getDefault()` في `BackendMapper.formatTimestamp` ورسائل Pusher اللحظية + تمرير المرفقات اللحظية.
  3. **تصحيح الأكشنز والصلاحيات والـ Pagination (`ISSUE-11`, `ISSUE-12`, `ISSUE-13`, `ISSUE-14`):**
     - توحيد `perPage` للإشعارات، ومنع سقوط `enrollmentId` إلى `courseId`/`offeringId`، واستخدام `MANAGE_ATTENDANCE` في `execSaveAttendanceSession`.
     - تمرير المعاملات الضائعة (`mediaPublicId` للعذر، `amount`/`currency` للدفع، `facultyId`/`departmentId` للتسجيل، `courseId`/`scope` والنص العربي للإعلانات) أو إزالة غير المدعوم منها في الباك إند.
     - توحيد `device_uuid` مع `SguPushTokenManager`، وإلغاء النصوص الإنجليزية `"Just now"`.
  4. **اللحظية والإشعارات (`ISSUE-17`, `ISSUE-22`):**
     - إضافة Reconnect مع Exponential Backoff وإغلاق Scope في `PusherChatClient`، ونقل مفتاح Pusher لـ `BuildConfig`/الإعدادات.
     - إضافة أيقونة إشعار Vector أحادية اللون في `SguFirebaseMessagingService`، وجمع `SguServerUpdateBus.updates` داخل `CampusAppState` لتنفيذ `syncDelta()`.
- **معيار الانتهاء (Gate):** تغطية اختبارات MockWebServer لكل دوال `ServicesAndAdminActions` و`RemoteCampusSyncService` و`BackendMapper` (بما فيها حالات القائمة الفارغة والـ UTC->Local وأدوار TA/Staff).

---

### Phase 3 — إزالة الوهميات وإصلاح المنطق المعطوب في الواجهات (UI Honesty & Polish)
- **المشاكل المغطاة:** `ISSUE-21`, `ISSUE-25` → `ISSUE-34`
- **الهدف:** عدم ترك أي زر كاذب أو QR غير مقروء أو شاشة تعرض فراغاً دائماً.
- **الخطوات:**
  1. **الفعاليات والـ QR الحقيقي (`ISSUE-25`):** استبدال `DeterministicQrCanvas` بتوليد QR معياري عبر `com.google.zxing:core`، وتصحيح تناقض صلاحيات Student Check-in، وربط `EventCheckInScreen` بـ `getEventAttendees`/`checkInEvent` مع قارئ QR (أو حذف صلاحية `CAMERA` لو تقرر الاكتفاء بالإدخال اليدوي).
  2. **المجتمع والشات (`ISSUE-27`, `ISSUE-28`):**
     - تفعيل Share عبر `ClipboardManager` + `Intent.ACTION_SEND`.
     - ربط فلاتر ووسوم `CommunityFeedScreen`/`CreatePostScreen` بالباك إند أو حذف الفلاتر غير المدعومة.
     - ربط `isMuted` و`isTyping` بالشبكة/التخزين الفعلي أو تنظيفها من الواجهة.
  3. **الزجاجية والميديا (`ISSUE-21`, `ISSUE-26`):**
     - إصلاح `RemoteImageLoader` (`ARGB_8888` لشفافية PNG، تنظيف signatures فقط من الكاش، وحد 50 MB LRU) أو الانتقال لـ `coil-compose`.
     - حسم قرار Haze: إما تفعيل `useRealGlass` وتنظيف الكود الميت في `GradientBackground`، أو إزالة مكتبات `haze*` والـ 167 سطر الميتة و`ambientGlow` الفارغة.
  4. **البيانات المفقودة وتنظيف الشاشات (`ISSUE-29` → `ISSUE-34`):**
     - ربط `courseStudents`, `examNotifications`, `instructorFeedbacks`, `shelfLocation`, `financeTransactions`, وبانرات Export/Deactivation؛ وإصلاح `AccountPendingScreen` (`pendingRegistrationEmail`) وحذف `RoleSelectionScreen`/`QuickRoleDemoRow`/`UiSimulationMode` غير المستخدمة.
     - إصلاح النقر المزدوج في `SupportTicketsScreens` (`ISSUE-31`)، واستكمال/توضيح مسار Stripe Checkout (`ISSUE-32`) ومراجعة الـ 8 Endpoints الميتة (`ISSUE-34`).

---

### Phase 4 — التفكيك المعماري وتقليل التضخم (Refactor & Bloat Removal)
- **المشاكل المغطاة:** `ISSUE-35`, `ISSUE-36`, `ISSUE-37`, `ISSUE-38`
- **الهدف:** جعل المشروع قابلاً للصيانة والتوسع وتقليل حجم الـ APK وتحسين الأداء.
- **الخطوات:**
  1. **استبدال `SnapshotDiskCacheCodec` (`ISSUE-38`):** تعليم `CampusDataSnapshot` وموديلاته بـ `@Serializable` واستبدال 545 سطر يدوي بـ `kotlinx.serialization` + تضييق قواعد `proguard-rules.pro`.
  2. **ترشيد الـ Assets والـ Loader (`ISSUE-37`):** اختيار صيغة واحدة خفيفة للـ Loader وحذف المكرر (~700 KB–1.2 MB توفير) وضغط PNGs الكبيرة لـ WebP، وتبسيط `MainActivity`.
  3. **تفكيك `CampusAppState` والشاشات العملاقة (`ISSUE-35`):** تقسيم الحالة والـ Sync والـ Mappers إلى موديولات مستقلة (Auth, Academic, Services, Comms, Community, Admin) بعد تأمين اختبارات `Phase 1-3`.
  4. **خطة التدويل التدريجي (`ISSUE-36`):** تأسيس `values/strings.xml` و`values-ar/strings.xml` وترحيل النصوص موديولاً بموديول مع الحفاظ على التبديل الفوري للغة.

---

### Phase 5 — الاختبارات الشاملة وتحديث التقارير وتجهيز النشر (Release Readiness)
- **المشاكل المغطاة:** `ISSUE-24` (Signing/Channel), `ISSUE-40`
- **الهدف:** الوصول إلى تغطية عالية وموثوقة، وتجهيز Build إنتاجي جاهز للنشر.
- **الخطوات:**
  1. رفع تغطية اختبارات الوحدة للطبقات الأساسية فوق 65%+ وإضافة Compose UI instrumented/Robolectric tests لأهم التدفقات الحرجة (Login+2FA، تسجيل مادة، إرسال عذر، شات، QR pass، تصدير جدول).
  2. إعداد Keystore إنتاجي آمن عبر CI secrets / `local.properties` (بدون debug signing في release) وضبط `IS_BETA = false` لنسخة الإنتاج (`production` flavor).
  3. التحقق من حجم APK النهائي ونتائج R8 و`lintRelease` (0 Fatal, 0 Errors) وتحديث كل تقارير الجذر (`QA_REPORT.md`, `TEST_COVERAGE.md`, `SECURITY_AUDIT.md`, `API_INTEGRATION_REPORT.md`, `PERFORMANCE_REPORT.md`) بالقياسات الجديدة الحقيقية.

---

## مسارات العمل المتوازية المقترحة (Parallel Tracks)

إذا عمل أكثر من مطور بالتوازي بعد إنهاء `Phase 0`:
- **المسار A (Core / Network / Security):** ينفذ `ISSUE-18`, `ISSUE-03`, `ISSUE-04`, `ISSUE-15`, `ISSUE-16`, `ISSUE-17`, `ISSUE-38`.
- **المسار B (State / Sync / Mapper):** ينفذ `ISSUE-01`, `ISSUE-02`, `ISSUE-05` → `ISSUE-14`, `ISSUE-22`.
- **المسار C (UI / Media / Crashes):** ينفذ `ISSUE-19`, `ISSUE-20`, `ISSUE-21`, `ISSUE-23`, `ISSUE-25` → `ISSUE-33`, `ISSUE-37`.
