package io.github.bentohub.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.github.bentohub.BuildConfig;
import io.github.bentohub.sync.PcBridge;
import io.github.bentohub.sys.BatteryMonitor;
import io.github.bentohub.sys.ConnectivityMonitor;
import io.github.bentohub.views.IconView;

/** Tanka gornja traka: tabovi, statusni bedževi, noćni režim, podešavanja. */
public class TopBar extends LinearLayout {
    public interface Listener {
        void onTab(int screen);

        void onNightToggle();

        void onSettings();
    }

    private static final String[] TABS = {"HUB", "ZADACI", "BELEŠKE", "AUDIO", "FOKUS"};

    private final Palette p;
    private final TextView[] tabs = new TextView[TABS.length];
    private final Badge wifi, bt, temp, pc;
    private final IconView gear;

    public TopBar(Context c, Palette pal, final Listener l) {
        super(c);
        p = pal;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setPadding(Ui.s(16), Ui.s(8), Ui.s(16), Ui.s(4));

        // Brend
        View dot = new View(c);
        dot.setBackground(Ui.round(p.accent, 0, 4));
        addView(dot, Ui.lpm(Ui.s(10), Ui.s(10), 0, 0, Ui.s(8), 0));
        addView(Ui.text(c, "bento", 18, p.text, Ui.BOLD), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, Ui.s(16), 0));

        // Tabovi u "pill" grupi
        LinearLayout group = Ui.row(c);
        group.setBackground(Ui.round(p.chip, p.cardStroke, 22));
        group.setPadding(Ui.s(4), Ui.s(4), Ui.s(4), Ui.s(4));
        for (int i = 0; i < TABS.length; i++) {
            TextView t = Ui.text(c, TABS[i], 13.5f, p.textDim, Ui.BOLD);
            t.setGravity(Gravity.CENTER);
            int hp = Ui.s(Ui.portrait ? 9 : 14);
            t.setPadding(hp, Ui.s(9), hp, Ui.s(9));
            final int idx = i;
            t.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    l.onTab(idx);
                }
            });
            tabs[i] = t;
            group.addView(t);
        }
        addView(group);

        Ui.flex(this);

        wifi = new Badge(c, IconView.WIFI, "Wi-Fi");
        if (Ui.portrait) wifi.label.setVisibility(GONE); // uspravno samo ikonica, da stane zupčanik
        bt = new Badge(c, IconView.BT, "BT");
        temp = new Badge(c, IconView.BATTERY, "--%");
        pc = new Badge(c, IconView.PC, PcBridge.label());
        addView(wifi, badgeLp());
        if (BuildConfig.HAS_BLUETOOTH) addView(bt, badgeLp());
        addView(temp, badgeLp()); // baterija tableta (temperatura samo kao upozorenje ≥ 40 °C)
        addView(pc, badgeLp());

        IconView moon = circleButton(c, pal.night ? IconView.SUN : IconView.MOON, pal.night ? p.accent : p.textDim);
        moon.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                l.onNightToggle();
            }
        });
        addView(moon, Ui.lpm(Ui.s(40), Ui.s(40), Ui.s(6), 0, 0, 0));

        gear = circleButton(c, IconView.GEAR, p.textDim);
        gear.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                l.onSettings();
            }
        });
        addView(gear, Ui.lpm(Ui.s(40), Ui.s(40), Ui.s(8), 0, 0, 0));
    }

    private LayoutParams badgeLp() {
        return Ui.lpm(Ui.WRAP, Ui.s(32), Ui.s(6), 0, 0, 0);
    }

    private IconView circleButton(Context c, int type, int color) {
        IconView v = new IconView(c, type, color);
        v.setBackground(Ui.pressable(Ui.oval(p.chip), Ui.oval(Ui.alpha(p.accent, 0x40))));
        int pad = Ui.s(10);
        v.setPadding(pad, pad, pad, pad);
        return v;
    }

    public void setActive(int screen) {
        for (int i = 0; i < tabs.length; i++) {
            boolean a = i == screen;
            tabs[i].setBackground(a ? Ui.round(Ui.alpha(p.accent, 0x30), Ui.alpha(p.accent, 0x50), 18) : null);
            tabs[i].setTextColor(a ? p.text : p.textDim);
        }
        gear.setColor(screen == MainActivity.SETTINGS ? p.accent : p.textDim);
    }

    public void setBridge(PcBridge.Status s) {
        int col = s.online() ? p.accent : (s.state == PcBridge.SEARCHING ? p.textDim : p.textFaint);
        pc.set(PcBridge.label(), col, false);
    }

    /** Nivo baterije; puni se = akcent boja. Samo kad je tablet vruć (≥ 40 °C) prikazuje temperaturu, upozorenjem. */
    public void setBattery(BatteryMonitor b) {
        if (b.hot()) {
            temp.icon.setType(IconView.THERMO);
            temp.set(Math.round(b.tempC) + "°C", p.warn, true);
            return;
        }
        temp.icon.setType(IconView.BATTERY);
        temp.icon.setLevel(b.level);
        if (b.level < 0) {
            temp.set("--%", p.textDim, false);
            return;
        }
        temp.set(b.level + "%", b.charging ? p.accent : (b.level <= 15 ? p.warn : p.textDim), false);
    }

    public void setConnectivity(ConnectivityMonitor m) {
        wifi.icon.setLevel(m.wifi ? Math.max(1, m.wifiLevel) : -1);
        wifi.set("Wi-Fi", m.wifi ? p.text : p.textFaint, false);
    }

    /** Samo bt varijanta: "BT: SPOJEN" / "BT" / "BT off". */
    public void setBt(String badge, boolean connected) {
        if (badge == null) return;
        bt.set(badge, connected ? p.accent : p.textFaint, false);
    }

    /** Statusni "pill" bedž: ikonica + tekst. */
    private final class Badge extends LinearLayout {
        final IconView icon;
        final TextView label;

        Badge(Context c, int iconType, String text) {
            super(c);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(Ui.s(10), 0, Ui.s(12), 0);
            setBackground(Ui.round(p.chip, p.cardStroke, 16));
            icon = new IconView(c, iconType, p.textDim);
            addView(icon, Ui.lpm(Ui.s(16), Ui.s(16), 0, 0, Ui.s(6), 0));
            label = Ui.text(c, text, 12.5f, p.textDim, Ui.MEDIUM);
            addView(label);
        }

        void set(String text, int color, boolean alert) {
            label.setText(text);
            label.setTextColor(color);
            icon.setColor(color);
            setBackground(alert ? Ui.round(Ui.alpha(p.warn, 0x26), Ui.alpha(p.warn, 0x80), 16)
                    : Ui.round(p.chip, p.cardStroke, 16));
        }
    }

    /** Pomoćno: kontejner bez dodatnih slojeva. */
    static FrameLayout.LayoutParams fill() {
        return new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH);
    }
}
