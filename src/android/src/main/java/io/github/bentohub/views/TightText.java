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
 * Visina = visina cifara. Ako tekst ne staje u širinu koju roditelj daje (uzak telefon), veličina se u onMeasure
 * smanji tačno koliko treba (nikad preko zadate). onDraw ne alocira.
 */
public class TightText extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Rect bounds = new Rect();
    private String text = "";
    /** Širina trenutnog teksta (keš: onDraw i onMeasure ne mere ponovo; paint se menja samo bojom). */
    private float textW;
    private float capH;
    private int gravity = Gravity.LEFT;
    /** Zadata (najveća) veličina; stvarna može biti manja kad tekst ne staje. */
    private final float maxSize;

    public TightText(Context c, float sizePx, int color, Typeface tf) {
        super(c);
        maxSize = sizePx;
        p.setTypeface(tf);
        p.setColor(color);
        applySize(sizePx);
    }

    private void applySize(float size) {
        p.setTextSize(size);
        p.getTextBounds("0123456789", 0, 10, bounds);
        capH = -bounds.top;
        textW = p.measureText(text);
    }

    /** Najveća veličina ≤ maxSize pri kojoj tekst staje u avail px (0 = bez ograničenja). */
    private void fit(int avail) {
        float size = maxSize;
        if (avail > 0 && text.length() > 0) {
            p.setTextSize(maxSize);
            float w = p.measureText(text);
            if (w > avail) size = Math.max(1f, (float) Math.floor(maxSize * avail / w));
        }
        applySize(size);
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
        int pad = getPaddingLeft() + getPaddingRight() + 2;
        fit(MeasureSpec.getMode(wSpec) == MeasureSpec.UNSPECIFIED ? 0 : MeasureSpec.getSize(wSpec) - pad);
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
