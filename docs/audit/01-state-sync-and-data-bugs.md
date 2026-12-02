# 01 — أخطاء إدارة الـ State والمزامنة والـ Mapper

هذا الملف يوثق جميع المشاكل المنطقية والبرمجية في طبقات `state/` و`data/` وربط الـ API (`ISSUE-01` إلى `ISSUE-14`).

---

<a id="issue-01"></a>
## ISSUE-01 (Critical): تحديث `CampusRepository` دون تحديث `_uiState` + عدم تطابق حالة الطلب

### الوصف والسبب الجذري
في 6 دوال عملية عبر ملفَي الـ Actions، يتم تعديل البيانات داخل `repository.update { ... }` وعرض رسالة Banner، لكن لا يتم استدعاء `_uiState.update { it.copy(data = snap) }`، فتظل الواجهة (التي تقرأ `uiState.data`) تعرض القيم القديمة حتى يغادر المستخدم ويعمل Refresh:
- `execUpdateRequestStatus` في [`ServicesAndAdminActions.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/ServicesAndAdminActions.kt#L109-L116).
  - خطأ إضافي في [السطر 101](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/ServicesAndAdminActions.kt#L101): يحوّل `RequestStatus.INFO_REQUESTED` إلى `"payment_pending"`، بينما [`BackendMapper.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/BackendMapper.kt#L1034) يقرأ `"info_requested"` فقط عند التحميل التالي!
- `execUpdateComplaintStatus` في [`ServicesAndAdminActions.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/ServicesAndAdminActions.kt#L176-L190).
- `execUpdateTicketStatus` في [`ServicesAndAdminActions.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/ServicesAndAdminActions.kt#L309-L317).
- `execRateSupportTicket` في [`ServicesAndAdminActions.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/ServicesAndAdminActions.kt#L329-L343).
- `execToggleFaqHelpful` في [`ServicesAndAdminActions.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/ServicesAndAdminActions.kt#L356-L369).
- `execDeleteNotification` في [`CommunicationAndCommunityActions.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CommunicationAndCommunityActions.kt#L975-L980).

### الحل المقترح
1. إنشاء دالة مساعدة مركزية في `CampusAppState` مثل:
   ```kotlin
   internal inline fun updateDataSnapshot(
       crossinline transform: (CampusDataSnapshot) -> CampusDataSnapshot
   ): CampusDataSnapshot {
       val snap = repository.update { transform(it) }
       _uiState.update { it.copy(data = snap) }
       return snap
   }
   ```
   (أو دالة تقبل أيضاً رسالة Banner اختيارية) واستبدال كل `repository.update` اليدوية بها.
2. توحيد status slug لـ `RequestStatus.INFO_REQUESTED` بين `execUpdateRequestStatus` و`BackendMapper.mapServiceRequest` بالاتفاق مع الباك إند (دعم `"info_requested"` و`"payment_pending"` أو تعيين `"info_requested"` إن كان هو الصحيح في الباك إند).
3. إضافة اختبارات MockWebServer تتحقق من تحديث `state.uiState.value.data` مباشرة بعد كل عملية من العمليات الست.

---

<a id="issue-02"></a>
## ISSUE-02 (High): ازدواجية مصدر الحقيقة للبيانات (`CampusRepository` vs `CampusUiState.data`)

### الوصف والسبب الجذري
[`CampusAppState.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CampusAppState.kt) يمسك نسخة بيانات في `CampusRepository` ونسخة ثانية داخل `MutableStateFlow<CampusUiState>.data`. تعديل إحداهما بدون الأخرى أو تداخل coroutines متوازية قد يطغى على تعديلات أخرى (lost updates، بجانب أن بعض القراء يقرأ `repository.current()` وبعضهم `_uiState.value.data`).

### الحل المقترح
- جعل `CampusRepository` يمتلك `StateFlow<CampusDataSnapshot>` واحداً فقط (Single Source of Truth) مع `Mutex` أو `update { ... }` الذري.
- تحويل `CampusUiState.data` إما إلى تجميع مشتق (`combine`) من تدفقات الحالة والـ Repository أو إزالة الازدواجية بحيث أي تعديل في `CampusRepository` ينعكس تلقائياً على الـ UI بدون الحاجة لتكرار التحديث اليدوي.

---

<a id="issue-03"></a>
## ISSUE-03 (Critical): سباق حالة في `logout()` وبقاء مفاتيح تحميل الجلسة

### الوصف والسبب الجذري
في [`CampusAppState.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CampusAppState.kt#L1559-L1585):
1. `logout()` يطلق `viewModelScope.launch { service.logout(allDevices) }` غير متزامن؛ وداخل `RemoteCampusSyncService.logout` يتم مسح `tokenStorage.clear()` *بعد* انتهاء طلب HTTP. إذا سجل المستخدم دخولاً سريعاً لحساب آخر أو كان متصلاً بشبكة بطيئة، فقد ينتهي طلب الخروج المتأخر ويمسح توكن الجلسة الجديدة!
2. `sessionLoadedRouteKeys` (المعرفة في [السطر 156](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CampusAppState.kt#L156)) تُمسح داخل `onSessionExpired()` ([السطر 1225](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CampusAppState.kt#L1225)) ولا تُمسح داخل `logout()`، مما قد يوقف التحميل الأولي للشاشات عند إعادة تسجيل الدخول.

### الحل المقترح
1. التقاط الـ token الحالي محلياً (أو تمريره لطلب الإلغاء على السيرفر باستخدام معرّف التوكن الملتقط)، ثم استدعاء `tokenStorage.clear()` و`sessionLoadedRouteKeys.clear()` و`repository.clear()` **فوراً وبشكل متزامن** قبل العودة لشاشة `Welcome`.
2. منع طلب `/auth/logout` المؤجّل من استدعاء `tokenStorage.clear()` أو `expireSession` لاحقاً بعد أن تم تصفير الجلسة محلياً بالفعل (عبر ربط `sessionGeneration` في `TokenStorage`).

---

<a id="issue-04"></a>
## ISSUE-04 (Critical): فشل تغيير كلمة المرور مع تفعيل 2FA وطرد المستخدم

### الوصف والسبب الجذري
في `execChangePassword` داخل [`ProfileAndSettingsActions.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/ProfileAndSettingsActions.kt#L162-L186):
- بعد نجاح `changePassword`، يقوم السيرفر بإلغاء كل التوكنات، فيحاول التطبيق عمل `service.login(...)` تلقائياً.
- إذا كان الحساب مفعّل عليه المصادقة الثنائية (2FA)، سيعيد `/auth/login` حالة `TWO_FACTOR_REQUIRED`، وهو ما لا يُعد `ApiResult.Success`، فيدخل في فرع `else` ويستدعي `logout(allDevices = false)` ويطرد المستخدم!
- وحتى عندما ينجح `relogin` بدون 2FA، لا يتم تحديث `currentUser` أو استدعاء `syncAll()` أو فك حالة `isLoading` في جميع المسارات بالصورة الكاملة.

### الحل المقترح
1. عند رجوع استجابة تتطلب 2FA من إعادة تسجيل الدخول بعد تغيير كلمة المرور: الانتقال إلى شاشة إدخال رمز 2FA (`CampusRoute.TwoFactorChallenge`) مع حفظ الحالة المؤقتة بدلاً من `logout()`.
2. في مسار النجاح المباشر: تحديث `currentUser` وحفظه في الكاش، وتحديث `sessionGeneration` / التوكن بشكل كامل، مع إظهار رسالة واضحة للمستخدم.
3. التحقق مما إذا كان الباك إند يوفر خيار الاحتفاظ بالجلسة الحالية أو إرجاع توكن جديد من `/auth/change-password` لتجنب إعادة تسجيل الدخول من الأساس.

---

<a id="issue-05"></a>
## ISSUE-05 (High): دوال `fetch*Only` تمسح علاقات الكيانات و`fetchGradesOnly` يزوّر أصحاب الدرجات

### الوصف والسبب الجذري
في [`RemoteCampusSyncService.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/RemoteCampusSyncService.kt#L1711-L1757):
- `fetchGradesOnly(currentUser)` ([L1716-L1742](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/RemoteCampusSyncService.kt#L1716-L1742)): ينشئ `StudentGradeRow` من `GradeItem` ويثبت `studentId = currentUser.id`, `studentNameEn = currentUser.nameEn`, `studentNameAr = currentUser.nameAr` على **جميع الدرجات**، ويضع `midtermScore = 0.0`, `courseworkScore = 0.0`, `finalScore = 0.0`! (كارثة عند استخدامها من حساب عضو هيئة تدريس/أدمن).
- `fetchCoursesOnly`, `fetchTimetableOnly`, `fetchExamsOnly`, `fetchAttendanceOnly`: تستدعي `BackendMapper.mapCourse` / `mapTimetableEntry` / `mapExamItem` / `mapAttendance` بدون تمرير قواميس الربط (`offeringsById`, `enrollmentsById`, `coursesById`, `roomsById`, `facultiesById`, `termsById`)، مما يمسح `isEnrolled` وأسماء القاعات والكليات عند عمل Refresh منفرد للشاشة!

### الحل المقترح
1. تمرير الـ DTOs/Lookups المخزنة أو جلب القواميس المرجعية مع الطلب (أو دمج الحقول المستلمة مع Lookup maps الحالية بدلاً من تمرير خرائط فارغة).
2. فصل نموذج الطالب عن عضو هيئة التدريس: في `fetchGradesOnly`، قراءة بيانات الطالب الحقيقية (`student_id`, `student_name`, إلخ) والدرجات التفصيلية من DTO الدرجة بدلاً من افتراض `currentUser`، وعدم تصفير `midterm`/`coursework`/`final` أو حفظها كما وردت من السيرفر.

---

<a id="issue-06"></a>
## ISSUE-06 (High): بوابة `isStudent` في الـ Sync تمنع غير الطلاب من بياناتهم

### الوصف والسبب الجذري
في [`RemoteCampusSyncService.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/RemoteCampusSyncService.kt#L1119-L1201)، العديد من الاستدعاءات مقيدة بشرط `if (isStudent)` (مثل `/sync/delta`, `/offerings`, `/enrollments`, `/class-sessions`, `/exam-sessions`, `/attendance`, `/assignments`, `/events`, `/library/*`, `/community/*`, `/service-catalogue`, `/faqs`, `/rooms`, `/programs`, `/terms`).
كما أن `studentGradeRows` لا يُعبّأ خلال المزامنة الأولية (`buildHydrationResult`)؛ والنتيجة أن `TEACHING_ASSISTANT`, `STAFF_*`, و`ADMIN` يبدأون ببيانات ناقصة عند دخولهم للشاشات المشتركة.

### الحل المقترح
1. استبدال شرط `isStudent` بـ Capability / Role-specific fetch plan لكل دور (`STUDENT`, `TEACHING_ASSISTANT`, `STAFF_*`, `ADMIN`) بحيث يحصل المدرس/المعيد على مقرراته وجدوله وقاعاته وطلابه ودرجات مقرراته، والموظف/الأدمن على خدماته وإحصائياته ولوحة تحكمه.
2. بناء `studentGradeRows` أيضاً أثناء المزامنة الأولية للأدوار المخوّلة.

---

<a id="issue-07"></a>
## ISSUE-07 (High): `.ifEmpty { existing }` يمنع مسح البيانات المحذوفة من السيرفر

### الوصف والسبب الجذري
في [`CampusAppState.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CampusAppState.kt#L840-L896) وكذلك دالة الدمج في [L1890-L1911](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CampusAppState.kt#L1890-L1911)، يتم استخدام `.ifEmpty { data.timetable }`, `.ifEmpty { data.users }`, `.ifEmpty { existing.courses }`, إلخ.
إذا أعاد السيرفر قائمة فارغة `[]` بنجاح (`ApiResult.Success`) لأن المستخدم أسقط كل مواده أو تم تفريغ الجدول أو حذف العناصر، يرفض التطبيق استبدال القائمة القديمة ويعرض الكاش القديم للأبد.

### الحل المقترح
- التفريق الصريح بين:
  - **"هذا الـ Endpoint لم يُطلب أو فشل"** (الاحتفاظ بالبيانات الحالية).
  - **"السيرفر استجاب بنجاح بـ `[]`"** (استبدال القائمة لتصبح فارغة فعلياً).
- استخدام `Optional`/wrapper مثل `SyncField<T>` (`Fetched(value)` vs `NotFetched`) في `syncDelta` و`buildHydrationResult` وإزالة `.ifEmpty { existing }` عند نجاح الاستجابة.

---

<a id="issue-08"></a>
## ISSUE-08 (Medium): التنقل الصامت إلى `CoursesList` يتجاهل جلب المواد

### الوصف والسبب الجذري
في [`CampusAppState.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CampusAppState.kt#L1028)، مسار `CampusRoute.CoursesList` مغلّف بشرط `if (!silent)`؛ وبالتالي عند الدخول الأولي الصامت (`silent = true`) عبر `syncScreenForRoute`، لا تُجلب المقررات.

### الحل المقترح
- إزالة قيد `if (!silent)` والاعتماد فقط على حالة `needsLoad` (فراغ البيانات أو عدم تحميل المسار في الجلسة)، تماماً مثل باقي المسارات.

---

<a id="issue-09"></a>
## ISSUE-09 (High): تخمينات الربط الخطيرة في المابر (`size == 1` و `index + 1`)

### الوصف والسبب الجذري
1. في [`MapperUtils.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/mapper/MapperUtils.kt#L25-L40): `buildIndexedMap` يضيف `(index + 1).toString()` كمفتاح fallback! إذا أرجع السيرفر عنصراً واحداً أو بترتيب مفلتر، فإن `index + 1` سيطابق ID رقمي بالصدفة (مثل `id = "1"`) لكيان مختلف تماماً!
2. في [`BackendMapper.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/BackendMapper.kt#L228-L383) و[L644](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/BackendMapper.kt#L644) و[L1085](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/BackendMapper.kt#L1085): توجد أكثر من 10 مواضع تطبق `if (map.size == 1) map.values.first()` — أي لو لديك مادة واحدة أو كتاب واحد أو قسم واحد في الاستجابة، سيُلصق المابر أي درجة/امتحان/استعارة غير مطابقة بهذا العنصر الوحيد!
3. في `mapServiceRequest` ([L1057-L1059](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/BackendMapper.kt#L1057-L1059)) و`mapComplaint` ([L969](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/BackendMapper.kt#L969)): يتم وضع `requesterNameEn = currentUser?.nameEn`، مما يجعل الموظف يرى كل طلبات/شكاوى الطلاب وكأنها باسمه هو!

### الحل المقترح
1. حذف توليد المفتاح الوهمي `(index + 1).toString()` من `buildIndexedMap` والاكتفاء بـ `id` و`publicId` الحقيقيين.
2. حذف جميع شروط `size == 1` في `BackendMapper.kt` والاكتفاء بالمطابقة الصريحة عبر المعرفات (`id` / `public_id` / الكائن المضمن من الباك إند) مع fallback آمن فارغ أو `"Unknown"`.
3. قراءة اسم صاحب الطلب/الشكوى من الـ DTO (`dto.user` / `dto.student` / `requester_name`) وعدم نسبة الكيانات لـ `currentUser` إلا لو لم يكن للـ DTO صاحب وكان الدور طالباً.

---

<a id="issue-10"></a>
## ISSUE-10 (High): قص توقيت UTC بدون تحويل للمحلي + تجاهل مرفقات الرسائل اللحظية

### الوصف والسبب الجذري
1. [`BackendMapper.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/BackendMapper.kt#L1309-L1319) دالة `formatTimestamp` تقص `Z` و`+...` بالمعالجة النصية (`removeSuffix("Z").substringBefore("+")`) بدون تحليل الـ Timezone وتحويله لـ `TimeZone.getDefault()`، فيظهر الوقت متأخراً ساعتين أو ثلاثاً في مصر.
2. [`CampusAppState.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CampusAppState.kt#L1714) في `subscribeConversationRealtime` يقرأ `created_at?.substringAfter('T')?.take(5)` (UTC خام) ويتجاهل حقل المرفقات عند تحويل رسالة Pusher الفورية.

### الحل المقترح
1. تحويل `formatTimestamp` لاستخدام `SimpleDateFormat` بصيغ ISO-8601 (`TimeZone.getTimeZone("UTC")` للقراءة -> `TimeZone.getDefault()` للعرض، متوافق مع `minSdk = 24`) تماماً مثل `parseEpochMillisOrNull` في `MapperUtils.kt`.
2. استخدام نفس الدالة الموحدة في `subscribeConversationRealtime` وتحويل مرفقات الرسالة الفورية عبر `BackendMapper`.

---

<a id="issue-11"></a>
## ISSUE-11 (Medium): تضارب حجم الصفحة (`perPage`) في Pagination الإشعارات

### الوصف والسبب الجذري
التحميل الأولي للإشعارات في [`CampusAppState.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CampusAppState.kt#L962) يطلب `page = 1, perPage = 50`، بينما `execLoadMoreNotifications` في [`CommunicationAndCommunityActions.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CommunicationAndCommunityActions.kt#L991-L994) يطلب `page = state.notificationsPage + 1` مع **`perPage = 20`**! إذا بدأ بـ `notificationsPage = 1` (50 عنصراً) ثم طلب الصفحة `2` بحجم `20`، فسيجلب العناصر من 21 إلى 40 التي جُلبت بالفعل، ويفشل في جلب ما بعد 50 أو يتوقف `notificationsHasMore` خطأً.

### الحل المقترح
- توحيد `perPage` في كل من التحميل الأولي (`CampusAppState` و`RemoteCampusSyncService`) و`execLoadMoreNotifications` (مثلاً ثابت `NOTIFICATIONS_PAGE_SIZE = 20` أو `50` في كل الأماكن)، وحفظ `notificationsPage` و`last_page` بدقة من استجابة الباك إند الأولية.

---

<a id="issue-12"></a>
## ISSUE-12 (High): تمرير `courseId` أو `offeringId` بدلاً من `enrollmentId` في السحب ورصد الدرجات

### الوصف والسبب الجذري
في [`AcademicAndFinanceActions.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/AcademicAndFinanceActions.kt):
- `execDropCourse` ([L68-L69](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/AcademicAndFinanceActions.kt#L68-L69)): إذا لم يجد `enrollment` يعمل fallback إلى `courseId` ويرسله إلى `DELETE /enrollments/$enrollmentId`.
- `execCreateGrade` ([L305-L307](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/AcademicAndFinanceActions.kt#L305-L307)): يسقط إلى `offeringId` لو لم يجد في `enrollmentRecords` — وفي حالة المعيد/المدرس لا تُجلب `enrollmentRecords` أصلاً في المزامنة الأولية!

### الحل المقترح
1. عدم السقوط أبداً إلى `courseId` أو `offeringId` محل `enrollmentId` (وإظهار خطأ واضح أو جلب `/enrollments` للمقرر أولاً عند غياب السجل).
2. جلب تسجيلات طلاب المقرر للمدرس/المعيد في `fetchAcademicRaw` أو عند فتح شاشة رصد الدرجات.

---

<a id="issue-13"></a>
## ISSUE-13 (Medium): فحص صلاحية خاطئ في حفظ الحضور (`execSaveAttendanceSession`)

### الوصف والسبب الجذري
في [`AcademicAndFinanceActions.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/AcademicAndFinanceActions.kt#L218)، تتحقق الدالة من `if (!actor.role.canManageGrades)` لحفظ جلسة حضور، بدلاً من استخدام صلاحية `CampusPermission.MANAGE_ATTENDANCE` كما في `execApproveAttendanceExcuse` و`execRejectAttendanceExcuse`.

### الحل المقترح
- استبدال الفحص بـ `if (!requirePermission(CampusPermission.MANAGE_ATTENDANCE)) { onComplete(false); return }`.

---

<a id="issue-14"></a>
## ISSUE-14 (Medium): إسقاط معاملات حقيقية + نصوص مرمزة + اختلاف معرّف الجهاز + عدم حفظ `syncDelta`

### الوصف والسبب الجذري
عدة تفاصيل مفقودة أو مهملة في طبقة Actions وState:
1. **إسقاط معاملات مستقبلة من الواجهة:**
   - `execSubmitAttendanceExcuse` ([AcademicAndFinanceActions.kt#L165-L181](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/AcademicAndFinanceActions.kt#L165-L181)): يأخذ `mediaPublicId: String?` ولا يمرره للـ API.
   - `execCreatePaymentIntent` ([AcademicAndFinanceActions.kt#L247-L253](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/AcademicAndFinanceActions.kt#L247-L253)): يأخذ `amount` و`currency` ولا يمررهما للـ API.
   - `registerAccount` ([CampusAppState.kt#L1405-L1431](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CampusAppState.kt#L1405-L1431)): يأخذ `facultyId` و`departmentId` ولا يمررهما لـ `service.register(...)`.
   - `execCreateAnnouncement` ([CommunicationAndCommunityActions.kt#L25-L43](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CommunicationAndCommunityActions.kt#L25-L43)): يتجاهل `courseId` ويسقط العنوان/النص العربي إذا وُجد الإنجليزي، ويمسح التغييرات بمجرد الـ refresh التالي لأن `scope` يُعيّن محلياً فقط.
2. **سلاسل وقت ثابتة بالإنجليزية:** `"Just now"` في `execSubmitAssignment` ([AcademicAndFinanceActions.kt#L139](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/AcademicAndFinanceActions.kt#L139)) و`execReplyToSupportTicket` ([ServicesAndAdminActions.kt#L276](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/ServicesAndAdminActions.kt#L276)) — لا تحترم العربية.
3. **معرف جهاز متناقض:** `CampusAppState.kt#L54` يولّد `sessionDeviceId = "android-${UUID.randomUUID()}"` عشوائياً عند كل تشغيل، بينما `SguPushTokenManager` يقرأ ويخزن `device_uuid` دائماً في `SharedPreferences`.
4. **عدم تحديث الكاش المحلي بعد `syncDelta`:** دالة `syncDelta()` في [`CampusAppState.kt#L1192`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CampusAppState.kt#L1192) تحدّث الـ UI ولا تستدعي `persistCachedSnapshot(snap)`.

### الحل المقترح
1. ربط جميع المعاملات المهملة بالـ Request DTOs المقابلة في الباك إند (أو إزالة المدخلات غير المدعومة من الـ UI إذا لم يكن الباك إند يدعمها).
2. استبدال `"Just now"` بنظام تنسيق محلي يدعم العربية والإنجليزية أو أخذ الوقت الفعلي المنسق.
3. توحيد `device_uuid` عبر مصدر واحد (`SguPushTokenManager.getOrCreateDeviceUuid(context)` أو حقنه في `CampusAppState`) لربط الجلسات وتوكن FCM وجهاز المستخدم بنفس المعرف.
4. استدعاء `persistCachedSnapshot(snap)` بعد نجاح `syncDelta()`.
