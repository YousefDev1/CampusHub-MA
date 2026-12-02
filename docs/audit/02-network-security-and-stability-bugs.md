# 02 — أخطاء الشبكة والأمان والاستقرار وإعدادات البناء

هذا الملف يوثق عيوب الشبكة، التشفير، الانهيارات، الأداء، الإشعارات، وإعدادات النشر (`ISSUE-15` إلى `ISSUE-24`).

---

<a id="issue-15"></a>
## ISSUE-15 (High): تسرب ذاكرة (Memory Leak) في `CampusApiClient.inFlightGetLocks`

### الوصف والسبب الجذري
في [`CampusApiClient.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/network/CampusApiClient.kt#L61-L326):
`private val inFlightGetLocks = ConcurrentHashMap<String, Any>()`
عند كل طلب GET يُستدعى `inFlightGetLocks.computeIfAbsent(cacheKey) { Any() }` ([السطر 326](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/network/CampusApiClient.kt#L326))، لكن لا يوجد أي تنظيف أو `remove` بعد انتهاء الطلب! مع عمليات البحث (`/search?q=...`) والـ pagination وتغير المسارات، ينمو الـ Map في الذاكرة بلا توقف طوال عمر التطبيق.

### الحل المقترح
- استبدال `ConcurrentHashMap<String, Any>` بآلية `inFlightRequests: ConcurrentHashMap<String, CompletableDeferred<ApiResult<*>>>` (أو عدّاد مرجعي للـ Lock يحذفه في كتلة `finally` عند وصول العداد للصفر).
- إضافة اختبار وحدة في `NetworkAndApiClientTest` يتحقق من عدم بقاء أي مداخل في الخريطة بعد اكتمال 100 طلب بحث متغير `cacheKey`.

---

<a id="issue-16"></a>
## ISSUE-16 (High): ثغرة في مسار `initialToken.isNullOrBlank()` وتعامل `304 Not Modified`

### الوصف والسبب الجذري
1. في [`CampusApiClient.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/network/CampusApiClient.kt#L374-L411): عندما يدخل الطلب بـ `initialToken.isNullOrBlank()`، يحاول الـ client عمل refresh ثم يعيد إرسال الطلب؛ ولكن إذا عاد الطلب الثاني بـ `401`، لا يستدعي `expireSessionLocked` أو `handleUnauthorizedAndRetry`، فيظل التطبيق يعتقد أن الجلسة صالحة أو يفشل بصمت بدون تحويل المستخدم لشاشة الدخول!
2. في [السطر 542-543](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/network/CampusApiClient.kt#L542-L543): عند نجاح Retry واستلام HTTP `304`, يُرجع `onSuccess("", 304, ...)`. لأي مسار JSON عادي (`executeJson`)، محاولة `json.decodeFromString` على نص فارغ `""` سترمي `SerializationException`!

### الحل المقترح
1. تمرير استجابة الـ `401` بعد الـ refresh في مسار `initialToken.isNullOrBlank()` عبر نفس منطق `expireSessionLocked` عند فشل المصادقة النهائي.
2. قصر قبول `304 Not Modified` على الطلبات المخصصة لها (مثل `syncDelta` مع ETag cache) وعدم إرجاع نص فارغ `""` لدالة `onSuccess` التي تتوقع JSON DTO.

---

<a id="issue-17"></a>
## ISSUE-17 (High): مشاكل اتصال Pusher Realtime (`PusherChatClient`)

### الوصف والسبب الجذري
في [`PusherChatClient.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/network/PusherChatClient.kt#L46-L197):
1. `onFailure` ([L84-L88](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/network/PusherChatClient.kt#L84-L88)): يوقف `heartbeatJob` فقط ولا يقوم بأي **إعادة اتصال تلقائية** (exponential backoff reconnect) عند انقطاع شبكة الهاتف أو تبديل Wi-Fi/4G!
2. `private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)` ([L56](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/network/PusherChatClient.kt#L56)): لا يُلغى في `disconnect()` أو عند تدمير ViewModel.
3. `PUSHER_APP_KEY = "88321de31184cf847d98"` و`PUSHER_CLUSTER = "eu"` مكتوبان hardcoded ([L196-L197](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/network/PusherChatClient.kt#L196-L197)) بدلاً من تمريرهما عبر `BuildConfig` أو إعدادات الباك إند (`/platform/settings`).

### الحل المقترح
1. إضافة آلية Exponential Backoff Reconnect داخل `PusherChatClient` عندما يكون المستخدم متصلاً وبحاجة لقناة نشطة (مع إعادة الاشتراك في القنوات المفتوحة بعد إعادة الاتصال).
2. توفير دالة `close()` لإلغاء `scope` عند التخلص من `CampusAppState` (`onCleared()`).
3. نقل `PUSHER_APP_KEY` و`PUSHER_CLUSTER` إلى `BuildConfig` أو قراءتهما ديناميكياً من `/platform/settings`.

---

<a id="issue-18"></a>
## ISSUE-18 (Critical): تخزين التوكنات بنص صريح (Plaintext Fallback) عند فشل Keystore

### الوصف والسبب الجذري
في [`TokenStorage.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/network/TokenStorage.kt#L94-L209):
عند حدوث أي استثناء في `EncryptedSharedPreferences.create` أو أثناء القراءة/الكتابة، ينتقل الكود بصمت إلى `appContext.getSharedPreferences("sgu_fallback_auth_prefs", Context.MODE_PRIVATE)`، ما يعني حفظ `access_token` و`refresh_token` في XML غير مشفّر على الجهاز دون علم المستخدم!

### الحل المقترح
1. في حال تلف مفتاح Keystore (`AEADBadTagException` / `KeyStoreException` الشائعة بعد Restore النسخ الاحتياطي): مسح ملف التفضيلات التالف (`sgu_auth_prefs`) وإعادة إنشاء `EncryptedSharedPreferences` مرة واحدة مع إجبار إعادة تسجيل الدخول.
2. حذف الـ plaintext fallback تماماً للـ `access_token` و`refresh_token` (أو عدم حفظ Refresh Token إلا في الذاكرة المؤقتة طوال الجلسة إذا تعذّر التشفير الموثوق على جهاز معيوب).

---

<a id="issue-19"></a>
## ISSUE-19 (Critical): قراءة الملفات بـ `readBytes()` على Main Thread بدون حد حجم (ANR & OOM)

### الوصف والسبب الجذري
الواجهات التالية تقرأ كامل الملف في مصفوفة `ByteArray` مباشرة من UI Thread (`onClick` / `rememberLauncherForActivityResult`) بدون `Dispatchers.IO` ومع منتقي ملفات `*/*` بدون فحص `OpenableColumns.SIZE` قبل القراءة:
- [`AssignmentDetailScreen.kt#L120`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/academic/AssignmentDetailScreen.kt#L120)
- [`ProfileHubScreens.kt#L1324`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/auth/ProfileHubScreens.kt#L1324)
- [`CreatePostScreen.kt#L124`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/social/CreatePostScreen.kt#L124) و [`L177`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/social/CreatePostScreen.kt#L177)
- (`ChatRoomScreen.kt#L211` يعمل في background ولكن بدون فحص حد الحجم أيضاً قبل `readBytes()`).

اختيار فيديو أو ملف PDF بحجم 50–150 MB يجمّد الواجهة (ANR) أو يسقط التطبيق بـ `OutOfMemoryError`.

### الحل المقترح
1. نقل كل عمليات `ContentResolver.openInputStream` و`MediaUploadHelper` إلى `withContext(Dispatchers.IO)` داخل `rememberCoroutineScope` أو طبقة Actions.
2. فحص حجم الملف عبر `ContentResolver.query(..., OpenableColumns.SIZE)` **قبل** القراءة ورفض الملفات الأكبر من الحد المسموح (مثلاً 10–20 MB حسب نوع الرفع) برسالة خطأ واضحة بالعربية والإنجليزية.
3. للصور: فك وتصغير الأبعاد عبر `BitmapFactory.Options.inSampleSize` أو `ImageDecoder` مباشرة من الـ `InputStream` دون تحميل الملف الأصلي كاملاً في الذاكرة أولاً.

---

<a id="issue-20"></a>
## ISSUE-20 (Critical): انهيار تصدير ومشاركة صورة الجدول (`TimetableImageExporter`) على Android 7–9

### الوصف والسبب الجذري
في [`TimetableImageExporter.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/timetable/TimetableImageExporter.kt#L345-L357) و[`AndroidManifest.xml`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/AndroidManifest.xml):
1. في الأجهزة الأقدم من Android 10 (`Build.VERSION.SDK_INT < Build.VERSION_CODES.Q`)، يحفظ الكود في `Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)` **دون وجود `WRITE_EXTERNAL_STORAGE`** (`maxSdkVersion="28"`) في المانيفست ودون طلب الصلاحية، فيفشل بـ `SecurityException`.
2. يرجع `Uri.fromFile(file)` ([L356](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/timetable/TimetableImageExporter.kt#L356))؛ عند مشاركة هذا الـ `file://` URI عبر `Intent.ACTION_SEND` يرمي أندرويد **`FileUriExposedException`** على كل الأجهزة منذ Android 7.0 (`minSdk = 24`)!
3. لا يوجد تعريف `<provider>` لـ `androidx.core.content.FileProvider` في `AndroidManifest.xml`.
4. تضارب كتابة يوم الإثنين: `"الإثنين"` في [`TimetableImageExporter.kt#L109`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/timetable/TimetableImageExporter.kt#L109) مقابل `"الاثنين"` في [`BackendMapper.kt#L1373`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/BackendMapper.kt#L1373).

### الحل المقترح
1. إضافة `FileProvider` في `AndroidManifest.xml` مع ملف `res/xml/file_paths.xml`.
2. لحفظ المعرض (`Gallery`): على Android Q+ استخدام `MediaStore` كما هو، وعلى `< Q` استخدام `MediaStore` عبر `insertImage` أو إضافة `WRITE_EXTERNAL_STORAGE (maxSdkVersion="28")` مع فحص الصلاحية، **وللمشاركة (`Share`)** استخدام ملف في `context.cacheDir/shared_timetables/` وإرجاع `FileProvider.getUriForFile(...)` دائماً مع `FLAG_GRANT_READ_URI_PERMISSION`.
3. توحيد أسماء الأيام بالاعتماد على `dayIndex` (1..7) أو تطبيع الهمزات بدلاً من المقارنة النصية الحساسة.

---

<a id="issue-21"></a>
## ISSUE-21 (Medium): عيوب محمل الصور المخصص (`RemoteImageLoader`)

### الوصف والسبب الجذري
في [`RemoteImageLoader.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/components/media/RemoteImageLoader.kt#L57-L123):
1. ضبط `Bitmap.Config.RGB_565` ([L96, L106](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/components/media/RemoteImageLoader.kt#L96)) يلغي قناة الشفافية (Alpha)، مما يحوّل خلفيات شعارات/أيقونات PNG الشفافة إلى مستطيلات سوداء.
2. `normalizeCacheKey(url)` يقطع ما بعد `?` (`url.substringBefore('?')` في [L123](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/components/media/RemoteImageLoader.kt#L123))؛ إذا استخدم الباك إند مساراً موحداً مثل `/media/download?id=1` و`?id=2` أو `signature` مختلف، فستتصادم الصورتان! (وإذا كان الهدف إزالة Signed R2 signatures فقط، يجب قص query signatures المحددة وليس أي query string).
3. مجلد `cacheDir/remote_images` لا يحتوي على سياسة إخلاء (LRU Max Size أو TTL)، فينمو على القرص بلا سقف.

### الحل المقترح
1. استخدام `ARGB_8888` للصور ذات الشفافية (أو الاعتماد على مكتبة **Coil** المعيارية بدلاً من صيانة image loader يدوي).
2. إزالة التوكنات الموقّتة فقط (`X-Amz-*`, `signature`, `expires`) عند اشتقاق `cacheKey` والاحتفاظ بباقي المعرفات في الـ query.
3. تطبيق حد أقصى لحجم كاش القرص (مثلاً 50 MB LRU) أو استبدال `RemoteImageLoader` بـ `coil-compose`.

---

<a id="issue-22"></a>
## ISSUE-22 (Medium): أيقونة الإشعار المعيوبة وناقل الأحداث الميت في FCM

### الوصف والسبب الجذري
في [`SguFirebaseMessagingService.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/notifications/SguFirebaseMessagingService.kt):
1. السطر [112](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/notifications/SguFirebaseMessagingService.kt#L112) يستخدم `.setSmallIcon(R.mipmap.ic_launcher)` — على أندرويد 5+ أيقونة الإشعار الصغيرة يجب أن تكون أحادية اللون بشفافية (Vector drawable)، واستخدام `ic_launcher` الملون يجعل النظام يطمسها كمربع أبيض/رمادي مصمت.
2. السطر [73](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/notifications/SguFirebaseMessagingService.kt#L73) و[287-293](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/notifications/SguFirebaseMessagingService.kt#L287-L293) يُطلقان إشعار التحديث على `SguServerUpdateBus.notifyUpdate(...)`. ورغم استيراده في `CampusAppState.kt#L16`، **لا يوجد أي collector يجمع هذا الـ Flow**، فلا تتحدث الواجهة تلقائياً عند وصول Push!

### الحل المقترح
1. إنشاء أيقونة Vector أحادية اللون شفافة `ic_stat_sgu_notification.xml` وتمريرها لـ `.setSmallIcon(...)`.
2. تفعيل جمع `SguServerUpdateBus.updates` داخل `CampusAppState.init` لعمل `syncDelta()` أو تحديث قائمة الإشعارات والرسائل تلقائياً أثناء فتح التطبيق.

---

<a id="issue-23"></a>
## ISSUE-23 (Medium): تنسيق `"null"` لـ GPA وتراكم ملفات الصور المؤقتة

### الوصف والسبب الجذري
1. [`TranscriptAndGpaScreens.kt#L555`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/academic/TranscriptAndGpaScreens.kt#L555): المتغير `currentGpa` قد يكون `null` (كما يظهر في فحص `if (currentGpa != null)` بالسطر [447](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/academic/TranscriptAndGpaScreens.kt#L447))، وتمريره لـ `String.format(Locale.US, "%.2f", currentGpa)` يعرض حرفياً كلمة **`"null"`** على الشاشة إذا كان غير متاح!
2. [`ProfileAndSettingsActions.kt#L123`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/ProfileAndSettingsActions.kt#L123): عند تحديث صورة البروفايل بنجاح يُخزن المسار الجديد في `avatarLocalPath` لكن الملف القديم في `filesDir/avatars` لا يُحذف أبداً.

### الحل المقترح
1. استبدال السطر 555 بـ `currentGpa?.let { String.format(Locale.US, "%.2f", it) } ?: "—"` (كما تم في السطر [189](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/academic/TranscriptAndGpaScreens.kt#L189)).
2. حذف ملف الصورة المحلي القديم `current.avatarLocalPath` عند حفظ المسار الجديد بنجاح أو عند `logout()`.

---

<a id="issue-24"></a>
## ISSUE-24 (High): إعدادات الـ Build/Release غير الإنتاجية وتعطيل Lint

### الوصف والسبب الجذري
في [`app/build.gradle.kts`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/build.gradle.kts#L17-L41):
- السطر 30: `signingConfig = signingConfigs.getByName("debug")` داخل `buildTypes.release`!
- السطور 38–41: `lint { checkReleaseBuilds = false; abortOnError = false }` تعطل فحص أخطاء Android Lint القاتلة أثناء بناء الإصدارات.
- السطر 17: `IS_BETA = true` و`APP_CHANNEL = "beta"`.

### الحل المقترح
1. إعداد `signingConfigs.create("release")` يقرأ مسار الـ Keystore وكلمات المرور من `local.properties` أو متغيرات بيئة CI (`System.getenv`) فقط — وعدم ترك `debug` توقّع إصدارات المتجر.
2. إعادة تفعيل `lint { checkReleaseBuilds = true; abortOnError = true; warningsAsErrors = false }` وإصلاح أي أخطاء تمنع الـ Release build.
3. فصل Flavor أو channel واضح (`beta` مقابل `production`) عبر `productFlavors` عند الاستعداد للإطلاق.
