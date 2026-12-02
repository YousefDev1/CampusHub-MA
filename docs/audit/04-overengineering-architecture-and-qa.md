# 04 — التعقيد الزائد وتضخم الملفات والموارد والاختبارات

هذا الملف يوثق المشاكل المعمارية ("الحاجات الأوفر") وتضخم الكود وفجوات الاختبار والتقارير (`ISSUE-35` إلى `ISSUE-40`).

---

<a id="issue-35"></a>
## ISSUE-35 (High): تضخم God Object وتجاوز الملفات للحدود المعقولة

### الوصف والسبب الجذري
التطبيق مبني كـ God ViewModel واحد يتحكم في أكثر من 50 شاشة:
- [`CampusAppState.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CampusAppState.kt): **1,915** سطر + 4 ملفات Extension (`AcademicAndFinanceActions.kt` 471 سطر، `ProfileAndSettingsActions.kt` 449 سطر، `ServicesAndAdminActions.kt` 503 سطر، `CommunicationAndCommunityActions.kt` 1,017 سطر) = **~4,355 سطر** في كلاس واحد!
- [`RemoteCampusSyncService.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/RemoteCampusSyncService.kt): **1,864** سطر.
- [`BackendMapper.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/BackendMapper.kt): **1,385** سطر.
- شاشات Compose مكدسة في ملفات عملاقة: `ChatRoomScreen.kt` (1,824 سطر)، `CommunityFeedScreen.kt` (1,621 سطر)، `AuthLoginRegisterScreens.kt` (1,584 سطر)، `SettingsSecurityScreens.kt` (1,413 سطر)، `ProfileHubScreens.kt` (1,336 سطر)، `StudentDashboardScreen.kt` (1,101 سطر)، `SupportTicketsScreens.kt` (1,044 سطر)، `RequestsTrackingScreens.kt` (1,015 سطر).

هذا يجعل أي تعديل يسبب Recomposition واسعة أو كسر تزامن الحالة في شاشات غير مرتبطة، ويصعّب اختبار الوحدات بشكل معزول.

### الحل المقترح
1. تفكيك `CampusAppState` تدريجياً إلى ViewModels/Stores متخصصة لكل نطاق (`AuthSessionStore`, `AcademicViewModel`, `ChatViewModel`, `CommunityViewModel`, `ServicesViewModel`, `AdminViewModel`) تتشارك `CampusRepository` و`CampusApiClient` فقط.
2. تقسيم `RemoteCampusSyncService` و`BackendMapper` إلى Mappers وSyncers لكل موديول (`AcademicSync`, `ChatSync`, `ServicesSync`).
3. تقسيم شاشات 1000+ سطر إلى Composables مستقلة ومقروءة.

---

<a id="issue-36"></a>
## ISSUE-36 (Medium): التدويل اليدوي بـ `bi("en", "ar")` بدلاً من `strings.xml`

### الوصف والسبب الجذري
ملف [`strings.xml`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/res/values/strings.xml#L1-L3) لا يحتوي سوى `<string name="app_name">SGU</string>` (3 أسطر / 69 بايت)، بينما كل نصوص التطبيق مكتوبة مباشرة في Kotlin عبر استدعاءات `bi("English", "عربي")` في آلاف المواضع!
الأثر:
- زيادة حجم كود الـ DEX وصعوبة مراجعة الأخطاء الإملائية والمصطلحات الموحدة.
- استحالة استخدام أدوات Android Studio Translations Editor أو فحوصات Lint المدمجة للنصوص المفقودة أو صيغ الجمع (`plurals`).

### الحل المقترح
1. إنشاء `res/values/strings.xml` و`res/values-ar/strings.xml` للغة العربية، وضبط `AppCompatDelegate.setApplicationLocales(...)` أو تحديث Configuration مع تغيير اللغة.
2. نقل النصوص المشتركة وأسماء الشاشات ورسائل الخطأ تدريجياً إلى `stringResource(R.string.*)` موديولاً بموديول (بدءاً من المشتركة وAuth ثم باقي الموديولات).

---

<a id="issue-37"></a>
## ISSUE-37 (Medium): تكرار ملفات الـ Loader (2 MB) وضبط أولوية الخيوط في `MainActivity`

### الوصف والسبب الجذري
1. التطبيق يشحن نسختين لنفس أنيميشن اللودينج في الـ APK:
   - `app/src/main/res/drawable-nodpi/salheya_loader_anim.webp` (**1,270,434 بايت** ≈ 1.27 MB — يستخدمه `MainActivity.kt#L132`).
   - `app/src/main/res/raw/salheya_loader.mp4` (**697,069 بايت** ≈ 697 KB — يستخدمه `SalheyaLoaders.kt#L291` عبر `MediaPlayer`).
   - بالإضافة إلى `salheya_logo.png` (396 KB) و`sgu_login_graduate_cover.png` (424 KB) و`sgu_login_graduate.png` (184 KB).
2. [`MainActivity.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/MainActivity.kt) يستخدم تعقيداً إضافياً (`Process.setThreadPriority(BACKGROUND)` وpre-inflation يدوي مع Animated WebP + MP4 MediaPlayer) بينما تشغيل `MediaPlayer` لكل لودينج داخلي يستهلك موارد فك ترميز الفيديو (hardware codec instances) وقد يتعطل على الأجهزة منخفضة المواصفات.

### الحل المقترح
1. توحيد الـ Loader في صيغة واحدة خفيفة (يفضّل Animated WebP مضغوط بحجم أقل أو Lottie JSON خفيف) وحذف `salheya_loader.mp4` لتقليل حجم الـ APK بنحو ~700 KB–1.2 MB والتخلص من تعقيد `MediaPlayer` / `Surface`.
2. تحويل صور PNG الكبيرة (`salheya_logo.png`, `sgu_login_graduate*.png`) إلى WebP مع ضغط lossless/lossy مناسب.

---

<a id="issue-38"></a>
## ISSUE-38 (Medium): 545 سطر يدوي لـ `SnapshotDiskCacheCodec` وقواعد ProGuard واسعة

### الوصف والسبب الجذري
1. [`SnapshotDiskCacheCodec.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/SnapshotDiskCacheCodec.kt): **545 سطر** من تحويل `JSONObject` / `JSONArray` اليدوي لكائنات Domain Models غير المعلّمة بـ `@Serializable`. أي حقل جديد يُضاف لأي موديل قد يُنسى في هذا الملف (كما لم تعد تُحفظ بعض الحقول بالتساوي).
2. [`proguard-rules.pro`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/proguard-rules.pro#L32-L33): يحتوي `-keep class com.sgu.app.model.** { *; }` و`-keep class com.sgu.app.network.** { *; }` بالكامل، ما يعطّل التشويش (obfuscation) وتقليص الحجم (shrinking) على عشرات الكلاسات بلا داعٍ (التسلسل عبر Kotlinx Serialization يحتاج `@Serializable` + `$$serializer` فقط).

### الحل المقترح
1. إضافة `@Serializable` مباشرة على `CampusDataSnapshot` وموديلاتها، واستبدال كامل `SnapshotDiskCacheCodec.kt` بسطرين من `campusApiJson.encodeToString` / `decodeFromString` مع schema version check.
2. تضييق `proguard-rules.pro` بإزالة `-keep class com.sgu.app.model.** { *; }` والاكتفاء بـ `@Serializable` rules بعد التنظيف والاختبار على `assembleRelease`.

---

<a id="issue-39"></a>
## ISSUE-39 (High): `LivePayloadContractAuditTest` يمر بنجاح صامت على الأجهزة/CI

### الوصف والسبب الجذري
في [`LivePayloadContractAuditTest.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/test/java/com/sgu/app/LivePayloadContractAuditTest.kt#L27-L28):
```kotlin
val dir = File("/tmp/sgu_live_full")
if (!dir.exists()) return // Skip gracefully on CI where live dump isn't present
```
1. المسار `/tmp/sgu_live_full` خاص بلينكس ولا يوجد على أجهزة المطورين (خصوصاً Windows) ولا داخل GitHub Actions!
2. استخدام `return` داخل `@Test` يجعل JUnit يسجل الاختبار كـ **PASSED** وليس `SKIPPED` (`Assume.assumeTrue`)! وبهذا يدخل الاختبار ضمن حساب "88 PASSED, 0 SKIPPED" رغم أنه لم يفحص بايتاً واحداً!

### الحل المقترح
1. حفظ عينات JSON حقيقية منقحة من البيانات الحساسة داخل `app/src/test/resources/contracts/` (بمسار نسبي/ClassLoader يعمل على Windows وLinux وCI دائماً) ليعمل الاختبار فعلياً في كل بناء!
2. في أي اختبار اختياري يعتمد على بيئة خارجية، استخدام `org.junit.Assume.assumeTrue(...)` بدلاً من `return` حتى يُسجل صراحةً كـ `SKIPPED` لا `PASSED`.

---

<a id="issue-40"></a>
## ISSUE-40 (Medium): تقارير التدقيق والتغطية (`QA_REPORT.md`, `TEST_COVERAGE.md`) قديمة ومتناقضة مع الواقع

### الوصف والسبب الجذري
- [`QA_REPORT.md`](file:///C:/Users/yousef/Desktop/SGU-Mobile/QA_REPORT.md#L4-L36) و[`TEST_COVERAGE.md`](file:///C:/Users/yousef/Desktop/SGU-Mobile/TEST_COVERAGE.md#L3-L31) ما زالا يوثقان النسخة `1.0.0-beta.36` و**82 اختباراً**، بينما النسخة الحالية هي `1.0.0-beta.57` وتحتوي **88 اختباراً** (مع مرور `LivePayloadContractAuditTest` صامتاً).
- تغطية الكود الفعلية المذكورة في `TEST_COVERAGE.md` هي **9.0% إجمالاً** (**0.0%** لكل شاشات Compose الـ 70 و**10.7%** تفرعات `state/`).
- التقارير أغفلت كل العيوب الحرجة المكتشفة في `ServicesAndAdminActions`, `EventPassAndActionsScreens`, `TimetableImageExporter`, `TokenStorage fallback`, و`lint { checkReleaseBuilds = false }`.

### الحل المقترح
- بعد تنفيذ المراحل `Phase 0` → `Phase 4`، إعادة توليد تقرير JaCoCo، وتشغيل `lintRelease`، وإضافة اختبارات Compose UI (`connectedCheck` أو Roborazzi/Compose Robolectric JVM tests)، ثم تحديث جميع تقارير الجذر (`QA_REPORT.md`, `TEST_COVERAGE.md`, `SECURITY_AUDIT.md`, `API_INTEGRATION_REPORT.md`, `PERFORMANCE_REPORT.md`) بأرقام محدثة وصادقة.
