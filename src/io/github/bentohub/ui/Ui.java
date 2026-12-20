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

/** Dizajn jedinice: 1024x720 (landscape, sa sistemskom trakom). Sve dimenzije idu kroz s(). */
public final class Ui {
    public static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT;
    public static final int WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    public static float S = 1f;
    public static int screenW, screenH, densityDpi;
    public static float density = 1f;
    public static Typeface LIGHT, REGULAR, MEDIUM, BOLD;

    private Ui() { }

    public static void init(Activity a) {
        Point p = new Point();
        a.getWindowManager().getDefaultDisplay().getSize(p);
        screenW = Math.max(p.x, p.y);
        screenH = Math.min(p.x, p.y);
        DisplayMetrics dm = a.getResources().getDisplayMetrics();
        density = dm.density;
        densityDpi = dm.densityDpi;
        S = Math.min(screenW / 1024f, screenH / 720f);
        if (LIGHT == null) {
            LIGHT = load(a, "Manrope-Light.ttf", "sans-serif-light");
            REGULAR = load(a, "Manrope-Regular.ttf", "sans-serif");
            MEDIUM = load(a, "Manrope-SemiBold.ttf", "sans-serif");
            BOLD = load(a, "Manrope-Bold.ttf", "sans-serif");
        }
    }

    private static Typeface load(Context c, String file, String fallback) {
        try {
            return Typeface.createFromAsset(c.getAssets(), "fonts/" + file);
        } catch (RuntimeException e) {
            return Typeface.create(fallback, Typeface.NORMAL);
        }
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
        tv.setTextSize(TypedValue.COMPLEX_UNIT_PX, s(size));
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
        g.setCornerRadius(s(radius));
        if (strokeColor != 0) g.setStroke(stroke(), strokeColor);
        return g;
    }

    public static GradientDrawable oval(int fill) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(fill);
        return g;
    }

    public static GradientDrawable card(Palette p) {
        return round(p.cardFill, p.cardStroke, 18);
    }

    /** Pritisnuto stanje bez RippleDrawable-a (API 16). */
    public static Drawable pressable(Drawable normal, Drawable pressed) {
        StateListDrawable sl = new StateListDrawable();
        sl.addState(new int[]{android.R.attr.state_pressed}, pressed);
        sl.addState(new int[0], normal);
        return sl;
    }

    public static Drawable pill(int fill, int pressedFill, int strokeColor, float radius) {
        return pressable(round(fill, strokeColor, radius), round(pressedFill, strokeColor, radius));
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
