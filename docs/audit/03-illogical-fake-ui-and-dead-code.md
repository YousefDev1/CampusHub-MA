# 03 — الواجهات الوهمية والتناقضات المنطقية والكود الميت

هذا الملف يوثق الشاشات والأزرار والميزات المزيّفة أو المقطوعة عن الباك إند أو المعطّلة داخلياً (`ISSUE-25` إلى `ISSUE-34`).

---

<a id="issue-25"></a>
## ISSUE-25 (Critical): QR Code مزيف + تناقض صلاحيات الفعاليات + كاميرا غير مستخدمة

### الوصف والسبب الجذري
في [`EventPassAndActionsScreens.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/events/EventPassAndActionsScreens.kt) و[`AndroidManifest.xml`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/AndroidManifest.xml#L19-L22):
1. **QR Code غير قابل للمسح:** الدالة `DeterministicQrCanvas` ([L345-L398](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/events/EventPassAndActionsScreens.kt#L345-L398)) ترسم 3 مربعات Finder وبداخلها مربعات hash عشوائي (`seed xor (r * 73856093) xor (c * 19349663)`) بدون ترميز QR حقيقي (Reed-Solomon ECC, Format/Version info, Masking)، فلا يمكن لأي كاميرا مسحه!
2. **تناقض صلاحيات Self Check-in:** في [L303](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/events/EventPassAndActionsScreens.kt#L303) و[L498](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/events/EventPassAndActionsScreens.kt#L498)، زر الطالب `"Confirm self check-in"` يستدعي `appState.checkInEvent(event.id)` الذي يفشل دائماً للطالب لأن الدالة تحظر غير أصحاب صلاحية `CHECK_IN_EVENTS`!
3. **إخفاء شاشة المنظم رغم وجود الـ APIs:** في [L543-L587](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/events/EventPassAndActionsScreens.kt#L543-L587) يعرض رسالة تفيد بأن endpoints قائمة الحضور ومسح البطاقة غير متاحة على السيرفر، **بينما** `RemoteCampusSyncService.getEventAttendees` و`checkInEvent` موجودان بالفعل.
4. **صلاحية الكاميرا بلا استخدام:** [`AndroidManifest.xml#L19`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/AndroidManifest.xml#L19) يطلب `android.permission.CAMERA` ولكن لا يوجد أي كود كاميرا أو QR Scanner في كامل المشروع.

### الحل المقترح
1. إضافة `com.google.zxing:core` وتوليد مصفوفة QR معيارية حقيقية (`QRCodeWriter().encode(...)`) للعرض في `EventPassScreen`.
2. ربط شاشة المنظم (`EventCheckInScreen`) فعلياً بـ `getEventAttendees` وبـ `checkInEvent` مع ماسح QR (CameraX + ML Kit Barcode / ZXing) أو إدخال رمز التذكرة يدوياً.
3. إذا لم يكن الباك إند يسمح بـ self-check-in للطالب، استبدال زر `"Confirm self check-in"` بعرض تعليمات إبراز التذكرة للمنظم فقط؛ وإذا كان السيرفر يدعم self check-in بـ QR فعلي، فصله في endpoint/صلاحية مخصصة.

---

<a id="issue-26"></a>
## ISSUE-26 (High): تعطيل الـ Glassmorphism رغم الاعتماديات + 167 سطر كود ميت

### الوصف والسبب الجذري
1. [`GlassComponents.kt#L121`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/components/glass/GlassComponents.kt#L121): `val useRealGlass = false` ثابتة وتمنع تنفيذ كل كود Haze رغم تحميل مكتبات `haze`, `haze-blur`, `haze-glass` في `build.gradle.kts` ولفّ أكثر من 70 شاشة بـ `LocalHazeState`/`GlassCard`.
2. [`GlassModifiersAndBackdrop.kt#L247-L251`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/components/glass/GlassModifiersAndBackdrop.kt#L247-L251): الدالة `Modifier.ambientGlow(...)` ترجع `this` بدون أي رسم!
3. [`GlassModifiersAndBackdrop.kt#L277-L462`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/components/glass/GlassModifiersAndBackdrop.kt#L277-L462): في `GradientBackground`، الشرط الأول `if (useSolidPostLoginBg) return@drawBehind` (`!isDark`) والشرط الثاني `if (isDark) { ... return@drawBehind }` يغطيان 100% من الحالات الممكنة! وبالتالي **الأسطر 295–462 (167 سطراً للأنماط الخمسة من `GlassBackdropVariant`) كود ميت بالكامل لا يُنفّذ نهائياً.**

### الحل المقترح
- اتخاذ قرار تصميمي واضح:
  - **الخيار أ (الأفضل أداءً ووضوحاً):** إذا كان التوجه التصميمي هو Solid obsidian / flat surface، يجب إزالة تبعيات `haze` / `haze-blur` / `haze-glass` وحذف الـ 167 سطر الميتة و`ambientGlow` الفارغة و`hazeSource` لتقليل حجم الـ APK وتحسين سرعة Compose.
  - **الخيار ب:** إذا كان المطلوب إبقاء خلفيات متدرجة، إزالة `return@drawBehind` المبكرة وتمرير خيار واضح بدل الكود الميت، وإما تفعيل Haze على Android 12+ (`API 31+`) بقياس أداء فعلي أو حذفه نهائياً.

---

<a id="issue-27"></a>
## ISSUE-27 (High): فلاتر ووسوم ومشاركة وهمية في المجتمع (`CommunityFeed` & `CreatePost`)

### الوصف والسبب الجذري
1. [`CommunityFeedScreen.kt#L162-L179`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/social/CommunityFeedScreen.kt#L162-L179): شرائح الفلترة ("Research", "Study", "Project", ...) تفلتر بناءً على `post.categoryEn` و`post.tags`. لكن [`BackendMapper.kt#L595`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/BackendMapper.kt#L595) يضع دائماً `categoryEn = ""` ولا يعبّئ `tags`! لذا الضغط على أي فلتر غير "All" يُفرغ الشاشة.
2. [`CommunityFeedScreen.kt#L424-L434`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/social/CommunityFeedScreen.kt#L424-L434): الضغط على زر Share يعرض رسالة Snackbar `"Post link copied for sharing."` دون نسخ أي نص إلى `ClipboardManager` ودون فتح `Intent.ACTION_SEND`!
3. [`CreatePostScreen.kt#L90-L455`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/social/CreatePostScreen.kt#L90-L455): يعرض UI كامل لاختيار الموضوع `selectedTopic` ووسم المادة والوسوم المخصصة `selectedTags`، ثم عند الحفظ [L284](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/social/CreatePostScreen.kt#L284) يستدعي `createSocialPost(content, groupId, mediaPublicId)` و**يتجاهل كل المواضيع والوسوم**.

### الحل المقترح
1. إضافة `category` / `tags` (أو حقن `#tag` في المحتوى واستخلاصها في `BackendMapper.mapCommunityPost` إذا لم يكن هناك عمود مخصص في الـ API)، أو إخفاء فلاتر المواضيع التي لا يدعمها الباك إند.
2. تفعيل زر المشاركة باستخدام `LocalClipboardManager` + `Intent(Intent.ACTION_SEND)` فعلي.
3. تمرير `tags`/`category` للباك إند أو إزالة مدخلات الوسوم غير المخزنة من `CreatePostScreen`.

---

<a id="issue-28"></a>
## ISSUE-28 (Medium): كتم المحادثة ومؤشر الكتابة الوهميان في `ChatRoomScreen`

### الوصف والسبب الجذري
في [`ChatRoomScreen.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/chat/ChatRoomScreen.kt):
- السطر [300](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/chat/ChatRoomScreen.kt#L300): `var isMuted by rememberSaveable(conversationId) { mutableStateOf(false) }` — حالة محلية فقط تختفي عند إغلاق التطبيق ولا ترسل أي طلب للسيرفر ولا تكتم إشعارات Pusher/FCM.
- السطر [427](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/chat/ChatRoomScreen.kt#L427): `val showLiveTyping = conversation.isTyping` — الحقل `isTyping` لا يُحدَّث من أي حدث Pusher (`client-typing` / `user.typing`) أو API في كامل المشروع.

### الحل المقترح
- ربط `isMuted` بـ `SharedPreferences` + endpoint كتم المحادثة على السيرفر إن وُجد (أو إزالته إن لم يكن مدعوماً في الباك إند مع توضيح ذلك).
- الاشتراك في حدث الكتابة عبر `PusherChatClient` مع مؤقت إخفاء (timeout 3 ثوانٍ) أو إزالة واجهة `isTyping` الميتة.

---

<a id="issue-29"></a>
## ISSUE-29 (Medium): حالات وشاشات ميتة في الإعدادات والمصادقة

### الوصف والسبب الجذري
1. [`SettingsSecurityScreens.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/auth/SettingsSecurityScreens.kt#L466-L631):
   - `exportRequested` ([L466](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/auth/SettingsSecurityScreens.kt#L466)) و`deactivationSubmitted` ([L469](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/auth/SettingsSecurityScreens.kt#L469)) لا يُضبطان إلى `true` أبداً، وبالتالي البانرات المرتبطة بهما ([L526, L535](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/auth/SettingsSecurityScreens.kt#L526)) لا تظهر أبداً؛ كما أن `appState.requestDataExport()` يتجاهل ملف/بيانات التصدير العائدة من السيرفر.
2. [`PasswordRecoveryScreens.kt`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/auth/PasswordRecoveryScreens.kt#L618-L874):
   - `AccountPendingScreen` ([L618-L751](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/auth/PasswordRecoveryScreens.kt#L618)) تعرض خط زمني ثابت مزيف من 4 خطوات وتعرض `uiState.pendingResetEmail` (بريد إعادة تعيين كلمة المرور!) بدلاً من بريد التسجيل الفعلي!
   - `RoleSelectionScreen` ([L758-L874](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/auth/PasswordRecoveryScreens.kt#L758)) تسمح بتحديد `selectedRole` بدون حفظه أو إرساله أو تطبيق تغييره.
3. [`AuthLoginRegisterScreens.kt#L1211`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/auth/AuthLoginRegisterScreens.kt#L1211): دالة `QuickRoleDemoRow` كود ميت خاص بنماذج الديمو غير المستخدمة.

### الحل المقترح
1. تفعيل `exportRequested` و`deactivationSubmitted` بناءً على callbacks حقيقية من `appState` وحفظ/عرض بيانات التصدير المُستلمة (JSON/Download/Share).
2. فصل متغير `pendingRegistrationEmail` عن `pendingResetEmail`، وتنظيف/حذف `RoleSelectionScreen` و`QuickRoleDemoRow` وأي خط زمني ثابت في `AccountPendingScreen` إذا لم يعد لها مسار فعلي في Navigation أو ربطها بحالة حقيقية من `/auth/me`.

---

<a id="issue-30"></a>
## ISSUE-30 (Medium): شاشات وحقول تعتمد على بيانات غير معبّأة أبداً

### الوصف والسبب الجذري
عدة شاشات وبطاقات تعرض قوائم أو حقولاً تظل فارغة دائماً لأن لا `RemoteCampusSyncService` ولا `BackendMapper` يملؤها:
- `uiState.data.courseStudents` في [`CourseDetailScreen.kt#L248`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/academic/CourseDetailScreen.kt#L248) (تظهر قائمة الطلاب فارغة دائماً).
- `uiState.data.examNotifications` في [`ExamsScreens.kt#L714-L763`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/timetable/ExamsScreens.kt#L714).
- `uiState.data.instructorFeedbacks` في [`TranscriptAndGpaScreens.kt#L723-L764`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/academic/TranscriptAndGpaScreens.kt#L723).
- `book.shelfLocation` في [`LibraryCatalogScreen.kt#L645`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/library/LibraryCatalogScreen.kt#L645) مقابل `shelfLocation = ""` في [`BackendMapper.kt#L630`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/BackendMapper.kt#L630).
- `uiState.data.financeTransactions` في `CampusDataSnapshot` غير مستخدمة/غير معبّأة رغم جلب `getFinanceTransactions` في `RemoteCampusSyncService.kt#L1163`.

### الحل المقترح
- لكل حقل من هذه الحقول: إما ربطه بالـ DTOs والـ endpoints الفعلية (مثلاً تعبئة `courseStudents` من `/enrollments` للمدرس، و`examNotifications` بفلترة `notifications` أو endpoint، و`shelfLocation` من DTO الكتاب، و`financeTransactions` في شاشة المالية)، أو إخفاء التبويب/الحقل غير المدعوم في الـ API بدلاً من عرض شاشة تبدو معطلة.

---

<a id="issue-31"></a>
## ISSUE-31 (Low): زر إرسال بنقر مزدوج غير منطقي في `SupportTicketsScreens`

### الوصف والسبب الجذري
في [`SupportTicketsScreens.kt#L455-L491`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/ui/screens/support/SupportTicketsScreens.kt#L455-L491): تم وضع `IconButton(onClick = { appState.replyToSupportTicket(...) })` داخل `Surface(onClick = { appState.replyToSupportTicket(...) })` بنفس المنطق! وجود عنصرين قابلين للنقر متداخلين يربك Accessibility / TalkBack ويلتقط اللمس بشكل غير متسق.

### الحل المقترح
- إزالة `onClick` من الـ `Surface` وجعله مجرد خلفية (`Surface` بدون `onClick`)، والإبقاء على `IconButton` وحده كمستقبل للنقر.

---

<a id="issue-32"></a>
## ISSUE-32 (Medium): مسار الدفع الإلكتروني والاسترداد غير مكتمل في الواجهة

### الوصف والسبب الجذري
`execCreatePaymentIntent` و`execRequestRefund` موجودتان في [`AcademicAndFinanceActions.kt#L247-L283`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/AcademicAndFinanceActions.kt#L247-L283) ومربوطتان بـ API، ولكن لا توجد شاشة دفع متكاملة تفتح رابط الدفع/Stripe Sheet وتتحقق من اكتمال العملية أو تعرض سجل المعاملات (`financeTransactions`) لطلب الاسترداد.

### الحل المقترح
- إكمال ربط شاشة الرسوم المالية بعرض `financeAssessments` و`financeTransactions`، وفتح Checkout URL / Payment sheet من استجابة `PaymentIntentDto` مع تحديث الحالة بعد العودة للتطبيق.

---

<a id="issue-33"></a>
## ISSUE-33 (Low): `UiSimulationMode` المزروع في 18 موضعاً بدون تفعيل

### الوصف والسبب الجذري
`enum class UiSimulationMode` ([`UserModels.kt#L41`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/model/UserModels.kt#L41)) و`CampusUiState.simulationMode` ([`CampusUiState.kt#L21`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/state/CampusUiState.kt#L21)) يظهران في 18 موضعاً عبر `UiStates.kt` و`AuthSharedComponents.kt` و`NotificationsCenterScreen.kt` بدون أي طريقة حقيقية لتغيير القيمة عن `NORMAL`.

### الحل المقترح
- إزالة `UiSimulationMode` من كود الإنتاج (أو تقييده بمبدل `BuildConfig.DEBUG` إن احتجته للـ UI Previews فقط)، وتبسيط دوال `UiStates` و`AuthSharedComponents`.

---

<a id="issue-34"></a>
## ISSUE-34 (Low): 8 Endpoints ميتة + قوائم حوكمة مُصفّرة في `RemoteCampusSyncService`

### الوصف والسبب الجذري
- في [`CampusServicesApi.kt#L795-L966`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/network/CampusServicesApi.kt#L795-L966) توجد 8 دوال ليس لها أي مستدعٍ واحد: `getInstructorDashboard`, `getStaffDashboard`, `getAdminDashboard`, `getSystemMetrics`, `getDeadLetterOutboxEvents`, `getSecurityIncidents`, `getStudentDocuments`, `checkHealth`.
- وفي [`RemoteCampusSyncService.kt#L1208-L1225`](file:///C:/Users/yousef/Desktop/SGU-Mobile/app/src/main/java/com/sgu/app/data/RemoteCampusSyncService.kt#L1208-L1225) تم تثبيت `rolesMatrix = emptyList()`, `auditLogs = emptyList()`, `settings = emptyList()`.

### الحل المقترح
- ربط `getInstructorDashboard`/`getStaffDashboard`/`getAdminDashboard`/`getStudentDocuments` وشاشات الإدارة والحوكمة بالبيانات الحقيقية أو حذف الدوال غير المطلوبة لتقليل حجم الكود والصيانة.
