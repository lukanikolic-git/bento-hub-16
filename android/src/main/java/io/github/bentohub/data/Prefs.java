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
    /** v0.6.3: pun ekran (sakrij Android sistemsku traku; radi samo uz root). */
    public static final String HIDE_BAR = "hide_systembar";
    /** v0.6.0: "liquid" (podrazumevano) | "rustic". */
    public static final String THEME = "theme";
    /** v0.6.0: "auto" (senzor/zalazak) | "light" | "dark". */
    public static final String APPEARANCE = "appearance";
    /** v0.6.0: noću u vreme spavanja ćilibarni noćni prikaz (podrazumevano uključeno). */
    public static final String NIGHT_AMBER_CLOCK = "night_amber_clock";
    /** v0.6.1: "inter" (SF stil, podrazumevano) | "manrope" | "jetbrains". */
    public static final String FONT = "font";
    /** v0.6.1: čuvar ekrana posle 90 s: "night" (podrazumevano, kao do sada) | "always" | "off". */
    public static final String SCREENSAVER = "screensaver";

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

    public String theme() {
        return sp.getString(THEME, "bento"); // v0.7.0: Bento Glass je podrazumevan (Liquid i Rustic ostaju)
    }

    public String appearance() {
        return sp.getString(APPEARANCE, "auto");
    }

    public void setString(String key, String v) {
        sp.edit().putString(key, v).apply();
    }

    public String font() {
        return sp.getString(FONT, "inter");
    }

    public String screensaver() {
        return sp.getString(SCREENSAVER, "night");
    }

    public boolean amberClock() {
        return sp.getBoolean(NIGHT_AMBER_CLOCK, true);
    }

    public boolean night() {
        return get(NIGHT);
    }
}
