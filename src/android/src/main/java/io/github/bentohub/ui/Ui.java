package io.github.bentohub.ui;

import android.app.Activity;
import android.content.Context;
import android.graphics.Point;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.github.bentohub.R;
import io.github.bentohub.util.Lang;

/**
 * Dizajn jedinice: 1024x720 horizontalno, 720x1024 uspravno. Sve dimenzije idu kroz s().
 * Faktor S (px po jedinici) je ograničen u dp: tablet 0,6–1,75 dp, telefon (najuža strana < 600 dp) ≥ 0,85 dp
 * da tekst (najmanje 13 jedinica ≈ 11 dp) i ciljevi dodira (44 ≈ 37 dp) ostanu upotrebljivi; tada je ekran uži od
 * dizajna, pa telefon dobija jednu kolonu (flip/flipCompact) i ekrane u ScrollView-u (MainActivity).
 */
public final class Ui {
    public static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    public static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    public static float S = 1f;
    public static int screenW, screenH, densityDpi;
    public static float density = 1f;
    public static boolean portrait;
    /** Telefon: najuža strana prozora < 600 dp (jedna kolona, skrolovanje, sažeta gornja traka i dok). */
    public static boolean compact;
    /** Granice faktora skale u dp po dizajn jedinici. */
    private static final float SDP_MIN_TABLET = 0.6f, SDP_MIN_PHONE = 0.85f, SDP_MAX = 1.75f;
    public static Typeface LIGHT, REGULAR, MEDIUM, BOLD;
    /** Veliki brojevi (sat, temperatura, FOKUS): Inter Display = najbliže SF Pro Display. */
    public static Typeface DISPLAY;
    private static String family;

    private Ui() { }

    /**
     * Stvarni prostor aplikacije (meri ga koren UI-a). Uspravno neki tableti preko getSize() prijavljuju punu visinu,
     * pa bi donja traka završila ispod sistemske trake. Vraća true ako se veličina promenila.
     */
    public static boolean setSize(int w, int h) {
        if (w <= 0 || h <= 0 || (Math.abs(w - screenW) < 3 && Math.abs(h - screenH) < 3)) return false;
        screenW = w;
        screenH = h;
        portrait = h > w;
        float d = density > 0f ? density : 1f;
        compact = Math.min(w, h) / d < 600f;
        float raw = portrait ? Math.min(w / 720f, h / 1024f) : Math.min(w / 1024f, h / 720f);
        float lo = (compact ? SDP_MIN_PHONE : SDP_MIN_TABLET) * d, hi = SDP_MAX * d;
        S = Math.max(lo, Math.min(hi, raw));
        return true;
    }

    public static void init(Activity a) {
        Point p = new Point();
        a.getWindowManager().getDefaultDisplay().getSize(p);
        DisplayMetrics dm = a.getResources().getDisplayMetrics();
        density = dm.density;
        densityDpi = dm.densityDpi;
        setSize(p.x, p.y);
        if (LIGHT == null) setFont(a, "inter");
    }

    /**
     * Porodica fonta: "inter" (SF stil, podrazumevano), "manrope", "jetbrains" (JetBrains Mono NFM).
     * Učitava se samo izabrana porodica (~165 KB u memoriji), stari Typeface oslobađa GC.
     */
    public static void setFont(Context a, String f) {
        if (f == null) f = "inter";
        if (f.equals(family) && LIGHT != null) return;
        family = f;
        if ("manrope".equals(f)) {
            LIGHT = load(a, "Manrope-Light.ttf", "sans-serif-light");
            REGULAR = load(a, "Manrope-Regular.ttf", "sans-serif");
            MEDIUM = load(a, "Manrope-SemiBold.ttf", "sans-serif");
            BOLD = load(a, "Manrope-Bold.ttf", "sans-serif");
            DISPLAY = MEDIUM;
        } else if ("jetbrains".equals(f)) {
            LIGHT = load(a, "JetBrainsMonoNFM-Light.ttf", "monospace");
            REGULAR = load(a, "JetBrainsMonoNFM-Regular.ttf", "monospace");
            MEDIUM = load(a, "JetBrainsMonoNFM-SemiBold.ttf", "monospace");
            BOLD = load(a, "JetBrainsMonoNFM-Bold.ttf", "monospace");
            DISPLAY = MEDIUM;
        } else {
            LIGHT = load(a, "Inter-Light.ttf", "sans-serif-light");
            REGULAR = load(a, "Inter-Regular.ttf", "sans-serif");
            MEDIUM = load(a, "Inter-SemiBold.ttf", "sans-serif");
            BOLD = load(a, "Inter-Bold.ttf", "sans-serif");
            DISPLAY = load(a, "InterDisplay-SemiBold.ttf", "sans-serif");
        }
    }

