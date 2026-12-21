package io.github.bentohub.util;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;

import java.lang.reflect.Method;

/**
 * Jedino mesto u aplikaciji koje sme da poziva API iznad 16. Svaki takav poziv je iza provere
 * Build.VERSION.SDK_INT; scripts/tools/api16-audit.py dozvoljava novije reference samo u ovoj klasi.
 * API 26+ metode kojih nema u android-23.jar idu preko refleksije.
 */
public final class Compat {
    private static final String TAG = "BentoHub";

    public static final int KITKAT = 19, LOLLIPOP = 21, MARSHMALLOW = 23, OREO_MR1 = 27, Q = 29;

    private static final String[] STORAGE = {
            Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE};

    private Compat() { }

    // ------------------------------------------------------------ Bluetooth

    /** true ako uređaj ima Bluetooth adapter (bez adaptera se BT podešavanja i bedž ne prikazuju). */
    public static boolean hasBluetooth() {
        try {
            return BluetoothAdapter.getDefaultAdapter() != null;
        } catch (RuntimeException e) {
            return false;
        }
    }

    // ------------------------------------------------------------ budilnik

    /**
     * Tačno buđenje: API 16–18 set() (tačan), 19–20 setExact(), 21+ setAlarmClock() (izuzet od Doze-a,
     * sistem prikazuje ikonicu budilnika). show = šta se otvara dodirom na sistemski prikaz budilnika.
     */
    public static void setExactAlarm(AlarmManager am, long atMs, PendingIntent op, PendingIntent show) {
        int sdk = Build.VERSION.SDK_INT;
        if (sdk >= LOLLIPOP) {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(atMs, show), op);
        } else if (sdk >= KITKAT) {
            am.setExact(AlarmManager.RTC_WAKEUP, atMs, op);
        } else {
            am.set(AlarmManager.RTC_WAKEUP, atMs, op);
        }
    }

    // ------------------------------------------------------------ memorija (lokalna muzika)

    /** Pristup deljenoj memoriji (folder sa muzikom). Do API 22 dozvola se daje pri instalaciji. */
    public static boolean hasStorage(Context c) {
        if (Build.VERSION.SDK_INT < MARSHMALLOW) return true;
        return c.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    /** Traži dozvolu za memoriju (samo API 23+); rezultat stiže u Activity.onRequestPermissionsResult. */
    public static void requestStorage(Activity a, int requestCode) {
        if (Build.VERSION.SDK_INT < MARSHMALLOW) return;
        a.requestPermissions(STORAGE, requestCode);
    }

    // ------------------------------------------------------------ prozor

    /**
     * API 27+: prikaz preko zaključanog ekrana i paljenje ekrana preko Activity metoda (prozorske zastavice
     * su tu zastarele). Starije verzije koriste FLAG_SHOW_WHEN_LOCKED / FLAG_TURN_SCREEN_ON iz MainActivity.
     */
    public static void showWhenLocked(Activity a) {
        if (Build.VERSION.SDK_INT < OREO_MR1) return;
        try {
            Method m = Activity.class.getMethod("setShowWhenLocked", boolean.class);
            m.invoke(a, Boolean.TRUE);
            m = Activity.class.getMethod("setTurnScreenOn", boolean.class);
            m.invoke(a, Boolean.TRUE);
        } catch (Exception e) {
            Log.w(TAG, "showWhenLocked: " + e);
        }
    }
}
