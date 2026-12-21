package com.temzit.store;

/** Every Android app of his that the store knows about. */
public final class Catalog {

    public static final class App {
        public final String name, pkg, repo, glyph, desc, descLong;
        public final int bg, fg;
        public boolean localOnly() { return repo.isEmpty(); }

        App(String name, String pkg, String repo, String glyph, String desc, String descLong, int bg, int fg) {
            this.name = name; this.pkg = pkg; this.repo = repo; this.glyph = glyph;
            this.desc = desc; this.descLong = descLong; this.bg = bg; this.fg = fg;
        }
    }

    public static final App[] APPS = {
        new App("تطبيقاتي", "com.temzit.store", "Tatbeeqati", "grid", "عرض تطبيقاتك المثبتة ومتابعة تحديثاتها من مكان واحد.", "يخبرك بما صدر من كل تطبيق، ويثبّت التحديث من نفس الشاشة. يتحقق من الإصدارات المنشورة، ويحفظ آخر نتيجة حتى لا يفحص من جديد مع كل فتح.", 0xFFEDF0F8, 0xFF2A4CD8),
        new App("مكتبة", "com.temzit.books", "books", "book", "قراءة كتب PDF مع حفظ موضع القراءة والأرفف.", "تضع علامات وتمييزات في الصفحات، وتفتح المفضلة بسرعة، وترى نسبة تقدمك في كل كتاب. يعمل بلا إنترنت.", 0xFFE9F1F6, 0xFF3E6B8C),
        new App("أذان", "com.temzit.adan", "Adan", "moon", "مواقيت الصلاة والتنبيه للأذان، بلا إنترنت.", "تنبّه لكل صلاة على حدة، بصوت الأذان أو بإشعار، ويعرض اتجاه القبلة. يمكن إدخال الموقع يدويا.", 0xFFE6EFEC, 0xFF1F4F45),
        new App("قرآن", "com.yousef.quran", "quran", "book", "مصحف ورش كامل، يعمل دون إنترنت.", "فيه 114 سورة و604 صفحات، بوضع الصفحة أو التمرير المستمر، والتنقل بالسورة والصفحة والحزب. البحث يتجاهل التشكيل، والضغط المطول على كلمة يعرض شرحها. ويمكن الاستماع لسورة كاملة وحفظ الصوت للاستماع دون اتصال.", 0xFFF8EFDF, 0xFF8C5A24),
        new App("ملاحظات", "com.temzit.notes", "notes", "note", "ملاحظات ومهام.", "تكتب نصا أو قائمة تحقق، وتضيف تسجيلا صوتيا، وتبحث في كل ما كتبت. تصدّر الملاحظة كملف Markdown، وتغيّر حجم الخط ونوعه. تعمل بلا إنترنت.", 0xFFFBEFE4, 0xFFB96A2B),
        new App("المعرض", "com.temzit.gallery", "gallery", "photo", "صور وفيديو، بلا إنترنت.", "يجمع الصور والفيديو حسب الشهر والسنة. فيه بحث وترتيب ومفضلة، وتحرير بسيط للصور. يعمل بلا إنترنت.", 0xFFF1ECFA, 0xFF7A5BB5),
        new App("خزنة", "com.temzit.vault", "Vault", "shield", "وثائق العائلة الرسمية مع تنبيه تاريخ الصلاحية.", "محمية بكلمة سر، وتنبّهك قبل انتهاء صلاحية الوثيقة. تجد الوثيقة بالبحث بالاسم أو الشخص أو النوع. تشاركها كصورة أو PDF، ويمكن حجب أجزاء منها قبل المشاركة.", 0xFFE8F0F5, 0xFF1D4E6B),
        new App("مسجل", "com.temzit.recorder", "Recorder", "mic", "تسجيل الصوت وتحريره.", "توقف التسجيل وتكمله، وترى مستوى الإدخال أثناء التسجيل. تعيد تسمية التسجيلات وتبحث فيها، وتحفظ المفضلة، وتختار مجلدا لحفظها.", 0xFFF8EAEF, 0xFF8A3E5C),
        new App("يوميات", "com.temzit.journal", "journal", "note", "دفتر يوميات.", "صفحة لكل يوم. تضيف صورا وتسجيلا صوتيا ورمز مزاج ورسمة. تنسخ اليومية أو تصدّرها، وتنشئ نسخة احتياطية وتستعيدها. تعمل بلا إنترنت.", 0xFFF0EDF8, 0xFF6A5A8C),
        new App("حاسبة", "com.temzit.calculator", "calculator", "calc", "حاسبة للعمليات اليومية.", "فيها وضع علمي ومحوّل للوحدات، إلى جانب العمليات اليومية. تعمل بلا إنترنت.", 0xFFFBF0E5, 0xFFC07A3A),
        new App("الموسيقى", "com.temzit.music", "music", "music", "تشغيل الموسيقى المحفوظة على الهاتف.", "يرتب الأغاني حسب الألبوم والفنان وقوائم التشغيل. فيه مفضلة ومؤقت نوم يخفت الصوت قبل التوقف، وتصدير القوائم.", 0xFFE7F1F4, 0xFF2E6B7A),
        new App("المعاجم", "com.temzit.maajim", "Maajim-assets", "book", "معاجم عربية للبحث عن معاني الكلمات، بلا إنترنت.", "منها الوسيط والصحاح ولسان العرب. تبحث في مواد المعجم، وتثبّت الحزم من ملف، وتحفظ المفضلة. تعمل بلا إنترنت.", 0xFFF6F0E3, 0xFF7A6438),
        new App("تقويم", "com.temzit.calender", "calender", "cal", "تقويم عربي للمواعيد.", "يعرض التاريخ الهجري مع الميلادي. تضيف الأحداث وتضع تذكيرا لها، وتدير أكثر من تقويم.", 0xFFFBEDE9, 0xFFB4553F),
        new App("ساعة", "com.yousser.clock", "clock", "clock", "ساعة: منبه وساعة عالمية ومؤقت وإيقاف.", "ينبّهك المنبه حتى لو كان التطبيق مغلقا، ويستمر المؤقت على الزمن المنقضي ولو غُيّرت ساعة الهاتف. تعمل بلا إنترنت.", 0xFFEEF0F3, 0xFF4A5568),
        new App("أوفيس", "com.temzit.office", "office", "doc", "عرض ملفات Word وExcel وPowerPoint.", "تفتح الملف من هاتفك مباشرة. للقراءة فقط، بلا تعديل.", 0xFFE8F2EE, 0xFF2F6E5A),
        new App("ميزان", "com.temzit.balance", "balance", "level", "ميزان بمستوى الفقاعة لضبط الاستواء.", "تضع الهاتف على الشيء فيريك أين يميل. تعمل بلا إنترنت.", 0xFFE9F2F2, 0xFF3C6E71),
        new App("نونوغرام", "com.temzit.nonogram", "Nonogram", "grid", "لعبة نونوغرام بالألغاز العربية.", "فيه ألغاز أصلية وحل تلقائي للغز. تعمل بلا إنترنت.", 0xFFEDEEF9, 0xFF5B5FA8),
    };

    public static App byPackage(String pkg) {
        for (App a : APPS) if (a.pkg.equals(pkg)) return a;
        return null;
    }

    private Catalog() {}
}
