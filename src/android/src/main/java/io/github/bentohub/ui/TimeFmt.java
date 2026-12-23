package io.github.bentohub.ui;

import java.util.Calendar;
import java.util.TimeZone;

import io.github.bentohub.R;
import io.github.bentohub.util.Lang;

/**
 * Time formats in the app language (English / Serbian Latin, from string resources; 24 h clock in both).
 * The time zone is the device zone (Android settings).
 */
public final class TimeFmt {
    /** Day and month names of the current language (reloaded when the language changes). */
    private static String[] days, months;
    private static String namesLang;

    private TimeFmt() { }

    public static Calendar now() {
        return Calendar.getInstance(); // podrazumevana zona uređaja (prati promenu zone bez restarta)
    }

    /** Kratka oznaka zone za zaglavlje sata, npr. "CET" / "CEST" (ili "GMT+01:00"). */
    public static String zoneLabel(Calendar c) {
        TimeZone tz = c.getTimeZone();
        return tz.getDisplayName(tz.inDaylightTime(c.getTime()), TimeZone.SHORT, java.util.Locale.US);
    }

    public static String two(int v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }

    public static String hhmm(Calendar c) {
        return two(c.get(Calendar.HOUR_OF_DAY)) + ":" + two(c.get(Calendar.MINUTE));
    }

    private static void names() {
        if (days != null && Lang.current().equals(namesLang)) return;
        days = Lang.a(R.array.days);
        months = Lang.a(R.array.months);
        namesLang = Lang.current();
    }

    /** Long date: "Monday, 5 January" / "Ponedeljak, 5. januar". */
    public static String date(Calendar c) {
        names();
        return Lang.f(R.string.date_long, days[c.get(Calendar.DAY_OF_WEEK) - 1], c.get(Calendar.DAY_OF_MONTH),
                months[c.get(Calendar.MONTH)]);
    }

    public static String isoDate(Calendar c) {
        return c.get(Calendar.YEAR) + "-" + two(c.get(Calendar.MONTH) + 1) + "-" + two(c.get(Calendar.DAY_OF_MONTH));
    }

    public static String mmss(long ms) {
        long s = (ms + 999) / 1000;
        return two((int) (s / 60)) + ":" + two((int) (s % 60));
    }

    /** Part of day for the HUB greeting. */
    public static String partOfDay(Calendar c) {
        int h = c.get(Calendar.HOUR_OF_DAY);
        if (h < 5) return Lang.s(R.string.pod_night);
        if (h < 11) return Lang.s(R.string.pod_morning);
        if (h < 17) return Lang.s(R.string.pod_day);
        if (h < 21) return Lang.s(R.string.pod_evening);
        return Lang.s(R.string.pod_night);
    }
}
