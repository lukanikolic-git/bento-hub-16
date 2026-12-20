package io.github.bentohub.data;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {
    public static final String NIGHT = "night";
    public static final String PIXEL_SHIFT = "pixel_shift";
    public static final String AUTO_RETURN = "auto_return";
    public static final String KEEP_ON = "keep_on";
    public static final String KIOSK = "kiosk";

    private final SharedPreferences sp;

    public Prefs(Context c) {
        sp = c.getSharedPreferences("bento", Context.MODE_PRIVATE);
    }

    private static boolean def(String key) {
        return PIXEL_SHIFT.equals(key) || AUTO_RETURN.equals(key) || KEEP_ON.equals(key);
    }

    public boolean get(String key) {
        return sp.getBoolean(key, def(key));
    }

    public void set(String key, boolean v) {
        sp.edit().putBoolean(key, v).apply();
    }

    public boolean night() {
        return get(NIGHT);
    }
}
