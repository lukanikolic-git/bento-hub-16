package io.github.bentohub.data;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {
    public static final String NIGHT = "night";
    public static final String PIXEL_SHIFT = "pixel_shift";
    public static final String AUTO_RETURN = "auto_return";
    public static final String KEEP_ON = "keep_on";
    public static final String KIOSK = "kiosk";
    public static final String BT_RESUME = "bt_resume";
    public static final String BT_PAUSE = "bt_pause";
    public static final String NIGHT_MODE = "night_mode";

    private final SharedPreferences sp;

    public Prefs(Context c) {
        sp = c.getSharedPreferences("bento", Context.MODE_PRIVATE);
    }

    private static boolean def(String key) {
        return PIXEL_SHIFT.equals(key) || AUTO_RETURN.equals(key) || KEEP_ON.equals(key)
                || BT_RESUME.equals(key) || BT_PAUSE.equals(key);
    }

    public boolean get(String key) {
        return sp.getBoolean(key, def(key));
    }

    public void set(String key, boolean v) {
        sp.edit().putBoolean(key, v).apply();
    }

    public int nightMode() {
        return sp.getInt(NIGHT_MODE, 0);
    }

    public void setNightMode(int m) {
        sp.edit().putInt(NIGHT_MODE, m).apply();
    }

    public boolean night() {
        return get(NIGHT);
    }
}
