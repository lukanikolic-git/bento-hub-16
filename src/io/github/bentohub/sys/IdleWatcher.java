package io.github.bentohub.sys;

import android.os.Handler;

/** Posle 90 s bez dodira vraća u Glance HUB (osim kada traje FOKUS tajmer). */
public final class IdleWatcher implements Runnable {
    public static final long TIMEOUT_MS = 90 * 1000L;

    public interface Callback {
        boolean shouldReturnToHub();

        void onIdleReturn();
    }

    private final Handler handler;
    private final Callback cb;

    public IdleWatcher(Handler h, Callback cb) {
        handler = h;
        this.cb = cb;
    }

    public void poke() {
        handler.removeCallbacks(this);
        handler.postDelayed(this, TIMEOUT_MS);
    }

    public void stop() {
        handler.removeCallbacks(this);
    }

    @Override
    public void run() {
        if (cb.shouldReturnToHub()) cb.onIdleReturn();
        else poke();
    }
}
