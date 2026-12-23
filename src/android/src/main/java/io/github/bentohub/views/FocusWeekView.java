package io.github.bentohub.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

import java.util.Calendar;

import io.github.bentohub.R;
import io.github.bentohub.ui.TimeFmt;

/**
 * FOKUS u poslednjih 7 dana: stubići po danu + zbir. Tekstovi se prave u setWeek(), onDraw ne alocira ništa.
 * Kad je visina premala (uspravno, puna kartica), crta se samo zbir.
 */
public class FocusWeekView extends View {
    /** Weekday initials of the app language; Calendar.DAY_OF_WEEK 1 = Sunday. Loaded in setWeek(), not in onDraw. */
    private String[] day;
    private final int[] min = new int[7];
    private final String[] labels = new String[7];
    private String total = "";
    private int max = 1;
    private final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barToday = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint lab = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint head = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rf = new RectF();
    private final float dp;

    public FocusWeekView(Context c, int accent, int dim, int trackColor, int textColor, Typeface tf, Typeface tfBold, float px) {
        super(c);
        dp = px;
        bar.setColor(dim);
        barToday.setColor(accent);
        track.setColor(trackColor);
        lab.setColor(dim);
        lab.setTypeface(tf);
        lab.setTextAlign(Paint.Align.CENTER);
        lab.setTextSize(11 * px);
        head.setColor(textColor);
        head.setTypeface(tfBold);
        head.setTextSize(13 * px);
        for (int i = 0; i < 7; i++) labels[i] = "";
        day = c.getResources().getStringArray(R.array.day_initials);
    }

    /** m[0] = pre 6 dana … m[6] = danas. */
    public void setWeek(int[] m) {
        int sum = 0;
        max = 25;
        Calendar k = TimeFmt.now();
        k.add(Calendar.DAY_OF_YEAR, -6);
        for (int i = 0; i < 7; i++) {
            min[i] = m != null && i < m.length ? Math.max(0, m[i]) : 0;
            sum += min[i];
            max = Math.max(max, min[i]);
            labels[i] = day[k.get(Calendar.DAY_OF_WEEK) - 1];
            k.add(Calendar.DAY_OF_YEAR, 1);
        }
        Context c = getContext();
        total = c.getString(R.string.focus_week_total, sum >= 60 ? c.getString(R.string.h_min, sum / 60, sum % 60)
                : c.getString(R.string.n_min, sum));
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float top = 16 * dp;
        c.drawText(total, 0, 12 * dp, head);
        float labH = 16 * dp;
        float barsH = h - top - labH - 4 * dp;
        if (barsH < 18 * dp) return;
        float slot = w / 7f, bw = Math.min(22 * dp, slot * 0.55f), r = Math.min(5 * dp, bw / 2f);
        for (int i = 0; i < 7; i++) {
            float cx = slot * i + slot / 2f;
            rf.set(cx - bw / 2f, top + 4 * dp, cx + bw / 2f, top + 4 * dp + barsH);
            c.drawRoundRect(rf, r, r, track);
            if (min[i] > 0) {
                float bh = Math.max(4 * dp, barsH * min[i] / (float) max);
                rf.top = rf.bottom - bh;
                c.drawRoundRect(rf, r, r, i == 6 ? barToday : bar);
            }
            c.drawText(labels[i], cx, h - 2 * dp, lab);
        }
    }
}
