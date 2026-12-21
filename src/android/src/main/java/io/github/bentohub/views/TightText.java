package io.github.bentohub.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;

/**
 * Veliki brojevi (sat, temperatura, tajmer) bez ascent/descent "vazduha" koji TextView dodaje.
 * Visina = visina cifara. onDraw ne alocira.
 */
public class TightText extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Rect bounds = new Rect();
    private String text = "";
    /** Širina trenutnog teksta (keš: onDraw i onMeasure ne mere ponovo; paint se menja samo bojom). */
    private float textW;
    private float capH;
    private int gravity = Gravity.LEFT;

    public TightText(Context c, float sizePx, int color, Typeface tf) {
        super(c);
        p.setTypeface(tf);
        p.setColor(color);
        p.setTextSize(sizePx);
        p.getTextBounds("0123456789", 0, 10, bounds);
        capH = -bounds.top;
    }

    public void setGravity(int g) {
        gravity = g;
        invalidate();
    }

    public void setColor(int color) {
        p.setColor(color);
        invalidate();
    }

    public void setText(String t) {
        if (t == null) t = "";
        if (t.equals(text)) return;
        float w = p.measureText(t);
        boolean relayout = Math.abs(w - textW) > 0.5f;
        text = t;
        textW = w;
        if (relayout) requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(int wSpec, int hSpec) {
        int w = Math.round(textW) + getPaddingLeft() + getPaddingRight() + 2;
        int h = Math.round(capH) + getPaddingTop() + getPaddingBottom() + 2;
        setMeasuredDimension(resolveSize(w, wSpec), resolveSize(h, hSpec));
    }

    @Override
    protected void onDraw(Canvas c) {
        float tw = textW;
        float x;
        int hg = gravity & Gravity.HORIZONTAL_GRAVITY_MASK;
        if (hg == Gravity.CENTER_HORIZONTAL) x = (getWidth() - tw) / 2f;
        else if (hg == Gravity.RIGHT) x = getWidth() - getPaddingRight() - tw;
        else x = getPaddingLeft();
        float avail = getHeight() - getPaddingTop() - getPaddingBottom();
        float baseline = getPaddingTop() + (avail + capH) / 2f;
        c.drawText(text, x, baseline, p);
    }
}
