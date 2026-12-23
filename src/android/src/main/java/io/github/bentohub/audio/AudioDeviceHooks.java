package io.github.bentohub.audio;

import android.bluetooth.BluetoothA2dp;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.util.Log;

import io.github.bentohub.R;
import io.github.bentohub.util.Compat;
import io.github.bentohub.util.Lang;

/**
 * Izlazni audio uređaj: klasični Bluetooth A2DP monitor (API 11+, bez BLE-a i bez API 31 dozvola) kada uređaj
 * ima Bluetooth adapter; bez adaptera prazna implementacija (bez bedža i bez BT podešavanja).
 */
public final class AudioDeviceHooks {
    private AudioDeviceHooks() { }

    public static AudioDeviceHook create() {
        return Compat.hasBluetooth() ? new A2dpHook() : new NoHook();
    }

    static final class NoHook implements AudioDeviceHook {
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
    }

    static final class A2dpHook extends BroadcastReceiver implements AudioDeviceHook, BluetoothProfile.ServiceListener {
        private BluetoothAdapter adapter;
        private BluetoothA2dp a2dp;
        private Listener listener;
        private boolean connected, registered;

        @Override
        public void start(Context c, Listener l) {
            listener = l;
            adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter == null) return;
            try {
                adapter.getProfileProxy(c.getApplicationContext(), this, BluetoothProfile.A2DP);
            } catch (RuntimeException e) {
                Log.w("BentoHub", "A2DP proxy: " + e);
            }
            IntentFilter f = new IntentFilter(BluetoothDevice.ACTION_ACL_CONNECTED);
            f.addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED);
            f.addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED);
            f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
            c.registerReceiver(this, f);
            registered = true;
            refresh(false);
        }

        @Override
        public void stop(Context c) {
            if (registered) {
                try {
                    c.unregisterReceiver(this);
                } catch (IllegalArgumentException ignored) {
                }
                registered = false;
            }
            if (adapter != null && a2dp != null) {
                adapter.closeProfileProxy(BluetoothProfile.A2DP, a2dp);
                a2dp = null;
            }
        }

        @Override
        public boolean available() {
            return adapter != null;
        }

        @Override
        public boolean connected() {
            return connected;
        }

        @Override
        public String badge() {
            if (adapter == null) return "BT —";
            if (!adapter.isEnabled()) return Lang.s(R.string.bt_off);
            return connected ? Lang.s(R.string.bt_connected) : "BT";
        }

        @Override
        public void onServiceConnected(int profile, BluetoothProfile proxy) {
            if (profile == BluetoothProfile.A2DP) {
                a2dp = (BluetoothA2dp) proxy;
                refresh(false);
            }
        }

        @Override
        public void onServiceDisconnected(int profile) {
            if (profile == BluetoothProfile.A2DP) a2dp = null;
        }

        @Override
        public void onReceive(Context c, Intent i) {
            refresh(true);
        }

        private void refresh(boolean notify) {
            boolean now = false;
            try {
                if (adapter != null && adapter.isEnabled()) {
                    if (a2dp != null) now = !a2dp.getConnectedDevices().isEmpty();
                    else now = adapter.getProfileConnectionState(BluetoothProfile.A2DP) == BluetoothProfile.STATE_CONNECTED;
                }
            } catch (RuntimeException e) {
                now = false;
            }
            boolean changed = now != connected;
            connected = now;
            if (listener != null) listener.onAudioDevice(now, notify && changed);
        }
    }
}
