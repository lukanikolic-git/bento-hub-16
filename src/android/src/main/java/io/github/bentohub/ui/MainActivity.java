package io.github.bentohub.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

import io.github.bentohub.BuildConfig;
import io.github.bentohub.R;
import io.github.bentohub.audio.AudioDeviceHook;
import io.github.bentohub.audio.AudioDeviceHooks;
import io.github.bentohub.audio.TabAudio;
import io.github.bentohub.data.FocusTimer;
import io.github.bentohub.data.Prefs;
import io.github.bentohub.sync.PcBridge;
import io.github.bentohub.sys.AlarmClock;
import io.github.bentohub.sys.AlarmReceiver;
import io.github.bentohub.sys.BatteryMonitor;
import io.github.bentohub.sys.ConnectivityMonitor;
import io.github.bentohub.sys.IdleWatcher;
import io.github.bentohub.sys.NightController;
import io.github.bentohub.sys.PixelShifter;
import io.github.bentohub.sys.SystemBar;
import io.github.bentohub.util.Compat;
import io.github.bentohub.util.Lang;
import io.github.bentohub.views.BackgroundView;

public class MainActivity extends Activity implements TopBar.Listener, HubScreen.Actions, FocusScreen.Listener,
        SettingsScreen.Listener, BatteryMonitor.Listener, ConnectivityMonitor.Listener, IdleWatcher.Callback,
        PcBridge.Listener, TabAudio.Listener, NightController.Listener, AudioDeviceHook.Listener {

    public static final String TAG = "BentoHub";
    public static final int HUB = 0, TASKS = 1, NOTES = 2, AUDIO = 3, FOCUS = 4, SETTINGS = 5;
    private static final String[] SCREEN_KEYS = {"hub", "tasks", "notes", "audio", "focus", "settings"};

    private final Handler h = new Handler();
    private Prefs prefs;
    private Palette pal;

    private BackgroundView bg;
    private LinearLayout shell;
    private TopBar top;
    private TextView warnStrip;
    private final View[] screens = new View[6];
    /** Ono što je zaista u kontejneru: ekran ili (telefon, Ui.compact) ScrollView oko njega. */
    private final View[] hosts = new View[6];
    private static final int REQ_STORAGE = 41;
    private HubScreen hub;
    private TasksScreen tasks;
    private NotesScreen notes;
    private AudioScreen audio;
    private FocusScreen focus;
    private SettingsScreen settings;
    private AudioBar audioBar;
    private BriefingView briefing;
    private NightClockView nightClock;
    private int current = HUB;
    private boolean clockShown, briefingShown;

    private BatteryMonitor battery;
    private ConnectivityMonitor conn;
    private PixelShifter shifter;
    private IdleWatcher idle;
    private PcBridge bridge;
    private TabAudio tab;
    private NightController night;
    private AudioDeviceHook btHook;
    private boolean warnedHot, resumed, btWasPlaying;
    private int lastBridgeState = -1;

    private final BroadcastReceiver timeRx = new BroadcastReceiver() {
        @Override
        public void onReceive(Context c, Intent i) {
            onMinute();
        }
    };

    private final Runnable secondTick = new Runnable() {
        @Override
        public void run() {
            onSecond();
        }
    };

    private final Runnable heapLog = new Runnable() {
        @Override
        public void run() {
            logHeap("periodic");
            h.postDelayed(this, 5 * 60 * 1000L);
        }
    };

    private final Runnable lowProfile = new Runnable() {
        @Override
        public void run() {
            applySystemUi();
        }
    };

    private final Runnable idleTyping = new Runnable() {
        @Override
        public void run() {
            idle.poke();
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Lang.apply(this); // app language (Settings: Auto / English / Srpski) before any text is built
        prefs = new Prefs(this);
        Ui.init(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        Compat.showWhenLocked(this); // API 27+: iste osobine preko Activity metoda
        applyKeepOn();
        battery = new BatteryMonitor(this);
        conn = new ConnectivityMonitor(this);
        shifter = new PixelShifter(h);
        idle = new IdleWatcher(h, this);
        bridge = PcBridge.get(this);
        bridge.setListener(this);
        tab = TabAudio.get(this);
        tab.setListener(this);
        AlarmClock.schedule(this);
        night = new NightController(this, this);
        // v0.9.1: noćni režim podrazumevano automatski — sa senzorom svetla po svetlu u sobi,
        // bez senzora po zalasku sunca. Jednom se primeni i na postojeću instalaciju.
        android.content.SharedPreferences bsp = getSharedPreferences("bento", MODE_PRIVATE);
        if (!bsp.getBoolean("night_auto_v091", false)) {
            prefs.setNightMode(night.hasLightSensor() ? NightController.AUTO_LIGHT : NightController.AUTO_SUNSET);
            bsp.edit().putBoolean("night_auto_v091", true).apply();
            Log.i(TAG, "noćni režim → " + NightController.label(prefs.nightMode()));
        }
        night.setMode(prefs.nightMode(), prefs.night());
        btHook = AudioDeviceHooks.create();
        getWindow().getDecorView().setOnSystemUiVisibilityChangeListener(new View.OnSystemUiVisibilityChangeListener() {
            @Override
            public void onSystemUiVisibilityChange(int vis) {
                if ((vis & View.SYSTEM_UI_FLAG_LOW_PROFILE) == 0) {
                    h.removeCallbacks(lowProfile);
                    h.postDelayed(lowProfile, 3000);
                }
            }
        });
        buildUi();
        handleIntent(getIntent());
        Log.i(TAG, "start v" + BuildConfig.VERSION + " " + BuildConfig.FLAVOR + " lang=" + Lang.current() + " sdk=" + Build.VERSION.SDK_INT + " model="
                + Build.MODEL + " display=" + Ui.screenW + "x" + Ui.screenH + " dpi=" + Ui.densityDpi + " light="
                + night.hasLightSensor());
        logHeap("onCreate");
    }

    // ---------------------------------------------------------------- UI

    /** Samo za snimke ekrana (test skripta): light | dark | night | mocha | alabaster | graphite. Nikad se ne upisuje u prefs. */
    private String previewMode;

    private Palette choosePalette() {
        boolean n = prefs.night();
        int hour = TimeFmt.now().get(java.util.Calendar.HOUR_OF_DAY);
        if ("light".equals(previewMode)) return Palette.liquidLight();
        if ("dark".equals(previewMode)) return Palette.liquidDark(false);
        if ("night".equals(previewMode)) return Palette.nightAmber();
        if ("rustic".equals(previewMode) || "mocha".equals(previewMode)) return Palette.mocha(false);
        if ("alabaster".equals(previewMode)) return Palette.bentoAlabaster();
        if ("graphite".equals(previewMode)) return Palette.bentoGraphite(false);
        if ("tokyo".equals(previewMode)) return Palette.tokyoNight(false);
        return Palette.select(prefs.theme(), prefs.appearance(), n, prefs.amberClock(), hour);
    }

    /** Iz Podešavanja: odmah prikaži čuvar ekrana (dodir ga gasi). */
    public void showScreensaverNow() {
        show(HUB);
        showNightClock();
    }

    /** Noć po suncu iz prognoze (keš); bez prognoze 21:00–07:00. */
    private boolean isNightTime() {
        java.util.Calendar c = TimeFmt.now();
        int now = c.get(java.util.Calendar.HOUR_OF_DAY) * 60 + c.get(java.util.Calendar.MINUTE);
        int rise = 7 * 60, set = 21 * 60;
        io.github.bentohub.weather.Forecast f = io.github.bentohub.weather.WeatherStore.current();
        if (f != null && f.sunrise != null && f.sunrise.length() >= 5 && f.sunset != null && f.sunset.length() >= 5) {
            try {
                rise = Integer.parseInt(f.sunrise.substring(0, 2)) * 60 + Integer.parseInt(f.sunrise.substring(3, 5));
                set = Integer.parseInt(f.sunset.substring(0, 2)) * 60 + Integer.parseInt(f.sunset.substring(3, 5)) + 30;
            } catch (NumberFormatException ignored) {
            }
        }
        return now >= set || now < rise;
    }

    /** Ćilibar na crnom (spavaća soba) noću; inače čuvar ekrana u stilu teme. */
    private boolean amberSaver() {
        if ("night".equals(previewMode)) return true;
        if (previewMode != null) return false;
        // noću (ručni/auto noćni režim ili po zalasku sunca) u spavaćoj sobi: ćilibar, bez plave i bele svetlosti
        return pal != null && (pal.night || isNightTime()) && prefs.amberClock();
    }

    /** Tema ili izgled su promenjeni u Podešavanjima: nova paleta, isti podaci. */
    public void onAppearanceChanged() {
        buildUi();
        show(SETTINGS);
    }

    /** Settings: language changed ("auto" | "en" | "sr") — apply the locale and rebuild the UI. */
    public void onLanguageChanged(String choice) {
        Lang.setChoice(this, choice);
        tab.relabel();
        Log.i(TAG, "language → " + choice + " (" + Lang.current() + ")");
        onAppearanceChanged();
    }

    /** Samo za snimke: font bez upisa u prefs (inter | manrope | jetbrains). */
    private String previewFont;

    /**
     * Stari UI se odbacuje: zaustavi sve što ga posle zamene i dalje drži živim (aurora invalidate petlja,
     * animatori, odložena potvrda u ZADACIMA). Fokus se rešava posle setContentView (releaseFocus).
     */
    private void releaseUi() {
        if (uiRoot == null) return;
        bg.setAnimating(false);
        top.release();
        if (screenAnim != null) {
            screenAnim.animate().cancel();
            screenAnim = null;
        }
        if (clockIn != null) clockIn.cancel();
        if (clockOut != null) clockOut.cancel();
        clockIn = clockOut = null;
        if (current == TASKS) tasks.onHide(); // kao pri napuštanju ekrana: Handler ZADATAKA ne drži staro stablo 5 s
    }

    /**
     * Android 4.1: ViewRootImpl.mOldFocusedView i InputMethodManager.mServedView i dalje pokazuju na poslednji
     * fokusirani View (npr. EditText beleške) iz STAROG stabla, pa ceo stari UI ostaje u memoriji. Kratko
     * fokusiranje novog korena (i odmah skidanje fokusa) prepiše te reference; vidljivo stanje ostaje isto (bez fokusa).
     */
    private static void releaseFocus(FrameLayout root) {
        root.setFocusableInTouchMode(true);
        root.requestFocus();
        root.clearFocus();
        root.setFocusable(false);
    }

    private void buildUi() {
        boolean rebuild = uiRoot != null;
        if (notes != null) notes.hideKeyboard();
        releaseUi();
        pal = choosePalette();
        Ui.setFont(this, previewFont != null ? previewFont : prefs.font());
        Ui.tiling = pal.tiling;
        FrameLayout root = new FrameLayout(this) {
            @Override
            protected void onSizeChanged(int w, int h, int ow, int oh) {
                super.onSizeChanged(w, h, ow, oh);
                if (Ui.setSize(w, h)) {
                    Log.i(TAG, "stvarni prostor " + w + "x" + h + ", gradim ponovo");
                    post(new Runnable() {
                        @Override
                        public void run() {
                            buildUi();
                        }
                    });
                }
            }
        };
        bg = new BackgroundView(this);
        bg.setPalette(pal);
        bg.setAnimating(resumed && !clockShown);
        root.addView(bg, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        shell = Ui.col(this);
        top = new TopBar(this, pal, this);
        shell.addView(top, Ui.lp(Ui.MATCH, Ui.s(62)));

        warnStrip = Ui.text(this, "", 14, pal.warn, Ui.BOLD);
        warnStrip.setBackground(Ui.round(Ui.alpha(pal.warn, 0x1E), Ui.alpha(pal.warn, 0x70), 12));
        warnStrip.setPadding(Ui.s(16), Ui.s(8), Ui.s(16), Ui.s(8));
        warnStrip.setVisibility(View.GONE);
        shell.addView(warnStrip, Ui.lpm(Ui.MATCH, Ui.WRAP, Ui.s(16), Ui.s(8), Ui.s(16), 0));

        FrameLayout content = new FrameLayout(this);
        hub = new HubScreen(this, pal, this);
        tasks = new TasksScreen(this, pal, bridge);
        notes = new NotesScreen(this, pal, bridge, idleTyping);
        audio = new AudioScreen(this, pal, bridge, idleTyping);
        audio.setModeListener(new AudioScreen.ModeListener() {
            @Override
            public void onAudioMode(boolean tabMode) {
                audioBar.setMode(tabMode);
            }
        });
        focus = new FocusScreen(this, pal, this);
        settings = new SettingsScreen(this, pal, prefs, night, this);
        screens[HUB] = hub;
        screens[TASKS] = tasks;
        screens[NOTES] = notes;
        screens[AUDIO] = audio;
        screens[FOCUS] = focus;
        screens[SETTINGS] = settings;
        Ui.flip(focus);
        Ui.flip(notes);
        Ui.flip(settings);
        for (int i = 0; i < screens.length; i++) {
            // Telefon (Ui.compact): ekran u ScrollView-u (fillViewport) — kad sve stane, raspored je isti kao na
            // tabletu; kad ne stane, kartice zadrže prirodnu visinu i ekran se skroluje. ZADACI imaju svoje liste.
            View host = screens[i];
            if (Ui.compact && i != TASKS) {
                android.widget.ScrollView sv = new android.widget.ScrollView(this);
                sv.setFillViewport(true);
                sv.setVerticalScrollBarEnabled(false);
                sv.addView(host, new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
                host = sv;
            }
            hosts[i] = host;
            content.addView(host, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        }
        briefing = new BriefingView(this, pal, new Runnable() {
            @Override
            public void run() {
                dismissBriefing();
            }
        }, new Runnable() {
            @Override
            public void run() {
                Log.i(TAG, "budilnik: dodir Odloži");
                tab.snoozeAlarm();
                dismissBriefing();
            }
        }, new Runnable() {
            @Override
            public void run() { // „Ugasi": tišina, pa isti prozor pokazuje pregled dana
                Log.i(TAG, "budilnik: dodir Ugasi");
                tab.dismissAlarm();
                briefing.update();
                scheduleBriefAuto();
            }
        });
        briefing.setVisibility(briefingShown ? View.VISIBLE : View.GONE);
        content.addView(briefing, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        shell.addView(content, Ui.lpw(Ui.MATCH, 0, 1f));

        audioBar = new AudioBar(this, pal, bridge, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                show(AUDIO);
            }
        });
        audioBar.setOnModeToggle(new Runnable() {
            @Override
            public void run() {
                boolean t = !audio.isTabMode();
                audio.setMode(t, false);
                audioBar.setMode(t);
            }
        });
        // Bento: tanji dok (60 + margine ≤ visina iz v0.5.1)
        shell.addView(audioBar, Ui.lpm(Ui.MATCH, Ui.s(pal.bento ? 56 : 72), Ui.gutter(), 0, Ui.gutter(), Ui.gutter()));
        root.addView(shell, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        uiRoot = root;
        makeNightClock();
        nightClock.setVisibility(clockShown ? View.VISIBLE : View.GONE);
        getWindow().setFormat(android.graphics.PixelFormat.RGBA_8888); // 32-bitna površina: glatki prelazi bez traka
        setContentView(root);
        if (rebuild) releaseFocus(root);

        shifter.attach(shell);
        applyBrightness();
        show(current);
        onBattery(battery);
        onConnectivity(conn);
        lastBridgeState = -1; // posle rotacije/noći ponovo napuni HUB, zadatke i belešku
        onBridge(PcBridge.status());
        onAudioDevice(btHook.connected(), false);
    }

    @Override
    public void onConfigurationChanged(android.content.res.Configuration cfg) {
        super.onConfigurationChanged(cfg);
        Lang.apply(this); // the system resets the resources' locale on every configuration change
        boolean was = Ui.portrait;
        int w = Ui.screenW;
        Ui.init(this);
        if (was != Ui.portrait || w != Ui.screenW) {
            Log.i(TAG, "rotacija " + (Ui.portrait ? "uspravno " : "horizontalno ") + Ui.screenW + "x" + Ui.screenH);
            buildUi();
        }
    }

    /** Dok budilnik zvoni: ekran budilnika je sam (bez gornje trake i doka, da se ništa ne dodirne slučajno). */
    private boolean ringingUi;

    private void ringingChrome(boolean on) {
        ringingUi = on;
        top.setVisibility(on ? View.GONE : View.VISIBLE);
        audioBar.setVisibility(on || current == AUDIO ? View.GONE : View.VISIBLE);
    }

    private static final android.view.animation.DecelerateInterpolator DECEL = new android.view.animation.DecelerateInterpolator(1.6f);
    /** Ekran sa poslednjim Tokyo prelazom (da se animacija otkaže pri ponovnoj izgradnji UI-a). */
    private View screenAnim;
    /** Pojavljivanje/nestajanje čuvara ekrana (otkazuju se pri ponovnoj izgradnji UI-a). */
    private ObjectAnimator clockIn, clockOut;

    public void show(int s) {
        if (s < 0 || s >= screens.length) s = HUB;
        if (current == TASKS && s != TASKS) tasks.onHide();
        int prev = current;
        current = s;
        for (int i = 0; i < screens.length; i++) {
            int vis = i == s ? View.VISIBLE : View.GONE;
            screens[i].setVisibility(vis);
            if (hosts[i] != screens[i]) hosts[i].setVisibility(vis);
        }
        if (pal.tiling && prev != s && prev >= 0 && prev < screens.length) { // Hyprland: radni prostor klizne + pojavi se
            View v = screens[s];
            screenAnim = v;
            v.animate().cancel();
            v.setAlpha(0f);
            v.setTranslationX((s > prev ? 1 : -1) * Ui.s(48));
            v.animate().alpha(1f).translationX(0f).setDuration(220).setInterpolator(DECEL).withLayer().start();
        }
        top.setActive(s);
        if (s == SETTINGS) settings.refresh(battery, conn);
        else settings.hideKeyboard();
        if (s == FOCUS) focus.update();
        if (s == NOTES) bridge.loadNote();
        else notes.hideKeyboard();
        if (s == TASKS) {
            bridge.loadTasks();
            bridge.loadMail();
        }
        if (s == AUDIO) audio.setTab();
        else audio.hideKeyboard();
        briefing.setVisibility(briefingShown && s == HUB ? View.VISIBLE : View.GONE);
        audioBar.setVisibility(s == AUDIO ? View.GONE : View.VISIBLE); // AUDIO ima pun plejer; dok bi bio duplikat
        idle.poke();
        Log.i(TAG, "screen=" + SCREEN_KEYS[s]);
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        if (prefs.get(Prefs.HIDE_BAR) && !barHiddenOnce) { // posle restarta tableta traka se vraća: sakrij ponovo
            barHiddenOnce = true;
            applySystemBar(true, false);
        }
        battery.register(this);
        conn.register(this);
        bridge.start();
        btHook.start(this, this);
        night.start();
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(timeRx, f);
        onMinute();
        shifter.setEnabled(prefs.get(Prefs.PIXEL_SHIFT));
        idle.poke();
        applySystemUi();
        ensureTicking();
        maybeBriefing();
        bg.setAnimating(!clockShown);
        h.removeCallbacks(heapLog);
        h.postDelayed(heapLog, 5 * 60 * 1000L);
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        bg.setAnimating(false);
        battery.unregister(this);
        conn.unregister(this);
        bridge.stop();
        btHook.stop(this);
        night.stop();
        try {
            unregisterReceiver(timeRx);
        } catch (IllegalArgumentException ignored) {
        }
        shifter.stop();
        idle.stop();
        h.removeCallbacks(secondTick);
        h.removeCallbacks(heapLog);
        h.removeCallbacks(lowProfile);
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        handleIntent(i);
    }

    /** Test/automatizacija (adb am start ... --es/--ez). */
    private void handleIntent(Intent i) {
        if (i == null) return;
        if (i.hasExtra("preview_font")) { // snimci ekrana: font bez upisa u SharedPreferences
            String pf = i.getStringExtra("preview_font");
            previewFont = pf == null || pf.length() == 0 || "off".equals(pf) ? null : pf;
            if (!i.hasExtra("preview_mode")) buildUi();
        }
        if (i.hasExtra("preview_mode")) { // snimci ekrana: bez upisa u SharedPreferences
            String pm = i.getStringExtra("preview_mode");
            previewMode = pm == null || pm.length() == 0 || "off".equals(pm) ? null : pm;
            buildUi();
            if ("night".equals(previewMode)) showNightClock();
        }
        if (i.hasExtra("night")) {
            boolean n = i.getBooleanExtra("night", false);
            if (n != prefs.night()) {
                prefs.set(Prefs.NIGHT, n);
                buildUi();
            }
        }
        if (i.getBooleanExtra("focusReset", false)) {
            FocusTimer.reset();
            ensureTicking();
        }
        if (i.getBooleanExtra("focus", false)) {
            FocusTimer.start();
            ensureTicking();
        }
        String s = i.getStringExtra("screen");
        if (s != null) {
            if (s.startsWith("audio_")) {
                boolean t = "audio_tab".equals(s);
                audio.setMode(t, false);
                audioBar.setMode(t);
                s = "audio";
            }
            for (int k = 0; k < SCREEN_KEYS.length; k++) if (SCREEN_KEYS[k].equalsIgnoreCase(s)) show(k);
        }
        if (i.hasExtra("nightclock")) {
            if (i.getBooleanExtra("nightclock", false)) showNightClock();
            else hideNightClock(false);
        }
        if (i.getBooleanExtra("alarm", false)) { // radio budilnik (AlarmReceiver ili test)
            AlarmReceiver.cancelNotice(this); // Android 10+: obaveštenje je otvorilo ekran, više nije potrebno
            hideNightClock(false);
            int src = i.hasExtra("alarm_src") ? i.getIntExtra("alarm_src", AlarmClock.TONE_BASE) : AlarmClock.source(this);
            boolean test = i.getBooleanExtra("alarmTest", false) || i.hasExtra("alarm_src");
            // Android 10+: isto buđenje može da stigne dvaput (startActivity + obaveštenje) — ne kreći ispočetka
            if (test || !tab.ringing()) tab.startAlarm(src, !i.getBooleanExtra("alarmTest", false)); // test ne dira jačinu
            audioBar.setMode(true);
            briefingShown = true;
            briefing.update();
            show(HUB);
            ringingChrome(tab.ringing());
            ensureTicking();
        }
        if (i.getBooleanExtra("alarm_stop", false)) { // test: ugasi budilnik kao dugme „Ugasi"
            tab.dismissAlarm(); // bez upisa u prefs (dismissBriefing bi upisao brief_date)
            briefingShown = false;
            briefing.setVisibility(View.GONE);
        }
        if (i.hasExtra("tone_preview")) tab.previewTone(i.getIntExtra("tone_preview", 0)); // test: proba tona
        if (i.hasExtra("briefing")) {
            if (i.getBooleanExtra("briefing", false)) {
                briefingShown = true;
                briefing.update();
                show(HUB);
            } else if (briefingShown) {
                briefingShown = false;
                briefing.setVisibility(View.GONE);
            }
        }
        String tp = i.getStringExtra("tabplay");
        if (tp != null) {
            if ("ambient".equals(tp)) tab.setAmbient(0.5f, 0.3f, 0.2f);
            else if (tp.startsWith("radio:")) tab.playRadio(parseInt(tp.substring(6)));
            else if ("local".equals(tp)) tab.playLocal(0);
            else if ("stop".equals(tp)) tab.stopAll();
            ensureTicking();
        }
        if (i.getBooleanExtra("weatherDirect", false)) bridge.forceDirectWeather();
        String q = i.getStringExtra("quick");
        if (q != null && q.length() > 0) bridge.addQuickNote(q);
        if (i.getBooleanExtra("heap", false)) { // test: prvo GC (Dalvik ga ne radi za dumpsys), pa log
            System.gc();
            Runtime.getRuntime().gc();
            logHeap("intent");
        }
        String bh = i.getStringExtra("bridge");
        if (bh != null && bh.length() >= 7) bridge.setHost(bh, i.getIntExtra("bridgePort", PcBridge.DEFAULT_PORT));
    }

    /**
     * Lokalna muzika: API 23+ traži dozvolu za memoriju tek kad je korisnik zatraži (lista „Muzika" ili
     * „Keš sa PC-a"). Vraća true ako je pristup već dozvoljen.
     */
    public boolean ensureStorage() {
        if (Compat.hasStorage(this)) return true;
        Compat.requestStorage(this, REQ_STORAGE);
        return false;
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        if (code != REQ_STORAGE) return;
        boolean ok = results != null && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED;
        Log.i(TAG, "dozvola za memoriju: " + ok);
        if (ok) tab.rescan();
        if (audio != null) audio.setTab();
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s.trim());
        } catch (RuntimeException e) {
            return 0;
        }
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        idle.poke();
        maybeBriefing();
    }

    @Override
    public void onBackPressed() {
        if (clockShown) {
            hideNightClock(true);
            return;
        }
        if (briefingShown) {
            dismissBriefing();
            return;
        }
        if (current != HUB) {
            show(HUB);
            return;
        }
        if (prefs.get(Prefs.KIOSK)) return;
        super.onBackPressed();
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) applySystemUi();
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        Log.w(TAG, "onLowMemory");
        logHeap("lowMemory");
    }

    // ---------------------------------------------------------------- vreme / tik

    private void onMinute() {
        applyBrightness(); // svetlina po senzoru (ako postoji) prati sobu svakog minuta
        hub.updateClock();
        bg.refresh();
        if (clockShown) nightClock.update();
        maybeBriefing();
    }

    private boolean needsTick() {
        return FocusTimer.isRunning() || tab.isPlaying() || tab.sleepLeftMs() > 0;
    }

    private void ensureTicking() {
        h.removeCallbacks(secondTick);
        if (needsTick() && resumed) h.post(secondTick);
        hub.updateFocus();
        focus.update();
    }

    private void onSecond() {
        boolean done = FocusTimer.checkFinished();
        if (FocusTimer.isRunning() || done) {
            hub.updateFocus();
            if (current == FOCUS || done) focus.update();
        }
        if (done) {
            Log.i(TAG, "focus finished");
            beep();
            logFocusBlock();
            show(FOCUS);
        }
        if (current == AUDIO) audio.tick();
        if (needsTick()) h.postDelayed(secondTick, 1000 - (SystemClock.uptimeMillis() % 1000));
    }

    /** Završen FOKUS blok -> Outbox -> "- [f] 25m — zadatak (HH:MM)" u Obsidianu. */
    private void logFocusBlock() {
        try {
            JSONObject b = new JSONObject();
            b.put("minutes", FocusTimer.minutes());
            b.put("task", FocusTimer.task != null ? FocusTimer.task : getString(R.string.focus_default_task));
            b.put("at", TimeFmt.hhmm(TimeFmt.now()));
            bridge.enqueue("/api/focus/log", b, false);
        } catch (Exception e) {
            Log.w(TAG, "focus log: " + e);
        }
    }

    private void beep() {
        try {
            final ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_MUSIC, 90); // v0.8.1: jačina alarma na tabletu je nečujna
            tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 700);
            h.postDelayed(new Runnable() {
                @Override
                public void run() {
                    tg.release();
                }
            }, 1500);
        } catch (RuntimeException e) {
            Log.w(TAG, "tone failed: " + e);
        }
    }

    // ---------------------------------------------------------------- jutarnji brifing

    private void maybeBriefing() {
        if (briefingShown || clockShown || current != HUB || hub == null) return;
        Calendar c = TimeFmt.now();
        int hr = c.get(Calendar.HOUR_OF_DAY);
        if (hr < 6 || hr >= 11) return; // pre datuma: poziva se na svaki dodir i svakog minuta
        String today = TimeFmt.isoDate(c);
        if (today.equals(getSharedPreferences("bento", MODE_PRIVATE).getString("brief_date", ""))) return;
        briefingShown = true;
        briefing.update();
        briefing.setVisibility(View.VISIBLE);
        scheduleBriefAuto();
        Log.i(TAG, "jutarnji brifing");
    }

    /** Pregled dana sam nestaje posle 60 s (niko možda ne stoji ispred tableta); nikad dok budilnik zvoni. */
    private final Runnable briefAuto = new Runnable() {
        @Override
        public void run() {
            if (briefingShown && !tab.ringing()) {
                Log.i(TAG, "pregled dana: auto-zatvaranje");
                dismissBriefing();
            }
        }
    };

    private void scheduleBriefAuto() {
        h.removeCallbacks(briefAuto);
        h.postDelayed(briefAuto, 60000);
    }

    private void dismissBriefing() {
        h.removeCallbacks(briefAuto);
        if (tab.ringing()) tab.dismissAlarm(); // „Ugasi budilnik"
        briefingShown = false;
        briefing.setVisibility(View.GONE);
        getSharedPreferences("bento", MODE_PRIVATE).edit().putString("brief_date", TimeFmt.isoDate(TimeFmt.now())).apply();
    }

    // ---------------------------------------------------------------- noć

    private FrameLayout uiRoot;
    private boolean barHiddenOnce;

    /** Čuvar ekrana se pravi ponovo kad se promeni stil (ćilibar noću / tema danju); deli bitmap-e pozadine. */
    private void makeNightClock() {
        boolean amber = amberSaver();
        if (nightClock != null && nightClock.getParent() == uiRoot && nightClock.isAmber() == amber) return;
        if (nightClock != null && nightClock.getParent() == uiRoot) uiRoot.removeView(nightClock);
        nightClock = new NightClockView(this, pal, amber);
        nightClock.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                hideNightClock(true);
            }
        });
        nightClock.setVisibility(View.GONE);
        uiRoot.addView(nightClock, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
    }

    private void showNightClock() {
        if (clockShown) return;
        makeNightClock();
        clockShown = true;
        bg.setAnimating(false); // čuvar ekrana: pozadina miruje
        nightClock.update();
        nightClock.setAlpha(0f);
        nightClock.setVisibility(View.VISIBLE);
        ObjectAnimator a = ObjectAnimator.ofFloat(nightClock, "alpha", 0f, 1f);
        a.setDuration(1200);
        a.start();
        clockIn = a;
        notes.hideKeyboard();
        applyBrightness();
        Log.i(TAG, "noćni sat");
    }

    private void hideNightClock(boolean peek) {
        if (!clockShown) return;
        clockShown = false;
        bg.setAnimating(resumed);
        ObjectAnimator a = ObjectAnimator.ofFloat(nightClock, "alpha", 1f, 0f);
        clockOut = a;
        a.setDuration(peek ? 300 : 900);
        a.addListener(new AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(Animator animation) {
                if (!clockShown) nightClock.setVisibility(View.GONE);
            }
        });
        a.start();
        applyBrightness();
        idle.poke();
    }

    @Override
    public void onAutoNight(boolean n) {
        if (n) {
            showNightClock();
            if (!prefs.night()) {
                prefs.set(Prefs.NIGHT, true);
                buildUi();
            }
        } else {
            if (prefs.night()) {
                prefs.set(Prefs.NIGHT, false);
                buildUi();
            }
            hideNightClock(false);
        }
    }

    @Override
    public void onNightMode(int mode) {
        prefs.setNightMode(mode);
        night.setMode(mode, prefs.night());
        if (mode == NightController.MANUAL) hideNightClock(false);
        settings.refresh(battery, conn);
    }

    // ---------------------------------------------------------------- sistem

    private void applySystemUi() {
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LOW_PROFILE);
    }

    private void applyKeepOn() {
        if (prefs.get(Prefs.KEEP_ON)) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    private void applyBrightness() {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        float br = clockShown ? (amberSaver() ? 0.08f : 0.35f)
                : (pal != null && pal.night ? 0.2f : sensorBrightness());
        if (br == lp.screenBrightness) return; // poziva se i svakog minuta: bez nepotrebnog setAttributes
        lp.screenBrightness = br;
        getWindow().setAttributes(lp);
    }

    /**
     * Svetlina po senzoru (samo uređaji sa senzorom svetla, režim „Auto: svetlo"): mračna soba → prigušeno,
     * dnevno svetlo → sistemska svetlina. Stepenasto (bez treperenja); bez senzora = sistemska svetlina.
     */
    private float sensorBrightness() {
        float lx = night != null && night.mode() == NightController.AUTO_LIGHT ? night.lux() : -1f;
        if (lx < 0) return WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        if (lx < 5) return 0.15f;
        if (lx < 40) return 0.35f;
        if (lx < 250) return 0.6f;
        return WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
    }

    private void setKiosk(boolean on) {
        try {
            getPackageManager().setComponentEnabledSetting(
                    new ComponentName(getPackageName(), getPackageName() + ".HomeAlias"),
                    on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP);
            Toast.makeText(this, on ? R.string.kiosk_on : R.string.kiosk_off, Toast.LENGTH_LONG).show();
        } catch (RuntimeException e) {
            Log.w(TAG, "kiosk toggle failed: " + e);
        }
    }

    private void logHeap(String why) {
        Runtime rt = Runtime.getRuntime();
        long used = rt.totalMemory() - rt.freeMemory();
        Log.i(TAG, "heap[" + why + "] used=" + (used / 1024) + "KB total=" + (rt.totalMemory() / 1024) + "KB max="
                + (rt.maxMemory() / (1024 * 1024)) + "MB");
    }

    // ---------------------------------------------------------------- listeneri

    @Override
    public void onTab(int screen) {
        show(screen);
    }

    @Override
    public void onNightToggle() {
        if (prefs.nightMode() != NightController.MANUAL) {
            prefs.setNightMode(NightController.MANUAL);
            night.setMode(NightController.MANUAL, prefs.night());
        }
        hideNightClock(false);
        prefs.set(Prefs.NIGHT, !prefs.night());
        buildUi();
    }

    @Override
    public void onSettings() {
        show(current == SETTINGS ? HUB : SETTINGS);
    }

    @Override
    public void openNotes() {
        show(NOTES);
    }

    @Override
    public void startFocus() {
        if (!FocusTimer.isRunning()) FocusTimer.start();
        ensureTicking();
        show(FOCUS);
    }

    @Override
    public void onFocusChanged() {
        ensureTicking();
    }

    @Override
    public void onSetting(String key, boolean value) {
        prefs.set(key, value);
        if (Prefs.PIXEL_SHIFT.equals(key)) shifter.setEnabled(value);
        else if (Prefs.KEEP_ON.equals(key)) applyKeepOn();
        else if (Prefs.KIOSK.equals(key)) setKiosk(value);
        else if (Prefs.HIDE_BAR.equals(key)) applySystemBar(value, true);
    }

    /** Pun ekran: sakrij/vrati Android sistemsku traku (root). Bez root-a vrati prekidač i objasni. */
    private void applySystemBar(final boolean hide, final boolean userAction) {
        SystemBar.Result r = new SystemBar.Result() {
            @Override
            public void done(boolean ok, String message) {
                if (!ok && hide) {
                    prefs.set(Prefs.HIDE_BAR, false);
                    if (userAction && current == SETTINGS) onAppearanceChanged();
                }
                if (userAction) android.widget.Toast.makeText(MainActivity.this, message, android.widget.Toast.LENGTH_LONG).show();
            }
        };
        if (hide) SystemBar.hide(r);
        else SystemBar.show(r);
    }

    @Override
    public void onBackToHub() {
        show(HUB);
    }

    @Override
    public void onBattery(BatteryMonitor b) {
        if (top == null) return;
        top.setBattery(b);
        if (b.hot()) {
            warnStrip.setText(getString(R.string.battery_hot_warning, String.valueOf(Math.round(b.tempC * 10) / 10f)));
            warnStrip.setVisibility(View.VISIBLE);
            if (!warnedHot) {
                warnedHot = true;
                Log.w(TAG, "battery hot " + b.tempC + "C");
            }
        } else {
            warnStrip.setVisibility(View.GONE);
            if (!Float.isNaN(b.tempC) && b.tempC < BatteryMonitor.WARN_C - 2f) warnedHot = false;
        }
        if (current == SETTINGS) settings.refresh(b, conn);
    }

    @Override
    public void onConnectivity(ConnectivityMonitor m) {
        if (top == null) return;
        top.setConnectivity(m);
        if (current == SETTINGS) settings.refresh(battery, m);
    }

    @Override
    public void onBridge(PcBridge.Status s) {
        if (top == null) return;
        top.setBridge(s);
        audioBar.set(s);
        audio.set(s);
        if (current == SETTINGS) settings.refresh(battery, conn);
        if (s.state != lastBridgeState) {
            hub.setHub(PcBridge.hub(), s.online());
            if (s.online() && current == NOTES) bridge.loadNote();
            if (s.online() && current == TASKS) {
                bridge.loadTasks();
                bridge.loadMail();
            }
            if (s.online()) bridge.loadMusicList();
            lastBridgeState = s.state;
            Log.i(TAG, "bridge state=" + s.state + " host=" + s.host + " pc=" + s.pcName + " pcRam=" + s.memMb + "MB");
        }
    }

    @Override
    public void onHub(PcBridge.Hub hb) {
        if (hub == null) return;
        hub.setHub(hb, PcBridge.status().online());
        if (focus != null) focus.setWeek(hb.focusWeek);
        if (clockShown) nightClock.update();
        if (briefingShown) briefing.update();
        Log.i(TAG, "hub vault=" + hb.vaultOk + " mail=" + hb.mailOk + " next=" + hb.nextTime);
    }

    @Override
    public void onNote(PcBridge.Note n) {
        if (notes != null) notes.setNote(n);
    }

    @Override
    public void onTasks(JSONArray t, boolean online) {
        if (tasks != null) tasks.setTasks(t, online);
        Log.i(TAG, "zadaci: " + (t == null ? 0 : t.length()) + (online ? "" : " (keš)"));
    }

    @Override
    public void onMail(JSONObject m, boolean online) {
        if (tasks != null) tasks.setMail(m, online);
    }

    @Override
    public void onMusicList(JSONObject lib) {
        if (audio != null) audio.setMusicList(lib);
    }

    @Override
    public void onDownload(String rel, int pct, boolean done, boolean failed) {
        if (audio != null) audio.onDownload(rel, pct, done, failed);
    }

    @Override
    public void onTabAudio() {
        if (audio == null) return;
        if (ringingUi && !tab.ringing()) ringingChrome(false); // ugašen/odložen/auto-stop posle 60 min
        audio.setTab();
        audioBar.setTabState();
        ensureTicking();
    }

    @Override
    public void onAudioDevice(boolean connected, boolean changed) {
        if (top != null) top.setBt(btHook.badge(), connected);
        if (!changed || !btHook.available()) return;
        if (connected && prefs.get(Prefs.BT_RESUME) && btWasPlaying && !tab.isPlaying()) {
            tab.toggle();
            btWasPlaying = false;
        } else if (!connected && prefs.get(Prefs.BT_PAUSE) && tab.isPlaying()) {
            btWasPlaying = true;
            tab.toggle();
        }
    }

    @Override
    public boolean shouldReturnToHub() {
        return prefs.get(Prefs.AUTO_RETURN) && (current != HUB || (night.mode() != NightController.MANUAL && night.isNight() && !clockShown))
                && !FocusTimer.isRunning();
    }

    @Override
    public void onIdleReturn() {
        Log.i(TAG, "idle 90s -> HUB");
        if (current != HUB) show(HUB);
        String ss = prefs.screensaver();
        // tablet nema senzor svetla: „Noću" = posle zalaska / pre izlaska sunca (ili ručni noćni režim)
        boolean isNight = isNightTime() || prefs.night() || (night.mode() != NightController.MANUAL && night.isNight());
        if ("always".equals(ss) || ("night".equals(ss) && isNight)) showNightClock();
    }
}
