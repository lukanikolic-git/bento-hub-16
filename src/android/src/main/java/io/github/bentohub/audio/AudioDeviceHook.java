package io.github.bentohub.audio;

import android.content.Context;

/**
 * Izlazni audio uređaj (Bluetooth zvučnik). AudioDeviceHooks.create() bira implementaciju u toku rada:
 * klasični A2DP (API 16, bez BLE-a) kada uređaj ima Bluetooth, inače prazna (no-op).
 */
public interface AudioDeviceHook {
    interface Listener {
        /** connected: A2DP zvučnik spojen; changed=true kada je ovo promena stanja (ne početno stanje). */
        void onAudioDevice(boolean connected, boolean changed);
    }

    void start(Context c, Listener l);

    void stop(Context c);

    boolean available();

    boolean connected();

    /** Kratak tekst za bedž ("BT: SPOJEN", "BT", "BT off") ili null kada nema BT-a. */
    String badge();
}
