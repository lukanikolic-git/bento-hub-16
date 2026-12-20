package io.github.bentohub.sys;

import android.os.Handler;
import android.view.View;

/** Diskretni pixel-shift (1–2 px) svakih 3 minuta, protiv urezivanja statičnih elemenata. */
public final class PixelShifter implements Runnable {
    public static final long PERIOD_MS = 3 * 60 * 1000L;
    private static final int[] DX = {0, 1, 2, 1, 0, -1, -2, -1};
    private static final int[] DY = {0, 1, 0, -1, -2, -1, 0, 1};

    private final Handler handler;
    private View target;
    private int idx;
    private boolean enabled;

    public PixelShifter(Handler h) {
        handler = h;
    }

    public void attach(View v) {
        target = v;
        apply();
    }

    public void setEnabled(boolean e) {
        enabled = e;
        handler.removeCallbacks(this);
        if (e) handler.postDelayed(this, PERIOD_MS);
        else idx = 0;
        apply();
    }

    public void stop() {
        handler.removeCallbacks(this);
    }

    public int offsetX() {
        return enabled ? DX[idx] : 0;
    }

    public int offsetY() {
        return enabled ? DY[idx] : 0;
    }

    @Override
    public void run() {
        idx = (idx + 1) % DX.length;
        apply();
        handler.postDelayed(this, PERIOD_MS);
    }

    private void apply() {
        if (target == null) return;
        target.setTranslationX(offsetX());
        target.setTranslationY(offsetY());
    }
}
