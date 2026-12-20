package io.github.bentohub.ui;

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

import io.github.bentohub.data.FocusTimer;
import io.github.bentohub.data.Prefs;
import io.github.bentohub.sync.PcBridge;
import io.github.bentohub.sys.BatteryMonitor;
import io.github.bentohub.sys.ConnectivityMonitor;
import io.github.bentohub.sys.IdleWatcher;
import io.github.bentohub.sys.PixelShifter;
import io.github.bentohub.views.BackgroundView;
import io.github.bentohub.views.IconView;

public class MainActivity extends Activity implements TopBar.Listener, HubScreen.Actions, FocusScreen.Listener,
        SettingsScreen.Listener, BatteryMonitor.Listener, ConnectivityMonitor.Listener, IdleWatcher.Callback,
        PcBridge.Listener {

    public static final String TAG = "BentoHub";
    public static final int HUB = 0, NOTES = 1, AUDIO = 2, FOCUS = 3, SETTINGS = 4;
    private static final String[] SCREEN_KEYS = {"hub", "notes", "audio", "focus", "settings"};

    private final Handler h = new Handler();
    private Prefs prefs;
    private Palette pal;

    private BackgroundView bg;
    private LinearLayout shell;
    private TopBar top;
    private TextView warnStrip;
    private final View[] screens = new View[5];
    private HubScreen hub;
    private FocusScreen focus;
    private SettingsScreen settings;
    private AudioBar audioBar;
    private AudioScreen audioScreen;
    private NotesScreen notes;
    private PcBridge bridge;
    private int current = HUB;

    private BatteryMonitor battery;
    private ConnectivityMonitor conn;
    private PixelShifter shifter;
    private IdleWatcher idle;
    private boolean warnedHot;
    private boolean resumed;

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

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = new Prefs(this);
        Ui.init(this);
        // Zidni hub: prikaz preko lock screen-a (ne-sigurni slide lock se odbacuje), pali ekran pri pokretanju.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        applyKeepOn();
        battery = new BatteryMonitor(this);
        conn = new ConnectivityMonitor(this);
        shifter = new PixelShifter(h);
        idle = new IdleWatcher(h, this);
        bridge = PcBridge.get(this);
        bridge.setListener(this);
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
        Log.i(TAG, "start sdk=" + Build.VERSION.SDK_INT + " model=" + Build.MODEL + " display=" + Ui.screenW + "x"
                + Ui.screenH + " dpi=" + Ui.densityDpi + " scale=" + Ui.S);
        logHeap("onCreate");
    }

    // ---------------------------------------------------------------- UI

    private void buildUi() {
        pal = prefs.night() ? Palette.night() : Palette.day();
        FrameLayout root = new FrameLayout(this);
        bg = new BackgroundView(this);
        bg.setPalette(pal);
        root.addView(bg, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        shell = Ui.col(this);
        top = new TopBar(this, pal, this);
        shell.addView(top, Ui.lp(Ui.MATCH, Ui.s(62)));

        warnStrip = Ui.text(this, "", 14, pal.warn, Ui.BOLD);
        warnStrip.setBackground(Ui.round(Ui.alpha(pal.warn, 0x1E), Ui.alpha(pal.warn, 0x70), 12));
        warnStrip.setPadding(Ui.s(14), Ui.s(9), Ui.s(14), Ui.s(9));
        warnStrip.setVisibility(View.GONE);
        shell.addView(warnStrip, Ui.lpm(Ui.MATCH, Ui.WRAP, Ui.s(16), Ui.s(6), Ui.s(16), 0));

        FrameLayout content = new FrameLayout(this);
        hub = new HubScreen(this, pal, this);
        screens[HUB] = hub;
        notes = new NotesScreen(this, pal, bridge, new Runnable() {
            @Override
            public void run() {
                idle.poke();
            }
        });
        screens[NOTES] = notes;
        audioScreen = new AudioScreen(this, pal, bridge);
        screens[AUDIO] = audioScreen;
        focus = new FocusScreen(this, pal, this);
        screens[FOCUS] = focus;
        settings = new SettingsScreen(this, pal, prefs, this);
        screens[SETTINGS] = settings;
        for (View v : screens) content.addView(v, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        shell.addView(content, Ui.lpw(Ui.MATCH, 0, 1f));

        audioBar = new AudioBar(this, pal, bridge, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                show(AUDIO);
            }
        });
        shell.addView(audioBar, Ui.lpm(Ui.MATCH, Ui.s(72), Ui.s(16), 0, Ui.s(16), Ui.s(14)));

        root.addView(shell, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));
        setContentView(root);

        shifter.attach(shell);
        applyBrightness();
        show(current);
        onBattery(battery);
        onConnectivity(conn);
        onBridge(PcBridge.status());
    }

    public void show(int s) {
        if (s < 0 || s >= screens.length) s = HUB;
        current = s;
        for (int i = 0; i < screens.length; i++) screens[i].setVisibility(i == s ? View.VISIBLE : View.GONE);
        top.setActive(s);
        if (s == SETTINGS) settings.refresh(battery, conn);
        if (s == FOCUS) focus.update();
        if (s == NOTES) bridge.loadNote();
        else if (notes != null) notes.hideKeyboard();
        idle.poke();
        Log.i(TAG, "screen=" + SCREEN_KEYS[s]);
    }

    // ---------------------------------------------------------------- lifecycle

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        battery.register(this);
        conn.register(this);
        bridge.start();
        IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
        f.addAction(Intent.ACTION_TIME_CHANGED);
        f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        registerReceiver(timeRx, f);
        onMinute();
        shifter.setEnabled(prefs.get(Prefs.PIXEL_SHIFT));
        idle.poke();
        applySystemUi();
        ensureTicking();
        h.removeCallbacks(heapLog);
        h.postDelayed(heapLog, 5 * 60 * 1000L);
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        battery.unregister(this);
        conn.unregister(this);
        bridge.stop();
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

    /** Test/automatizacija: am start ... --es screen notes --ez night true --ez focus true */
    private void handleIntent(Intent i) {
        if (i == null) return;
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
            for (int k = 0; k < SCREEN_KEYS.length; k++) if (SCREEN_KEYS[k].equalsIgnoreCase(s)) show(k);
        }
        if (i.getBooleanExtra("heap", false)) logHeap("intent");
        String bh = i.getStringExtra("bridge");
        if (bh != null && bh.length() >= 7) bridge.setHost(bh, i.getIntExtra("bridgePort", PcBridge.DEFAULT_PORT));
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        idle.poke();
    }

    @Override
    public void onBackPressed() {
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

    // ---------------------------------------------------------------- vreme

    private void onMinute() {
        hub.updateClock();
        bg.refresh();
    }

    private void ensureTicking() {
        h.removeCallbacks(secondTick);
        if (FocusTimer.isRunning() && resumed) h.post(secondTick);
        hub.updateFocus();
        focus.update();
    }

    private void onSecond() {
        boolean done = FocusTimer.checkFinished();
        hub.updateFocus();
        if (current == FOCUS || done) focus.update();
        if (done) {
            Log.i(TAG, "focus finished");
            beep();
            show(FOCUS);
        }
        if (FocusTimer.isRunning()) h.postDelayed(secondTick, 1000 - (SystemClock.uptimeMillis() % 1000));
    }

    private void beep() {
        try {
            final ToneGenerator tg = new ToneGenerator(AudioManager.STREAM_ALARM, 80);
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
        lp.screenBrightness = pal.night ? 0.2f : WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE;
        getWindow().setAttributes(lp);
    }

    private void setKiosk(boolean on) {
        try {
            getPackageManager().setComponentEnabledSetting(
                    new ComponentName(getPackageName(), getPackageName() + ".HomeAlias"),
                    on ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP);
            Toast.makeText(this, on ? "Kiosk uključen: pritisni Home i izaberi Bento Hub (Uvek)" : "Kiosk isključen",
                    Toast.LENGTH_LONG).show();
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
        if (Prefs.NIGHT.equals(key)) {
            buildUi();
        } else if (Prefs.PIXEL_SHIFT.equals(key)) {
            shifter.setEnabled(value);
        } else if (Prefs.KEEP_ON.equals(key)) {
            applyKeepOn();
        } else if (Prefs.KIOSK.equals(key)) {
            setKiosk(value);
        }
    }

    @Override
    public void onBackToHub() {
        show(HUB);
    }

    @Override
    public void onBattery(BatteryMonitor b) {
        if (top == null) return;
        top.setBattery(b);
        boolean hot = b.hot();
        if (hot) {
            warnStrip.setText("Baterija je vruća: " + (Math.round(b.tempC * 10) / 10f)
                    + " °C — skini tablet sa punjača ili mu obezbedi ventilaciju.");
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

    private int lastBridgeState = -1;

    @Override
    public void onBridge(PcBridge.Status s) {
        if (top == null) return;
        top.setBridge(s);
        audioBar.set(s);
        audioScreen.set(s);
        if (current == SETTINGS) settings.refresh(battery, conn);
        if (s.state != lastBridgeState) {
            hub.setHub(PcBridge.hub(), s.online());
            if (s.online() && current == NOTES) bridge.loadNote();
            lastBridgeState = s.state;
            Log.i(TAG, "bridge state=" + s.state + " host=" + s.host + " pc=" + s.pcName);
        }
    }

    @Override
    public void onHub(PcBridge.Hub h) {
        if (hub == null) return;
        hub.setHub(h, PcBridge.status().online());
        Log.i(TAG, "hub weather=" + h.weatherOk + " vault=" + h.vaultOk + " mail=" + h.mailOk + " next=" + h.nextTime);
    }

    @Override
    public void onNote(PcBridge.Note n) {
        if (notes != null) notes.setNote(n);
    }

    @Override
    public boolean shouldReturnToHub() {
        return prefs.get(Prefs.AUTO_RETURN) && current != HUB && !FocusTimer.isRunning();
    }

    @Override
    public void onIdleReturn() {
        Log.i(TAG, "idle 90s -> HUB");
        show(HUB);
    }
}