    public static String fontLabel(String f) {
        return "manrope".equals(f) ? "Manrope" : ("jetbrains".equals(f) ? "JetBrains Mono NFM" : Lang.s(R.string.font_inter));
    }

    private static Typeface load(Context c, String file, String fallback) {
        try {
            return Typeface.createFromAsset(c.getAssets(), "fonts/" + file);
        } catch (RuntimeException e) {
            return Typeface.create(fallback, Typeface.NORMAL);
        }
    }

    /**
     * Uspravno: dvokolonski red postaje kolona. Deca sa težinom (širina 0) dobijaju punu širinu i visinu po
     * težini; levi razmak postaje gornji. Horizontalno ne radi ništa (nula troška).
     */
    public static void flip(LinearLayout l) {
        if (!portrait) return;
        l.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < l.getChildCount(); i++) {
            ViewGroup.LayoutParams g = l.getChildAt(i).getLayoutParams();
            if (!(g instanceof LinearLayout.LayoutParams)) continue;
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) g;
            if (lp.width != 0) continue;
            lp.width = MATCH;
            lp.height = 0;
            if (lp.leftMargin > 0) {
                lp.topMargin = lp.leftMargin;
                lp.leftMargin = 0;
            }
        }
    }

    /** Telefon uspravno: i redovi koji na tabletu ostaju u dve kolone postaju kolona. */
    public static void flipCompact(LinearLayout l) {
        if (compact) flip(l);
    }

    /** Fiksna širina (px) najviše do širine ekrana minus margine — za dugmad i kartice zadate u jedinicama. */
    public static int fitW(int px) {
        int max = screenW - 2 * s(SP_L);
        return max > 0 ? Math.min(px, max) : px;
    }

    public static int s(float v) {
        int r = Math.round(v * S);
        return (v > 0 && r < 1) ? 1 : r;
    }

    public static int stroke() {
        return Math.max(1, Math.round(S));
    }

    public static int alpha(int color, int a) {
        return (color & 0x00FFFFFF) | ((a & 0xFF) << 24);
    }

    public static TextView text(Context c, CharSequence t, float size, int color, Typeface tf) {
        TextView tv = new TextView(c);
        tv.setText(t);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, s(Math.max(13f, size))); // v0.8.1: ništa sitnije od 13 (čita se sa 1–4 m)
        tv.setTextColor(color);
        tv.setTypeface(tf);
        tv.setIncludeFontPadding(false);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        return tv;
    }

    public static TextView para(Context c, CharSequence t, float size, int color, int maxLines) {
        TextView tv = text(c, t, size, color, REGULAR);
        tv.setSingleLine(false);
        tv.setMaxLines(maxLines);
        tv.setLineSpacing(0f, 1.15f);
        return tv;
    }

    public static GradientDrawable round(int fill, int strokeColor, float radius) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        g.setCornerRadius(tiling ? 0 : s(radius));
        if (strokeColor != 0) g.setStroke(stroke(), strokeColor);
        return g;
    }

    public static GradientDrawable oval(int fill) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(fill);
        return g;
    }

    /**
     * Bento Glass hijerarhija: nivo 1 = staklo (samo glavne zone), nivo 2 = ravna zatamnjena površina,
     * nivo 3 = bez okvira (tekst + linija od 1 px). Liquid/Mocha: hero je isto što i kartica.
     */
    public static Drawable hero(Palette p) {
        if (p.tiling) return window(p, true);
        if (p.bento) return new io.github.bentohub.views.LiquidGlassDrawable(p, io.github.bentohub.views.LiquidGlassDrawable.Z1, s(18), true);
        return card(p);
    }

    /** Nivo 2 (Bento): ravna površina bez ruba i senke. */
    public static Drawable flat(Palette p) {
        if (p.tiling) return window(p, false);
        return round(p.inner, 0, 16);
    }

    /** i3/Sway prozor: neprozirna površina, oštri uglovi; glavna zona ima fokus okvir 2 px u akcentu. */
    public static Drawable window(Palette p, boolean focused) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(focused ? p.lq.z1[0] : p.inner);
        g.setStroke(focused ? Math.max(2, stroke() * 2) : stroke(), focused ? p.accent : p.lq.rim[0]);
        return g;
    }

    /** Linija od 1 px (Bento razdelnik umesto kutija). */
    public static View hairline(Context c, Palette p) {
        View v = new View(c);
        v.setBackgroundColor(p.cardStroke);
        return v;
    }

    /** Kartica: Liquid Glass (Z1, senka + kosina); u Bento temi ravna površina (nivo 2). */
    public static Drawable card(Palette p) {
        if (p.bento) return flat(p);
        return new io.github.bentohub.views.LiquidGlassDrawable(p, io.github.bentohub.views.LiquidGlassDrawable.Z1, s(24), true);
    }

    /** Pritisak (bez RippleDrawable): dugme se spusti 1 px i vrati; klik ostaje na OnClickListener-u. */
    public static void pressFx(View v) {
        v.setOnTouchListener(PRESS);
    }

    private static final View.OnTouchListener PRESS = new View.OnTouchListener() {
        @Override
        public boolean onTouch(View v, android.view.MotionEvent e) {
            int a = e.getActionMasked();
            if (a == android.view.MotionEvent.ACTION_DOWN) v.animate().translationY(1f).setDuration(60).start();
            else if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL)
                v.animate().translationY(0f).setDuration(140).start();
            return false;
        }
    };

    /** Liquid: klizači postaju kapsule kao u Control Center-u. */
    public static void slider(io.github.bentohub.views.LevelBar b, Palette p) {
        if (!p.bento) b.setChunky(p.lq.sliderTrack, p.lq.sliderFill); // Bento: tanka mirna traka
    }

    /** Gusta lista (zadaci, beleške, audio): više „mleka" radi čitljivosti sa 3–4 m. */
    public static Drawable cardDense(Palette p) {
        if (p.bento) return flat(p);
        return new io.github.bentohub.views.LiquidGlassDrawable(p, io.github.bentohub.views.LiquidGlassDrawable.DENSE, s(24), true);
    }

    /** Z2 plutajuća traka (gornja/donja traka, brifing): kapsula iznad sadržaja. */
    public static Drawable glassBar(Palette p, int radiusPx) {
        if (p.tiling) return window(p, false);
        if (p.bento) return round(p.inner, p.cardStroke, 14); // mirna ravna traka sa linijom od 1 px
        return new io.github.bentohub.views.LiquidGlassDrawable(p, io.github.bentohub.views.LiquidGlassDrawable.Z2, radiusPx, true);
    }

    /** Pritisnuto stanje bez RippleDrawable-a (API 16). */
    public static Drawable pressable(Drawable normal, Drawable pressed) {
        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sl.addState(new int[0], normal);
        return sl;
    }

    /** Dugmad su kapsule (Liquid Glass): radijus veći od pola visine, Skia ga sama ograniči. */
    public static Drawable pill(int fill, int pressedFill, int strokeColor, float radius) {
        return pressable(round(fill, strokeColor, 100), round(pressedFill, strokeColor, 100));
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    // ---------------------------------------------------------------- Razmaci (v0.7.1)
    /**
     * Jedna skala za celu aplikaciju (4-pt mreža): 4 · 8 · 12 · 16 · 20 · 24 · 32.
     * Pravila: margina ekrana = razmak između kartica = 16; unutrašnji razmak svake kartice = 20;
     * naslov → sadržaj 12; redovi liste 8; ikonica → tekst 8 (mala) ili 12 (naslovna); nova sekcija 24.
     */
    /** Tokyo Night / tiling: oštri uglovi (i3), razmaci 8 (i3-gaps). Postavlja MainActivity pre izgradnje UI-a. */
    public static boolean tiling;

    public static final int SP_XS = 4, SP_S = 8, SP_M = 12, SP_L = 16, SP_CARD = 20, SP_XL = 24, SP_XXL = 32;

    /** Razmak između kartica/kolona (isti kao margina ekrana). */
    public static int gutter() {
        return s(tiling ? SP_S : SP_L);
    }

    /** Koren ekrana: margina 16 levo/desno/dole, 8 ispod gornje trake. */
    public static void padScreen(View v) {
        int m = s(tiling ? SP_S : SP_L);
        v.setPadding(m, s(SP_S), m, m);
    }

    /** Unutrašnji razmak kartice (svi nivoi, sve teme). */
    public static void padCard(View v) {
        int c = s(tiling ? SP_L : SP_CARD);
        v.setPadding(c, c, c, c);
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lpw(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    public static LinearLayout.LayoutParams lpm(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(l, t, r, b);
        return p;
    }

    public static View space(Context c) {
        return new View(c);
    }

    /** Prazan prostor koji gura ostale elemente (weight=1). */
    public static void flex(LinearLayout parent) {
        parent.addView(new View(parent.getContext()), lpw(0, 0, 1f));
    }

    public static void flexV(LinearLayout parent) {
        parent.addView(new View(parent.getContext()), lpw(MATCH, 0, 1f));
    }

    public static View divider(Context c, int color) {
        View v = new View(c);
        v.setBackgroundColor(color);
        return v;
    }
}
