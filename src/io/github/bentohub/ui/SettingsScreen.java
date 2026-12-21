package io.github.bentohub.ui;

import android.content.Context;
import android.os.Build;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.github.bentohub.BuildConfig;
import io.github.bentohub.audio.TabAudio;
import io.github.bentohub.data.Prefs;
import io.github.bentohub.sync.PcBridge;
import io.github.bentohub.sys.AlarmClock;
import io.github.bentohub.sys.SystemBar;
import io.github.bentohub.sys.BatteryMonitor;
import io.github.bentohub.sys.ConnectivityMonitor;
import io.github.bentohub.sys.NightController;
import io.github.bentohub.views.IconView;
import io.github.bentohub.views.ToggleView;
import io.github.bentohub.weather.Forecast;
import io.github.bentohub.weather.WeatherStore;

/** Podešavanja + informacije o uređaju. */
public class SettingsScreen extends LinearLayout {
    public interface Listener {
        void onSetting(String key, boolean value);

        void onNightMode(int mode);

        void onBackToHub();
    }

    private interface Saver {
        void save(String value);
    }

    private final Palette p;
    private final TextView vHeap, vBattery, vWifi, vPc, vLux, vWeather, nightMode;
    private final EditText radioUrl, musicDir;
    private final NightController night;

    public SettingsScreen(Context c, Palette pal, Prefs prefs, NightController nc, final Listener l) {
        super(c);
        p = pal;
        night = nc;
        setOrientation(HORIZONTAL);
        setPadding(Ui.s(16), Ui.s(10), Ui.s(16), Ui.s(16));

        LinearLayout left = Ui.col(c);
        left.setBackground(Ui.hero(p)); // Bento: nivo 1 (glavna grupa podešavanja)
        left.setPadding(Ui.s(26), Ui.s(20), Ui.s(26), Ui.s(12));
        LinearLayout head = Ui.row(c);
        head.addView(new IconView(c, IconView.GEAR, p.accent), Ui.lpm(Ui.s(26), Ui.s(26), 0, 0, Ui.s(12), 0));
        head.addView(Ui.text(c, "Podešavanja", 26, p.text, Ui.MEDIUM));
        Ui.flex(head);
        LinearLayout back = Ui.row(c);
        back.setBackground(Ui.pill(p.chip, Ui.alpha(p.accent, 0x40), p.cardStroke, 16));
        back.setPadding(Ui.s(10), 0, Ui.s(16), 0);
        back.addView(new IconView(c, IconView.BACK, p.text), Ui.lp(Ui.s(20), Ui.s(20)));
        back.addView(Ui.text(c, "HUB", 14, p.text, Ui.BOLD), Ui.lpm(Ui.WRAP, Ui.WRAP, Ui.s(4), 0, 0, 0));
        back.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                l.onBackToHub();
            }
        });
        head.addView(back, Ui.lp(Ui.WRAP, Ui.s(38)));
        left.addView(head, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, Ui.s(6)));
        section(c, left, "IZGLED I EKRAN");

        LinearLayout nr = Ui.row(c);
        LinearLayout nt = Ui.col(c);
        nt.addView(Ui.text(c, "Noćni režim", 17, p.text, Ui.MEDIUM));
        nt.addView(Ui.text(c, nc.hasLightSensor() ? "Tapni: Ručno → Auto: svetlo → Auto: zalazak" : "Ručno ili Auto: zalazak (nema senzora svetla)",
                13, p.textDim, Ui.REGULAR), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(5), 0, 0));
        nr.addView(nt, Ui.lpw(0, Ui.WRAP, 1f));
        nightMode = Ui.text(c, NightController.label(nc.mode()), 14, p.accent, Ui.BOLD);
        nightMode.setGravity(Gravity.CENTER);
        nightMode.setPadding(Ui.s(14), 0, Ui.s(14), 0);
        nightMode.setBackground(Ui.pill(Ui.alpha(p.accent, 0x1A), Ui.alpha(p.accent, 0x45), Ui.alpha(p.accent, 0x60), 14));
        nightMode.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                int m = (night.mode() + 1) % 3;
                if (m == NightController.AUTO_LIGHT && !night.hasLightSensor()) m = NightController.AUTO_SUNSET;
                l.onNightMode(m);
                nightMode.setText(NightController.label(m));
            }
        });
        nr.addView(nightMode, Ui.lp(Ui.WRAP, Ui.s(40)));
        left.addView(nr, Ui.lpw(Ui.MATCH, 0, 1f));

        addSaver(c, left, prefs);
        addToggle(c, left, prefs, l, Prefs.PIXEL_SHIFT, "Pixel-shift", "Pomera sadržaj 1–2 px svaka 3 minuta");
        addToggle(c, left, prefs, l, Prefs.KEEP_ON, "Ekran uvek uključen", "Dok je aplikacija otvorena");
        addToggle(c, left, prefs, l, Prefs.HIDE_BAR, "Pun ekran (sakrij Android traku)",
                SystemBar.hasRoot() ? "Bez trake: Nazad/Home se vraćaju ovim prekidačem" : "Potreban root; ovaj tablet ga nema");
        section(c, left, "ZVUK I BUDILNIK");
        addAlarm(c, left);
        if (BuildConfig.HAS_BLUETOOTH) {
            addToggle(c, left, prefs, l, Prefs.BT_RESUME, "Nastavi muziku kad se zvučnik spoji", "Bluetooth A2DP (TAB plejer)");
            addToggle(c, left, prefs, l, Prefs.BT_PAUSE, "Pauziraj kad se zvučnik odspoji", "Bluetooth A2DP (TAB plejer)");
        }
        section(c, left, "SISTEM");
        addToggle(c, left, prefs, l, Prefs.AUTO_RETURN, "Auto-povratak u HUB", "Posle 90 s neaktivnosti (ne tokom FOKUS-a)");
        addToggle(c, left, prefs, l, Prefs.KIOSK, "Kiosk / početni ekran", "Posle uključivanja pritisni Home i izaberi Bento Hub");
        addView(left, Ui.lpw(0, Ui.MATCH, 1.35f));

        LinearLayout right = Ui.col(c);
        right.setBackground(Ui.card(p));
        right.setPadding(Ui.s(24), Ui.s(20), Ui.s(24), Ui.s(16));
        addThemeRow(c, right, prefs);
        section(c, right, "DIJAGNOSTIKA");
        info(c, right, "Android", Build.VERSION.RELEASE + " · API " + Build.VERSION.SDK_INT + " · " + BuildConfig.FLAVOR);
        info(c, right, "Ekran", Ui.screenW + "×" + Ui.screenH + " · " + Ui.densityDpi + " dpi");
        vHeap = info(c, right, "Java heap", "—");
        vBattery = info(c, right, "Baterija", "—");
        vWifi = info(c, right, "Wi-Fi", "—");
        vPc = info(c, right, "PC Bridge", "—");
        vLux = info(c, right, "Svetlo", "—");
        vWeather = info(c, right, "Vreme", "—");
        section(c, right, "ZVUK: SVOJ RADIO STREAM (http://…)");
        radioUrl = input(c, right, c.getSharedPreferences("bento", Context.MODE_PRIVATE).getString("radio_custom", ""),
                "http://primer.rs:8000/stream.mp3", new Saver() {
                    @Override
                    public void save(String v) {
                        TabAudio.get(getContext()).setCustomStream(v);
                    }
                });
        section(c, right, "ZVUK: MUZIKA NA TABLETU (folder)");
        musicDir = input(c, right, TabAudio.get(c).musicDir().getAbsolutePath(), "/sdcard/Music/Bento", new Saver() {
            @Override
            public void save(String v) {
                TabAudio.get(getContext()).setMusicDir(v);
            }
        });
        Ui.flexV(right);
        right.addView(Ui.text(c, "Bento Hub 16 · v" + BuildConfig.VERSION + " · " + BuildConfig.FLAVOR, 12, p.textFaint, Ui.MEDIUM));
        LayoutParams rlp = Ui.lpw(0, Ui.MATCH, 1f);
        rlp.leftMargin = Ui.s(14);
        addView(right, rlp);
    }

    private EditText input(Context c, LinearLayout parent, String value, String hint, final Saver saver) {
        LinearLayout r = Ui.row(c);
        r.setBackground(Ui.round(p.inner, p.cardStroke, 12));
        r.setPadding(Ui.s(10), 0, Ui.s(6), 0);
        final EditText e = new EditText(c);
        e.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.s(14));
        e.setTypeface(Ui.REGULAR);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textFaint);
        e.setHint(hint);
        e.setText(value);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        e.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN | EditorInfo.IME_ACTION_DONE);
        e.setBackground(null);
        r.addView(e, Ui.lpw(0, Ui.s(42), 1f));
        TextView s = Ui.text(c, "Sačuvaj", 13, p.accent, Ui.BOLD);
        s.setGravity(Gravity.CENTER);
        s.setPadding(Ui.s(12), 0, Ui.s(12), 0);
        s.setBackground(Ui.pill(Ui.alpha(p.accent, 0x1A), Ui.alpha(p.accent, 0x45), 0, 10));
        s.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                saver.save(e.getText().toString().trim());
                InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
                if (imm != null) imm.hideSoftInputFromWindow(e.getWindowToken(), 0);
                e.clearFocus();
            }
        });
        r.addView(s, Ui.lp(Ui.WRAP, Ui.s(34)));
        parent.addView(r, Ui.lp(Ui.MATCH, Ui.s(46)));
        return e;
    }

    public void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.hideSoftInputFromWindow(radioUrl.getWindowToken(), 0);
            imm.hideSoftInputFromWindow(musicDir.getWindowToken(), 0);
        }
    }

    /** Tema (Liquid Glass / Rustic Glass) i izgled (Auto / Svetli / Tamni); tap menja i odmah primenjuje. */
    private void addThemeRow(final Context c, LinearLayout parent, final Prefs prefs) {
        LinearLayout r = Ui.row(c);
        final String th = prefs.theme();
        final boolean liquid = !"rustic".equals(th); // izgled (svetlo/tamno) važi za Bento i Liquid
        // Bento Glass (Alabaster svetlo / Graphite tamno) → Liquid Glass → Rustic Glass → …
        final String nextTheme = "bento".equals(th) ? "liquid" : ("liquid".equals(th) ? "rustic" : "bento");
        TextView theme = chip(c, "Tema: " + ("bento".equals(th) ? "Bento Glass" : ("liquid".equals(th) ? "Liquid Glass" : "Rustic Glass")));
        theme.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setString(Prefs.THEME, nextTheme);
                ((MainActivity) getContext()).onAppearanceChanged();
            }
        });
        r.addView(theme, Ui.lpw(0, Ui.s(40), 1f));
        String a = prefs.appearance();
        final String next = "auto".equals(a) ? "light" : ("light".equals(a) ? "dark" : "auto");
        boolean b = "bento".equals(th);
        TextView look = chip(c, "Izgled: " + ("light".equals(a) ? (b ? "Alabaster" : "Svetli")
                : ("dark".equals(a) ? (b ? "Graphite" : "Tamni") : "Auto")));
        look.setEnabled(liquid);
        look.setAlpha(liquid ? 1f : 0.45f);
        look.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setString(Prefs.APPEARANCE, next);
                ((MainActivity) getContext()).onAppearanceChanged();
            }
        });
        LinearLayout.LayoutParams lp = Ui.lpw(0, Ui.s(40), 1f);
        lp.leftMargin = Ui.s(10);
        r.addView(look, lp);
        parent.addView(r, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, Ui.s(8)));

        // Font (Inter = najbliže Apple SF Pro; Manrope; JetBrains Mono NFM) i čuvar ekrana (Noću / Uvek / Isključen)
        LinearLayout r2 = Ui.row(c);
        String f = prefs.font();
        final String nf = "inter".equals(f) ? "manrope" : ("manrope".equals(f) ? "jetbrains" : "inter");
        TextView font = chip(c, "Font: " + Ui.fontLabel(f));
        font.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setString(Prefs.FONT, nf);
                ((MainActivity) getContext()).onAppearanceChanged();
            }
        });
        r2.addView(font, Ui.lpw(0, Ui.s(40), 1f));
        parent.addView(r2, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, Ui.s(14)));
    }

    private TextView chip(Context c, String text) {
        TextView t = Ui.text(c, text, 14, p.text, Ui.BOLD);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.pill(p.chip, Ui.alpha(p.accent, 0x40), p.cardStroke, 20));
        return t;
    }

    /** Čuvar ekrana: posle 90 s bez dodira veliki sat u stilu teme; Noću (po zalasku sunca) / Uvek / Isključen. */
    private void addSaver(final Context c, LinearLayout parent, final Prefs prefs) {
        parent.addView(Ui.divider(c, p.cardStroke), Ui.lp(Ui.MATCH, Ui.stroke()));
        LinearLayout r = Ui.row(c);
        LinearLayout t = Ui.col(c);
        t.addView(Ui.text(c, "Čuvar ekrana", 17, p.text, Ui.MEDIUM));
        t.addView(Ui.text(c, "Posle 90 s bez dodira: sat preko teme; dodir ga gasi", 13, p.textDim, Ui.REGULAR),
                Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(5), 0, 0));
        r.addView(t, Ui.lpw(0, Ui.WRAP, 1f));
        TextView show = chip(c, "Pokaži");
        show.setPadding(Ui.s(14), 0, Ui.s(14), 0);
        show.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                ((MainActivity) getContext()).showScreensaverNow();
            }
        });
        r.addView(show, Ui.lp(Ui.WRAP, Ui.s(38)));
        String ss = prefs.screensaver();
        final String nss = "night".equals(ss) ? "always" : ("always".equals(ss) ? "off" : "night");
        TextView mode = Ui.text(c, "always".equals(ss) ? "Uvek" : ("off".equals(ss) ? "Isključen" : "Noću"), 14, p.accent, Ui.BOLD);
        mode.setGravity(Gravity.CENTER);
        mode.setPadding(Ui.s(14), 0, Ui.s(14), 0);
        mode.setBackground(Ui.pill(Ui.alpha(p.accent, 0x1A), Ui.alpha(p.accent, 0x45), Ui.alpha(p.accent, 0x60), 14));
        mode.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setString(Prefs.SCREENSAVER, nss);
                ((MainActivity) getContext()).onAppearanceChanged();
            }
        });
        r.addView(mode, Ui.lpm(Ui.WRAP, Ui.s(38), Ui.s(10), 0, 0, 0));
        parent.addView(r, Ui.lpw(Ui.MATCH, 0, 1f));
    }

    /** Budilnik: vreme (−/+ 15 min), izvor (tap: kiša → stanice), radni dani, uključen/isključen. */
    private void addAlarm(final Context c, LinearLayout parent) {
        final android.content.SharedPreferences sp = AlarmClock.sp(c);
        parent.addView(Ui.divider(c, p.cardStroke), Ui.lp(Ui.MATCH, Ui.stroke()));
        LinearLayout r = Ui.row(c);
        LinearLayout t = Ui.col(c);
        t.addView(Ui.text(c, "Budilnik", 17, p.text, Ui.MEDIUM));
        final TextView sub = Ui.text(c, "", 13, p.accent2, Ui.MEDIUM);
        sub.setPadding(0, Ui.s(5), Ui.s(8), Ui.s(5));
        t.addView(sub);
        r.addView(t, Ui.lpw(0, Ui.WRAP, 1f));
        final TextView time = Ui.text(c, AlarmClock.label(c), 20, p.text, Ui.MEDIUM);
        final Runnable refresh = new Runnable() {
            @Override
            public void run() {
                int src = AlarmClock.source(c);
                java.util.List<TabAudio.Station> st = TabAudio.get(c).stations();
                String name = src >= 0 && src < st.size() ? st.get(src).name : "Kiša";
                sub.setText(name + " · " + (AlarmClock.weekdays(c) ? "pon–pet" : "svaki dan") + "  (tapni)");
                time.setText(AlarmClock.label(c));
                AlarmClock.schedule(c);
            }
        };
        sub.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                // izvor: kiša (-1) → stanice redom; posle poslednje stanice menja pon–pet / svaki dan
                int n = TabAudio.get(c).stations().size();
                int src = AlarmClock.source(c) + 1;
                android.content.SharedPreferences.Editor e = sp.edit();
                if (src >= n) {
                    src = -1;
                    e.putBoolean(AlarmClock.K_WD, !AlarmClock.weekdays(c));
                }
                e.putInt(AlarmClock.K_SRC, src).apply();
                refresh.run();
            }
        });
        for (int k = 0; k < 2; k++) {
            final int d = k == 0 ? -15 : 15;
            TextView b = Ui.text(c, k == 0 ? "–" : "+", 20, p.text, Ui.MEDIUM);
            b.setGravity(Gravity.CENTER);
            b.setBackground(Ui.pill(p.chip, Ui.alpha(p.text, 0x30), p.cardStroke, 14));
            b.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    int m = ((AlarmClock.minute(c) + d) % 1440 + 1440) % 1440;
                    sp.edit().putInt(AlarmClock.K_MIN, m).apply();
                    refresh.run();
                }
            });
            if (k == 1) {
                time.setGravity(Gravity.CENTER);
                r.addView(time, Ui.lp(Ui.s(70), Ui.WRAP));
            }
            r.addView(b, Ui.lp(Ui.s(38), Ui.s(34)));
        }
        ToggleView tv = new ToggleView(c, AlarmClock.on(c), p.accent, Ui.alpha(p.text, 0x26), knob());
        tv.setListener(new ToggleView.Listener() {
            @Override
            public void onToggle(ToggleView v, boolean on) {
                sp.edit().putBoolean(AlarmClock.K_ON, on).apply();
                refresh.run();
            }
        });
        r.addView(tv, Ui.lpm(Ui.s(p.bento ? 44 : 54), Ui.s(p.bento ? 24 : 30), Ui.s(12), 0, 0, 0));
        parent.addView(r, Ui.lpw(Ui.MATCH, 0, 1f));
        refresh.run();
    }

    private void addToggle(Context c, LinearLayout parent, Prefs prefs, final Listener l, final String key,
                           String title, String sub) {
        parent.addView(Ui.divider(c, p.cardStroke), Ui.lp(Ui.MATCH, Ui.stroke()));
        LinearLayout r = Ui.row(c);
        LinearLayout t = Ui.col(c);
        t.addView(Ui.text(c, title, 17, p.text, Ui.MEDIUM));
        t.addView(Ui.text(c, sub, 13, p.textDim, Ui.REGULAR), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(5), 0, 0));
        r.addView(t, Ui.lpw(0, Ui.WRAP, 1f));
        ToggleView tv = new ToggleView(c, prefs.get(key), p.accent, Ui.alpha(p.text, 0x26), knob());
        tv.setListener(new ToggleView.Listener() {
            @Override
            public void onToggle(ToggleView v, boolean on) {
                l.onSetting(key, on);
            }
        });
        r.addView(tv, Ui.lpm(Ui.s(p.bento ? 44 : 54), Ui.s(p.bento ? 24 : 30), Ui.s(16), 0, 0, 0)); // Bento: manji, mirniji
        parent.addView(r, Ui.lpw(Ui.MATCH, 0, 1f));
    }

    /** Ručica prekidača: bela u svetlim temama (kao iOS), inače boja teksta. */
    private int knob() {
        return p.liquid && !p.darkUi ? 0xFFFFFFFF : p.text;
    }

    /** Naslov kategorije (mala slova u verzalu, prigušeno). */
    private void section(Context c, LinearLayout parent, String t) {
        parent.addView(Ui.text(c, t, 11, p.textFaint, Ui.BOLD), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(10), 0, Ui.s(4)));
    }

    /** Specifikacija uređaja: naziv levo, vrednost desno (tabularne cifre), linija od 1 px u Bento temi. */
    private TextView info(Context c, LinearLayout parent, String k, String v) {
        if (p.bento) parent.addView(Ui.hairline(c, p), Ui.lp(Ui.MATCH, 1));
        LinearLayout r = Ui.row(c);
        r.addView(Ui.text(c, k, 14, p.textFaint, Ui.MEDIUM), Ui.lp(Ui.s(100), Ui.WRAP));
        TextView val = Ui.text(c, v, 14, p.text, Ui.MEDIUM);
        val.setGravity(Gravity.RIGHT);
        r.addView(val, Ui.lpw(0, Ui.WRAP, 1f));
        parent.addView(r, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(5), 0, Ui.s(5)));
        return val;
    }

    public void refresh(BatteryMonitor b, ConnectivityMonitor m) {
        PcBridge.Status ps = PcBridge.status();
        vPc.setText(ps.online() ? "Online · " + ps.pcName + (ps.memMb > 0 ? " · " + Math.round(ps.memMb) + " MB" : "")
                : (ps.state == PcBridge.SEARCHING ? "traži…" : "Offline" + (ps.host != null ? " · " + ps.host : "")));
        vPc.setTextColor(ps.online() ? p.accent : p.text);
        Runtime rt = Runtime.getRuntime();
        long used = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        vHeap.setText(used + " MB / " + rt.maxMemory() / (1024 * 1024) + " MB");
        if (b != null && !Float.isNaN(b.tempC)) {
            vBattery.setText(b.level + "% · " + (Math.round(b.tempC * 10) / 10f) + " °C" + (b.charging ? " · puni se" : ""));
            vBattery.setTextColor(b.hot() ? p.warn : p.text);
        }
        if (m != null) vWifi.setText(m.wifi ? (m.ssid != null ? m.ssid : "povezan") + " · " + (m.wifiLevel + 1) + "/4" : "nije povezan");
        vLux.setText(night.hasLightSensor() ? (night.lux() >= 0 ? Math.round(night.lux()) + " lx" : "čeka senzor") + " · " + NightController.label(night.mode())
                : "nema senzora");
        Forecast f = WeatherStore.current();
        vWeather.setText(f == null ? "—" : f.src + " · pre " + Math.max(0, f.ageMin()) + " min");
        nightMode.setText(NightController.label(night.mode()));
    }
}
