package com.temzit.store;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Numbers, sizes and dates in the form he reads. */
public final class Fmt {

    public static String bytes(long b) {
        if (b <= 0) return "";
        if (b < 1024 * 1024) return one(b / 1024.0) + " ك.ب";
        return one(b / (1024.0 * 1024.0)) + " م.ب";
    }

    public static String one(double v) {
        String s = String.format(Locale.US, "%.1f", v);
        if (s.endsWith(".0")) s = s.substring(0, s.length() - 2);
        return s;
    }

    public static String ago(long millis) {
        if (millis <= 0) return "لم يفحص بعد";
        long s = (System.currentTimeMillis() - millis) / 1000;
        if (s < 60) return "قبل لحظات";
        if (s < 3600) {
            long m = s / 60;
            if (m == 1) return "قبل دقيقة";
            if (m == 2) return "قبل دقيقتين";
            return "قبل " + m + " دقائق";
        }
        long h = s / 3600;
        if (h == 1) return "قبل ساعة";
        if (h == 2) return "قبل ساعتين";
        if (h < 24) return "قبل " + h + " ساعات";
        long d = h / 24;
        if (d == 1) return "قبل يوم";
        if (d == 2) return "قبل يومين";
        return "قبل " + d + " أيام";
    }

    /** The same age, short enough to sit at the end of a row's line. */
    public static String agoShort(long millis) {
        if (millis <= 0) return "لم يُفحص";
        long s = (System.currentTimeMillis() - millis) / 1000;
        if (s < 60) return "الآن";
        if (s < 3600) return (s / 60) + " د";
        if (s < 86400) return (s / 3600) + " س";
        return (s / 86400) + " ي";
    }

    private static final String[] MONTHS = {"يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};

    public static String date(String iso) {
        try {
            SimpleDateFormat in = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US);
            in.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            Date d = in.parse(iso.substring(0, 19));
            java.util.Calendar c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"));
            c.setTime(d);
            return c.get(java.util.Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(java.util.Calendar.MONTH)]
                    + " " + c.get(java.util.Calendar.YEAR);
        } catch (Exception e) {
            return "";
        }
    }

    /** The same wording for a moment the store recorded itself, in milliseconds. */
    public static String dateOf(long millis) {
        if (millis <= 0) return "";
        java.util.Calendar c = java.util.Calendar.getInstance();
        c.setTimeInMillis(millis);
        return c.get(java.util.Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(java.util.Calendar.MONTH)]
                + " " + c.get(java.util.Calendar.YEAR);
    }

    private Fmt() {}
}
