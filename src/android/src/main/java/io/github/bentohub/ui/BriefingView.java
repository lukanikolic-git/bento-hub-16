package io.github.bentohub.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

import io.github.bentohub.R;
import io.github.bentohub.sync.PcBridge;
import io.github.bentohub.util.Lang;
import io.github.bentohub.views.IconView;
import io.github.bentohub.weather.Forecast;
import io.github.bentohub.weather.WeatherAdvice;
import io.github.bentohub.weather.WeatherInfo;
import io.github.bentohub.weather.WeatherStore;

/** Jutarnji brifing (06–11 h, prvi pogled u danu): vreme + savet, sledeće, zadaci, mejlovi. Sve iz keša, radi offline. */
public class BriefingView extends FrameLayout {
    private final TextView title, weather, next, counts, ok, snooze, ringTime;
    private final LinearLayout card, ringBox;
    private final Palette p;

    public BriefingView(Context c, Palette pal, final Runnable onDismiss, final Runnable onSnooze, final Runnable onStop) {
        super(c);
        p = pal;
        setBackgroundColor(0x99000000);
        setClickable(true);
        card = Ui.col(c);
        card.setBackground(Ui.glassBar(p, Ui.s(24)));
        int cardPad = Ui.s(Ui.compact ? Ui.SP_CARD : Ui.SP_XXL);
        int cardW = Ui.fitW(Ui.s(620));
        card.setPadding(cardPad, Ui.s(24), cardPad, Ui.s(24));
        LinearLayout hd = Ui.row(c);
        hd.addView(new IconView(c, IconView.SUN, p.accent), Ui.lpm(Ui.s(30), Ui.s(30), 0, 0, Ui.s(12), 0));
        title = Ui.text(c, c.getString(R.string.good_morning), 30, p.text, Ui.MEDIUM);
        hd.addView(title);
        card.addView(hd);
        weather = Ui.para(c, "", 20, p.text, 2);
        card.addView(weather, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(24), 0, 0));
        next = Ui.text(c, "", 18, p.textDim, Ui.MEDIUM);
        card.addView(next, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(16), 0, 0));
        counts = Ui.text(c, "", 18, p.textDim, Ui.MEDIUM);
        card.addView(counts, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(12), 0, 0));
        ok = Ui.text(c, c.getString(R.string.ok), 17, p.onAccent, Ui.BOLD);
        ok.setGravity(Gravity.CENTER);
        ok.setBackground(Ui.pill(p.accent, Ui.alpha(p.accent, 0xB0), 0, 16));
        ok.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                onDismiss.run();
            }
        });
        // v0.8.1: dok budilnik zvoni — ceo ekran: „Budilnik", veliko vreme, ogromno „Ugasi", „Odloži" odvojeno ispod
        ringBox = Ui.col(c);
        ringBox.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView lbl = Ui.text(c, c.getString(R.string.alarm), 22, p.textDim, Ui.MEDIUM);
        lbl.setGravity(Gravity.CENTER);
        ringBox.addView(lbl, Ui.lp(Ui.MATCH, Ui.WRAP));
        ringTime = new TextView(c);
        ringTime.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Math.min(Ui.s(150), Ui.fitW(Ui.s(450)) / 3f));
        ringTime.setTypeface(Ui.DISPLAY);
        ringTime.setTextColor(p.text);
        ringTime.setIncludeFontPadding(false);
        ringTime.setGravity(Gravity.CENTER);
        ringBox.addView(ringTime, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(Ui.SP_S), 0, 0));
        TextView stop = Ui.text(c, c.getString(R.string.alarm_stop), 26, p.onAccent, Ui.BOLD);
        stop.setGravity(Gravity.CENTER);
        stop.setBackground(Ui.pill(p.accent, Ui.alpha(p.accent, 0xB0), 0, 24));
        stop.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                onStop.run();
            }
        });
        ringBox.addView(stop, Ui.lpm(Ui.fitW(Ui.s(440)), Ui.s(96), 0, Ui.s(Ui.SP_XXL), 0, 0));
        String snoozeText = c.getString(R.string.snooze_min, io.github.bentohub.sys.AlarmClock.SNOOZE_MIN);
        TextView later = Ui.text(c, snoozeText, 20, p.text, Ui.BOLD);
        later.setGravity(Gravity.CENTER);
        later.setBackground(Ui.pill(p.chip, Ui.alpha(p.accent, 0x40), p.cardStroke, 20));
        later.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                onSnooze.run();
            }
        });
        ringBox.addView(later, Ui.lpm(Ui.fitW(Ui.s(280)), Ui.s(64), 0, Ui.s(Ui.SP_XL), 0, 0));
        addView(ringBox, new LayoutParams(Ui.WRAP, Ui.WRAP, Gravity.CENTER));

        LinearLayout btns = Ui.row(c);
        snooze = Ui.text(c, snoozeText, 17, p.text, Ui.BOLD);
        snooze.setGravity(Gravity.CENTER);
        snooze.setBackground(Ui.pill(p.chip, Ui.alpha(p.accent, 0x40), p.cardStroke, 16));
        snooze.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                onSnooze.run();
            }
        });
        int btnW = Math.min(Ui.s(200), (cardW - 2 * cardPad - Ui.s(Ui.SP_M)) / 2); // telefon: dva dugmeta u širinu kartice
        btns.addView(snooze, Ui.lpm(btnW, Ui.s(56), 0, 0, Ui.s(Ui.SP_M), 0));
        btns.addView(ok, Ui.lp(btnW, Ui.s(56)));
        card.addView(btns, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(Ui.SP_XL), 0, 0));
        addView(card, new LayoutParams(cardW, Ui.WRAP, Gravity.CENTER));
        update();
    }

    public void update() {
        boolean ring = io.github.bentohub.audio.TabAudio.get(getContext()).ringing();
        // zvoni: neprozirni ceo ekran sa vremenom; posle „Ugasi" isti prozor prelazi u pregled dana
        setBackgroundColor(ring ? (p.darkUi ? 0xFF0A0A0C : 0xFFF2F0EC) : 0x99000000); // zvoni: potpuno neprozirno
        ringBox.setVisibility(ring ? VISIBLE : GONE);
        card.setVisibility(ring ? GONE : VISIBLE);
        if (ring) ringTime.setText(TimeFmt.hhmm(TimeFmt.now()));
        ok.setText(Lang.s(R.string.ok));
        snooze.setVisibility(GONE);
        int hr = TimeFmt.now().get(Calendar.HOUR_OF_DAY);
        title.setText(Lang.s(hr < 11 ? R.string.good_morning : R.string.day_overview));
        Forecast f = WeatherStore.current();
        String pl = WeatherStore.place();
        weather.setText(f != null && f.ok()
                ? (pl != null ? pl + " " : "") + Math.round(f.temp) + "° · " + WeatherInfo.describe(f.code) + "\n" + WeatherAdvice.of(f)
                : Lang.s(WeatherStore.hasLocation() || pl != null ? R.string.weather_not_loaded : R.string.location_not_set_dot));
        PcBridge.Hub h = PcBridge.hub();
        next.setText(Lang.s(R.string.next_colon) + " " + (h != null && h.nextTime != null ? h.nextTime + "  " + h.nextText
                : Lang.s(R.string.next_free_today)));
        String tasks = h != null && h.vaultOk ? Lang.q(R.plurals.open_tasks, h.tasksOpen) : Lang.s(R.string.tasks_waiting_pc);
        String mail = h != null && h.unread >= 0 ? Lang.q(R.plurals.unread_mails, h.unread) : Lang.s(R.string.gmail_not_connected);
        counts.setText(tasks + " · " + mail);
    }
}
