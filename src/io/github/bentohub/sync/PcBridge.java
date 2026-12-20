package io.github.bentohub.sync;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.DhcpInfo;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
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
    private static final long POLL_ONLINE_MS = 2000, POLL_OFFLINE_MS = 5000, HUB_MS = 60000;
    private static final String P_QUEUE = "quick_queue", P_HUB = "hub_cache";

    public interface Listener {
        void onBridge(Status s);

        void onHub(Hub h);

        void onNote(Note n);
    }

    /** HUB podaci sa PC-a: vreme, Gmail, Obsidian (nepromenljivo). */
    public static final class Hub {
        public final boolean weatherOk, isDay;
        public final float temp, feels, wind, tmax, tmin;
        public final int humidity, code;
        public final String sunrise, sunset;
        public final long weatherUpdated;
        public final boolean mailConfigured, mailOk;
        public final int unread;
        public final String mailTop;
        public final boolean vaultOk, noteExists;
        public final String noteFile, preview, taskTop, nextTime, nextText;
        public final int tasksOpen, tasksTotal, quickCount;

        Hub(JSONObject j) {
            JSONObject w = j.optJSONObject("weather");
            weatherOk = w != null && w.optBoolean("ok", false);
            temp = weatherOk ? (float) w.optDouble("temp", 0) : Float.NaN;
            feels = weatherOk ? (float) w.optDouble("feels", 0) : Float.NaN;
            wind = weatherOk ? (float) w.optDouble("wind", 0) : Float.NaN;
            humidity = weatherOk ? w.optInt("humidity", -1) : -1;
            code = weatherOk ? w.optInt("code", -1) : -1;
            isDay = !weatherOk || w.optInt("is_day", 1) == 1;
            sunrise = weatherOk ? w.optString("sunrise", "") : "";
            sunset = weatherOk ? w.optString("sunset", "") : "";
            weatherUpdated = weatherOk ? w.optLong("updated", 0) : 0;
            JSONArray days = weatherOk ? w.optJSONArray("days") : null;
            JSONObject d0 = days != null && days.length() > 0 ? days.optJSONObject(0) : null;
            tmax = d0 != null ? (float) d0.optDouble("tmax", Double.NaN) : Float.NaN;
            tmin = d0 != null ? (float) d0.optDouble("tmin", Double.NaN) : Float.NaN;

            JSONObject m = j.optJSONObject("mail");
            mailConfigured = m != null && m.optBoolean("configured", false);
            mailOk = m != null && m.optBoolean("ok", false);
            unread = mailOk ? m.optInt("unread", 0) : -1;
            JSONArray items = mailOk ? m.optJSONArray("items") : null;
            JSONObject i0 = items != null && items.length() > 0 ? items.optJSONObject(0) : null;
            mailTop = i0 != null ? i0.optString("from", "") + ": " + i0.optString("subject", "") : null;

            JSONObject v = j.optJSONObject("vault");
            vaultOk = v != null && v.optBoolean("ok", false);
            noteExists = vaultOk && v.optBoolean("exists", false);
            noteFile = vaultOk ? v.optString("file", "") : null;
            preview = vaultOk ? v.optString("preview", "") : "";
            JSONArray open = vaultOk ? v.optJSONArray("tasks_open") : null;
            taskTop = open != null && open.length() > 0 ? open.optString(0) : null;
            tasksTotal = vaultOk ? v.optInt("tasks_total", 0) : 0;
            tasksOpen = vaultOk ? tasksTotal - v.optInt("tasks_done", 0) : 0;
            JSONObject nx = vaultOk ? v.optJSONObject("next") : null;
            nextTime = nx != null ? nx.optString("time", null) : null;
            nextText = nx != null ? nx.optString("text", "") : null;
            quickCount = vaultOk ? v.optInt("quick_count", 0) : 0;
        }
    }

    /** Današnja dnevna beleška (za BELEŠKE tab). */
    public static final class Note {
        public final boolean ok, exists;
        public final String file, text, error;
        public final String[] quick;
        public final int pending;

        Note(JSONObject j, int pending) {
            ok = j != null && j.optBoolean("ok", false);
            exists = ok && j.optBoolean("exists", false);
            file = ok ? j.optString("file", "") : "";
            text = ok ? j.optString("text", "") : "";
            error = j != null ? j.optString("error", null) : "PC nije povezan";
            JSONArray q = ok ? j.optJSONArray("quick_today") : null;
            quick = new String[q != null ? q.length() : 0];
            for (int i = 0; i < quick.length; i++) quick[i] = q.optString(i);
            this.pending = pending;
        }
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
    private static Hub lastHub;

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
    private long hubAt;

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
        try {
            String cached = sp.getString(P_HUB, null);
            if (cached != null) lastHub = new Hub(new JSONObject(cached));
        } catch (Exception ignored) {
        }
        thread = new HandlerThread("bento-bridge");
        thread.start();
        worker = new Handler(thread.getLooper());
    }

    public static Status status() {
        return last;
    }

    /** Poslednji HUB podaci (i iz keša posle restarta), može biti null. */
    public static Hub hub() {
        return lastHub;
    }

    public int pendingQuick() {
        return queue().length();
    }

    /** Brza beleška: ide u red, šalje se odmah ako je PC dostupan. */
    public void addQuickNote(final String text) {
        worker.post(new Runnable() {
            @Override
            public void run() {
                JSONArray q = queue();
                q.put(text);
                sp.edit().putString(P_QUEUE, q.toString()).apply();
                flushQueue();
                loadNoteNow();
                hubAt = 0;
            }
        });
    }

    public void loadNote() {
        worker.post(new Runnable() {
            @Override
            public void run() {
                loadNoteNow();
            }
        });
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
                hubAt = 0;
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
            if (System.currentTimeMillis() - hubAt > HUB_MS) {
                hubAt = System.currentTimeMillis();
                flushQueue();
                fetchHub();
            }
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
                hubAt = 0;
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

    private JSONArray queue() {
        try {
            return new JSONArray(sp.getString(P_QUEUE, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private void flushQueue() {
        if (host == null) return;
        JSONArray q = queue();
        if (q.length() == 0) return;
        JSONArray left = new JSONArray();
        for (int i = 0; i < q.length(); i++) {
            String t = q.optString(i);
            try {
                JSONObject b = new JSONObject();
                b.put("text", t);
                JSONObject r = new JSONObject(http("POST", "/api/notes/quick", b.toString()));
                if (!r.optBoolean("ok", false)) left.put(t);
            } catch (Exception e) {
                left.put(t);
            }
        }
        sp.edit().putString(P_QUEUE, left.toString()).apply();
        Log.i(TAG, "quick notes sent=" + (q.length() - left.length()) + " left=" + left.length());
    }

    private void fetchHub() {
        try {
            String body = http("GET", "/api/hub");
            final Hub h = new Hub(new JSONObject(body));
            // keširaj samo vreme + vault (ne mejl) za prikaz posle restarta
            JSONObject j = new JSONObject(body);
            j.remove("mail");
            sp.edit().putString(P_HUB, j.toString()).apply();
            main.post(new Runnable() {
                @Override
                public void run() {
                    lastHub = h;
                    if (listener != null) listener.onHub(h);
                }
            });
        } catch (Exception e) {
            Log.i(TAG, "hub: " + e);
        }
    }

    private void loadNoteNow() {
        JSONObject j = null;
        if (host != null) {
            try {
                j = new JSONObject(http("GET", "/api/notes/today"));
            } catch (Exception e) {
                Log.i(TAG, "note: " + e);
            }
        }
        final Note n = new Note(j, queue().length());
        main.post(new Runnable() {
            @Override
            public void run() {
                if (listener != null) listener.onNote(n);
            }
        });
    }

    private String http(String method, String path) throws Exception {
        return http(method, path, null);
    }

    private String http(String method, String path, String body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL("http://" + host + ":" + port + path).openConnection();
        try {
            c.setConnectTimeout(1500);
            c.setReadTimeout(2500);
            c.setUseCaches(false);
            c.setRequestProperty("Connection", "close");
            c.setRequestMethod(method);
            if ("POST".equals(method)) {
                byte[] data = body == null ? new byte[0] : body.getBytes("UTF-8");
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                c.setFixedLengthStreamingMode(data.length);
                OutputStream o = c.getOutputStream();
                o.write(data);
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
