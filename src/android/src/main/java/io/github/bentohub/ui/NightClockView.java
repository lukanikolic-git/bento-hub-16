package io.github.bentohub.ui;

import android.content.Context;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

import io.github.bentohub.R;
import io.github.bentohub.sync.PcBridge;
import io.github.bentohub.util.Lang;
import io.github.bentohub.views.BackgroundView;
import io.github.bentohub.views.TightText;
import io.github.bentohub.weather.Forecast;
import io.github.bentohub.weather.WeatherAdvice;
import io.github.bentohub.weather.WeatherStore;

/**
 * Čuvar ekrana (screensaver) u stilu teme. Ćilibar na crnom za spavaću sobu (noć); danju sat iznad pozadine teme:
 * Bento, Liquid i Mocha (fluid + staklena kapsula). Pomera se par piksela svakog minuta (zaštita panela). Dodir = sakrij.
 * Pozadina deli iste bitmap-e kao glavni ekran (bez dodatne memorije).
 */
public class NightClockView extends FrameLayout {
    private static final int AMBER = 0xFFFFA24A, AMBER_DIM = 0xFF8A5A2E, AMBER_FAINT = 0xFF5A3C20;
    private final TightText time;
    private final TextView date, line;
    private final LinearLayout box;
    private int drift;

    private final boolean amber;
    private BackgroundView bg;

    public boolean isAmber() {
        return amber;
    }

    public NightClockView(Context c, Palette p, boolean amber) {
        super(c);
        this.amber = amber;
        int cTime = AMBER, cDate = AMBER_DIM, cLine = AMBER_FAINT;
        if (amber) {
            setBackgroundColor(0xFF000000);
        } else {
            bg = new BackgroundView(c);
            bg.setPalette(p);
            addView(bg, new LayoutParams(Ui.MATCH, Ui.MATCH));
            cTime = p.text;
            cDate = p.textDim;
            cLine = p.text;
        }
        box = Ui.col(c);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        time = new TightText(c, Ui.s(amber ? 230 : 210), cTime, amber ? Ui.LIGHT : Ui.DISPLAY);
        time.setGravity(Gravity.CENTER_HORIZONTAL);
        box.addView(time, Ui.lp(Ui.MATCH, Ui.WRAP));
        date = Ui.text(c, "", 26, cDate, Ui.MEDIUM);
        date.setGravity(Gravity.CENTER);
        box.addView(date, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(Ui.SP_XL), 0, 0)); // ritam 24 / 24 (sat → datum → kapsula)
        line = Ui.text(c, "", 18, cLine, Ui.MEDIUM);
        line.setGravity(Gravity.CENTER);
        if (!amber) { // informacije u plutajućoj staklenoj kapsuli
            line.setPadding(Ui.s(24), Ui.s(12), Ui.s(24), Ui.s(12));
            line.setBackground(Ui.glassBar(p, Ui.s(24)));
            box.addView(line, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(24), 0, 0));
        } else {
            box.addView(line, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(Ui.SP_XL), 0, 0));
        }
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
            b.append(Lang.s(R.string.next_plain)).append(' ').append(hb.nextTime).append(' ').append(hb.nextText);
        }
        line.setText(b.toString());
        line.setVisibility(b.length() > 0 ? VISIBLE : GONE);
        if (bg != null) bg.refresh();
        drift = (drift + 1) % 8;
        box.setTranslationX((drift % 4 - 1.5f) * Ui.s(6));
        box.setTranslationY((drift / 4 - 0.5f) * Ui.s(10));
    }
}
