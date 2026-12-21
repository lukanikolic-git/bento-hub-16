package io.github.bentohub.ui;

import android.content.Context;
import android.graphics.RectF;
import android.graphics.Paint;
import android.graphics.Canvas;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.github.bentohub.util.Compat;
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

    /** Nazivi kao na iPadOS-u (veliko samo prvo slovo) + ikonica i boja po tabu, kao Apple aplikacije. */
    private static final String[] TABS_LQ = {"Hub", "Zadaci", "Beleške", "Audio", "Fokus"};
    private static final int[] TAB_ICONS = {IconView.HUB, IconView.CHECK, IconView.NOTE, IconView.MUSIC, IconView.FOCUS};
    // plava (Hub), narandžasta (Podsetnici), žuta (Beleške), roze (Muzika), indigo (Fokus)
    private static final int[] TAB_LIGHT = {0xFF007AFF, 0xFFE07800, 0xFFB78A00, 0xFFE8264D, 0xFF5856D6};
    private static final int[] TAB_DARK = {0xFF0A84FF, 0xFFFF9F0A, 0xFFFFD60A, 0xFFFF375F, 0xFF7D7AFF};
    private final IconView[] tabIcons = new IconView[TABS_LQ.length];

    private final Palette p;
    private final TextView[] tabs = new TextView[TABS_LQ.length];
    private final Badge wifi, bt, temp, pc;
    private final IconView gear;

    public TopBar(Context c, Palette pal, final Listener l) {
        super(c);
        p = pal;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        if (!p.bento) {
            // Plutajuća Z2 kapsula unutar iste visine kao v0.5 (62): uvučena ≥ 4 px da pixel-shift ne seče rub
            int ih = Ui.s(62) - Ui.s(6) - Ui.s(2);
            setBackground(new android.graphics.drawable.InsetDrawable(Ui.glassBar(p, ih / 2), Ui.s(8), Ui.s(6), Ui.s(8), Ui.s(2)));
        }
        int hpad = Ui.s(p.tiling || Ui.compact ? Ui.SP_S : (p.bento ? 16 : 20));
        setPadding(hpad, Ui.s(8), hpad, Ui.s(4)); // Bento: poravnato sa ivicom kartica

        // Brend
        View dot = new View(c);
        dot.setBackground(Ui.round(p.accent, 0, 4));
        TextView brand = Ui.text(c, p.tiling ? "[bento]" : "bento", 18, p.text, Ui.BOLD);
        addView(dot, Ui.lpm(Ui.s(10), Ui.s(10), 0, 0, Ui.s(8), 0));
        addView(brand, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, Ui.s(16), 0));
        if (Ui.compact) { // telefon: tabovi, PC i podešavanja imaju prednost nad brendom
            dot.setVisibility(GONE);
            brand.setVisibility(GONE);
        }

        // Tabovi u "pill" grupi
        group = new TabGroup(c);
        if (!p.bento) group.setBackground(Ui.round(p.chip, 0, 22)); // Bento: bez pilule
        group.setPadding(Ui.s(4), Ui.s(4), Ui.s(4), Ui.s(4));
        for (int i = 0; i < TABS_LQ.length; i++) {
            final int idx = i;
            OnClickListener click = new OnClickListener() {
                @Override
                public void onClick(View v) {
                    l.onTab(idx);
                }
            };
            // ikonica u boji taba + naziv; uspravno neaktivni tabovi pokazuju samo ikonicu (kao kompaktni iPadOS)
            LinearLayout tv = Ui.row(c);
            tv.setGravity(Gravity.CENTER);
            int tp = Ui.s(Ui.compact ? 6 : 12);
            tv.setPadding(tp, Ui.s(8), tp, Ui.s(8));
            tv.setMinimumHeight(Ui.s(44)); // cilj dodira ≥ 44
            IconView ic = new IconView(c, TAB_ICONS[i], tabColor(i));
            tv.addView(ic, Ui.lp(Ui.s(18), Ui.s(18)));
            // Tokyo Night: radni prostori kao u i3bar/waybar („1:hub")
            TextView t = Ui.text(c, p.tiling ? (i + 1) + ":" + TABS_LQ[i].toLowerCase(java.util.Locale.ROOT) : TABS_LQ[i],
                    14, p.lq.inkInactive, Ui.MEDIUM);
            tv.addView(t, Ui.lpm(Ui.WRAP, Ui.WRAP, p.tiling ? 0 : Ui.s(8), 0, 0, 0));
            if (p.tiling) ic.setVisibility(GONE); // i3bar: samo „1:hub", bez ikonica (oslobađa mesto za zupčanik)
            tv.setOnClickListener(click);
            Ui.pressFx(tv);
            tabs[i] = t;
            tabIcons[i] = ic;
            group.addView(tv);
        }
        addView(group);

        Ui.flex(this);

        wifi = new Badge(c, IconView.WIFI, "Wi-Fi");
        wifi.label.setVisibility(GONE); // v0.9: Wi-Fi samo ikonica (nivo signala je u ikonici) // uspravno samo ikonica, da stane zupčanik
        bt = new Badge(c, IconView.BT, "BT");
        temp = new Badge(c, IconView.BATTERY, "--%");
        pc = new Badge(c, IconView.PC, PcBridge.label());
        addView(wifi, badgeLp());
        if (Compat.hasBluetooth()) addView(bt, badgeLp()); // samo kad uređaj ima Bluetooth
        addView(temp, badgeLp()); // baterija tableta (temperatura samo kao upozorenje ≥ 40 °C)
        addView(pc, badgeLp());

        IconView moon = circleButton(c, pal.night ? IconView.SUN : IconView.MOON, pal.night ? p.accent : p.textDim);
        moon.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                l.onNightToggle();
            }
        });
        addView(moon, Ui.lpm(Ui.s(40), Ui.s(40), Ui.s(8), 0, 0, 0));
        if (Ui.compact) { // telefon: samo PC (ikonica) i podešavanja; noć/baterija/Wi-Fi su u Podešavanjima
            wifi.setVisibility(GONE);
            bt.setVisibility(GONE);
            temp.setVisibility(GONE);
            pc.label.setVisibility(GONE);
            moon.setVisibility(GONE);
        }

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
        return Ui.lpm(Ui.WRAP, Ui.s(32), Ui.s(8), 0, 0, 0);
    }

    private IconView circleButton(Context c, int type, int color) {
        IconView v = new IconView(c, type, color);
        v.setBackground(Ui.pressable(Ui.oval(p.bento ? 0 : p.chip), Ui.oval(Ui.alpha(p.accent, 0x40))));
        int pad = Ui.s(10);
        v.setPadding(pad, pad, pad, pad);
        return v;
    }

    public void setActive(int screen) {
        for (int i = 0; i < tabs.length; i++) {
            boolean a = i == screen;
            // aktivni: naziv i ikonica u boji taba na „kapi"; neaktivni: prigušena ikonica u boji + sivo mastilo
            int col = tabColor(i);
            if (p.tiling) { // i3bar: aktivni radni prostor = puna plava pozadina, tamno mastilo
                tabs[i].setTextColor(a ? p.onAccent : p.textFaint);
                tabIcons[i].setColor(a ? p.onAccent : p.textFaint);
            } else if (p.bento) { // mirna navigacija: mastilo + podvlaka u akcentu, bez obojenih ikonica
                tabs[i].setTextColor(a ? p.text : p.textFaint);
                tabIcons[i].setColor(a ? p.accent : p.textFaint);
            } else {
                tabs[i].setTextColor(a ? (p.darkUi ? 0xFFFFFFFF : col) : p.lq.inkInactive);
                tabIcons[i].setColor(a ? col : Ui.alpha(col, 0xB8));
            }
            if (Ui.portrait && p.tiling) // uspravno: neaktivni radni prostor = samo broj (kao i3bar)
                tabs[i].setText(a ? (i + 1) + ":" + TABS_LQ[i].toLowerCase(java.util.Locale.ROOT) : String.valueOf(i + 1));
            else if (Ui.portrait) tabs[i].setVisibility(a ? VISIBLE : GONE);
        }
        group.moveTo(screen >= 0 && screen < tabs.length ? screen : -1, screen >= 0 && screen < tabs.length ? tabColor(screen) : 0);
        gear.setColor(screen == MainActivity.SETTINGS ? p.accent : p.textDim);
    }

    public void setBridge(PcBridge.Status s) {
        // mirna traka: boja samo za izuzetak (PC offline = upozorenje)
        int col = s.online() || s.state == PcBridge.SEARCHING ? p.textDim : p.warn;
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
        temp.set(b.level + "%", b.level <= 15 && !b.charging ? p.warn : p.textDim, false);
    }

    public void setConnectivity(ConnectivityMonitor m) {
        wifi.icon.setLevel(m.wifi ? Math.max(1, m.wifiLevel) : -1);
        wifi.set("Wi-Fi", m.wifi ? p.text : p.textFaint, false);
    }

    /** Samo kad uređaj ima Bluetooth: "BT: SPOJEN" / "BT" / "BT off" (badge null = bez promene). */
    public void setBt(String badge, boolean connected) {
        if (badge == null) return;
        bt.set(badge, connected ? p.accent : p.textFaint, false);
    }

    private TabGroup group;

    /** UI se gradi ponovo: zaustavi animaciju „kapi" da animator ne drži staru traku. */
    public void release() {
        if (group.anim != null) group.anim.cancel();
    }

    private int tabColor(int i) {
        if (p.lq.mode == Palette.MODE_AMBER || p.bento) return p.accent;
        return (p.lq.mode == Palette.MODE_DARK ? TAB_DARK : TAB_LIGHT)[i];
    }

    /** Linearno mešanje dve ARGB boje (bez alokacija). */
    private static int mix(int a, int b, float f) {
        int aa = a >>> 24, ar = (a >> 16) & 255, ag = (a >> 8) & 255, ab = a & 255;
        int ba = b >>> 24, br = (b >> 16) & 255, bg = (b >> 8) & 255, bb = b & 255;
        return ((int) (aa + (ba - aa) * f) << 24) | ((int) (ar + (br - ar) * f) << 16)
                | ((int) (ag + (bg - ag) * f) << 8) | (int) (ab + (bb - ab) * f);
    }

    /**
     * Grupa tabova sa „tečnom kapi" (Liquid): bela kapsula iza aktivnog taba, ivice se kreću odvojeno
     * (vodeća usporava, zadnja kasni uz blag overshoot) ~240 ms. Bez canvas.scale i bez novih shadera.
     */
    private final class TabGroup extends LinearLayout {
        private final Paint pill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rf = new RectF();
        /** Decelerate(1.6) i Overshoot(0.9) kao formule (iste krive kao Android interpolatori, bez objekata). */
        private float lead(float f) {
            return (float) (1.0 - Math.pow(1.0 - f, 3.2));
        }

        private float trail(float f) {
            float t = f - 1f;
            return t * t * (1.9f * t + 0.9f) + 1f;
        }

        private android.animation.ValueAnimator anim;
        private float pl, pr, fromL, fromR, toL, toR;
        private int target = -1;
        private boolean moving;

        TabGroup(Context c) {
            super(c);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setWillNotDraw(false);
            pill.setColor(p.bento ? p.accent : p.lq.pill);
            shadow.setColor(p.lq.pillShadow);
        }

        void moveTo(int idx, int color) {
            target = idx;
            if (idx >= 0 && !p.bento) {
                // svetlo: bela kap sa daškom boje taba; tamno: obojeno staklo (boja taba ~25 %)
                pill.setColor(p.lq.mode == Palette.MODE_DARK ? (color & 0x00FFFFFF) | 0x47000000
                        : (p.lq.mode == Palette.MODE_AMBER ? p.lq.pill : mix(0xFFFFFFFF, color | 0xFF000000, 0.10f)));
            }
            if (idx < 0 || getWidth() == 0) {
                invalidate();
                return;
            }
            View t = getChildAt(idx);
            toL = t.getLeft();
            toR = t.getRight();
            if (pr <= pl) { // prvi put: bez animacije
                pl = toL;
                pr = toR;
                invalidate();
                return;
            }
            fromL = pl;
            fromR = pr;
            moving = toL > fromL;
            if (anim == null) {
                anim = android.animation.ValueAnimator.ofFloat(0f, 1f);
                anim.setDuration(240);
                anim.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() {
                    @Override
                    public void onAnimationUpdate(android.animation.ValueAnimator a) {
                        float f = a.getAnimatedFraction(); // = vrednost ofFloat(0, 1), bez Float boxing-a po frejmu
                        float fl = lead(f);
                        float ft = trail(Math.max(0f, (f - 0.12f) / 0.88f));
                        pl = fromL + (toL - fromL) * (moving ? ft : fl);
                        pr = fromR + (toR - fromR) * (moving ? fl : ft);
                        invalidate();
                    }
                });
            }
            anim.cancel();
            anim.start();
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            if (target >= 0 && target < getChildCount()) { // rotacija/raspored: odmah na mesto
                if (anim != null) anim.cancel();
                View v = getChildAt(target);
                pl = v.getLeft();
                pr = v.getRight();
            }
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            if (target < 0 || pr <= pl) return;
            if (p.tiling) { // i3bar fokus: oštar pravougaonik koji klizi (Hyprland kriva)
                rf.set(pl, getPaddingTop(), pr, getHeight() - getPaddingBottom());
                c.drawRect(rf, pill);
                return;
            }
            if (p.bento) { // podvlaka 2 px ispod aktivnog taba (bez balona)
                float inset = Ui.s(10);
                rf.set(pl + inset, getHeight() - getPaddingBottom() - 3, pr - inset, getHeight() - getPaddingBottom() - 1);
                c.drawRect(rf, pill);
                return;
            }
            float top = getPaddingTop(), bot = getHeight() - getPaddingBottom();
            float r = (bot - top) / 2f; // koncentrično: 22 − 4 = 18
            rf.set(pl, top + 1, pr, bot + 1);
            c.drawRoundRect(rf, r, r, shadow);
            rf.set(pl, top, pr, bot);
            c.drawRoundRect(rf, r, r, pill);
        }
    }

    /** Statusni "pill" bedž: ikonica + tekst. */
    private final class Badge extends LinearLayout {
        final IconView icon;
        final TextView label;
        /** Pozadine se prave jednom (ne pri svakom statusu PC-a na 2 s); null u Bento temi. */
        private final android.graphics.drawable.Drawable normalBg, alertBg;
        private String shownText;
        private int shownColor;
        private boolean shownAlert;

        Badge(Context c, int iconType, String text) {
            super(c);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(Ui.s(12), 0, Ui.s(12), 0);
            if (p.bento) { // Bento: status kao običan tekst
                normalBg = alertBg = null;
            } else {
                normalBg = Ui.round(p.chip, p.cardStroke, 16);
                alertBg = Ui.round(Ui.alpha(p.warn, 0x26), Ui.alpha(p.warn, 0x80), 16);
                setBackground(normalBg);
            }
            icon = new IconView(c, iconType, p.textDim);
            addView(icon, Ui.lpm(Ui.s(16), Ui.s(16), 0, 0, Ui.s(8), 0));
            label = Ui.text(c, text, 12.5f, p.textDim, Ui.MEDIUM);
            addView(label);
            shownText = text;
            shownColor = p.textDim;
        }

        /** Menja samo ono što se zaista promenilo (bez requestLayout/invalidate i novih objekata pri istom stanju). */
        void set(String text, int color, boolean alert) {
            if (!text.equals(shownText)) {
                label.setText(text);
                shownText = text;
            }
            if (color != shownColor) {
                label.setTextColor(color);
                icon.setColor(color);
                shownColor = color;
            }
            if (normalBg != null && alert != shownAlert) {
                setBackground(alert ? alertBg : normalBg);
                shownAlert = alert;
            }
        }
    }
}
