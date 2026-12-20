package io.github.bentohub.sync;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.DhcpInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URL;

/**
 * Veza sa BentoBridge-om na Windows PC-u (Wi-Fi, LAN).
 * Otkrivanje: UDP broadcast na 47016, HTTP API na portu koji PC vrati (podrazumevano 47017).
 * Sva mreža ide na pozadinskoj niti; UI dobija nepromenljiv Status na glavnoj niti.
 */
public final class PcBridge {
    public static final int OFFLINE = 0, SEARCHING = 1, ONLINE = 2;
    public static final int DISCOVERY_PORT = 47016;
    public static final int DEFAULT_PORT = 47017;
    private static final String TAG = "BentoBridge";
    private static final String P_HOST = "bridge_host", P_PORT = "bridge_port";
    private static final long POLL_ONLINE_MS = 2000, POLL_OFFLINE_MS = 5000;

    public interface Listener {
        void onBridge(Status s);
    }

    /** Snimak stanja (nepromenljiv). */
    public static final class Status {
        public final int state;
        public final String host, pcName, title, artist, source;
        public final boolean hasMedia, playing, muted, smtc;
        public final int volume;

        Status(int state, String host, String pcName, String title, String artist, String source,
               boolean hasMedia, boolean playing, int volume, boolean muted, boolean smtc) {
            this.state = state;
            this.host = host;
            this.pcName = pcName;
            this.title = title;
            this.artist = artist;
            this.source = source;
            this.hasMedia = hasMedia;
            this.playing = playing;
            this.volume = volume;
            this.muted = muted;
            this.smtc = smtc;
        }

        static Status of(int state, String host) {
            return new Status(state, host, null, null, null, null, false, false, -1, false, false);
        }

        public boolean online() {
            return state == ONLINE;
        }
    }

    private static PcBridge instance;
    private static Status last = Status.of(OFFLINE, null);

    private final Context app;
    private final SharedPreferences sp;
    private final HandlerThread thread;
    private final Handler worker;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Listener listener;
    private volatile boolean running;
    // Samo na worker niti:
    private String host;
    private int port;
    private int fails;

    private final Runnable poll = new Runnable() {
        @Override
        public void run() {
            if (!running) return;
            long next = tick();
            worker.removeCallbacks(poll);
            if (running) worker.postDelayed(poll, next);
        }
    };

    public static synchronized PcBridge get(Context c) {
        if (instance == null) instance = new PcBridge(c.getApplicationContext());
        return instance;
    }

    private PcBridge(Context c) {
        app = c;
        sp = c.getSharedPreferences("bento", Context.MODE_PRIVATE);
        host = sp.getString(P_HOST, null);
        port = sp.getInt(P_PORT, DEFAULT_PORT);
        thread = new HandlerThread("bento-bridge");
        thread.start();
        worker = new Handler(thread.getLooper());
    }

    public static Status status() {
        return last;
    }

