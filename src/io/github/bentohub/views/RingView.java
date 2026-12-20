package io.github.bentohub.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Prsten napretka (FOKUS). Bez clipPath / BlurMaskFilter. */
public class RingView extends View {
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint arc = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private float progress;
    private float cx, cy, r, sw;

    public RingView(Context c, int trackColor, int arcColor) {
        super(c);
        track.setStyle(Paint.Style.STROKE);
        track.setColor(trackColor);
        arc.setStyle(Paint.Style.STROKE);
        arc.setStrokeCap(Paint.Cap.ROUND);
        arc.setColor(arcColor);
        tick.setColor(trackColor);
    }

    public void setProgress(float p) {
        if (p < 0) p = 0;
        if (p > 1) p = 1;
        if (Math.abs(p - progress) < 0.0005f) return;
        progress = p;
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        float u = Math.min(w, h);
        sw = Math.max(3f, u * 0.035f);
        track.setStrokeWidth(sw);
        arc.setStrokeWidth(sw);
        cx = w / 2f;
        cy = h / 2f;
        r = u / 2f - sw * 1.6f;
        rf.set(cx - r, cy - r, cx + r, cy + r);
    }

    @Override
    protected void onDraw(Canvas c) {
        c.drawCircle(cx, cy, r, track);
        if (progress > 0.001f) c.drawArc(rf, -90, 360f * progress, false, arc);
        float tr = r + sw * 1.25f;
        float dot = sw * 0.18f;
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * i / 6.0;
            c.drawCircle(cx + (float) Math.cos(a) * tr, cy + (float) Math.sin(a) * tr, dot, tick);
        }
    }
}
