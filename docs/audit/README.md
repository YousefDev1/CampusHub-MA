# سجل التدقيق الشامل وخطة الإصلاح — تطبيق SGU Mobile

> **تاريخ التدقيق:** 2026-12-02  
> **الإصدار المفحوص:** `1.0.0-beta.57` (`versionCode = 57`, `applicationId = com.sgu.app`)  
> **حجم الكود:** 111 ملف Kotlin في `app/src/main/java` بإجمالي 55,411 سطر + 8 ملفات اختبار في `app/src/test/java` (88 اختباراً)  
> **نتيجة البناء الأساسي قبل الإصلاح:** `.\gradlew.bat testDebugUnitTest assembleRelease` نجح (88/88 اختبار وحدة، APK بحجم 7,202,391 بايت)

---

## فهرس ملفات التدقيق والخطة

| الملف | المحتوى | النطاق |
|---|---|---|
| [`REMEDIATION_PLAN.md`](./REMEDIATION_PLAN.md) | الخطة التنفيذية الكاملة لإصلاح جميع المشاكل على 6 مراحل | `Phase 0` → `Phase 5` |
| [`TASKS_CHECKLIST.md`](./TASKS_CHECKLIST.md) | قائمة المهام التفصيلية القابلة للتتبع مع معايير القبول | `T-001` → `T-048` |
| [`01-state-sync-and-data-bugs.md`](./01-state-sync-and-data-bugs.md) | أخطاء إدارة الـ State والمزامنة والـ Mapper وربط الـ API | `ISSUE-01` → `ISSUE-14` |
| [`02-network-security-and-stability-bugs.md`](./02-network-security-and-stability-bugs.md) | أخطاء الشبكة والأمان والانهيارات والأداء وإعدادات الـ Build | `ISSUE-15` → `ISSUE-24` |
| [`03-illogical-fake-ui-and-dead-code.md`](./03-illogical-fake-ui-and-dead-code.md) | الواجهات الوهمية والتناقضات المنطقية والكود الميت | `ISSUE-25` → `ISSUE-34` |
| [`04-overengineering-architecture-and-qa.md`](./04-overengineering-architecture-and-qa.md) | التعقيد الزائد وتضخم الملفات والموارد والاختبارات والتقارير | `ISSUE-35` → `ISSUE-40` |

---

## السجل الموحد لجميع المشاكل (40 مشكلة)

