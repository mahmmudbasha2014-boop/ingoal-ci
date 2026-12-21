package app.mahmoud.kora;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Arabic dates and times in Cairo, the way an Egyptian football app says them. */
public final class Ui2 {

    public static final TimeZone CAIRO = TimeZone.getTimeZone("Africa/Cairo");

    private static final String[] MONTHS = {"يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};
    private static final String[] WEEK = {"الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"};

    private static Calendar cal(long millis) {
        Calendar c = Calendar.getInstance(CAIRO, Locale.US);
        c.setTimeInMillis(millis);
        return c;
    }

    public static String todayLine() {
        Calendar c = cal(System.currentTimeMillis());
        return WEEK[c.get(Calendar.DAY_OF_WEEK) - 1] + " " + c.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(Calendar.MONTH)];
    }

    public static String weekday(long millis) {
        return WEEK[cal(millis).get(Calendar.DAY_OF_WEEK) - 1];
    }

    public static String dateShort(long millis) {
        Calendar c = cal(millis);
        return c.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(Calendar.MONTH)];
    }

    public static String clock(long millis) {
        SimpleDateFormat f = new SimpleDateFormat("HH:mm", Locale.US);
        f.setTimeZone(CAIRO);
        return f.format(new Date(millis));
    }

    /** 3:00 العصر / 10:00 مساءً — the way kickoff times read in Egypt. */
    public static String clockAr(long millis) {
        Calendar c = cal(millis);
        int h = c.get(Calendar.HOUR_OF_DAY);
        int m = c.get(Calendar.MINUTE);
        int h12 = h % 12;
        if (h12 == 0) h12 = 12;
        String mm = m < 10 ? "0" + m : String.valueOf(m);
        String part;
        if (h < 5) part = "الفجر";
        else if (h < 12) part = "الصبح";
        else if (h < 14) part = "الظهر";
        else if (h < 17) part = "العصر";
        else part = "مساءً";
        return h12 + ":" + mm + " " + part;
    }

    public static String ago(long millis) {
        long diff = System.currentTimeMillis() - millis;
        if (diff < 0) diff = 0;
        long min = diff / 60000L;
        if (min < 2) return "الآن";
        if (min < 60) return "منذ " + min + " دقيقة";
        long hr = min / 60;
        if (hr == 1) return "منذ ساعة";
        if (hr == 2) return "منذ ساعتين";
        if (hr < 24) return "منذ " + hr + " ساعات";
        long d = hr / 24;
        if (d == 1) return "أمس";
        if (d == 2) return "منذ يومين";
        if (d < 7) return "منذ " + d + " أيام";
        return dateShort(millis);
    }

    /** "بعد ساعتين و24 دقيقة" style countdown to kickoff. */
    public static String countdown(long kickoff) {
        long diff = kickoff - System.currentTimeMillis();
        if (diff <= 0) return "بدأت";
        long min = diff / 60000L;
        if (min < 60) return "بعد " + min + " دقيقة";
        long h = min / 60;
        long m = min % 60;
        if (h < 24) return m == 0 ? "بعد " + h + " ساعة" : "بعد " + h + " س " + m + " د";
        long d = h / 24;
        if (d == 1) return "بكرة";
        if (d < 7) return "بعد " + d + " أيام";
        return dateShort(kickoff);
    }

    public static String dayTab(int offset) {
        if (offset == -1) return "أمس";
        if (offset == 0) return "النهاردة";
        if (offset == 1) return "بكرة";
        return dateShort(Api.dayStart(offset));
    }

    public static String statusLine(Api.Match m) {
        if (m.live) {
            if (m.minute != null && m.minute.contains("استراحة")) return "استراحة";
            return m.minute != null && m.minute.length() > 0 ? "مباشر · " + m.minute : "مباشر";
        }
        if (m.finished) return "انتهت";
        if (m.status != null && m.status.contains("تأجل")) return "مؤجلة";
        return clockAr(m.kickoff);
    }

    public static String num(int v) {
        return String.valueOf(v);
    }
}
