package io.github.bentohub.ui;

import android.content.Context;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.github.bentohub.data.Prefs;
import io.github.bentohub.sync.PcBridge;
import io.github.bentohub.sys.BatteryMonitor;
import io.github.bentohub.sys.ConnectivityMonitor;
import io.github.bentohub.views.IconView;
import io.github.bentohub.views.ToggleView;

/** Osnovna podešavanja + informacije o uređaju. */
public class SettingsScreen extends LinearLayout {
    public interface Listener {
        void onSetting(String key, boolean value);

        void onBackToHub();
    }

    private final Palette p;
    private final TextView vHeap, vBattery, vWifi, vBt, vPc;

    public SettingsScreen(Context c, Palette pal, Prefs prefs, final Listener l) {
        super(c);
        p = pal;
        setOrientation(HORIZONTAL);
        setPadding(Ui.s(16), Ui.s(10), Ui.s(16), Ui.s(16));

        LinearLayout left = Ui.col(c);
        left.setBackground(Ui.card(p));
        left.setPadding(Ui.s(26), Ui.s(22), Ui.s(26), Ui.s(16));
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
        left.addView(head, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, Ui.s(10)));

        addToggle(c, left, prefs, l, Prefs.NIGHT, "Noćni režim", "Smiren tamni ton, topli akcenat, niža osvetljenost");
        addToggle(c, left, prefs, l, Prefs.PIXEL_SHIFT, "Pixel-shift", "Pomera sadržaj 1–2 px svaka 3 minuta");
        addToggle(c, left, prefs, l, Prefs.AUTO_RETURN, "Auto-povratak u HUB", "Posle 90 s neaktivnosti (ne tokom FOKUS-a)");
        addToggle(c, left, prefs, l, Prefs.KEEP_ON, "Ekran uvek uključen", "FLAG_KEEP_SCREEN_ON dok je aplikacija otvorena");
        addToggle(c, left, prefs, l, Prefs.KIOSK, "Kiosk / početni ekran", "Posle uključivanja pritisni Home i izaberi Bento Hub");
        addView(left, Ui.lpw(0, Ui.MATCH, 1.4f));

        LinearLayout right = Ui.col(c);
        right.setBackground(Ui.card(p));
        right.setPadding(Ui.s(26), Ui.s(22), Ui.s(26), Ui.s(22));
        right.addView(Ui.text(c, "Uređaj", 20, p.text, Ui.MEDIUM), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, 0, Ui.s(14)));
        info(c, right, "Android", Build.VERSION.RELEASE + " · API " + Build.VERSION.SDK_INT);
        info(c, right, "Model", Build.MANUFACTURER + " " + Build.MODEL);
        info(c, right, "Ekran", Ui.screenW + "×" + Ui.screenH + " · " + Ui.densityDpi + " dpi");
        vHeap = info(c, right, "Java heap", "—");
        vBattery = info(c, right, "Baterija", "—");
        vWifi = info(c, right, "Wi-Fi", "—");
        vBt = info(c, right, "Bluetooth", "—");
        vPc = info(c, right, "PC Bridge", "—");
        Ui.flexV(right);
        right.addView(Ui.text(c, "Bento Hub 16 · v0.2.1 · Faza 1", 12, p.textFaint, Ui.MEDIUM));
        LayoutParams rlp = Ui.lpw(0, Ui.MATCH, 1f);
        rlp.leftMargin = Ui.s(14);
        addView(right, rlp);
    }

    private void addToggle(Context c, LinearLayout parent, Prefs prefs, final Listener l, final String key,
                           String title, String sub) {
        if (parent.getChildCount() > 1) parent.addView(Ui.divider(c, p.cardStroke), Ui.lp(Ui.MATCH, Ui.stroke()));
        LinearLayout r = Ui.row(c);
        LinearLayout t = Ui.col(c);
        t.addView(Ui.text(c, title, 17, p.text, Ui.MEDIUM));
        t.addView(Ui.text(c, sub, 13, p.textDim, Ui.REGULAR), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(5), 0, 0));
        r.addView(t, Ui.lpw(0, Ui.WRAP, 1f));
        ToggleView tv = new ToggleView(c, prefs.get(key), p.accent, Ui.alpha(p.text, 0x26), p.text);
        tv.setListener(new ToggleView.Listener() {
            @Override
            public void onToggle(ToggleView v, boolean on) {
                l.onSetting(key, on);
            }
        });
        r.addView(tv, Ui.lpm(Ui.s(54), Ui.s(30), Ui.s(16), 0, 0, 0));
        parent.addView(r, Ui.lpw(Ui.MATCH, 0, 1f));
    }

    private TextView info(Context c, LinearLayout parent, String k, String v) {
        LinearLayout r = Ui.row(c);
        r.addView(Ui.text(c, k, 14, p.textFaint, Ui.MEDIUM), Ui.lp(Ui.s(110), Ui.WRAP));
        TextView val = Ui.text(c, v, 14, p.text, Ui.MEDIUM);
        val.setGravity(Gravity.RIGHT);
        r.addView(val, Ui.lpw(0, Ui.WRAP, 1f));
        parent.addView(r, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(7), 0, Ui.s(7)));
        return val;
    }

    public void refresh(BatteryMonitor b, ConnectivityMonitor m) {
        PcBridge.Status ps = PcBridge.status();
        vPc.setText(ps.online() ? "Online · " + ps.pcName + " · " + ps.host
                : (ps.state == PcBridge.SEARCHING ? "traži…" : "Offline" + (ps.host != null ? " · " + ps.host : "")));
        vPc.setTextColor(ps.online() ? p.accent : p.text);
        Runtime rt = Runtime.getRuntime();
        long used = (rt.totalMemory() - rt.freeMemory()) / (1024 * 1024);
        vHeap.setText(used + " MB / " + rt.maxMemory() / (1024 * 1024) + " MB");
        if (b != null && !Float.isNaN(b.tempC)) {
            vBattery.setText(b.level + "% · " + (Math.round(b.tempC * 10) / 10f) + " °C" + (b.charging ? " · puni se" : ""));
            vBattery.setTextColor(b.hot() ? p.warn : p.text);
        }
        if (m != null) {
            vWifi.setText(m.wifi ? (m.ssid != null ? m.ssid : "povezan") + " · " + (m.wifiLevel + 1) + "/4" : "nije povezan");
            String bt;
            switch (m.bt) {
                case ConnectivityMonitor.BT_A2DP: bt = "A2DP povezan"; break;
                case ConnectivityMonitor.BT_ON: bt = "uključen"; break;
                case ConnectivityMonitor.BT_OFF: bt = "isključen"; break;
                default: bt = "nije dostupan"; break;
            }
            vBt.setText(bt);
        }
    }
}