| المعرف | الخطورة | الفئة | الملخص | المرحلة | الملف المرجعي |
|---|---|---|---|---|---|
| **ISSUE-01** | Critical | State & Sync | نسيان `_uiState.update` بعد `repository.update` في 6 دوال + mismatch حالة `"payment_pending"` | Phase 2 | [`01-state-sync-and-data-bugs.md`](./01-state-sync-and-data-bugs.md#issue-01) |
| **ISSUE-02** | High | State & Sync | ازدواجية مصدر الحقيقة بين `CampusRepository` و`CampusUiState.data` | Phase 2 | [`01-state-sync-and-data-bugs.md`](./01-state-sync-and-data-bugs.md#issue-02) |
| **ISSUE-03** | Critical | Auth & State | سباق حالة في `logout()` ومسح التوكن بعد الشبكة + عدم تصفير `sessionLoadedRouteKeys` | Phase 1 | [`01-state-sync-and-data-bugs.md`](./01-state-sync-and-data-bugs.md#issue-03) |
| **ISSUE-04** | Critical | Auth & 2FA | `execChangePassword` يطرد المستخدم عند تفعيل 2FA ولا يحدّث البيانات عند النجاح | Phase 1 | [`01-state-sync-and-data-bugs.md`](./01-state-sync-and-data-bugs.md#issue-04) |
| **ISSUE-05** | High | Sync & Mapper | دوال `fetch*Only` تمسح العلاقات و`fetchGradesOnly` يطبع `currentUser` على كل الدرجات | Phase 2 | [`01-state-sync-and-data-bugs.md`](./01-state-sync-and-data-bugs.md#issue-05) |
| **ISSUE-06** | High | RBAC & Sync | بوابة `isStudent` تحرم غير الطلاب من البيانات وتترك `studentGradeRows` فارغة | Phase 2 | [`01-state-sync-and-data-bugs.md`](./01-state-sync-and-data-bugs.md#issue-06) |
| **ISSUE-07** | High | Cache & Sync | `.ifEmpty { existing }` يمنع مسح البيانات المحذوفة على السيرفر | Phase 2 | [`01-state-sync-and-data-bugs.md`](./01-state-sync-and-data-bugs.md#issue-07) |
| **ISSUE-08** | Medium | Navigation | التنقل الصامت لـ `CampusRoute.CoursesList` لا يجلب المواد (`if (!silent)`) | Phase 2 | [`01-state-sync-and-data-bugs.md`](./01-state-sync-and-data-bugs.md#issue-08) |
| **ISSUE-09** | High | Mapper | تخمينات `buildIndexedMap (index + 1)` و`size == 1` تربط كيانات غير متطابقة | Phase 2 | [`01-state-sync-and-data-bugs.md`](./01-state-sync-and-data-bugs.md#issue-09) |
| **ISSUE-10** | High | Timezone & Realtime | تجاهل تحويل UTC إلى التوقيت المحلي في المابر ورسائل Pusher + تجاهل المرفقات اللحظية | Phase 2 | [`01-state-sync-and-data-bugs.md`](./01-state-sync-and-data-bugs.md#issue-10) |
| **ISSUE-11** | Medium | Pagination | تضارب `perPage` في الإشعارات (`50` مبدئياً مقابل `20` عند تحميل المزيد) | Phase 2 | [`01-state-sync-and-data-bugs.md`](./01-state-sync-and-data-bugs.md#issue-11) |
| **ISSUE-12** | High | Academic API | سقوط `execDropCourse` و`execCreateGrade` لـ `courseId`/`offeringId` بدل `enrollmentId` | Phase 2 | [`01-state-sync-and-data-bugs.md`](./01-state-sync-and-data-bugs.md#issue-12) |
| **ISSUE-13** | Medium | RBAC | فحص `canManageGrades` بدل `MANAGE_ATTENDANCE` في `execSaveAttendanceSession` | Phase 2 | [`01-state-sync-and-data-bugs.md`](./01-state-sync-and-data-bugs.md#issue-13) |
| **ISSUE-14** | Medium | API & State | إسقاط بارامترات مرسلة من الواجهة + نصوص `"Just now"` + اختلاف `device_uuid` + عدم حفظ `syncDelta` | Phase 2 | [`01-state-sync-and-data-bugs.md`](./01-state-sync-and-data-bugs.md#issue-14) |
| **ISSUE-15** | High | Network | تسرب ذاكرة في `CampusApiClient.inFlightGetLocks` لعدم تنظيف المفاتيح | Phase 1 | [`02-network-security-and-stability-bugs.md`](./02-network-security-and-stability-bugs.md#issue-15) |
| **ISSUE-16** | High | Network | ثغرة `401` في مسار `initialToken.isNullOrBlank()` + إرجاع `""` عند `304` في مسار JSON عام | Phase 1 | [`02-network-security-and-stability-bugs.md`](./02-network-security-and-stability-bugs.md#issue-16) |
| **ISSUE-17** | High | Realtime | `PusherChatClient`: لا reconnect عند الفشل، `CoroutineScope` بلا cancel، ومفتاح hardcoded | Phase 2 | [`02-network-security-and-stability-bugs.md`](./02-network-security-and-stability-bugs.md#issue-17) |
| **ISSUE-18** | Critical | Security | سقوط صامت من `EncryptedSharedPreferences` إلى `SharedPreferences` غير مشفرة | Phase 1 | [`02-network-security-and-stability-bugs.md`](./02-network-security-and-stability-bugs.md#issue-18) |
| **ISSUE-19** | Critical | Stability / ANR | `readBytes()` على Main Thread بدون حد حجم وباختيار `*/*` في 3 شاشات (+ حد الحجم في الشات) | Phase 1 | [`02-network-security-and-stability-bugs.md`](./02-network-security-and-stability-bugs.md#issue-19) |
| **ISSUE-20** | Critical | Stability / Crash | `TimetableImageExporter`: `Uri.fromFile` يرمي `FileUriExposedException` + غياب `FileProvider` و`WRITE_EXTERNAL_STORAGE` + همزة الاثنين | Phase 1 | [`02-network-security-and-stability-bugs.md`](./02-network-security-and-stability-bugs.md#issue-20) |
| **ISSUE-21** | Medium | Media & Cache | `RemoteImageLoader`: استخدام `RGB_565` (تلف شفافية PNG)، إهمال query في الكاش، وعدم وجود TTL/LRU | Phase 3 | [`02-network-security-and-stability-bugs.md`](./02-network-security-and-stability-bugs.md#issue-21) |
| **ISSUE-22** | Medium | Notifications | `R.mipmap.ic_launcher` كـ `smallIcon` للإشعار + `SguServerUpdateBus` بدون مستمع | Phase 2 | [`02-network-security-and-stability-bugs.md`](./02-network-security-and-stability-bugs.md#issue-22) |
| **ISSUE-23** | Medium | Stability / Files | طباعة `"null"` عند تنسيق `currentGpa` + بقاء ملفات صور قديمة غير منظفة في `filesDir/avatars` | Phase 1 | [`02-network-security-and-stability-bugs.md`](./02-network-security-and-stability-bugs.md#issue-23) |
| **ISSUE-24** | High | Build & Release | توقيع `release` بـ `debug`، تعطيل `lint`، وبقاء `IS_BETA = true` | Phase 0 / Phase 5 | [`02-network-security-and-stability-bugs.md`](./02-network-security-and-stability-bugs.md#issue-24) |
| **ISSUE-25** | Critical | Fake UI / Logic | QR مزيف بـ XOR غير قابل للمسح + تناقض صلاحية Self Check-in + تعطيل شاشة المنظم + `CAMERA` غير مستخدمة | Phase 3 | [`03-illogical-fake-ui-and-dead-code.md`](./03-illogical-fake-ui-and-dead-code.md#issue-25) |
| **ISSUE-26** | High | Dead Code / UI | تعطيل `useRealGlass = false` رغم استيراد Haze + 167 سطر ميت في `GradientBackground` + `ambientGlow` فارغ | Phase 3 | [`03-illogical-fake-ui-and-dead-code.md`](./03-illogical-fake-ui-and-dead-code.md#issue-26) |
| **ISSUE-27** | High | Fake UI / Social | فلاتر المجتمع تبحث في حقول فارغة، Share يعرض SnackBar كاذب، و`CreatePost` يرمي الوسوم | Phase 3 | [`03-illogical-fake-ui-and-dead-code.md`](./03-illogical-fake-ui-and-dead-code.md#issue-27) |
| **ISSUE-28** | Medium | Fake UI / Chat | كتم المحادثة `isMuted` محلي وهمي + `isTyping` لا يتحدث أبداً | Phase 3 | [`03-illogical-fake-ui-and-dead-code.md`](./03-illogical-fake-ui-and-dead-code.md#issue-28) |
| **ISSUE-29** | Medium | Dead / Fake Flows | Banners ميتة وتجاهل Export في Settings + فوضى `RoleSelectionScreen` و`AccountPendingScreen` و`QuickRoleDemoRow` | Phase 3 | [`03-illogical-fake-ui-and-dead-code.md`](./03-illogical-fake-ui-and-dead-code.md#issue-29) |
| **ISSUE-30** | Medium | Dead Data | شاشات تقرأ قوائم فارغة دائماً (`courseStudents`, `examNotifications`, `instructorFeedbacks`, `shelfLocation`) | Phase 3 | [`03-illogical-fake-ui-and-dead-code.md`](./03-illogical-fake-ui-and-dead-code.md#issue-30) |
| **ISSUE-31** | Low | UI Anomaly | عنصر نقر مزدوج (`Surface(onClick)` بداخله `IconButton(onClick)`) في تذاكر الدعم | Phase 3 | [`03-illogical-fake-ui-and-dead-code.md`](./03-illogical-fake-ui-and-dead-code.md#issue-31) |
| **ISSUE-32** | Medium | Incomplete Flow | دوال الدفع والاسترداد (`execCreatePaymentIntent`, `execRequestRefund`) غير متصلة بمسار UI مكتمل | Phase 3 | [`03-illogical-fake-ui-and-dead-code.md`](./03-illogical-fake-ui-and-dead-code.md#issue-32) |
| **ISSUE-33** | Low | Dead Feature | `UiSimulationMode` منتشر في 18 موضعاً بدون تفعيل أو استخدام فعلي | Phase 3 | [`03-illogical-fake-ui-and-dead-code.md`](./03-illogical-fake-ui-and-dead-code.md#issue-33) |
| **ISSUE-34** | Low | Dead API | 8 Endpoints معرفة في `CampusServicesApi` بدون أي استدعاء + تصفير `rolesMatrix`/`auditLogs`/`settings` | Phase 3 | [`03-illogical-fake-ui-and-dead-code.md`](./03-illogical-fake-ui-and-dead-code.md#issue-34) |
| **ISSUE-35** | High | Architecture | God Object `CampusAppState` (1,915+2,440 سطر) وتضخم `RemoteCampusSyncService`/`BackendMapper`/الشاشات | Phase 4 | [`04-overengineering-architecture-and-qa.md`](./04-overengineering-architecture-and-qa.md#issue-35) |
| **ISSUE-36** | Medium | Localization | استبدال `strings.xml` بآلاف استدعاءات `bi("en", "ar")` المباشرة داخل 55 ألف سطر | Phase 4 | [`04-overengineering-architecture-and-qa.md`](./04-overengineering-architecture-and-qa.md#issue-36) |
| **ISSUE-37** | Medium | Assets & Boot | شحن نسختين للـ Loader (~2 MB) + ضبط Thread Priority يدوياً في `MainActivity` | Phase 4 | [`04-overengineering-architecture-and-qa.md`](./04-overengineering-architecture-and-qa.md#issue-37) |
| **ISSUE-38** | Medium | Serialization / R8 | 545 سطر `SnapshotDiskCacheCodec` يدوي + `-keep` واسع يضعف R8 | Phase 4 | [`04-overengineering-architecture-and-qa.md`](./04-overengineering-architecture-and-qa.md#issue-38) |
| **ISSUE-39** | High | QA / Testing | اختبار `LivePayloadContractAuditTest` يتخطى نفسه بصمت عند غياب `/tmp/sgu_live_full` | Phase 0 | [`04-overengineering-architecture-and-qa.md`](./04-overengineering-architecture-and-qa.md#issue-39) |
| **ISSUE-40** | Medium | Documentation | تقارير `QA_REPORT.md` و`TEST_COVERAGE.md` قديمة (`beta.36`/82 اختبار/9% تغطية) ولا تعكس العيوب الحالية | Phase 5 | [`04-overengineering-architecture-and-qa.md`](./04-overengineering-architecture-and-qa.md#issue-40) |
