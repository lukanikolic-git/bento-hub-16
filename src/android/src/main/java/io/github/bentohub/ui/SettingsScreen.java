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
import io.github.bentohub.R;
import io.github.bentohub.util.Compat;
import io.github.bentohub.audio.TabAudio;
import io.github.bentohub.data.Prefs;
import io.github.bentohub.sync.PcBridge;
import io.github.bentohub.sys.AlarmClock;
import io.github.bentohub.sys.SystemBar;
import io.github.bentohub.sys.BatteryMonitor;
import io.github.bentohub.sys.ConnectivityMonitor;
import io.github.bentohub.sys.NightController;
import io.github.bentohub.util.Lang;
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
        Ui.padScreen(this);

        // v0.8.1: zaglavlje fiksno, ostatak se pomera prstom (redovi prirodne visine, ne sabijeni težinama)
        LinearLayout leftCard = Ui.col(c);
        leftCard.setBackground(Ui.hero(p)); // Bento: nivo 1 (glavna grupa podešavanja)
        Ui.padCard(leftCard);
        LinearLayout left = Ui.col(c);
        LinearLayout head = Ui.row(c);
        head.addView(new IconView(c, IconView.GEAR, p.accent), Ui.lpm(Ui.s(26), Ui.s(26), 0, 0, Ui.s(12), 0));
        head.addView(Ui.text(c, c.getString(R.string.settings), 28, p.text, Ui.MEDIUM));
        Ui.flex(head);
        LinearLayout back = Ui.row(c);
        back.setBackground(Ui.pill(p.chip, Ui.alpha(p.accent, 0x40), p.cardStroke, 16));
        back.setPadding(Ui.s(12), 0, Ui.s(16), 0);
        back.addView(new IconView(c, IconView.BACK, p.text), Ui.lp(Ui.s(20), Ui.s(20)));
        back.addView(Ui.text(c, "HUB", 14, p.text, Ui.BOLD), Ui.lpm(Ui.WRAP, Ui.WRAP, Ui.s(4), 0, 0, 0));
        back.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                l.onBackToHub();
            }
        });
        head.addView(back, Ui.lp(Ui.WRAP, Ui.s(38)));
        leftCard.addView(head, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, Ui.s(8)));
        section(c, left, c.getString(R.string.sec_display));

        LinearLayout nr = Ui.row(c);
        LinearLayout nt = Ui.col(c);
        nt.addView(Ui.text(c, c.getString(R.string.night_mode), 17, p.text, Ui.MEDIUM));
        nt.addView(Ui.text(c, c.getString(nc.hasLightSensor() ? R.string.night_mode_sub_sensor : R.string.night_mode_sub_nosensor),
                13, p.textDim, Ui.REGULAR), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(4), 0, 0));
        nr.addView(nt, Ui.lpw(0, Ui.WRAP, 1f));
        nightMode = Ui.text(c, NightController.label(nc.mode()), 14, p.accent, Ui.BOLD);
        nightMode.setGravity(Gravity.CENTER);
        nightMode.setPadding(Ui.s(16), 0, Ui.s(16), 0);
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
        nr.setPadding(0, Ui.s(Ui.SP_M), 0, Ui.s(Ui.SP_M));
        left.addView(nr, Ui.lp(Ui.MATCH, Ui.WRAP));

        addSaver(c, left, prefs);
        addToggle(c, left, prefs, l, Prefs.PIXEL_SHIFT, R.string.set_pixel_shift, R.string.set_pixel_shift_sub);
        addToggle(c, left, prefs, l, Prefs.KEEP_ON, R.string.set_keep_on, R.string.set_keep_on_sub);
        addToggle(c, left, prefs, l, Prefs.HIDE_BAR, R.string.set_hide_bar,
                SystemBar.hasRoot() ? R.string.set_hide_bar_sub : R.string.set_hide_bar_noroot);
        section(c, left, c.getString(R.string.sec_sound_alarm));
        addAlarm(c, left);
        if (Compat.hasBluetooth()) { // samo kad uređaj ima Bluetooth adapter
            addToggle(c, left, prefs, l, Prefs.BT_RESUME, R.string.set_bt_resume, R.string.set_bt_sub);
            addToggle(c, left, prefs, l, Prefs.BT_PAUSE, R.string.set_bt_pause, R.string.set_bt_sub);
        }
        section(c, left, c.getString(R.string.sec_system));
        addToggle(c, left, prefs, l, Prefs.AUTO_RETURN, R.string.set_auto_return, R.string.set_auto_return_sub);
        addToggle(c, left, prefs, l, Prefs.KIOSK, R.string.set_kiosk, R.string.set_kiosk_sub);
        leftCard.addView(scroll(c, left), Ui.lpw(Ui.MATCH, 0, 1f));
        addView(leftCard, Ui.lpw(0, Ui.MATCH, 1.4f));

        LinearLayout rightCard = Ui.col(c); // desna kolona se takođe skroluje (dno se ranije seklo)
        rightCard.setBackground(Ui.card(p));
        Ui.padCard(rightCard);
        LinearLayout right = Ui.col(c);
        addThemeRow(c, right, prefs);
        section(c, right, c.getString(R.string.sec_diagnostics));
        info(c, right, "Android", Build.VERSION.RELEASE + " · API " + Build.VERSION.SDK_INT + " · " + BuildConfig.FLAVOR);
        info(c, right, c.getString(R.string.diag_screen), Ui.screenW + "×" + Ui.screenH + " · " + Ui.densityDpi + " dpi");
        vHeap = info(c, right, "Java heap", "—");
        vBattery = info(c, right, c.getString(R.string.diag_battery), "—");
        vWifi = info(c, right, c.getString(R.string.wifi), "—");
        vPc = info(c, right, "PC Bridge", "—");
        vLux = info(c, right, c.getString(R.string.diag_light), "—");
        vWeather = info(c, right, c.getString(R.string.weather), "—");
        section(c, right, c.getString(R.string.sec_custom_stream));
        radioUrl = input(c, right, c.getSharedPreferences("bento", Context.MODE_PRIVATE).getString("radio_custom", ""),
                c.getString(R.string.custom_stream_hint), new Saver() {
                    @Override
                    public void save(String v) {
                        TabAudio.get(getContext()).setCustomStream(v);
                    }
                });
        section(c, right, c.getString(R.string.sec_music_dir));
        musicDir = input(c, right, TabAudio.get(c).musicDir().getAbsolutePath(), "/sdcard/Music/Bento", new Saver() {
            @Override
            public void save(String v) {
                TabAudio.get(getContext()).setMusicDir(v);
            }
        });
        right.addView(Ui.text(c, "Bento Hub 16 · v" + BuildConfig.VERSION + " · " + BuildConfig.FLAVOR, 12, p.textFaint, Ui.MEDIUM),
                Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(Ui.SP_XL), 0, Ui.s(Ui.SP_S)));
        rightCard.addView(scroll(c, right), Ui.lpw(Ui.MATCH, 0, 1f));
        LayoutParams rlp = Ui.lpw(0, Ui.MATCH, 1f);
        rlp.leftMargin = Ui.gutter();
        addView(rightCard, rlp);
    }

    /** Kolona koja se pomera prstom: tanka traka za pomeranje (znak da ima još) + izbledela ivica 24 px. */
    private android.widget.ScrollView scroll(Context c, View content) {
        android.widget.ScrollView sc = new android.widget.ScrollView(c);
        sc.setVerticalScrollBarEnabled(true);
        sc.setScrollbarFadingEnabled(false);
        sc.setOverScrollMode(OVER_SCROLL_NEVER);
        sc.setFadingEdgeLength(Ui.s(Ui.SP_XL));
        sc.setVerticalFadingEdgeEnabled(true);
        content.setPadding(content.getPaddingLeft(), content.getPaddingTop(), Ui.s(Ui.SP_M), content.getPaddingBottom()); // mesto za traku
        sc.addView(content, new android.widget.FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        return sc;
    }

    private EditText input(Context c, LinearLayout parent, String value, String hint, final Saver saver) {
        LinearLayout r = Ui.row(c);
        r.setBackground(Ui.round(p.inner, p.cardStroke, 12));
        r.setPadding(Ui.s(12), 0, Ui.s(8), 0);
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
        TextView s = Ui.text(c, c.getString(R.string.save), 13, p.accent, Ui.BOLD);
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

    /** Tema (Bento Glass / Liquid Glass / Mocha) i izgled (Auto / Svetli / Tamni); tap menja i odmah primenjuje. */
    private void addThemeRow(final Context c, LinearLayout parent, final Prefs prefs) {
        LinearLayout r = Ui.row(c);
        final String th = prefs.theme();
        final boolean liquid = !"rustic".equals(th) && !"tokyo".equals(th); // izgled važi za Bento i Liquid; Mocha i Tokyo su uvek tamne
        // Bento Glass (Alabaster svetlo / Graphite tamno) → Liquid Glass → Mocha → Tokyo Night → …
        final String nextTheme = "bento".equals(th) ? "liquid" : ("liquid".equals(th) ? "rustic" : ("rustic".equals(th) ? "tokyo" : "bento"));
        TextView theme = chip(c, c.getString(R.string.theme_label, "bento".equals(th) ? "Bento Glass" : ("liquid".equals(th) ? "Liquid Glass"
                : ("tokyo".equals(th) ? "Tokyo Night" : "Mocha"))));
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
        TextView look = chip(c, c.getString(R.string.look_label, "light".equals(a) ? (b ? "Alabaster" : c.getString(R.string.look_light))
                : ("dark".equals(a) ? (b ? "Graphite" : c.getString(R.string.look_dark)) : c.getString(R.string.auto))));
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
        lp.leftMargin = Ui.s(12);
        r.addView(look, lp);
        parent.addView(r, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, Ui.s(8)));

        // Font (Inter = najbliže Apple SF Pro; Manrope; JetBrains Mono NFM) i čuvar ekrana (Noću / Uvek / Isključen)
        LinearLayout r2 = Ui.row(c);
        String f = prefs.font();
        final String nf = "inter".equals(f) ? "manrope" : ("manrope".equals(f) ? "jetbrains" : "inter");
        TextView font = chip(c, c.getString(R.string.font_label, Ui.fontLabel(f)));
        font.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setString(Prefs.FONT, nf);
                ((MainActivity) getContext()).onAppearanceChanged();
            }
        });
        r2.addView(font, Ui.lpw(0, Ui.s(40), 1f));

        // Language / Jezik: English ↔ Srpski; applied at once (UI rebuilt)
        final String nextLang = Lang.serbian() ? Lang.EN : Lang.SR;
        TextView lang = chip(c, c.getString(R.string.language_label,
                c.getString(Lang.serbian() ? R.string.lang_serbian : R.string.lang_english)));
        lang.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                ((MainActivity) getContext()).onLanguageChanged(nextLang);
            }
        });
        parent.addView(r2, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, Ui.s(8)));
        LinearLayout r3 = Ui.row(c); // own full-width row (bilingual label; the font chip keeps its full width)
        r3.addView(lang, Ui.lpw(0, Ui.s(40), 1f));
        parent.addView(r3, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, Ui.s(16)));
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
        t.addView(Ui.text(c, c.getString(R.string.screensaver), 17, p.text, Ui.MEDIUM));
        t.addView(Ui.text(c, c.getString(R.string.screensaver_sub), 13, p.textDim, Ui.REGULAR),
                Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(4), 0, 0));
        r.addView(t, Ui.lpw(0, Ui.WRAP, 1f));
        TextView show = chip(c, c.getString(R.string.show));
        show.setPadding(Ui.s(16), 0, Ui.s(16), 0);
        show.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                ((MainActivity) getContext()).showScreensaverNow();
            }
        });
        r.addView(show, Ui.lp(Ui.WRAP, Ui.s(38)));
        String ss = prefs.screensaver();
        final String nss = "night".equals(ss) ? "always" : ("always".equals(ss) ? "off" : "night");
        TextView mode = Ui.text(c, c.getString("always".equals(ss) ? R.string.ss_always : ("off".equals(ss) ? R.string.ss_off : R.string.ss_night)), 14, p.accent, Ui.BOLD);
        mode.setGravity(Gravity.CENTER);
        mode.setPadding(Ui.s(16), 0, Ui.s(16), 0);
        mode.setBackground(Ui.pill(Ui.alpha(p.accent, 0x1A), Ui.alpha(p.accent, 0x45), Ui.alpha(p.accent, 0x60), 14));
        mode.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                prefs.setString(Prefs.SCREENSAVER, nss);
                ((MainActivity) getContext()).onAppearanceChanged();
            }
        });
        r.addView(mode, Ui.lpm(Ui.WRAP, Ui.s(40), Ui.s(12), 0, 0, 0));
        r.setPadding(0, Ui.s(Ui.SP_M), 0, Ui.s(Ui.SP_M));
        parent.addView(r, Ui.lp(Ui.MATCH, Ui.WRAP));
    }

    /** Budilnik: vreme (−/+ 15 min), izvor (tap: kiša → stanice), radni dani, uključen/isključen. */
    /**
     * Budilnik (v0.8.0): vreme –/+, prekidač; ispod izbor zvuka (4 ugrađena tona, radio stanica, kiša), dani i „Probaj".
     * Tonovi rade bez interneta i PC-a; ako radio ne proradi, budilnik sam prelazi na ton.
     */
    private void addAlarm(final Context c, LinearLayout parent) {
        final android.content.SharedPreferences sp = AlarmClock.sp(c);
        final TabAudio ta = TabAudio.get(c);
        parent.addView(Ui.divider(c, p.cardStroke), Ui.lp(Ui.MATCH, Ui.stroke()));
        LinearLayout box = Ui.col(c);
        box.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout r = Ui.row(c);
        LinearLayout t = Ui.col(c);
        t.addView(Ui.text(c, c.getString(R.string.alarm), 17, p.text, Ui.MEDIUM));
        final TextView sub = Ui.text(c, "", 13, p.textDim, Ui.REGULAR);
        t.addView(sub, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(Ui.SP_XS), 0, 0));
        r.addView(t, Ui.lpw(0, Ui.WRAP, 1f));
        final TextView time = Ui.text(c, AlarmClock.label(c), 20, p.text, Ui.MEDIUM);
        final TextView sound = chip(c, ""), station = chip(c, ""), days = chip(c, ""), test = chip(c, c.getString(R.string.alarm_test));
        final Runnable refresh = new Runnable() {
            @Override
            public void run() {
                int src = AlarmClock.source(c);
                java.util.List<TabAudio.Station> st = ta.stations();
                boolean tone = AlarmClock.isTone(src), radio = src >= 0 && src < st.size();
                sound.setText(c.getString(R.string.alarm_sound_label, tone ? io.github.bentohub.audio.AlarmTone.name(AlarmClock.toneIdx(src))
                        : c.getString(radio ? R.string.radio : R.string.amb_rain)));
                station.setText(radio ? c.getString(R.string.alarm_station_label, st.get(src).name) : "");
                station.setVisibility(radio ? VISIBLE : GONE);
                days.setText(AlarmClock.weekdays(c) ? R.string.alarm_weekdays : R.string.alarm_every_day);
                test.setVisibility(tone ? VISIBLE : GONE); // proba samo za ugrađene tonove
                sub.setText(AlarmClock.on(c) ? c.getString(radio ? R.string.alarm_rings_at_radio : R.string.alarm_rings_at, AlarmClock.label(c))
                        : c.getString(R.string.off));
                time.setText(AlarmClock.label(c));
                AlarmClock.schedule(c);
            }
        };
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
                r.addView(time, Ui.lp(Ui.s(72), Ui.WRAP));
            }
            r.addView(b, Ui.lp(Ui.s(40), Ui.s(36)));
        }
        ToggleView tv = new ToggleView(c, AlarmClock.on(c), p.accent, Ui.alpha(p.text, 0x26), knob());
        tv.setListener(new ToggleView.Listener() {
            @Override
            public void onToggle(ToggleView v, boolean on) {
                sp.edit().putBoolean(AlarmClock.K_ON, on).apply();
                refresh.run();
            }
        });
        r.addView(tv, Ui.lpm(Ui.s(p.bento ? 44 : 56), Ui.s(p.bento ? 24 : 32), Ui.s(Ui.SP_M), 0, 0, 0));
        box.addView(r);

        // Zvuk: Marimba → Digitalni bip → Klasično zvono → Svitanje → Radio → Kiša → …
        sound.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                int src = AlarmClock.source(c), n = io.github.bentohub.audio.AlarmTone.IDS.length;
                int ns;
                if (AlarmClock.isTone(src)) {
                    int i = AlarmClock.toneIdx(src) + 1;
                    ns = i < n ? AlarmClock.TONE_BASE - i : Math.max(0, Math.min(sp.getInt(AlarmClock.K_ST, 0), ta.stations().size() - 1));
                    if (i >= n && ta.stations().isEmpty()) ns = -1;
                } else if (src >= 0) ns = -1;
                else ns = AlarmClock.TONE_BASE;
                sp.edit().putInt(AlarmClock.K_SRC, ns).apply();
                refresh.run();
            }
        });
        station.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                int n = ta.stations().size();
                if (n == 0) return;
                int ns = (AlarmClock.source(c) + 1) % n;
                sp.edit().putInt(AlarmClock.K_SRC, ns).putInt(AlarmClock.K_ST, ns).apply();
                refresh.run();
            }
        });
        days.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                sp.edit().putBoolean(AlarmClock.K_WD, !AlarmClock.weekdays(c)).apply();
                refresh.run();
            }
        });
        test.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                int src = AlarmClock.source(c);
                if (AlarmClock.isTone(src) && !ta.previewTone(AlarmClock.toneIdx(src)))
                    android.widget.Toast.makeText(c, R.string.volume_zero_hint, android.widget.Toast.LENGTH_LONG).show();
            }
        });
        LinearLayout r2 = Ui.row(c);
        // jedan red (stane i u horizontalnom rasporedu): Zvuk · [Stanica ako je radio] · Dani · [Probaj ako je ton]
        LinearLayout.LayoutParams slp = Ui.lpw(0, Ui.s(40), 1.2f);
        slp.leftMargin = Ui.s(Ui.SP_S);
        r2.addView(sound, Ui.lpw(0, Ui.s(40), 1f));
        r2.addView(station, slp);
        r2.addView(days, Ui.lpm(Ui.s(104), Ui.s(40), Ui.s(Ui.SP_S), 0, 0, 0));
        r2.addView(test, Ui.lpm(Ui.s(104), Ui.s(40), Ui.s(Ui.SP_S), 0, 0, 0));
        box.addView(r2, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(Ui.SP_M), 0, 0));
        box.setPadding(0, Ui.s(Ui.SP_M), 0, Ui.s(Ui.SP_M));
        parent.addView(box, Ui.lp(Ui.MATCH, Ui.WRAP));
        refresh.run();
    }

    private void addToggle(Context c, LinearLayout parent, Prefs prefs, final Listener l, final String key,
                           int titleRes, int subRes) {
        String title = c.getString(titleRes), sub = c.getString(subRes);
        parent.addView(Ui.divider(c, p.cardStroke), Ui.lp(Ui.MATCH, Ui.stroke()));
        LinearLayout r = Ui.row(c);
        LinearLayout t = Ui.col(c);
        t.addView(Ui.text(c, title, 17, p.text, Ui.MEDIUM));
        t.addView(Ui.text(c, sub, 13, p.textDim, Ui.REGULAR), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(4), 0, 0));
        r.addView(t, Ui.lpw(0, Ui.WRAP, 1f));
        ToggleView tv = new ToggleView(c, prefs.get(key), p.accent, Ui.alpha(p.text, 0x26), knob());
        tv.setListener(new ToggleView.Listener() {
            @Override
            public void onToggle(ToggleView v, boolean on) {
                l.onSetting(key, on);
            }
        });
        r.addView(tv, Ui.lpm(Ui.s(p.bento ? 44 : 54), Ui.s(p.bento ? 24 : 30), Ui.s(16), 0, 0, 0)); // Bento: manji, mirniji
        if (Prefs.HIDE_BAR.equals(key) && !SystemBar.hasRoot()) { // bez root-a ne radi: jasno onemogućeno
            tv.setEnabled(false);
            r.setAlpha(0.4f);
        }
        r.setPadding(0, Ui.s(Ui.SP_M), 0, Ui.s(Ui.SP_M));
        parent.addView(r, Ui.lp(Ui.MATCH, Ui.WRAP));
    }

    /** Ručica prekidača: bela u svetlim temama (kao iOS), inače boja teksta. */
    private int knob() {
        if (p.liquid && p.darkUi) return p.onAccent; // bijela traka u Liquid Dark traži tamnu ručicu
        return p.liquid ? 0xFFFFFFFF : p.text;
    }

    /** Naslov kategorije (mala slova u verzalu, prigušeno). */
    private void section(Context c, LinearLayout parent, String t) {
        parent.addView(Ui.text(c, t, 11, p.textFaint, Ui.BOLD), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(12), 0, Ui.s(4)));
    }

    /** Specifikacija uređaja: naziv levo, vrednost desno (tabularne cifre), linija od 1 px u Bento temi. */
    private TextView info(Context c, LinearLayout parent, String k, String v) {
        if (p.bento) parent.addView(Ui.hairline(c, p), Ui.lp(Ui.MATCH, 1));
        LinearLayout r = Ui.row(c);
        r.addView(Ui.text(c, k, 14, p.textFaint, Ui.MEDIUM), Ui.lp(Ui.s(96), Ui.WRAP));
        TextView val = Ui.text(c, v, 14, p.text, Ui.MEDIUM);
        val.setGravity(Gravity.RIGHT);
        r.addView(val, Ui.lpw(0, Ui.WRAP, 1f));
        parent.addView(r, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(4), 0, Ui.s(4)));
        return val;
    }

    public void refresh(BatteryMonitor b, ConnectivityMonitor m) {
        PcBridge.Status ps = PcBridge.status();
        Context c = getContext();
        vPc.setText(ps.online() ? "Online · " + ps.pcName + (ps.memMb > 0 ? " · " + Math.round(ps.memMb) + " MB" : "")
                : (ps.state == PcBridge.SEARCHING ? c.getString(R.string.searching) : "Offline" + (ps.host != null ? " · " + ps.host : "")));
        vPc.setTextColor(ps.online() ? p.accent : p.text);
        Runtime rt = Runtime.getRuntime();
        long used = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        vHeap.setText(used + " MB / " + rt.maxMemory() / (1024 * 1024) + " MB");
        if (b != null && !Float.isNaN(b.tempC)) {
            vBattery.setText(b.level + "% · " + (Math.round(b.tempC * 10) / 10f) + " °C" + (b.charging ? " · " + c.getString(R.string.charging) : ""));
            vBattery.setTextColor(b.hot() ? p.warn : p.text);
        }
        if (m != null) vWifi.setText(m.wifi ? (m.ssid != null ? m.ssid : c.getString(R.string.connected)) + " · " + (m.wifiLevel + 1) + "/4"
                : c.getString(R.string.not_connected));
        vLux.setText(night.hasLightSensor() ? (night.lux() >= 0 ? Math.round(night.lux()) + " lx" : c.getString(R.string.waiting_sensor))
                + " · " + NightController.label(night.mode()) : c.getString(R.string.no_sensor));
        Forecast f = WeatherStore.current();
        vWeather.setText(f == null ? "—" : ("direktno".equals(f.src) ? c.getString(R.string.direct) : f.src) + " · "
                + c.getString(R.string.age_min, Math.max(0, f.ageMin())));
        nightMode.setText(NightController.label(night.mode()));
    }
}
