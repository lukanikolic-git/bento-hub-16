package io.github.bentohub.sys;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;

/** ACTION_BATTERY_CHANGED: temperatura, nivo, punjenje. Upozorenje iznad 40 °C. */
public final class BatteryMonitor extends BroadcastReceiver {
    public static final float WARN_C = 40f;

    public interface Listener {
        void onBattery(BatteryMonitor b);
    }

    private final Listener listener;
    public float tempC = Float.NaN;
    public int level = -1;
    public boolean charging;
    private boolean registered;

    public BatteryMonitor(Listener l) {
        listener = l;
    }

    public boolean hot() {
        return !Float.isNaN(tempC) && tempC >= WARN_C;
    }

    public void register(Context c) {
        if (registered) return;
        c.registerReceiver(this, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        registered = true;
    }

    public void unregister(Context c) {
        if (!registered) return;
        try {
            c.unregisterReceiver(this);
        } catch (IllegalArgumentException ignored) {
        }
        registered = false;
    }

    @Override
    public void onReceive(Context c, Intent i) {
        int t = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Integer.MIN_VALUE);
        tempC = t == Integer.MIN_VALUE ? Float.NaN : t / 10f;
        int lv = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int sc = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        level = (lv >= 0 && sc > 0) ? lv * 100 / sc : -1;
        charging = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
        listener.onBattery(this);
    }
}
