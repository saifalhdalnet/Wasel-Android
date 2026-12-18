# واصل WASEL — V3 (Firebase Auth + Contacts)

## ما أُضيف
- ربط تسجيل الدخول وإنشاء الحساب بـ Firebase Authentication (بريد إلكتروني/كلمة مرور).
- حفظ ملف المستخدم في Cloud Firestore.
- البحث عن المستخدمين بالبريد عبر Cloud Function (حتى لا تُكشف قائمة المستخدمين كاملة) وإضافة جهة اتصال إلى حسابك.
- واجهات رئيسية ورسائل وإعدادات ومعاينة شاشة المكالمة.

## مطلوب منك قبل تشغيله
1. افتح Firebase Console وأنشئ مشروعاً باسم Wasel.
2. أضف تطبيق Android بمعرّف الحزمة `com.wasel.app`.
3. نزّل ملف `google-services.json` وضعه داخل مجلد `app/`.
4. فعّل Email/Password من Authentication > Sign-in method.
5. أنشئ قاعدة بيانات Cloud Firestore وطبّق القواعد الموجودة في `firestore.rules`.
6. انشر Cloud Function الخاصة بالبحث عن المستخدمين: من مجلد `functions` ثبّت الحزم (`npm install`) ثم انشرها باستخدام Firebase CLI (`firebase deploy --only functions`).
7. افتح المشروع في Android Studio، نفّذ Gradle Sync ثم Run.

## ما لم يُفعّل بعد
- المكالمات الصوتية والمرئية الحقيقية (تحتاج WebRTC وإشارات وخدمة STUN/TURN).
- الرسائل الفعلية بين الأجهزة.
- تحميل جهات الاتصال تلقائياً عند تسجيل الدخول في هذه النسخة.

## بناء APK
من Android Studio: Build > Build Bundle(s) / APK(s) > Build APK(s).

## الأمان
لا ترسل كلمات مرور المستخدمين أو مفاتيح خاصة. ملف `google-services.json` إعداد تطبيق Firebase وليس كلمة مرور، لكن لا تشاركه علناً. لا تنشر التطبيق قبل مراجعة قواعد Firestore وسياسة الخصوصية وإضافة الحظر والإبلاغ.
