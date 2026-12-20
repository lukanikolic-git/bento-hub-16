package io.github.bentohub.ui;

import android.content.Context;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

import io.github.bentohub.sync.PcBridge;
import io.github.bentohub.views.TightText;
import io.github.bentohub.weather.Forecast;
import io.github.bentohub.weather.WeatherAdvice;
import io.github.bentohub.weather.WeatherStore;

/** Minimalni topli noćni sat (mračna soba). Pomera se par piksela svakog minuta (zaštita panela). Dodir = sakrij. */
public class NightClockView extends FrameLayout {
    private static final int AMBER = 0xFFFFA24A, AMBER_DIM = 0xFF8A5A2E, AMBER_FAINT = 0xFF5A3C20;
    private final TightText time;
    private final TextView date, line;
    private final LinearLayout box;
    private int drift;

    public NightClockView(Context c) {
        super(c);
        setBackgroundColor(0xFF000000);
        box = Ui.col(c);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        time = new TightText(c, Ui.s(230), AMBER, Ui.LIGHT);
        time.setGravity(Gravity.CENTER_HORIZONTAL);
        box.addView(time, Ui.lp(Ui.MATCH, Ui.WRAP));
        date = Ui.text(c, "", 26, AMBER_DIM, Ui.MEDIUM);
        date.setGravity(Gravity.CENTER);
        box.addView(date, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(30), 0, 0));
        line = Ui.text(c, "", 18, AMBER_FAINT, Ui.MEDIUM);
        line.setGravity(Gravity.CENTER);
        box.addView(line, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(18), 0, 0));
        addView(box, new LayoutParams(Ui.MATCH, Ui.WRAP, Gravity.CENTER));
        update();
    }

    public void update() {
        Calendar c = TimeFmt.now();
        time.setText(TimeFmt.hhmm(c));
        date.setText(TimeFmt.date(c));
        StringBuilder b = new StringBuilder();
        Forecast f = WeatherStore.current();
        if (f != null && f.ok()) b.append(Math.round(f.temp)).append("° · ").append(WeatherAdvice.of(f));
        PcBridge.Hub hb = PcBridge.hub();
        if (hb != null && hb.nextTime != null) {
            if (b.length() > 0) b.append("   ·   ");
            b.append("Sledeće ").append(hb.nextTime).append(' ').append(hb.nextText);
        }
        line.setText(b.toString());
        drift = (drift + 1) % 8;
        box.setTranslationX((drift % 4 - 1.5f) * Ui.s(6));
        box.setTranslationY((drift / 4 - 0.5f) * Ui.s(10));
    }
}
