# عقاري (AQARI)

تطبيق Android لإدارة العقارات باستخدام Kotlin وJetpack Compose وRoom.

## بنية المشروع
- `app/src/main/java/com/aqari/app/data/db`: جداول Room وواجهات DAO وترحيلات قاعدة البيانات.
- `app/src/main/java/com/aqari/app/data`: المستودعات وربط البيانات.
- `app/src/main/java/com/aqari/app/ui`: شاشات Compose والتنقل.

## التحديث المالي (قاعدة البيانات v4)
- تمت إضافة سجل موحد `cash_transactions` للخزنة.
- تتم مزامنة القبض مع `payments` والصرف مع `expenses` داخل Room transaction.
- توجد مفاتيح فريدة `idempotencyKey` و`paymentId` و`expenseId` لمنع تكرار العملية أو ربط الدفع/المصروف مرتين، ورقم إيصال فريد.
- ترحيل `MIGRATION_2_3 وMIGRATION_3_4` ينسخ قيود `payments` و`expenses` الحالية إلى دفتر الخزنة دون حذف أو تعديل الجداول الأصلية.
- لا يستخدم المشروع `fallbackToDestructiveMigration`.
- إيصالات القبض تحفظ كلقطة بيانات وقت التحصيل، وتولد PDF داخل مساحة التطبيق الخاصة، ويمكن مشاركتها أو فتحها للطباعة.
- شاشة الخزنة تعرض الرصيد والحركات والمتأخرات المحسوبة من أشهر العقد والمدفوعات الجزئية والسابقة، مع إيراد عام مستقل وسجل المدفوعات والإيصالات في ملف الوحدة.

## البناء
يتطلب Android SDK 35 وJDK 17 وGradle 8.9. يمكن البناء بالأمر:

```bash
gradle assembleDebug --stacktrace
```

لا يتضمن هذا المصدر Gradle Wrapper. إعداد GitHub Actions في `.github/workflows/build.yml` يثبت Gradle 8.9 وينفذ `assembleDebug`.

## ملاحظة اختبار
تم التحقق من سلامة ملف ZIP، وصحة XML، وتجربة SQL لترحيل بيانات مالية قديمة وحساب متأخرات تجريبي. لم يتوفر Gradle أو Android SDK في بيئة التعديل، لذلك لم يتم تأكيد بناء APK هنا.

## ملاحظة الدمج
هذا الإصدار يجمع التصميم الفاخر (النسخة الشغالة) مع الخزنة والإيصالات والتذكير الشهري. التوقيع (`app/aqari-signing.jks`) محفوظ كما هو حتى يتثبّت التحديث فوق التطبيق الحالي دون فقد بيانات.
