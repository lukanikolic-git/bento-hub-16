package io.github.bentohub.sync;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Rezervni put kada mreža blokira UDP broadcast: BentoBridge preko USB-a pošalje
 * adb shell am broadcast -a io.github.bentohub.SET_BRIDGE --es host <ip-adresa-pc-a> --ei port 47017
 */
public class BridgeConfigReceiver extends BroadcastReceiver {
    public static final String ACTION = "io.github.bentohub.SET_BRIDGE";

    @Override
    public void onReceive(Context c, Intent i) {
        if (i == null || !ACTION.equals(i.getAction())) return;
        String host = i.getStringExtra("host");
        if (host == null || host.length() < 7 || host.length() > 45) return;
        PcBridge.get(c).setHost(host, i.getIntExtra("port", PcBridge.DEFAULT_PORT));
    }
}
