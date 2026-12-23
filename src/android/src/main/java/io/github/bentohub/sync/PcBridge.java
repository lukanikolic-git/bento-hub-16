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
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URLEncoder;
import java.util.UUID;

import io.github.bentohub.R;
import io.github.bentohub.util.Lang;
import io.github.bentohub.weather.WeatherStore;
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
    private static final String P_QUEUE = "quick_queue", P_HUB = "hub_cache", P_OUTBOX = "outbox";
    private static final String P_TASKS = "tasks_cache", P_MAIL = "mail_cache";

    public interface Listener {
        void onBridge(Status s);

        void onHub(Hub h);

        void onNote(Note n);

        void onTasks(JSONArray tasks, boolean online);

        void onMail(JSONObject mail, boolean online);

        void onMusicList(JSONObject lib);

        void onDownload(String rel, int pct, boolean done, boolean failed);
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
        public final String mailTop, mailStatus;
        /** Stable mail status code from BentoBridge ("not_configured", "connecting", "ok", "auth_failed", "error"). */
        public final String mailCode, mailErrorType;
        public final boolean vaultOk, noteExists;
        public final String noteFile, preview, taskTop, nextTime, nextText;
        public final int tasksOpen, tasksTotal, quickCount;
        /** Rokovi (zadaci sa datumom iz celog vault-a), FOKUS minuti za 7 dana, kalendar danas. */
        public final String[] dlDate, dlText;
        public final int[] focusWeek = new int[7];
        public final boolean calConfigured;
        public final String calStatus;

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
            String top = mailOk ? m.optString("top", null) : null;
            mailTop = top == null || "null".equals(top) ? null : top;
            mailStatus = m != null ? m.optString("status", "") : "";
            mailCode = m != null ? m.optString("code", "") : "";
            mailErrorType = m != null ? m.optString("error_type", "") : "";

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
            nextTime = nx != null ? nextLabel(nx) : null;
            String nt = nx != null ? nx.optString("text", "") : null;
            nextText = nt != null && nt.length() == 0 && nx.has("date") ? Lang.s(R.string.event_untitled) : nt;
            quickCount = vaultOk ? v.optInt("quick_count", 0) : 0;

            JSONArray dl = j.optJSONArray("deadlines");
            int n = dl != null ? Math.min(dl.length(), 8) : 0;
            dlDate = new String[n];
            dlText = new String[n];
            for (int i = 0; i < n; i++) {
                JSONObject o = dl.optJSONObject(i);
                dlDate[i] = o != null ? o.optString("date", "") : "";
                dlText[i] = o != null ? o.optString("text", "") : "";
            }
            JSONArray fw = j.optJSONArray("focus_week");
            for (int i = 0; fw != null && i < 7 && i < fw.length(); i++) focusWeek[i] = fw.optInt(i, 0);
            JSONObject cal = j.optJSONObject("calendar");
            calConfigured = cal != null && cal.optBoolean("configured", false);
            calStatus = cal != null ? cal.optString("status", "") : "";
        }
    }

    /**
     * "Next" time label in the app language. Calendar events carry "date" (YYYY-MM-DD), "clock" (HH:MM) and
     * "all_day"; vault items and older bridges only send a ready "time" label.
     */
    static String nextLabel(JSONObject nx) {
        String time = nx.optString("time", null);
        String date = nx.optString("date", "");
        if (date.length() < 10) return time;
        try {
            java.util.Calendar now = io.github.bentohub.ui.TimeFmt.now(), d = (java.util.Calendar) now.clone();
            d.set(Integer.parseInt(date.substring(0, 4)), Integer.parseInt(date.substring(5, 7)) - 1,
                    Integer.parseInt(date.substring(8, 10)), 12, 0, 0);
            now.set(java.util.Calendar.HOUR_OF_DAY, 12);
            now.set(java.util.Calendar.MINUTE, 0);
            now.set(java.util.Calendar.SECOND, 0);
            int days = Math.round((d.getTimeInMillis() - now.getTimeInMillis()) / 86400000f);
            String day = days <= 0 ? "" : (days == 1 ? Lang.s(R.string.due_tomorrow)
                    : Lang.a(R.array.days_short)[d.get(java.util.Calendar.DAY_OF_WEEK) - 1]);
            if (nx.optBoolean("all_day", false)) return day.length() > 0 ? day : Lang.s(R.string.due_today);
            String clock = nx.optString("clock", "");
            return day.length() > 0 ? day + " " + clock : clock;
        } catch (RuntimeException e) {
            return time;
        }
    }

    /** Današnja dnevna beleška (za BELEŠKE tab). */
    public static final class Note {
        public final boolean ok, exists;
        public final String file, text, error;
        /** Stable error code from BentoBridge (e.g. "vault_not_found"); empty for older bridges. */
        public final String errorCode;
        public final String[] quick;
        public final int pending;

        Note(JSONObject j, int pending) {
            ok = j != null && j.optBoolean("ok", false);
            exists = ok && j.optBoolean("exists", false);
            file = ok ? j.optString("file", "") : "";
            text = ok ? j.optString("text", "") : "";
            error = j != null ? j.optString("error", null) : Lang.s(R.string.pc_not_connected);
            errorCode = j != null ? j.optString("code", "") : "";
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
        public final boolean hasMedia, playing, muted, smtc, localPc;
        public final int volume, posMs, durMs, pcCpu, pcRam;
        public final float memMb;

        Status(int state, String host, String pcName, String title, String artist, String source,
               boolean hasMedia, boolean playing, int volume, boolean muted, boolean smtc) {
            this(state, host, pcName, title, artist, source, hasMedia, playing, volume, muted, smtc,
                    false, 0, 0, -1, -1, -1f);
        }

        Status(int state, String host, String pcName, String title, String artist, String source,
               boolean hasMedia, boolean playing, int volume, boolean muted, boolean smtc,
               boolean localPc, int posMs, int durMs, int pcCpu, int pcRam, float memMb) {
            this.localPc = localPc;
            this.posMs = posMs;
            this.durMs = durMs;
            this.pcCpu = pcCpu;
            this.pcRam = pcRam;
            this.memMb = memMb;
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
    private long lastOnlineAt = System.currentTimeMillis();
    private boolean forceDirect;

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
        Lang.ensure(c); // status texts may be built before the activity (BridgeConfigReceiver)
        app = c;
        sp = c.getSharedPreferences("bento", Context.MODE_PRIVATE);
        host = sp.getString(P_HOST, null);
        port = sp.getInt(P_PORT, DEFAULT_PORT);
        try {
            String cached = sp.getString(P_HUB, null);
            if (cached != null) lastHub = new Hub(new JSONObject(cached));
        } catch (Exception ignored) {
        }
        WeatherStore.load(c);
        migrateQueue();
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
        return outbox().length();
    }

    /** Brza beleška: ide u Outbox, šalje se odmah ako je PC dostupan. */
    public void addQuickNote(final String text) {
        JSONObject b = new JSONObject();
        try {
            b.put("text", text);
        } catch (Exception ignored) {
        }
        enqueue("/api/notes/quick", b, true);
    }

    /**
     * Outbox: izmene za vault/Gmail sa UUID-om (idempotentno na PC-u). Čuva se u prefs dok PC nije dostupan.
     */
    public void enqueue(final String path, final JSONObject body, final boolean reloadNote) {
        worker.post(new Runnable() {
            @Override
            public void run() {
                try {
                    if (!body.has("uuid")) body.put("uuid", UUID.randomUUID().toString());
                    JSONObject op = new JSONObject();
                    op.put("path", path);
                    op.put("body", body);
                    JSONArray q = outbox();
                    q.put(op);
                    sp.edit().putString(P_OUTBOX, q.toString()).apply();
                } catch (Exception e) {
                    Log.w(TAG, "outbox: " + e);
                }
                flushQueue();
                if (reloadNote) loadNoteNow();
                hubAt = 0;
            }
        });
    }

    public void loadTasks() {
        worker.post(new Runnable() {
            @Override
            public void run() {
                JSONArray t = null;
                boolean on = false;
                if (host != null) {
                    try {
                        JSONObject j = new JSONObject(http("GET", "/api/tasks"));
                        t = j.optJSONArray("tasks");
                        if (t != null) {
                            sp.edit().putString(P_TASKS, t.toString()).apply();
                            on = true;
                        }
                    } catch (Exception e) {
                        Log.i(TAG, "tasks: " + e);
                    }
                }
                if (t == null) t = cachedArray(P_TASKS);
                final JSONArray out = t;
                final boolean online = on;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (listener != null) listener.onTasks(out, online);
                    }
                });
            }
        });
    }

    public void loadMail() {
        worker.post(new Runnable() {
            @Override
            public void run() {
                JSONObject m = null;
                boolean on = false;
                if (host != null) {
                    try {
                        m = new JSONObject(http("GET", "/api/mail"));
                        sp.edit().putString(P_MAIL, m.toString()).apply();
                        on = true;
                    } catch (Exception e) {
                        Log.i(TAG, "mail: " + e);
                    }
                }
                if (m == null) {
                    try {
                        m = new JSONObject(sp.getString(P_MAIL, "{}"));
                    } catch (Exception e) {
                        m = new JSONObject();
                    }
                }
                final JSONObject out = m;
                final boolean online = on;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (listener != null) listener.onMail(out, online);
                    }
                });
            }
        });
    }

    public void loadMusicList() {
        worker.post(new Runnable() {
            @Override
            public void run() {
                JSONObject j = null;
                if (host != null) {
                    try {
                        j = new JSONObject(http("GET", "/api/music/list"));
                    } catch (Exception e) {
                        Log.i(TAG, "music list: " + e);
                    }
                }
                final JSONObject out = j != null ? j : new JSONObject();
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (listener != null) listener.onMusicList(out);
                    }
                });
            }
        });
    }

    /** "Keširaj za offline": preuzima pesmu sa PC-a u dir na tabletu (pozadinska nit). */
    public void download(final String rel, final File dir) {
        worker.post(new Runnable() {
            @Override
            public void run() {
                boolean ok = false;
                File tmp = null;
                try {
                    if (host == null) throw new Exception("PC offline");
                    String name = rel.substring(rel.lastIndexOf('/') + 1).replaceAll("[\\\\:*?\"<>|]", "_");
                    if (!dir.isDirectory() && !dir.mkdirs()) throw new Exception("nema foldera " + dir);
                    File dst = new File(dir, name);
                    tmp = new File(dir, name + ".part");
                    HttpURLConnection c = (HttpURLConnection) new URL("http://" + host + ":" + port
                            + "/api/music/file?path=" + URLEncoder.encode(rel, "UTF-8")).openConnection();
                    c.setConnectTimeout(3000);
                    c.setReadTimeout(15000);
                    if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
                    int total = c.getContentLength(), got = 0, lastPct = -1;
                    InputStream in = c.getInputStream();
                    FileOutputStream out = new FileOutputStream(tmp);
                    byte[] buf = new byte[16384];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        got += n;
                        int pct = total > 0 ? (int) (got * 100L / total) : 0;
                        if (pct >= lastPct + 10) {
                            lastPct = pct;
                            dl(rel, pct, false, false);
                        }
                    }
                    out.close();
                    in.close();
                    c.disconnect();
                    ok = tmp.renameTo(dst);
                    Log.i(TAG, "keširano: " + dst + " (" + got / 1024 + " KB)");
                } catch (Exception e) {
                    Log.w(TAG, "download: " + e);
                    if (tmp != null) tmp.delete();
                }
                dl(rel, 100, ok, !ok);
            }
        });
    }

    private void dl(final String rel, final int pct, final boolean done, final boolean failed) {
        main.post(new Runnable() {
            @Override
            public void run() {
                if (listener != null) listener.onDownload(rel, pct, done, failed);
            }
        });
    }

    public void seek(int ms) {
        postJson("/api/seek", "{\"ms\":" + Math.max(0, ms) + "}");
    }

    public void ytPlay(String q) {
        try {
            JSONObject b = new JSONObject();
            b.put("q", q);
            postJson("/api/yt/play", b.toString());
        } catch (Exception ignored) {
        }
    }

    public void pcPlay(JSONArray paths, int start) {
        try {
            JSONObject b = new JSONObject();
            b.put("paths", paths);
            b.put("start", start);
            postJson("/api/pc/play", b.toString());
        } catch (Exception ignored) {
        }
    }

    public void pcDeck(String action) {
        post("/api/pcdeck/" + action);
    }

    /** Za test: odmah probaj direktno vreme (bez čekanja 30 min). */
    public void forceDirectWeather() {
        forceDirect = true;
        worker.removeCallbacks(poll);
        if (running) worker.post(poll);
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
            case ONLINE: return Lang.s(R.string.pc_badge_online);
            case SEARCHING: return Lang.s(R.string.pc_badge_searching);
            default: return Lang.s(R.string.pc_badge_offline);
        }
    }

    /**
     * Mail status as a sentence in the app language. BentoBridge sends a stable code ("code"); older bridges
     * only send the human-readable "status" text, which is shown as is.
     */
    public static String mailStatusText(String code, String legacy, String errorType) {
        if ("not_configured".equals(code)) return Lang.s(R.string.mail_not_configured);
        if ("connecting".equals(code)) return Lang.s(R.string.connecting);
        if ("auth_failed".equals(code)) return Lang.s(R.string.mail_auth_failed);
        if ("error".equals(code)) return Lang.f(R.string.mail_error, errorType != null && errorType.length() > 0 ? errorType : "?");
        if ("ok".equals(code)) return "OK";
        return legacy != null ? legacy : "";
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
        postJson(path, null);
    }

    private void postJson(final String path, final String body) {
        worker.post(new Runnable() {
            @Override
            public void run() {
                if (host == null) return;
                try {
                    String r = http("POST", path, body);
                    if (r.contains("\"media\"")) publish(parse(r));
                    fails = 0;
                } catch (Exception e) {
                    Log.w(TAG, "POST " + path + " failed: " + e);
                }
            }
        });
    }

    // ------------------------------------------------------------ worker

    private void maybeDirectWeather() {
        io.github.bentohub.weather.Forecast f = WeatherStore.current();
        boolean stale = f == null || f.ageMin() < 0 || f.ageMin() > 25;
        if (forceDirect || (System.currentTimeMillis() - lastOnlineAt > WeatherStore.DIRECT_AFTER_MS && stale)) {
            forceDirect = false;
            if (WeatherStore.fetchDirect(app)) {
                final Hub h = lastHub;
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (listener != null && h != null) listener.onHub(h);
                        else if (listener != null) listener.onBridge(last);
                    }
                });
            }
        }
    }

    private long tick() {
        if (host == null || state0() != ONLINE) maybeDirectWeather();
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
            lastOnlineAt = System.currentTimeMillis();
            if (outbox().length() > 0) flushQueue();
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

    private int state0() {
        return last.state;
    }

    private JSONArray outbox() {
        try {
            return new JSONArray(sp.getString(P_OUTBOX, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    private JSONArray cachedArray(String key) {
        try {
            return new JSONArray(sp.getString(key, "[]"));
        } catch (Exception e) {
            return new JSONArray();
        }
    }

    /** Stari red brzih beleški (v0.3) -> Outbox. */
    private void migrateQueue() {
        try {
            JSONArray old = new JSONArray(sp.getString(P_QUEUE, "[]"));
            if (old.length() == 0) return;
            JSONArray q = outbox();
            for (int i = 0; i < old.length(); i++) {
                JSONObject b = new JSONObject();
                b.put("text", old.optString(i));
                b.put("uuid", UUID.randomUUID().toString());
                JSONObject op = new JSONObject();
                op.put("path", "/api/notes/quick");
                op.put("body", b);
                q.put(op);
            }
            sp.edit().putString(P_OUTBOX, q.toString()).remove(P_QUEUE).apply();
        } catch (Exception ignored) {
        }
    }

    private void flushQueue() {
        if (host == null) return;
        JSONArray q = outbox();
        if (q.length() == 0) return;
        JSONArray left = new JSONArray();
        int sent = 0;
        for (int i = 0; i < q.length(); i++) {
            JSONObject op = q.optJSONObject(i);
            if (op == null) continue;
            try {
                JSONObject r = new JSONObject(http("POST", op.getString("path"), op.getJSONObject("body").toString()));
                if (r.optBoolean("ok", false)) sent++;
                else {
                    // trajna greška (npr. zadatak izmenjen na PC-u) - ne vraćaj u red beskonačno
                    Log.w(TAG, "outbox odbijeno " + op.optString("path") + ": " + r.optString("message"));
                }
            } catch (Exception e) {
                left.put(op);
            }
        }
        sp.edit().putString(P_OUTBOX, left.toString()).apply();
        Log.i(TAG, "outbox poslato=" + sent + " preostalo=" + left.length());
    }

    private void fetchHub() {
        try {
            String body = http("GET", "/api/hub");
            final Hub h = new Hub(new JSONObject(body));
            WeatherStore.fromBridge(app, new JSONObject(body).optJSONObject("weather"));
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
        final Note n = new Note(j, outbox().length());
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
        JSONObject pc = j.optJSONObject("pc");
        boolean has = m != null && m.optBoolean("has", false);
        return new Status(ONLINE, host, j.optString("name", "PC"),
                has ? m.optString("title", "") : null,
                has ? m.optString("artist", "") : null,
                has ? m.optString("source", "") : null,
                has, has && m.optBoolean("playing", false),
                j.optInt("volume", -1), j.optBoolean("muted", false),
                caps != null && caps.optBoolean("smtc", false),
                has && m.optBoolean("local", false), has ? m.optInt("pos_ms", 0) : 0, has ? m.optInt("dur_ms", 0) : 0,
                pc != null ? pc.optInt("cpu", -1) : -1, pc != null ? pc.optInt("ram", -1) : -1,
                (float) j.optDouble("mem_mb", -1));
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
