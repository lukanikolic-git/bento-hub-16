package io.github.bentohub.sys;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;

/** Wi-Fi stanje. Bluetooth je u audio/AudioDeviceHooks (samo kad uređaj ima adapter). */
public final class ConnectivityMonitor extends BroadcastReceiver {
    public static final int BT_NONE = -1, BT_OFF = 0, BT_ON = 1, BT_A2DP = 2;

    public interface Listener {
        void onConnectivity(ConnectivityMonitor m);
    }

    private final Listener listener;
    public boolean wifi;
    public int wifiLevel = -1;
    public String ssid;
    public int bt = BT_NONE;
    private boolean registered;

    public ConnectivityMonitor(Listener l) {
        listener = l;
    }

    public void register(Context c) {
        if (registered) return;
        IntentFilter f = new IntentFilter();
        f.addAction(ConnectivityManager.CONNECTIVITY_ACTION);
        f.addAction(WifiManager.RSSI_CHANGED_ACTION);
        f.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);
        c.registerReceiver(this, f);
        registered = true;
        refresh(c);
    }

    public void unregister(Context c) {
        if (!registered) return;
        try {
            c.unregisterReceiver(this);
        } catch (IllegalArgumentException ignored) {
        }
        registered = false;
    }

    @Override
    public void onReceive(Context c, Intent i) {
        refresh(c);
    }

    public void refresh(Context c) {
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo ni = cm == null ? null : cm.getNetworkInfo(ConnectivityManager.TYPE_WIFI);
            wifi = ni != null && ni.isConnected();
            wifiLevel = -1;
            ssid = null;
            if (wifi) {
                WifiManager wm = (WifiManager) c.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
                WifiInfo wi = wm == null ? null : wm.getConnectionInfo();
                if (wi != null) {
                    wifiLevel = WifiManager.calculateSignalLevel(wi.getRssi(), 4);
                    ssid = wi.getSSID();
                    if (ssid != null && ssid.length() > 1 && ssid.charAt(0) == '"') ssid = ssid.substring(1, ssid.length() - 1);
                } else {
                    wifiLevel = 2;
                }
            }
        } catch (RuntimeException e) {
            wifi = false;
        }
        listener.onConnectivity(this);
    }
}
