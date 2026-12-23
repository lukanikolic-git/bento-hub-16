package io.github.bentohub.audio;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.wifi.WifiManager;
import android.os.Environment;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.PowerManager;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import io.github.bentohub.R;
import io.github.bentohub.util.Compat;
import io.github.bentohub.util.Lang;

/**
 * Zvuk sa samog tableta (radi i kad je PC ugašen; izlaz 3,5 mm / zvučnik tableta):
 * A) lokalna muzika (/sdcard/Music/Bento), B) HTTP radio, C) ambijent (AudioTrack), D) sleep tajmer sa fade-out-om.
 * Jedan MediaPlayer; WifiLock + PARTIAL_WAKE_LOCK samo dok nešto svira.
 */
public final class TabAudio implements MediaPlayer.OnPreparedListener, MediaPlayer.OnCompletionListener,
        MediaPlayer.OnErrorListener {
    public static final int SRC_NONE = 0, SRC_LOCAL = 1, SRC_RADIO = 2;
    private static final String TAG = "BentoHub";
    private static final String[] EXT = {".mp3", ".m4a", ".aac", ".ogg", ".wav", ".flac"};

    public interface Listener {
        void onTabAudio();
    }

    public static final class Station {
        /** Display name (the custom stream's name follows the app language, see relabel()). */
        public String name;
        /** Genre in Serbian (radio.json "genre") and in English ("genre_en", optional). */
        public final String genre, genreEn;
        final String[] urls;
        int alt;
        /** true kad nijedan URL ne radi u ovoj sesiji (lista ga prikazuje prigušeno, next() ga preskače). */
        public boolean dead;

        Station(String n, String[] u, String g, String gEn) {
            name = n;
            urls = u;
            genre = g;
            genreEn = gEn;
        }

        /** Genre in the app language. */
        public String genre() {
            return Lang.serbian() || genreEn == null || genreEn.length() == 0 ? genre : genreEn;
        }
    }

    private static final String CUSTOM = "custom";

    private static TabAudio inst;
    private final Context app;
    private final SharedPreferences sp;
    private final Handler h = new Handler(Looper.getMainLooper());
    private final AmbientSynth ambient = new AmbientSynth();
    private AlarmTone tone;
    private final List<Station> stations = new ArrayList<Station>();
    private final Random rnd = new Random();
    private List<File> tracks = new ArrayList<File>();
    private Listener listener;
    private MediaPlayer mp;
    private WifiManager.WifiLock wifiLock;
    private PowerManager.WakeLock wakeLock;
    private int src = SRC_NONE, idx = -1, radioIdx = -1;
    private boolean playing, preparing, shuffle;
    /** Playback error as a string resource id (0 = none), so it follows a language change. */
    private int error;
    private long sleepEnd;
    private float fade = 1f;

    private final Runnable sleepTick = new Runnable() {
        @Override
        public void run() {
            long left = sleepEnd - System.currentTimeMillis();
            if (sleepEnd == 0) return;
            if (left <= 0) {
                Log.i(TAG, "sleep timer: stop");
                sleepEnd = 0;
                stopAll();
                setFade(1f);
                notifyL();
                return;
            }
            setFade(left < 60000 ? left / 60000f : 1f);
            notifyL();
            h.postDelayed(this, 1000);
        }
    };

    public static synchronized TabAudio get(Context c) {
        if (inst == null) inst = new TabAudio(c.getApplicationContext());
        return inst;
    }

    /**
     * Amlogic tablet (AmSuperPlayer) ume da blokira setDataSource/release i po 20+ s na nekim stanicama.
     * Zato ti pozivi idu na posebnu nit; glavna (UI) nit nikad ne čeka plejer. Povratni pozivi stižu na
     * glavnu nit (MediaPlayer se pravi na njoj), a zastareli plejeri se prepoznaju poređenjem sa {@code mp}.
     */
    private final Handler mpH;

    private TabAudio(Context c) {
        Lang.ensure(c);
        HandlerThread t = new HandlerThread("bento-mp");
        t.start();
        mpH = new Handler(t.getLooper());
        app = c;
        tone = new AlarmTone(c);
        sp = c.getSharedPreferences("bento", Context.MODE_PRIVATE);
        shuffle = sp.getBoolean("tab_shuffle", false);
        loadStations();
        ambient.rain = sp.getFloat("amb_rain", 0f);
        ambient.brown = sp.getFloat("amb_brown", 0f);
        ambient.wind = sp.getFloat("amb_wind", 0f);
        rescan();
    }

    public void setListener(Listener l) {
        listener = l;
    }

    private void notifyL() {
        if (listener != null) listener.onTabAudio();
    }

    // ------------------------------------------------------------ biblioteka / stanice
    public File musicDir() {
        String custom = sp.getString("tab_music_dir", null);
        if (custom != null && custom.length() > 1) return new File(custom);
        return new File(Environment.getExternalStorageDirectory(), "Music/Bento");
    }

    public void rescan() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<File> out = new ArrayList<File>();
                File d = musicDir();
                if (Compat.hasStorage(app)) { // API 23+: bez dozvole se memorija ne dira (traži je ekran AUDIO)
                    if (!d.isDirectory()) d.mkdirs();
                    walk(d, out, 0);
                }
                Collections.sort(out, new Comparator<File>() {
                    @Override
                    public int compare(File a, File b) {
                        return a.getName().compareToIgnoreCase(b.getName());
                    }
                });
                h.post(new Runnable() {
                    @Override
                    public void run() {
                        tracks = out;
                        Log.i(TAG, "tab music: " + out.size() + " u " + musicDir());
                        notifyL();
                    }
                });
            }
        }, "bento-scan").start();
    }

    private static void walk(File d, List<File> out, int depth) {
        File[] fs = d.listFiles();
        if (fs == null || depth > 4) return;
        for (File f : fs) {
            if (f.isDirectory()) walk(f, out, depth + 1);
            else {
                String n = f.getName().toLowerCase();
                for (String e : EXT) {
                    if (n.endsWith(e)) {
                        out.add(f);
                        break;
                    }
                }
            }
            if (out.size() > 2000) return;
        }
    }

    private void loadStations() {
        stations.clear();
        try {
            InputStream in = app.getAssets().open("radio.json");
            byte[] b = new byte[in.available()];
            int r = in.read(b);
            in.close();
            JSONArray a = new JSONArray(new String(b, 0, Math.max(r, 0), "UTF-8"));
            for (int i = 0; i < a.length(); i++) {
                JSONObject o = a.getJSONObject(i);
                JSONArray ua = o.optJSONArray("urls");
                String[] u;
                if (ua != null) {
                    u = new String[ua.length()];
                    for (int j = 0; j < u.length; j++) u[j] = ua.getString(j);
                } else u = new String[]{o.getString("url")};
                stations.add(new Station(o.getString("name"), u, o.optString("genre", ""), o.optString("genre_en", "")));
            }
        } catch (Exception e) {
            Log.w(TAG, "radio.json: " + e);
        }
        String cu = sp.getString("radio_custom", null);
        if (cu != null && cu.startsWith("http")) stations.add(new Station(Lang.s(R.string.my_stream), new String[]{cu}, CUSTOM, CUSTOM));
    }

    /** App language changed: rename the custom stream (station indices stay the same). */
    public void relabel() {
        for (Station s : stations) if (CUSTOM.equals(s.genre)) s.name = Lang.s(R.string.my_stream);
    }

    public void setCustomStream(String url) {
        sp.edit().putString("radio_custom", url).apply();
        loadStations();
        notifyL();
    }

    public void setMusicDir(String dir) {
        sp.edit().putString("tab_music_dir", dir).apply();
        rescan();
    }

    public List<File> tracks() {
        return tracks;
    }

    public List<Station> stations() {
        return stations;
    }

    // ------------------------------------------------------------ reprodukcija
    public void playLocal(int i) {
        if (tracks.isEmpty()) return;
        idx = (i % tracks.size() + tracks.size()) % tracks.size();
        src = SRC_LOCAL;
        start(tracks.get(idx).getAbsolutePath());
    }

    public void playRadio(int i) {
        if (i < 0 || i >= stations.size()) return;
        Station st = stations.get(i);
        if (st.dead) {
            st.dead = false;
            st.alt = 0;
        }
        radioIdx = i;
        src = SRC_RADIO;
        start(st.urls[st.alt]);
    }

    private final Runnable prepTimeout = new Runnable() {
        @Override
        public void run() {
            if (preparing && mp != null) onError(mp, -110, 0);
        }
    };

    private int nextAlive(int from, int dir) {
        int n = stations.size();
        for (int k = 1; k <= n; k++) {
            int j = ((from + dir * k) % n + n) % n;
            if (!stations.get(j).dead) return j;
        }
        return Math.max(0, from);
    }

    private void start(String dataSource) {
        release();
        error = 0;
        final MediaPlayer n = new MediaPlayer();
        n.setAudioStreamType(AudioManager.STREAM_MUSIC);
        n.setOnPreparedListener(this);
        n.setOnCompletionListener(this);
        n.setOnErrorListener(this);
        mp = n;
        preparing = true;
        h.removeCallbacks(prepTimeout);
        h.postDelayed(prepTimeout, 15000);
        acquire();
        Log.i(TAG, "tab play src=" + src + " " + (src == SRC_RADIO ? stations.get(radioIdx).name : tracks.get(idx).getName()));
        final String ds = dataSource;
        mpH.post(new Runnable() {
            @Override
            public void run() {
                try {
                    n.setDataSource(ds);
                    n.prepareAsync();
                } catch (final Exception e) {
                    h.post(new Runnable() {
                        @Override
                        public void run() {
                            if (mp != n) return;
                            error = R.string.err_cannot_open_source;
                            Log.w(TAG, "tab play: " + e);
                            release();
                            notifyL();
                        }
                    });
                }
            }
        });
        notifyL();
    }

    @Override
    public void onPrepared(MediaPlayer m) {
        if (m != mp) return; // zastareo plejer (korisnik je u međuvremenu promenio stanicu)
        preparing = false;
        h.removeCallbacks(prepTimeout);
        if (src == SRC_RADIO && radioIdx >= 0) Log.i(TAG, "radio ok " + stations.get(radioIdx).name + " alt=" + stations.get(radioIdx).alt);
        m.setVolume(fade, fade);
        m.start();
        playing = true;
        Log.i(TAG, "tab prepared, svira");
        notifyL();
    }

    @Override
    public void onCompletion(MediaPlayer m) {
        if (m != mp) return;
        if (src == SRC_LOCAL) next();
        else {
            playing = false;
            releaseLocks();
            notifyL();
        }
    }

    @Override
    public boolean onError(MediaPlayer m, int what, int extra) {
        if (m != mp) return true;
        Log.w(TAG, "MediaPlayer greška " + what + "/" + extra);
        h.removeCallbacks(prepTimeout);
        if (src == SRC_RADIO && radioIdx >= 0) {
            Station st = stations.get(radioIdx);
            if (st.alt + 1 < st.urls.length) {
                st.alt++;
                Log.i(TAG, "radio rezervni URL " + st.name + " alt=" + st.alt);
                start(st.urls[st.alt]);
                return true;
            }
            st.dead = true;
            st.alt = 0;
            Log.w(TAG, "radio dead " + st.name);
            if (alarm) { // budilnik ne sme da ćuti: rezerva je ugrađeni ton (radi bez interneta i PC-a)
                Log.i(TAG, "budilnik: stanica ne radi, palim ton");
                playing = preparing = false;
                release();
                src = SRC_NONE;
                raise(android.media.AudioManager.STREAM_MUSIC);
                tone.master = fade;
                tone.start(0, 0);
                notifyL();
                return true;
            }
        }
        error = src == SRC_RADIO ? R.string.err_station_down : R.string.err_file_unplayable;
        playing = preparing = false;
        release();
        notifyL();
        return true;
    }

    public void toggle() {
        if (tone.isRunning()) { // plej/pauza dok zvoni ton = ugasi budilnik
            dismissAlarm();
            return;
        }
        if (mp == null) {
            if (src == SRC_RADIO && radioIdx >= 0) playRadio(radioIdx);
            else if (!tracks.isEmpty()) playLocal(Math.max(idx, 0));
            else if (!stations.isEmpty()) playRadio(0);
            return;
        }
        if (preparing) return;
        if (playing) {
            stopAlarm();
            mp.pause();
            playing = false;
            releaseLocks();
        } else {
            mp.start();
            playing = true;
            acquire();
        }
        notifyL();
    }

    public void next() {
        if (src == SRC_RADIO) playRadio(nextAlive(radioIdx, 1));
        else if (!tracks.isEmpty()) playLocal(shuffle ? rnd.nextInt(tracks.size()) : idx + 1);
    }

    public void prev() {
        if (src == SRC_RADIO) playRadio(nextAlive(radioIdx, -1));
        else if (!tracks.isEmpty()) {
            if (mp != null && playing && mp.getCurrentPosition() > 4000) mp.seekTo(0);
            else playLocal(idx - 1);
        }
    }

    public void seekFraction(float f) {
        if (mp != null && src == SRC_LOCAL && !preparing && mp.getDuration() > 0) mp.seekTo((int) (mp.getDuration() * f));
    }

    public float progress() {
        if (mp == null || src != SRC_LOCAL || preparing) return -1f;
        int d = mp.getDuration();
        return d > 0 ? mp.getCurrentPosition() / (float) d : -1f;
    }

    public void toggleShuffle() {
        shuffle = !shuffle;
        sp.edit().putBoolean("tab_shuffle", shuffle).apply();
        notifyL();
    }

    public void stopAll() {
        tone.stop(); // pre stopAlarm(): inače bi setFade(1) na trenutak pojačao ton
        stopAlarm();
        release();
        src = SRC_NONE;
        ambient.stop();
        notifyL();
    }

    private void release() {
        if (mp != null) {
            final MediaPlayer old = mp;
            mp = null;
            mpH.post(new Runnable() { // može da traje (Amlogic), zato ne na UI niti
                @Override
                public void run() {
                    try {
                        old.release();
                    } catch (RuntimeException ignored) {
                    }
                }
            });
        }
        playing = preparing = false;
        releaseLocks();
    }

    // ------------------------------------------------------------ ambijent
    public AmbientSynth ambient() {
        return ambient;
    }

    public void setAmbient(float rain, float brown, float wind) {
        ambient.rain = rain;
        ambient.brown = brown;
        ambient.wind = wind;
        sp.edit().putFloat("amb_rain", rain).putFloat("amb_brown", brown).putFloat("amb_wind", wind).apply();
        if (ambient.audible() && !ambient.isRunning()) ambient.start();
        else if (!ambient.audible()) ambient.stop();
        notifyL();
    }

    public void ambientOff() {
        ambient.stop();
        notifyL();
    }

    public void ambientOn() {
        if (!ambient.audible()) setAmbient(0.6f, 0f, 0f);
        else ambient.start();
        notifyL();
    }

    // ------------------------------------------------------------ budilnik
    private boolean alarm;
    private long alarmStart;
    private static final long ALARM_RAMP_MS = 90000, ALARM_MAX_MS = 60 * 60000L;

    /** Postepeno pojačavanje 25 % → 100 % za 90 s (v0.8.1; 8 % se na tabletu nije čulo) (jedan Runnable na 3 s, bez alokacija). */
    private final Runnable alarmTick = new Runnable() {
        @Override
        public void run() {
            if (!alarm) return;
            long t = System.currentTimeMillis() - alarmStart;
            if (t >= ALARM_MAX_MS) {
                Log.i(TAG, "budilnik: automatski stop posle 60 min");
                dismissAlarm();
                return;
            }
            float f = Math.min(1f, 0.25f + 0.75f * t / ALARM_RAMP_MS);
            setFade(f);
            h.postDelayed(this, f < 1f ? 3000 : 60000);
        }
    };

    private boolean raiseOk = true;

    /** Jačina toka (muzika ili alarm) na bar 60 % — samo za pravo buđenje, test je ne dira. */
    private void raise(int stream) {
        if (!raiseOk) return;
        try {
            android.media.AudioManager am = (android.media.AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
            int want = (int) Math.ceil(am.getStreamMaxVolume(stream) * 0.6f);
            if (am.getStreamVolume(stream) < want) am.setStreamVolume(stream, want, 0);
        } catch (Exception ignored) {
        }
    }

    /**
     * station ≥ 0 = radio stanica, -1 = kiša (ambijent), ≤ -10 = ugrađeni ton (AlarmClock.TONE_BASE).
     * Jačina sistema se podiže na bar 60 %; zvuk raste 8 % → 100 % za 2 min.
     */
    public void startAlarm(int station, boolean raiseVolume) {
        stopAll();
        ambient.stop();
        raiseOk = raiseVolume;
        alarm = true;
        // test (raiseVolume = false): odmah puna jačina aplikacije, sistemsku jačinu ne dira
        alarmStart = System.currentTimeMillis() - (raiseVolume ? 0 : ALARM_RAMP_MS);
        setFade(raiseVolume ? 0.25f : 1f);
        if (io.github.bentohub.sys.AlarmClock.isTone(station)) {
            raise(android.media.AudioManager.STREAM_MUSIC);
            tone.start(io.github.bentohub.sys.AlarmClock.toneIdx(station), 0);
        } else if (station >= 0 && station < stations.size()) {
            raise(android.media.AudioManager.STREAM_MUSIC);
            playRadio(station);
        } else {
            raise(android.media.AudioManager.STREAM_MUSIC);
            setAmbient(0.6f, 0.15f, 0f);
        }
        h.removeCallbacks(alarmTick);
        h.post(alarmTick);
        Log.i(TAG, "budilnik: start " + (io.github.bentohub.sys.AlarmClock.isTone(station)
                ? AlarmTone.IDS[io.github.bentohub.sys.AlarmClock.toneIdx(station)]
                : (station >= 0 && station < stations.size() ? stations.get(station).name : "kiša")));
    }

    /** Da li budilnik trenutno zvoni (bilo kojim izvorom). */
    public boolean ringing() {
        return alarm || tone.isRunning();
    }

    /** Ugasi budilnik: tišina (ton, radio i kiša). */
    public void dismissAlarm() {
        boolean was = ringing();
        stopAll();
        ambientOff();
        if (was) Log.i(TAG, "budilnik ugašen");
        notifyL();
    }

    /** Odloži 9 min: tišina sada, novo buđenje preko AlarmManager-a. */
    public void snoozeAlarm() {
        dismissAlarm();
        io.github.bentohub.sys.AlarmClock.snooze(app);
    }

    /** Proba tona iz Podešavanja (4 s, trenutna jačina muzike; ne menja jačinu). Vraća false ako je jačina 0. */
    public boolean previewTone(int idx) {
        if (alarm) return true;
        tone.master = 1f;
        tone.start(idx, 4000);
        try {
            android.media.AudioManager am = (android.media.AudioManager) app.getSystemService(Context.AUDIO_SERVICE);
            return am.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) > 0;
        } catch (RuntimeException e) {
            return true;
        }
    }

    public void stopAlarm() {
        if (!alarm) return;
        alarm = false;
        h.removeCallbacks(alarmTick);
        setFade(1f);
    }

    public boolean alarmActive() {
        return alarm;
    }

    // ------------------------------------------------------------ sleep tajmer
    public void sleep(int minutes) {
        h.removeCallbacks(sleepTick);
        setFade(1f);
        sleepEnd = minutes <= 0 ? 0 : System.currentTimeMillis() + minutes * 60000L;
        if (sleepEnd > 0) h.post(sleepTick);
        notifyL();
    }

    public long sleepLeftMs() {
        return sleepEnd == 0 ? 0 : Math.max(0, sleepEnd - System.currentTimeMillis());
    }

    private void setFade(float f) {
        fade = f;
        if (mp != null && !preparing) {
            try {
                mp.setVolume(f, f);
            } catch (IllegalStateException ignored) {
            }
        }
        ambient.master = f;
        if (tone != null) tone.master = f;
    }

    // ------------------------------------------------------------ stanje za UI
    public int source() {
        return src;
    }

    public boolean isPlaying() {
        return playing || preparing;
    }

    public boolean isPreparing() {
        return preparing;
    }

    public boolean isShuffle() {
        return shuffle;
    }

    /** Last playback error in the app language, or null. */
    public String error() {
        return error != 0 ? Lang.s(error) : null;
    }

    public String title() {
        if (src == SRC_RADIO && radioIdx >= 0) return stations.get(radioIdx).name;
        if (src == SRC_LOCAL && idx >= 0 && idx < tracks.size()) {
            String n = tracks.get(idx).getName();
            int d = n.lastIndexOf('.');
            return d > 0 ? n.substring(0, d) : n;
        }
        if (ambient.isRunning()) return Lang.s(R.string.ambient);
        return Lang.s(R.string.tablet_nothing_playing);
    }

    public String subtitle() {
        if (error != 0) return Lang.s(error);
        if (preparing) return Lang.s(R.string.loading);
        if (src == SRC_RADIO && radioIdx >= 0) return "Radio · " + stations.get(radioIdx).genre();
        if (src == SRC_LOCAL) return Lang.s(R.string.tablet) + " · " + (idx + 1) + " / " + tracks.size()
                + (shuffle ? " · " + Lang.s(R.string.shuffled) : "");
        if (ambient.isRunning()) return Lang.s(R.string.ambient_mix);
        // prazno stanje: bez „0 pesama" — ponudi ono što zaista postoji
        if (tracks.isEmpty()) // ime stanice koja će zasvirati na ▶ (bez uputstva)
            return stations.isEmpty() ? "Radio" : "Radio · " + stations.get(radioIdx >= 0 && radioIdx < stations.size() ? radioIdx : 0).name;
        return Lang.q(R.plurals.n_songs, tracks.size()) + " · " + Lang.q(R.plurals.n_stations, stations.size());
    }

    // ------------------------------------------------------------ lockovi (samo dok svira)
    private void acquire() {
        try {
            if (wakeLock == null) {
                PowerManager pm = (PowerManager) app.getSystemService(Context.POWER_SERVICE);
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "bento:audio");
                wakeLock.setReferenceCounted(false);
            }
            wakeLock.acquire();
            if (src == SRC_RADIO) {
                if (wifiLock == null) {
                    WifiManager wm = (WifiManager) app.getSystemService(Context.WIFI_SERVICE);
                    wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL, "bento:radio");
                    wifiLock.setReferenceCounted(false);
                }
                wifiLock.acquire();
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "lock: " + e);
        }
    }

    private void releaseLocks() {
        try {
            if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
            if (wifiLock != null && wifiLock.isHeld()) wifiLock.release();
        } catch (RuntimeException ignored) {
        }
    }
}
