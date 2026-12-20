package io.github.bentohub.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

/** Tanka traka nivoa (jačina zvuka) sa ručicom. Prevlačenje menja nivo, slanje tek na pustanje prsta. */
public class LevelBar extends View {
    public interface Listener {
        void onLevelPicked(float level);
    }

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private float level;
    private boolean known = true;
    private boolean dragging;
    private Listener listener;

    public LevelBar(Context c, int trackColor, int fillColor, float level) {
        super(c);
        track.setColor(trackColor);
        fill.setColor(fillColor);
        this.level = level;
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public float getLevel() {
        return known ? level : 0f;
    }

    public void setFillColor(int c) {
        fill.setColor(c);
        invalidate();
    }

    /** level < 0 = nepoznato (prikazuje se prazna traka). */
    public void setLevel(float l) {
        if (dragging) return;
        boolean k = l >= 0;
        if (k == known && Math.abs(l - level) < 0.005f) return;
        known = k;
        level = k ? l : 0;
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (listener == null || !isEnabled()) return false;
        float kr = getHeight() * 0.32f;
        float l = (e.getX() - kr) / Math.max(1f, getWidth() - 2 * kr);
        l = l < 0 ? 0 : (l > 1 ? 1 : l);
        switch (e.getAction()) {
            case MotionEvent.ACTION_DOWN:
                dragging = true;
                getParent().requestDisallowInterceptTouchEvent(true);
                // fall through
            case MotionEvent.ACTION_MOVE:
                level = l;
                known = true;
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                level = l;
                dragging = false;
                invalidate();
                listener.onLevelPicked(l);
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                return true;
            default:
                return true;
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float th = Math.max(2f, h * 0.22f);
        float kr = h * 0.32f;
        float top = (h - th) / 2f;
        rf.set(kr, top, w - kr, top + th);
        c.drawRoundRect(rf, th / 2f, th / 2f, track);
        if (!known) return;
        float x = kr + (w - 2 * kr) * level;
        rf.set(kr, top, x, top + th);
        c.drawRoundRect(rf, th / 2f, th / 2f, fill);
        c.drawCircle(x, h / 2f, kr, fill);
    }
}