    public static String label() {
        switch (last.state) {
            case ONLINE: return "PC: Online";
            case SEARCHING: return "PC: traži…";
            default: return "PC: Offline";
        }
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public void start() {
        running = true;
        worker.removeCallbacks(poll);
        worker.post(poll);
    }

    public void stop() {
        running = false;
        worker.removeCallbacks(poll);
    }

    /** Ručno podešavanje adrese (npr. iz adb broadcast-a koji pošalje BentoBridge). */
    public void setHost(final String h, final int p) {
        worker.post(new Runnable() {
            @Override
            public void run() {
                host = h;
                port = p > 0 ? p : DEFAULT_PORT;
                fails = 0;
                sp.edit().putString(P_HOST, host).putInt(P_PORT, port).apply();
                Log.i(TAG, "host set " + host + ":" + port);
                worker.removeCallbacks(poll);
                if (running) worker.post(poll);
            }
        });
    }

    /** cmd: playpause | next | prev | volup | voldown | mute */
    public void command(String cmd) {
        post("/api/cmd/" + cmd);
    }

    public void setVolume(int pct) {
        post("/api/volume/" + Math.max(0, Math.min(100, pct)));
    }

    /** src: spotify | youtube | music */
    public void open(String src) {
        post("/api/open/" + src);
    }

    private void post(final String path) {
        worker.post(new Runnable() {
            @Override
            public void run() {
                if (host == null) return;
                try {
                    publish(parse(http("POST", path)));
                    fails = 0;
                } catch (Exception e) {
                    Log.w(TAG, "POST " + path + " failed: " + e);
                }
            }
        });
    }

    // ------------------------------------------------------------ worker

    private long tick() {
        if (host == null) {
            publish(Status.of(SEARCHING, null));
            discover();
            if (host == null) {
                publish(Status.of(OFFLINE, null));
                return POLL_OFFLINE_MS;
            }
        }
        try {
            publish(parse(http("GET", "/api/status")));
            fails = 0;
            return POLL_ONLINE_MS;
        } catch (Exception e) {
            fails++;
            if (fails >= 3) {
                Log.i(TAG, "lost " + host + " (" + e + ")");
                String old = host;
                host = null;
                discover();
                if (host == null) host = old; // zadrži poslednju poznatu adresu, pokušaj ponovo kasnije
                fails = 0;
                publish(Status.of(OFFLINE, host));
                return POLL_OFFLINE_MS;
            }
            return POLL_ONLINE_MS;
        }
    }

    private void discover() {
        DatagramSocket s = null;
        try {
            s = new DatagramSocket();
            s.setBroadcast(true);
            s.setSoTimeout(1500);
            byte[] msg = "BENTO_DISCOVER".getBytes("UTF-8");
            s.send(new DatagramPacket(msg, msg.length, InetAddress.getByName("255.255.255.255"), DISCOVERY_PORT));
            InetAddress sub = subnetBroadcast();
            if (sub != null) s.send(new DatagramPacket(msg, msg.length, sub, DISCOVERY_PORT));
            byte[] buf = new byte[512];
            DatagramPacket in = new DatagramPacket(buf, buf.length);
            s.receive(in);
            JSONObject j = new JSONObject(new String(in.getData(), 0, in.getLength(), "UTF-8"));
            if (j.optInt("bento", 0) == 1) {
                host = in.getAddress().getHostAddress();
                port = j.optInt("port", DEFAULT_PORT);
                sp.edit().putString(P_HOST, host).putInt(P_PORT, port).apply();
                Log.i(TAG, "found " + j.optString("name") + " at " + host + ":" + port);
            }
        } catch (Exception e) {
            Log.i(TAG, "discover: " + e);
        } finally {
            if (s != null) s.close();
        }
    }

    private InetAddress subnetBroadcast() {
        try {
            WifiManager wm = (WifiManager) app.getSystemService(Context.WIFI_SERVICE);
            DhcpInfo d = wm == null ? null : wm.getDhcpInfo();
            if (d == null || d.netmask == 0) return null;
            int b = (d.ipAddress & d.netmask) | ~d.netmask;
            byte[] q = new byte[4];
            for (int k = 0; k < 4; k++) q[k] = (byte) ((b >> (k * 8)) & 0xFF);
            return InetAddress.getByAddress(q);
        } catch (Exception e) {
            return null;
        }
    }

    private String http(String method, String path) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL("http://" + host + ":" + port + path).openConnection();
        try {
            c.setConnectTimeout(1500);
            c.setReadTimeout(2500);
            c.setUseCaches(false);
            c.setRequestProperty("Connection", "close");
            c.setRequestMethod(method);
            if ("POST".equals(method)) {
                c.setDoOutput(true);
                c.setFixedLengthStreamingMode(0);
                OutputStream o = c.getOutputStream();
                o.close();
            }
            int code = c.getResponseCode();
            if (code != 200) throw new Exception("HTTP " + code);
            BufferedReader r = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }

    private Status parse(String body) throws Exception {
        JSONObject j = new JSONObject(body);
        JSONObject m = j.optJSONObject("media");
        JSONObject caps = j.optJSONObject("caps");
        boolean has = m != null && m.optBoolean("has", false);
        return new Status(ONLINE, host, j.optString("name", "PC"),
                has ? m.optString("title", "") : null,
                has ? m.optString("artist", "") : null,
                has ? m.optString("source", "") : null,
                has, has && m.optBoolean("playing", false),
                j.optInt("volume", -1), j.optBoolean("muted", false),
                caps != null && caps.optBoolean("smtc", false));
    }

    private void publish(final Status s) {
        main.post(new Runnable() {
            @Override
            public void run() {
                last = s;
                if (listener != null) listener.onBridge(s);
            }
        });
    }
}
