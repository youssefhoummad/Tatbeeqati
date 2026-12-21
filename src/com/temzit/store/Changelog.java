package com.temzit.store;

/**
 * «ما الجديد» written for him, one entry per app and version.
 *
 * The text never comes from a release body: those are written for the repositories, in the
 * language and the detail their owner needs there. Here it is one or two short Arabic lines
 * about what actually changed in that version, taken from that release's own commits or notes.
 * A version with no entry shows nothing at all.
 */
public final class Changelog {

    /** {package, release version as the store normalises it, text} */
    private static final String[][] ENTRIES = {
            {"com.temzit.store", "22",
                    "أُضيف قرآن إلى القائمة: مصحف ورش كامل يعمل دون إنترنت، ويظهر في المتجر مثل بقية التطبيقات."},
            {"com.temzit.store", "21",
                    "التثبيت صار يعرف نتيجته من أندرويد نفسه: نافذة التثبيت تنفتح، وإن ألغيتها يقول «أُلغي» ويترك نسختك كما هي، وإن نجحت يقول تم بعد أن يتأكد من الإصدار الجديد."},
            {"com.temzit.store", "20",
                    "التثبيت صار يمر بنافذة أندرويد نفسها: ينزل الملف، ويتحقق من الحزمة والتوقيع والإصدار، ثم يفتح المثبّت.\n"
                            + "وإن لم تكن سمحت بالتنصيب من المتجر، ينقلك إلى الإعداد مباشرة. و«ما الجديد» صار بالعربية لكل تطبيق."},
            {"com.temzit.store", "19",
                    "المتجر صار يعرض تحديثه هو أيضا، ويثبّته من نفس الشاشة.\n"
                            + "أيقونات الشريط السفلي وزر التحديث صارت من أيقوناتك."},
            {"com.temzit.books", "5.21",
                    "في الوضع الأفقي صار الرف يمتد على عرض الشاشة كاملا، بعد أن كان أسفله مقطوعا ويخفي بطاقات الكتب."},
            {"com.temzit.adan", "2.22",
                    "اسم صف يوم الجمعة صار «الجمعة»، وتغييرات الإعدادات تُطبَّق في مكانها بلا وميض أبيض."},
            {"com.temzit.notes", "80",
                    "المحرر صار سطحا واحدا للكتابة، بعد إزالة المحرر القديم ومفتاحه من الإعدادات.\n"
                            + "وأُصلح شريط الاقتباس عند نهاية السطر وبعد السطر الفارغ."},
            {"com.temzit.gallery", "1.67",
                    "المجموعات صارت في صف أفقي واحد، وصور الكاميرا الأمامية تُقرأ من بياناتها فتظهر في مكانها."},
            {"com.temzit.vault", "1.27",
                    "صار في الإعدادات مبدّل للغة التطبيق، ويتغيّر معه اتجاه الواجهة."},
            {"com.temzit.calculator", "1.9",
                    "أيقونة جديدة للتبديل بين الوضع العلمي والعادي، وملاحظات على عمليات السجل."},
            {"com.temzit.music", "1.28",
                    "حُذفت عبارة «قيد التشغيل» من شريط المشغّل العلوي."},
            {"com.temzit.maajim", "0.1.48",
                    "صفحة المقارنة صارت صفحة مستقلة: البطاقات في وسط الشاشة، والسحب يعمل من أي مكان فيها.\n"
                            + "البطاقة التي تخرج من المقدمة تُرى وهي تمر تحت غيرها، والضغط على بطاقة يفتحها في مكانها."},
            {"com.yousser.clock", "5",
                    "المؤقت يعمل بالوقت المنقضي، وتنبيه عندما يكون صوت المنبه صفرا.\n"
                            + "أرقام الساعة تتبع لون السمة فتُقرأ في الوضع الداكن."},
            {"com.temzit.office", "334",
                    "الأيقونة صارت أكبر والرسمة كاملة.\n"
                            + "مشاركة ملف وورد صارت بالامتداد الصحيح (.docx)، والملفات الكبيرة تُفتح وتُحفظ بلا انقطاع."},
    };

    public static String forRelease(String pkg, String version) {
        if (pkg == null || version == null) return "";
        for (String[] e : ENTRIES) {
            if (e[0].equals(pkg) && e[1].equals(version)) return e[2];
        }
        return "";
    }

    private Changelog() {}
}
