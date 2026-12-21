package io.github.bentohub.sys;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

import java.util.Calendar;

import io.github.bentohub.ui.MainActivity;
import io.github.bentohub.ui.TimeFmt;
import io.github.bentohub.util.Compat;

/**
 * Radio budilnik: jedno tačno buđenje (Compat.setExactAlarm: set na API 16–18, setExact na 19–20,
 * setAlarmClock na 21+ da ga Doze ne odloži) za sledeće buđenje.
 * Podešavanja u prefs "bento": alarm_on, alarm_min (minut u danu), alarm_src (-1 = kiša, ≥ 0 = stanica,
 * ≤ -10 = ugrađeni ton: -10 marimba, -11 digitalni, -12 zvono, -13 svitanje; v0.8.0), alarm_station (poslednja stanica),
 * alarm_weekdays (samo pon–pet). Posle svakog okidanja i posle restarta tableta zakazuje se sledeće.
 */
public final class AlarmClock {
    public static final String ACTION = "io.github.bentohub.ALARM";
    public static final String K_ON = "alarm_on", K_MIN = "alarm_min", K_SRC = "alarm_src", K_WD = "alarm_weekdays";
    /** v0.8.0: poslednja izabrana stanica (da se ne izgubi kad se pređe na ton). */
    public static final String K_ST = "alarm_station";
    public static final int TONE_BASE = -10, SNOOZE_MIN = 9;

    public static boolean isTone(int src) {
        return src <= TONE_BASE && TONE_BASE - src < io.github.bentohub.audio.AlarmTone.IDS.length;
    }

    public static int toneIdx(int src) {
        return TONE_BASE - src;
    }

    /** Odloži: jedno buđenje za SNOOZE_MIN minuta (poseban PendingIntent, redovno buđenje ostaje). */
    public static void snooze(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 8, new Intent(ACTION).setClass(c, AlarmReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT);
        Compat.setExactAlarm(am, System.currentTimeMillis() + SNOOZE_MIN * 60000L, pi, showIntent(c));
        Log.i(TAG, "budilnik odložen " + SNOOZE_MIN + " min");
    }
    private static final String TAG = "BentoHub";

    private AlarmClock() {
    }

    public static SharedPreferences sp(Context c) {
        return c.getSharedPreferences("bento", Context.MODE_PRIVATE);
    }

    public static boolean on(Context c) {
        return sp(c).getBoolean(K_ON, false);
    }

    public static int minute(Context c) {
        return sp(c).getInt(K_MIN, 7 * 60);
    }

    public static int source(Context c) {
        return sp(c).getInt(K_SRC, TONE_BASE); // v0.8.0: novi budilnik počinje sa tonom (radi i bez interneta)
    }

    public static boolean weekdays(Context c) {
        return sp(c).getBoolean(K_WD, false);
    }

    /** Sledeće buđenje u ms (ili 0 ako je isključeno). */
    public static long next(Context c) {
        if (!on(c)) return 0;
        int m = minute(c);
        Calendar k = TimeFmt.now();
        long now = k.getTimeInMillis();
        k.set(Calendar.HOUR_OF_DAY, m / 60);
        k.set(Calendar.MINUTE, m % 60);
        k.set(Calendar.SECOND, 0);
        k.set(Calendar.MILLISECOND, 0);
        if (k.getTimeInMillis() <= now + 5000) k.add(Calendar.DAY_OF_YEAR, 1);
        if (weekdays(c)) {
            for (int i = 0; i < 7; i++) {
                int d = k.get(Calendar.DAY_OF_WEEK);
                if (d != Calendar.SATURDAY && d != Calendar.SUNDAY) break;
                k.add(Calendar.DAY_OF_YEAR, 1);
            }
        }
        return k.getTimeInMillis();
    }

    public static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(c, 7, new Intent(ACTION).setClass(c, AlarmReceiver.class),
                PendingIntent.FLAG_UPDATE_CURRENT);
        am.cancel(pi);
        long t = next(c);
        if (t > 0) {
            Compat.setExactAlarm(am, t, pi, showIntent(c));
            Log.i(TAG, "budilnik zakazan za " + (t - System.currentTimeMillis()) / 60000 + " min");
        }
    }

    /** Dodir na sistemski prikaz sledećeg budilnika (API 21+) otvara aplikaciju. */
    private static PendingIntent showIntent(Context c) {
        return PendingIntent.getActivity(c, 9, new Intent(c, MainActivity.class), PendingIntent.FLAG_UPDATE_CURRENT);
    }

    public static String label(Context c) {
        int m = minute(c);
        return (m / 60 < 10 ? "0" : "") + m / 60 + ":" + (m % 60 < 10 ? "0" : "") + m % 60;
    }
}
