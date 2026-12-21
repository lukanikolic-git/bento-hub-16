package io.github.bentohub.ui;

import java.util.Calendar;
import java.util.TimeZone;

/** Srpski (latinica) formati vremena. Vremenska zona je zona uređaja (Android podešavanja). */
public final class TimeFmt {
    private static final String[] DAYS = {"Nedelja", "Ponedeljak", "Utorak", "Sreda", "Četvrtak", "Petak", "Subota"};
    private static final String[] MONTHS = {"januar", "februar", "mart", "april", "maj", "jun", "jul",
            "avgust", "septembar", "oktobar", "novembar", "decembar"};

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

    public static String date(Calendar c) {
        return DAYS[c.get(Calendar.DAY_OF_WEEK) - 1] + ", " + c.get(Calendar.DAY_OF_MONTH) + ". " + MONTHS[c.get(Calendar.MONTH)];
    }

    public static String isoDate(Calendar c) {
        return c.get(Calendar.YEAR) + "-" + two(c.get(Calendar.MONTH) + 1) + "-" + two(c.get(Calendar.DAY_OF_MONTH));
    }

    public static String mmss(long ms) {
        long s = (ms + 999) / 1000;
        return two((int) (s / 60)) + ":" + two((int) (s % 60));
    }

    /** Doba dana za pozdrav na HUB-u. */
    public static String partOfDay(Calendar c) {
        int h = c.get(Calendar.HOUR_OF_DAY);
        if (h < 5) return "Noć";
        if (h < 11) return "Jutro";
        if (h < 17) return "Dan";
        if (h < 21) return "Veče";
        return "Noć";
    }
}
