package io.github.bentohub.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.view.View;

import java.util.Calendar;

import io.github.bentohub.ui.Palette;
import io.github.bentohub.ui.TimeFmt;

/** Atmosferična pozadina. Shaderi se prave jednom u minutu (refresh), onDraw ne alocira ništa. */
public class BackgroundView extends View {
    private final Paint base = new Paint();
    private final Paint glow = new Paint();
    private final Paint glow2 = new Paint();
    private final int[] cols = new int[3];
    private Palette pal;

    public BackgroundView(Context c) {
        super(c);
        base.setDither(true);
        glow.setDither(true);
        glow2.setDither(true);
    }

    public void setPalette(Palette p) {
        pal = p;
        refresh();
    }

    public void refresh() {
        int w = getWidth(), h = getHeight();
        if (w == 0 || h == 0 || pal == null) return;
        Calendar c = TimeFmt.now();
        pal.background(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), cols);
        base.setShader(new LinearGradient(0, 0, w * 0.25f, h, cols[0], cols[1], Shader.TileMode.CLAMP));
        glow.setShader(new RadialGradient(w * 0.15f, h * 0.02f, w * 0.62f, cols[2], cols[2] & 0x00FFFFFF, Shader.TileMode.CLAMP));
        int g2 = (pal.accent2 & 0x00FFFFFF) | (pal.night ? 0x10000000 : 0x14000000);
        glow2.setShader(new RadialGradient(w * 0.95f, h * 1.0f, w * 0.5f, g2, g2 & 0x00FFFFFF, Shader.TileMode.CLAMP));
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        refresh();
    }

    @Override
    protected void onDraw(Canvas c) {
        int w = getWidth(), h = getHeight();
        c.drawRect(0, 0, w, h, base);
        c.drawRect(0, 0, w, h, glow);
        c.drawRect(0, 0, w, h, glow2);
    }
}
