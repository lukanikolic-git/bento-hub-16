package io.github.bentohub.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Moderan prekidač (nije Holo Switch). */
public class ToggleView extends View implements View.OnClickListener {
    public interface Listener {
        void onToggle(ToggleView v, boolean on);
    }

    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint knob = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final int onColor, offColor;
    private boolean on;
    private Listener listener;

    public ToggleView(Context c, boolean on, int onColor, int offColor, int knobColor) {
        super(c);
        this.on = on;
        this.onColor = onColor;
        this.offColor = offColor;
        knob.setColor(knobColor);
        setOnClickListener(this);
    }

    public void setListener(Listener l) {
        listener = l;
    }

    public boolean isOn() {
        return on;
    }

    @Override
    public void onClick(View v) {
        on = !on;
        invalidate();
        if (listener != null) listener.onToggle(this, on);
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        rf.set(0, 0, w, h);
        track.setColor(on ? onColor : offColor);
        c.drawRoundRect(rf, h / 2f, h / 2f, track);
        float pad = h * 0.14f;
        float kr = h / 2f - pad;
        float kx = on ? w - h / 2f : h / 2f;
        c.drawCircle(kx, h / 2f, kr, knob);
    }
}
