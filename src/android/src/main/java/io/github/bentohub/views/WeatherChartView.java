package io.github.bentohub.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

import io.github.bentohub.R;
import io.github.bentohub.weather.Forecast;

/**
 * 24 h: glatka Bezier kriva temperature (cubicTo, Catmull-Rom) + stubići verovatnoće padavina.
 * Prevlačenje prstom pokazuje detalj za sat. Putanje i tekstovi se prave u setData/onSizeChanged; onDraw ne alocira.
 */
public class WeatherChartView extends View {
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mark = new Paint(Paint.ANTI_ALIAS_FLAG);
    // Nove putanje pri svakoj izmeni podataka/veličine (HWUI 4.1 PathCache greška); nikad u onDraw.
    private Path curve = new Path();
    private Path area = new Path();
    private final float[] px = new float[24], py = new float[24], barTop = new float[24];
    private final String[] detail = new String[24];
    private final String[] tick = new String[24];
    /** Texts in the app language, read once (onDraw allocates nothing). */
    private final String emptyText, rainWord;
    private final int accent, dim;
    private Forecast f;
    private int n, sel = -1;
    private float pad, bottom, barW;
    private final Runnable clear = new Runnable() {
        @Override
        public void run() {
            sel = -1;
            invalidate();
        }
    };

    public WeatherChartView(Context c, int accent, int rain, int dim, Typeface tf, float textPx) {
        super(c);
        emptyText = c.getString(R.string.chart_empty);
        rainWord = c.getString(R.string.chart_rain);
        this.accent = accent;
        this.dim = dim;
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setColor(accent);
        bar.setColor((rain & 0x00FFFFFF) | 0x66000000);
        text.setTypeface(tf);
        text.setTextSize(textPx);
        text.setColor(dim);
        mark.setColor(accent);
        mark.setStrokeWidth(Math.max(1f, textPx / 10f));
    }

    public void setData(Forecast fc) {
        if (fc == f) return; // Forecast je nepromenljiv: ista prognoza (svaki HUB poziv) = isti grafikon, bez novih putanja/stringova
        f = fc;
        n = fc == null ? 0 : fc.hours;
        for (int i = 0; i < n; i++) {
            tick[i] = fc.hLabel[i];
            detail[i] = fc.hLabel[i] + " h · " + Math.round(fc.hTemp[i]) + "° · " + rainWord + " " + Math.round(fc.hPp[i]) + "%"
                    + (fc.hMm[i] >= 0.1f ? " · " + (Math.round(fc.hMm[i] * 10) / 10f) + " mm" : "");
        }
        rebuild();
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        rebuild();
    }

    private void rebuild() {
        curve = new Path();
        area = new Path();
        int w = getWidth(), h = getHeight();
        if (n < 2 || w == 0) return;
        pad = text.getTextSize() * 0.4f;
        bottom = h - text.getTextSize() * 1.4f;
        float top = text.getTextSize() * 1.5f;
        float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
        for (int i = 0; i < n; i++) {
            min = Math.min(min, f.hTemp[i]);
            max = Math.max(max, f.hTemp[i]);
        }
        if (max - min < 4) {
            float mid = (max + min) / 2f;
            min = mid - 2;
            max = mid + 2;
        }
        float step = (w - 2 * pad) / (n - 1);
        barW = Math.max(2f, step * 0.5f);
        for (int i = 0; i < n; i++) {
            px[i] = pad + i * step;
            py[i] = bottom - (f.hTemp[i] - min) / (max - min) * (bottom - top);
            barTop[i] = bottom - f.hPp[i] / 100f * (bottom - top) * 0.6f;
        }
        curve.moveTo(px[0], py[0]);
        for (int i = 0; i < n - 1; i++) {
            float x0 = i > 0 ? px[i - 1] : px[i], y0 = i > 0 ? py[i - 1] : py[i];
            float x3 = i + 2 < n ? px[i + 2] : px[i + 1], y3 = i + 2 < n ? py[i + 2] : py[i + 1];
            curve.cubicTo(px[i] + (px[i + 1] - x0) / 6f, py[i] + (py[i + 1] - y0) / 6f,
                    px[i + 1] - (x3 - px[i]) / 6f, py[i + 1] - (y3 - py[i]) / 6f, px[i + 1], py[i + 1]);
        }
        area.addPath(curve);
        area.lineTo(px[n - 1], bottom);
        area.lineTo(px[0], bottom);
        area.close();
        fill.setShader(new LinearGradient(0, top, 0, bottom, (accent & 0x00FFFFFF) | 0x40000000,
                accent & 0x00FFFFFF, Shader.TileMode.CLAMP));
        line.setStrokeWidth(Math.max(2f, h / 40f));
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (n < 2) return false;
        int a = e.getAction();
        if (a == MotionEvent.ACTION_DOWN || a == MotionEvent.ACTION_MOVE) {
            getParent().requestDisallowInterceptTouchEvent(true);
            float step = (getWidth() - 2 * pad) / (n - 1);
            int i = Math.round((e.getX() - pad) / step);
            sel = i < 0 ? 0 : (i >= n ? n - 1 : i);
            removeCallbacks(clear);
            invalidate();
            return true;
        }
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            postDelayed(clear, 3000);
            return true;
        }
        return true;
    }

    @Override
    protected void onDraw(Canvas c) {
        if (n < 2) {
            text.setColor(dim);
            c.drawText(emptyText, pad, getHeight() / 2f, text);
            return;
        }
        for (int i = 0; i < n; i++) {
            if (f.hPp[i] >= 5) c.drawRect(px[i] - barW / 2f, barTop[i], px[i] + barW / 2f, bottom, bar);
        }
        c.drawPath(area, fill);
        c.drawPath(curve, line);
        text.setColor(dim);
        for (int i = 0; i < n; i += 6) c.drawText(tick[i], px[i] - text.getTextSize() * 0.3f, getHeight() - 2f, text);
        if (sel >= 0) {
            c.drawLine(px[sel], text.getTextSize() * 1.3f, px[sel], bottom, mark);
            c.drawCircle(px[sel], py[sel], text.getTextSize() * 0.35f, mark);
            text.setColor(accent);
            float tw = text.measureText(detail[sel]);
            float x = Math.max(0, Math.min(getWidth() - tw, px[sel] - tw / 2f));
            c.drawText(detail[sel], x, text.getTextSize(), text);
        } else {
            text.setColor(dim);
            c.drawText("24 h", pad, text.getTextSize(), text);
        }
    }
}
