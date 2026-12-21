package io.github.bentohub.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

import io.github.bentohub.sync.PcBridge;
import io.github.bentohub.views.IconView;
import io.github.bentohub.weather.Forecast;
import io.github.bentohub.weather.WeatherAdvice;
import io.github.bentohub.weather.WeatherInfo;
import io.github.bentohub.weather.WeatherStore;

/** Jutarnji brifing (06–11 h, prvi pogled u danu): vreme + savet, sledeće, zadaci, mejlovi. Sve iz keša, radi offline. */
public class BriefingView extends FrameLayout {
    private final TextView title, weather, next, counts, ok, snooze;
    private final Palette p;

    public BriefingView(Context c, Palette pal, final Runnable onDismiss, final Runnable onSnooze) {
        super(c);
        p = pal;
        setBackgroundColor(0x99000000);
        setClickable(true);
        LinearLayout card = Ui.col(c);
        card.setBackground(p.liquid ? Ui.glassBar(p, Ui.s(24)) : Ui.round(p.night ? 0xFF1A130E : 0xFF141C2B, Ui.alpha(p.accent, 0x70), 22));
        card.setPadding(Ui.s(32), Ui.s(24), Ui.s(32), Ui.s(24));
        LinearLayout hd = Ui.row(c);
        hd.addView(new IconView(c, IconView.SUN, p.accent), Ui.lpm(Ui.s(30), Ui.s(30), 0, 0, Ui.s(12), 0));
        title = Ui.text(c, "Dobro jutro", 30, p.text, Ui.MEDIUM);
        hd.addView(title);
        card.addView(hd);
        weather = Ui.para(c, "", 20, p.text, 2);
        card.addView(weather, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(24), 0, 0));
        next = Ui.text(c, "", 18, p.textDim, Ui.MEDIUM);
        card.addView(next, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(16), 0, 0));
        counts = Ui.text(c, "", 18, p.textDim, Ui.MEDIUM);
        card.addView(counts, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(12), 0, 0));
        ok = Ui.text(c, "U redu", 17, p.onAccent, Ui.BOLD);
        ok.setGravity(Gravity.CENTER);
        ok.setBackground(Ui.pill(p.accent, Ui.alpha(p.accent, 0xB0), 0, 16));
        ok.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                onDismiss.run();
            }
        });
        // dok budilnik zvoni: „Odloži 9 min" + „Ugasi" (veliki ciljevi za dodir, i u polusnu)
        LinearLayout btns = Ui.row(c);
        snooze = Ui.text(c, "Odloži " + io.github.bentohub.sys.AlarmClock.SNOOZE_MIN + " min", 17, p.text, Ui.BOLD);
        snooze.setGravity(Gravity.CENTER);
        snooze.setBackground(Ui.pill(p.chip, Ui.alpha(p.accent, 0x40), p.cardStroke, 16));
        snooze.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                onSnooze.run();
            }
        });
        btns.addView(snooze, Ui.lpm(Ui.s(200), Ui.s(56), 0, 0, Ui.s(Ui.SP_M), 0));
        btns.addView(ok, Ui.lp(Ui.s(200), Ui.s(56)));
        card.addView(btns, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(Ui.SP_XL), 0, 0));
        addView(card, new LayoutParams(Ui.s(620), Ui.WRAP, Gravity.CENTER));
        update();
    }

    public void update() {
        boolean ring = io.github.bentohub.audio.TabAudio.get(getContext()).ringing();
        ok.setText(ring ? "Ugasi budilnik" : "U redu");
        snooze.setVisibility(ring ? VISIBLE : GONE);
        int hr = TimeFmt.now().get(Calendar.HOUR_OF_DAY);
        title.setText(hr < 11 ? "Dobro jutro" : "Pregled dana");
        Forecast f = WeatherStore.current();
        weather.setText(f != null && f.ok()
                ? "Beograd " + Math.round(f.temp) + "° · " + WeatherInfo.describe(f.code) + "\n" + WeatherAdvice.of(f)
                : "Vreme još nije preuzeto.");
        PcBridge.Hub h = PcBridge.hub();
        next.setText(h != null && h.nextTime != null ? "Sledeće: " + h.nextTime + "  " + h.nextText : "Sledeće: nema zakazanog");
        String tasks = h != null && h.vaultOk ? h.tasksOpen + " otvorenih zadataka" : "zadaci: čeka PC";
        String mail = h != null && h.unread >= 0 ? h.unread + " nepročitanih mejlova" : "mejl: —";
        counts.setText(tasks + " · " + mail);
    }
}
