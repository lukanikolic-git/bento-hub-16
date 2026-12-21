package io.github.bentohub.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/**
 * Proceduralne ikonice na mreži 24x24. Path-ovi se grade u onSizeChanged (u pikselima, bez canvas.scale
 * jer HWUI na 4.1 kešira path teksture u nesklairanoj veličini). onDraw ne alocira.
 */
public class IconView extends View {
    public static final int WIFI = 1, BT = 2, THERMO = 3, PC = 4, MOON = 5, GEAR = 6, PLAY = 7, PAUSE = 8,
            PREV = 9, NEXT = 10, NOTE = 11, PLUS = 12, MAIL = 13, CHECK = 14, FOCUS = 15, SUN = 16, PARTLY = 17,
            SPEAKER = 18, CAL = 19, WAVE = 20, BACK = 21, WARN = 22, RESET = 23, HUB = 24, MUSIC = 25, MINUS = 26, MUTE = 27, ARROW = 28,
            CLOUD = 29, RAIN = 30, SNOW = 31, FOG = 32, STORM = 33, BATTERY = 34;

    private static final float[] COS8 = new float[8];
    private static final float[] SIN8 = new float[8];
    private static final float[] WAVE_X = {4, 8, 12, 16, 20};
    private static final float[] WAVE_H = {5, 11, 16, 9, 4};

