package io.github.bentohub.sys;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.File;

import io.github.bentohub.R;
import io.github.bentohub.util.Lang;

/**
 * Pun ekran na Android 4.1 tabletu: donja sistemska traka (sat, Nazad, Home) se na API 16 NE može sakriti iz
 * aplikacije (SYSTEM_UI_FLAG_HIDE_NAVIGATION ne važi za tablet traku, a immersive postoji tek od 4.4).
 * Jedini put je root: zaustavi se SystemUI (traka nestane do restarta ili dok je ne vratimo).
 * Bez root-a aplikacija samo zatamni traku (LOW_PROFILE, već uključeno).
 */
public final class SystemBar {
    public interface Result {
        void done(boolean ok, String message);
    }

    private static final String TAG = "BentoHub";

    private SystemBar() {
    }

    /** Postoji li su binarni fajl (bez pokretanja, bez upita na tabletu). */
    public static boolean hasRoot() {
        String[] paths = {"/system/xbin/su", "/system/bin/su", "/sbin/su", "/system/sbin/su"};
        for (String p : paths) if (new File(p).exists()) return true;
        return false;
    }

    public static void hide(Result r) {
        // 4.0–4.2: transakcija 42 = forceStopPackage; SystemUI se ne podiže sam dok ga ne pokrenemo ponovo
        run("service call activity 42 s16 com.android.systemui", true, r);
    }

    public static void show(Result r) {
        run("am startservice -n com.android.systemui/.SystemUIService", false, r);
    }

    private static void run(final String cmd, final boolean hiding, final Result r) {
        final Handler ui = new Handler(Looper.getMainLooper());
        if (!hasRoot()) {
            ui.post(new Runnable() {
                @Override
                public void run() {
                    r.done(false, Lang.s(R.string.bar_no_root));
                }
            });
            return;
        }
        new Thread(new Runnable() {
            @Override
            public void run() {
                boolean ok;
                String msg;
                try {
                    Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
                    int code = p.waitFor();
                    ok = code == 0;
                    msg = ok ? Lang.s(hiding ? R.string.bar_hidden : R.string.bar_restored)
                            : Lang.f(R.string.bar_root_denied, code);
                } catch (Exception e) {
                    ok = false;
                    msg = Lang.f(R.string.bar_root_unavailable, String.valueOf(e.getMessage()));
                }
                Log.i(TAG, "sistemska traka " + (hiding ? "sakrij" : "prikaži") + ": " + msg);
                final boolean fOk = ok;
                final String fMsg = msg;
                ui.post(new Runnable() {
                    @Override
                    public void run() {
                        r.done(fOk, fMsg);
                    }
                });
            }
        }, "bento-systembar").start();
    }
}
