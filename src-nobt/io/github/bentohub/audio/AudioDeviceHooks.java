package io.github.bentohub.audio;

import android.content.Context;

/** nobt varijanta (CMX Aquila nema Bluetooth): bez dozvole, bez BT koda. */
public final class AudioDeviceHooks {
    private AudioDeviceHooks() { }

    public static AudioDeviceHook create() {
        return new AudioDeviceHook() {
            @Override
            public void start(Context c, Listener l) {
            }

            @Override
            public void stop(Context c) {
            }

            @Override
            public boolean available() {
                return false;
            }

            @Override
            public boolean connected() {
                return false;
            }

            @Override
            public String badge() {
                return null;
            }
        };
    }
}