    static {
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * i / 4.0;
            COS8[i] = (float) Math.cos(a);
            SIN8[i] = (float) Math.sin(a);
        }
    }

    private final Paint st = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fl = new Paint(Paint.ANTI_ALIAS_FLAG);
    // Nisu final: HWUI 4.1 PathCache ne primeti izmenu iste putanje (reset + nova geometrija) i crta staru
    // teksturu. Zato rebuild() pravi nove objekte (samo pri promeni veličine/tipa, nikad u onDraw).
    private Path path = new Path();
    private Path path2 = new Path();
    private final RectF rf = new RectF();
    private int type;
    private int baseAlpha = 255;
    private int level = 3;
    private float k = 1f, ox, oy;

    public IconView(Context c, int type, int color) {
        super(c);
        this.type = type;
        st.setStyle(Paint.Style.STROKE);
        st.setStrokeCap(Paint.Cap.ROUND);
        st.setStrokeJoin(Paint.Join.ROUND);
        fl.setStyle(Paint.Style.FILL);
        setColor(color);
    }

    public void setColor(int c) {
        if (c == st.getColor() && c == fl.getColor()) return; // ista boja: bez invalidate (statusi stižu na 2 s)
        st.setColor(c);
        fl.setColor(c);
        baseAlpha = Color.alpha(c);
        invalidate();
    }

    public void setType(int t) {
        if (t == type) return;
        type = t;
        rebuild();
        invalidate();
    }

    /** Za WIFI: broj upaljenih lukova 0..3, -1 = isključeno. */
    public void setLevel(int l) {
        if (l != level) {
            level = l;
            invalidate();
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        int pl = getPaddingLeft(), pt = getPaddingTop();
        float aw = w - pl - getPaddingRight(), ah = h - pt - getPaddingBottom();
        float u = Math.min(aw, ah);
        k = u / 24f;
        ox = pl + (aw - u) / 2f;
        oy = pt + (ah - u) / 2f;
        st.setStrokeWidth(Math.max(1.3f, 1.7f * k)); // SF Symbols „regular" debljina
        rebuild();
    }

    private float X(float v) {
        return ox + v * k;
    }

    private float Y(float v) {
        return oy + v * k;
    }

    private void rebuild() {
        path = new Path();
        path2 = new Path();
        switch (type) {
            case BT:
                path.moveTo(X(7), Y(7));
                path.lineTo(X(17), Y(16.5f));
                path.lineTo(X(12), Y(21));
                path.lineTo(X(12), Y(3));
                path.lineTo(X(17), Y(7.5f));
                path.lineTo(X(7), Y(17));
                break;
            case MOON:
                path.moveTo(X(15), Y(3.5f));
                path.cubicTo(X(9), Y(4.5f), X(5.5f), Y(10), X(7.5f), Y(15));
                path.cubicTo(X(9.5f), Y(19.5f), X(15.5f), Y(21.5f), X(20), Y(17));
                path.cubicTo(X(14.5f), Y(17.5f), X(10.5f), Y(10.5f), X(15), Y(3.5f));
                path.close();
                break;
            case PLAY:
                path.moveTo(X(8), Y(5));
                path.lineTo(X(19), Y(12));
                path.lineTo(X(8), Y(19));
                path.close();
                break;
            case PREV:
                path.moveTo(X(18), Y(6));
                path.lineTo(X(9), Y(12));
                path.lineTo(X(18), Y(18));
                path.close();
                break;
            case NEXT:
                path.moveTo(X(6), Y(6));
                path.lineTo(X(15), Y(12));
                path.lineTo(X(6), Y(18));
                path.close();
                break;
            case MAIL:
                path2.moveTo(X(3.8f), Y(6.5f));
                path2.lineTo(X(12), Y(12.8f));
                path2.lineTo(X(20.2f), Y(6.5f));
                break;
            case CHECK:
                path.moveTo(X(8), Y(12.5f));
                path.lineTo(X(11), Y(15.5f));
                path.lineTo(X(16.5f), Y(9.5f));
                break;
            case SPEAKER:
                path.moveTo(X(3.5f), Y(9.5f));
                path.lineTo(X(7.5f), Y(9.5f));
                path.lineTo(X(12.5f), Y(5));
                path.lineTo(X(12.5f), Y(19));
                path.lineTo(X(7.5f), Y(14.5f));
                path.lineTo(X(3.5f), Y(14.5f));
                path.close();
                break;
            case PARTLY:
                cloud(path, 1.5f, 2.5f);
                break;
            case CLOUD:
                cloud(path, 0, 1);
                break;
            case RAIN:
            case SNOW:
                cloud(path, 0, -3);
                break;
            case STORM:
                cloud(path, 0, -3);
                path2.moveTo(X(13), Y(15.5f));
                path2.lineTo(X(10), Y(19.5f));
                path2.lineTo(X(13.5f), Y(19.5f));
                path2.lineTo(X(11), Y(23));
                break;
            case BACK:
                path.moveTo(X(14), Y(6));
                path.lineTo(X(8), Y(12));
                path.lineTo(X(14), Y(18));
                break;
            case WARN:
                path.moveTo(X(12), Y(3.5f));
                path.lineTo(X(21), Y(19.5f));
                path.lineTo(X(3), Y(19.5f));
                path.close();
                break;
            case MUSIC:
                path.moveTo(X(10), Y(17.5f));
                path.lineTo(X(10), Y(4.5f));
                path.lineTo(X(19), Y(3));
                path.lineTo(X(19), Y(15.5f));
                break;
            case MUTE:
                path.moveTo(X(3.5f), Y(9.5f));
                path.lineTo(X(7.5f), Y(9.5f));
                path.lineTo(X(12.5f), Y(5));
                path.lineTo(X(12.5f), Y(19));
                path.lineTo(X(7.5f), Y(14.5f));
                path.lineTo(X(3.5f), Y(14.5f));
                path.close();
                break;
            case ARROW:
                path.moveTo(X(10), Y(6));
                path.lineTo(X(16), Y(12));
                path.lineTo(X(10), Y(18));
                break;
            case RESET:
                path.moveTo(X(4), Y(5));
                path.lineTo(X(4), Y(10));
                path.lineTo(X(9), Y(10));
                break;
            default:
                break;
        }
    }

    private void cloud(Path p, float dx, float dy) {
        p.moveTo(X(6.5f + dx), Y(18 + dy));
        p.lineTo(X(17.5f + dx), Y(18 + dy));
        p.cubicTo(X(20.8f + dx), Y(18 + dy), X(21.5f + dx), Y(13.2f + dy), X(18 + dx), Y(12.6f + dy));
        p.cubicTo(X(17.3f + dx), Y(8.8f + dy), X(12.6f + dx), Y(7.6f + dy), X(10.4f + dx), Y(10.4f + dy));
        p.cubicTo(X(7.6f + dx), Y(9.9f + dy), X(5.6f + dx), Y(11.9f + dy), X(6 + dx), Y(14.2f + dy));
        p.cubicTo(X(3.6f + dx), Y(14.7f + dy), X(3.8f + dx), Y(18 + dy), X(6.5f + dx), Y(18 + dy));
        p.close();
    }

    private void line(Canvas c, float x1, float y1, float x2, float y2) {
        c.drawLine(X(x1), Y(y1), X(x2), Y(y2), st);
    }

    private void rrect(Canvas c, float l, float t, float r, float b, float rad, Paint p) {
        rf.set(X(l), Y(t), X(r), Y(b));
        c.drawRoundRect(rf, rad * k, rad * k, p);
    }

    private void rays(Canvas c, float cx, float cy, float r1, float r2, int from, int to) {
        for (int i = from; i <= to; i++) {
            int j = i & 7;
            line(c, cx + COS8[j] * r1, cy + SIN8[j] * r1, cx + COS8[j] * r2, cy + SIN8[j] * r2);
        }
    }

    @Override
    protected void onDraw(Canvas c) {
        switch (type) {
            case WIFI: {
                float cx = X(12), cy = Y(19.5f);
                fl.setAlpha(level >= 0 ? baseAlpha : baseAlpha / 3);
                c.drawCircle(cx, cy, 1.7f * k, fl);
                fl.setAlpha(baseAlpha);
                for (int i = 1; i <= 3; i++) {
                    float r = 4.6f * i * k;
                    rf.set(cx - r, cy - r, cx + r, cy + r);
                    st.setAlpha(i <= level ? baseAlpha : baseAlpha * 3 / 10);
                    c.drawArc(rf, 225, 90, false, st);
                }
                st.setAlpha(baseAlpha);
                break;
            }
            case BT:
            case CHECK:
            case BACK:
                if (type == CHECK) c.drawCircle(X(12), Y(12), 9 * k, st);
                c.drawPath(path, st);
                break;
            case BATTERY: // level = 0..100 (procenat punjenja), < 0 = nepoznato
                rrect(c, 2.5f, 7, 19.5f, 17, 2.2f, st);
                rrect(c, 20.3f, 10, 22, 14, 0.8f, fl);
                if (level > 0) rrect(c, 4.6f, 9.1f, 4.6f + 12.8f * Math.min(100, level) / 100f, 14.9f, 1, fl);
                break;
            case THERMO:
                rrect(c, 10, 2.5f, 14, 15, 2, st);
                c.drawCircle(X(12), Y(18), 3.6f * k, fl);
                line(c, 12, 8, 12, 16);
                break;
            case PC:
                rrect(c, 3, 4, 21, 15.5f, 2, st);
                line(c, 12, 15.5f, 12, 19.5f);
                line(c, 8, 20, 16, 20);
                break;
            case MOON:
                c.drawPath(path, st);
                break;
            case GEAR:
                c.drawCircle(X(12), Y(12), 3 * k, st);
                c.drawCircle(X(12), Y(12), 6.8f * k, st);
                rays(c, 12, 12, 6.8f, 9.6f, 0, 7);
                break;
            case PLAY:
                c.drawPath(path, fl);
                break;
            case PREV:
                c.drawPath(path, fl);
                line(c, 6.5f, 6, 6.5f, 18);
                break;
            case NEXT:
                c.drawPath(path, fl);
                line(c, 17.5f, 6, 17.5f, 18);
                break;
            case PAUSE:
                rrect(c, 7, 5, 10.5f, 19, 1, fl);
                rrect(c, 13.5f, 5, 17, 19, 1, fl);
                break;
            case NOTE:
                rrect(c, 5, 3, 19, 21, 2.5f, st);
                line(c, 8.5f, 8.5f, 15.5f, 8.5f);
                line(c, 8.5f, 12.5f, 15.5f, 12.5f);
                line(c, 8.5f, 16.5f, 12.5f, 16.5f);
                break;
            case PLUS:
                line(c, 12, 5, 12, 19);
                line(c, 5, 12, 19, 12);
                break;
            case MAIL:
                rrect(c, 3, 5, 21, 19, 2.5f, st);
                c.drawPath(path2, st);
                break;
            case FOCUS:
                c.drawCircle(X(12), Y(12), 9 * k, st);
                c.drawCircle(X(12), Y(12), 5 * k, st);
                c.drawCircle(X(12), Y(12), 1.8f * k, fl);
                break;
            case SUN:
                c.drawCircle(X(12), Y(12), 4.2f * k, st);
                rays(c, 12, 12, 7f, 9.6f, 0, 7);
                break;
            case PARTLY:
                c.drawCircle(X(9), Y(8.5f), 3f * k, st);
                rays(c, 9, 8.5f, 4.9f, 6.7f, 4, 7);
                c.drawPath(path, st);
                break;
            case CLOUD:
                c.drawPath(path, st);
                break;
            case RAIN:
                c.drawPath(path, st);
                line(c, 8.5f, 17, 7.5f, 20.5f);
                line(c, 12.5f, 17, 11.5f, 20.5f);
                line(c, 16.5f, 17, 15.5f, 20.5f);
                break;
            case SNOW:
                c.drawPath(path, st);
                c.drawCircle(X(8), Y(19), 1.1f * k, fl);
                c.drawCircle(X(12), Y(20.5f), 1.1f * k, fl);
                c.drawCircle(X(16), Y(19), 1.1f * k, fl);
                break;
            case STORM:
                c.drawPath(path, st);
                c.drawPath(path2, st);
                break;
            case FOG:
                line(c, 4, 8, 20, 8);
                line(c, 6, 12, 18, 12);
                line(c, 4, 16, 20, 16);
                break;
            case SPEAKER:
                c.drawPath(path, st);
                rf.set(X(12.5f - 4), Y(8), X(16.5f), Y(16));
                c.drawArc(rf, -45, 90, false, st);
                rf.set(X(12.5f - 7.5f), Y(4.5f), X(20), Y(19.5f));
                c.drawArc(rf, -45, 90, false, st);
                break;
            case CAL:
                rrect(c, 3.5f, 5, 20.5f, 20.5f, 2.5f, st);
                line(c, 3.5f, 10, 20.5f, 10);
                line(c, 8, 3, 8, 7);
                line(c, 16, 3, 16, 7);
                break;
            case WAVE:
                for (int i = 0; i < 5; i++) {
                    float hh = WAVE_H[i] / 2f;
                    line(c, WAVE_X[i], 12 - hh, WAVE_X[i], 12 + hh);
                }
                break;
            case WARN:
                c.drawPath(path, st);
                line(c, 12, 9.5f, 12, 14);
                c.drawCircle(X(12), Y(17), 1.1f * k, fl);
                break;
            case RESET:
                rf.set(X(4.5f), Y(4), X(20.5f), Y(20));
                c.drawArc(rf, 200, 300, false, st);
                c.drawPath(path, st);
                break;
            case MUSIC:
                c.drawPath(path, st);
                c.drawCircle(X(7.5f), Y(17.5f), 2.6f * k, fl);
                c.drawCircle(X(16.5f), Y(15.5f), 2.6f * k, fl);
                break;
            case MINUS:
                line(c, 5, 12, 19, 12);
                break;
            case MUTE:
                c.drawPath(path, st);
                line(c, 15.5f, 9, 21, 15);
                line(c, 21, 9, 15.5f, 15);
                break;
            case ARROW:
                c.drawPath(path, st);
                break;
            case HUB:
                rrect(c, 3.5f, 3.5f, 11, 13, 2, st);
                rrect(c, 13, 3.5f, 20.5f, 9, 2, st);
                rrect(c, 3.5f, 15, 11, 20.5f, 2, st);
                rrect(c, 13, 11, 20.5f, 20.5f, 2, st);
                break;
            default:
                break;
        }
    }
}
