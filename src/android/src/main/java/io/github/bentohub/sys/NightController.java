package io.github.bentohub.sys;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Handler;
import android.util.Log;

import java.util.Calendar;

import io.github.bentohub.R;
import io.github.bentohub.ui.TimeFmt;
import io.github.bentohub.util.Lang;
import io.github.bentohub.weather.Forecast;
import io.github.bentohub.weather.WeatherStore;

/**
 * Noćni režim: RUČNO / AUTO: SVETLO (Sensor.TYPE_LIGHT) / AUTO: ZALAZAK (izlazak/zalazak iz prognoze).
 * Svetlo: EMA + histereza (mrak < 6 lx 20 s, svetlo > 25 lx 15 s) + 2 min pauze između promena (bez treperenja).
 * Senzor se registruje samo dok je aktivnost u prvom planu (ekran uključen).
 */
public final class NightController implements SensorEventListener, Runnable {
    public static final int MANUAL = 0, AUTO_LIGHT = 1, AUTO_SUNSET = 2;
    private static final float DARK_LX = 6f, LIGHT_LX = 25f;
    private static final long DARK_HOLD = 20000, LIGHT_HOLD = 15000, COOLDOWN = 120000;

    public interface Listener {
        void onAutoNight(boolean night);
    }

    private final SensorManager sm;
    private final Sensor light;
    private final Handler h = new Handler();
    private final Listener listener;
    private int mode = MANUAL;
    private boolean night, registered, started;
    private float lux = -1;
    private long belowSince, aboveSince, lastSwitch;

    public NightController(Context c, Listener l) {
        listener = l;
        sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        light = sm == null ? null : sm.getDefaultSensor(Sensor.TYPE_LIGHT);
    }

    public boolean hasLightSensor() {
        return light != null;
    }

    public float lux() {
        return lux;
    }

    public int mode() {
        return mode;
    }

    public boolean isNight() {
        return night;
    }

    public static String label(int m) {
        return Lang.s(m == AUTO_LIGHT ? R.string.night_auto_light : (m == AUTO_SUNSET ? R.string.night_auto_sunset : R.string.night_manual));
    }

    public void setMode(int m, boolean currentNight) {
        mode = m;
        night = currentNight;
        lastSwitch = 0;
        if (started) {
            stop();
            start();
        }
    }

    public void start() {
        started = true;
        if (mode == AUTO_LIGHT && light != null && !registered) {
            sm.registerListener(this, light, SensorManager.SENSOR_DELAY_NORMAL);
            registered = true;
        }
        h.removeCallbacks(this);
        if (mode == AUTO_SUNSET) h.post(this);
    }

    public void stop() {
        started = false;
        if (registered) {
            sm.unregisterListener(this);
            registered = false;
        }
        h.removeCallbacks(this);
    }

    @Override
    public void onSensorChanged(SensorEvent e) {
        float v = e.values[0];
        lux = lux < 0 ? v : lux + 0.2f * (v - lux);
        long now = System.currentTimeMillis();
        if (lux < DARK_LX) {
            if (belowSince == 0) belowSince = now;
            aboveSince = 0;
        } else if (lux > LIGHT_LX) {
            if (aboveSince == 0) aboveSince = now;
            belowSince = 0;
        } else {
            belowSince = aboveSince = 0;
        }
        if (now - lastSwitch < COOLDOWN && lastSwitch != 0) return;
        if (!night && belowSince != 0 && now - belowSince >= DARK_HOLD) switchTo(true);
        else if (night && aboveSince != 0 && now - aboveSince >= LIGHT_HOLD) switchTo(false);
    }

    @Override
    public void onAccuracyChanged(Sensor s, int a) {
    }

    /** AUTO: ZALAZAK - provera jednom u minutu. */
    @Override
    public void run() {
        Calendar c = TimeFmt.now();
        int m = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        int rise = 7 * 60, set = 17 * 60;
        Forecast f = WeatherStore.current();
        if (f != null) {
            rise = parse(f.sunrise, rise);
            set = parse(f.sunset, set);
        }
        boolean n = m >= set + 20 || m < rise;
        if (n != night) switchTo(n);
        h.postDelayed(this, 60000);
    }

    private static int parse(String hhmm, int def) {
        try {
            return Integer.parseInt(hhmm.substring(0, 2)) * 60 + Integer.parseInt(hhmm.substring(3, 5));
        } catch (RuntimeException e) {
            return def;
        }
    }

    private void switchTo(boolean n) {
        night = n;
        lastSwitch = System.currentTimeMillis();
        Log.i("BentoHub", "auto noć=" + n + " (lux=" + Math.round(lux) + ", mod=" + label(mode) + ")");
        listener.onAutoNight(n);
    }
}
