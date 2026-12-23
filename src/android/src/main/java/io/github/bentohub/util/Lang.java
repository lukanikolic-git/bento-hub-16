package io.github.bentohub.util;

import android.content.Context;
import android.content.res.Configuration;
import android.content.res.Resources;

import java.util.Locale;

import io.github.bentohub.BuildConfig;

/**
 * App language (English / Serbian). The choice is stored in SharedPreferences "bento" under {@link #KEY}:
 * "en" or "sr". With no stored choice the APK's own language is used ({@code BuildConfig.DEFAULT_LANG},
 * set by scripts/build-apk.sh), whatever the device language is.
 *
 * Applied as a Configuration locale override on the Activity and Application resources before the UI is built
 * (works on API 16: only the public {@code Configuration.locale} field and {@code updateConfiguration}).
 * Classes without a Context (time formats, weather texts, labels) read strings through the static helpers.
 */
public final class Lang {
    public static final String KEY = "app_language";
    public static final String EN = "en", SR = "sr";

    private static Context app;
    private static String lang = BuildConfig.DEFAULT_LANG;
    private static Locale locale = new Locale(lang);

    private Lang() { }

    /** Stored choice, or the APK's default language: "en" | "sr". */
    public static String choice(Context c) {
        String v = c.getSharedPreferences("bento", Context.MODE_PRIVATE).getString(KEY, null);
        return EN.equals(v) || SR.equals(v) ? v : BuildConfig.DEFAULT_LANG;
    }

    public static void setChoice(Context c, String v) {
        c.getSharedPreferences("bento", Context.MODE_PRIVATE).edit().putString(KEY, v).apply();
        apply(c);
    }

    /** Effective language code ("en" | "sr"). */
    public static String current() {
        return lang;
    }

    public static boolean serbian() {
        return SR.equals(lang);
    }

    /** For entry points other than the activity (receivers, singletons): apply once if nothing did yet. */
    public static void ensure(Context c) {
        if (app == null) apply(c);
    }

    /** Applies the chosen language to this context's and the application's resources. Call before building UI. */
    public static void apply(Context c) {
        app = c.getApplicationContext();
        lang = choice(c);
        locale = new Locale(lang);
        update(c.getResources());
        if (app != null) update(app.getResources());
    }

    private static void update(Resources r) {
        Configuration cur = r.getConfiguration();
        if (cur.locale != null && locale.getLanguage().equals(cur.locale.getLanguage())) return;
        Configuration cfg = new Configuration(cur);
        cfg.locale = locale;
        r.updateConfiguration(cfg, r.getDisplayMetrics());
    }

    /** Application resources in the chosen language (re-applied if the system reset the configuration). */
    public static Resources res() {
        Resources r = app.getResources();
        update(r);
        return r;
    }

    public static String s(int id) {
        return res().getString(id);
    }

    public static String f(int id, Object... args) {
        return res().getString(id, args);
    }

    /** Plural with the count as the first format argument. */
    public static String q(int id, int n) {
        return res().getQuantityString(id, n, n);
    }

    public static String q(int id, int n, Object... args) {
        return res().getQuantityString(id, n, args);
    }

    public static String[] a(int id) {
        return res().getStringArray(id);
    }
}
