package io.github.bentohub.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

import io.github.bentohub.data.DailyNote;
import io.github.bentohub.data.FocusTimer;
import io.github.bentohub.views.IconView;
import io.github.bentohub.views.TightText;
import io.github.bentohub.weather.WeatherInfo;

/** Glance HUB: 2x2 Bento (sat | vreme / beleška | mejlovi+zadaci+FOKUS). Čitljiv sa 3–4 m. */
public class HubScreen extends LinearLayout {
    public interface Actions {
        void openNotes();

        void startFocus();
    }

    private final Palette p;
    private final TightText time;
    private final TextView date, part, noteFile, focusValue, focusLabel;
    private final TightText temp;
    private final TextView cond;

    public HubScreen(Context c, Palette pal, final Actions actions) {
        super(c);
        p = pal;
        setOrientation(VERTICAL);
        setPadding(Ui.s(16), Ui.s(10), Ui.s(16), Ui.s(16));
        int gap = Ui.s(14);

        LinearLayout r1 = new LinearLayout(c);
        LinearLayout r2 = new LinearLayout(c);
        addView(r1, Ui.lpw(Ui.MATCH, 0, 1.18f));
        LayoutParams r2lp = Ui.lpw(Ui.MATCH, 0, 1f);
        r2lp.topMargin = gap;
        addView(r2, r2lp);

        // (1) Sat + datum + "Sledeće:"
        LinearLayout clock = card(c);
        LinearLayout head = Ui.row(c);
        part = Ui.text(c, "", 12.5f, p.textFaint, Ui.BOLD);
        head.addView(part);
        Ui.flex(head);
        head.addView(Ui.text(c, "CET", 12.5f, p.textFaint, Ui.BOLD));
        clock.addView(head, Ui.lp(Ui.MATCH, Ui.WRAP));
        Ui.flexV(clock);
        time = new TightText(c, Ui.s(140), p.text, Ui.LIGHT);
        clock.addView(time, Ui.lp(Ui.MATCH, Ui.WRAP));
        date = Ui.text(c, "", 24, p.textDim, Ui.MEDIUM);
        clock.addView(date, Ui.lpm(Ui.WRAP, Ui.WRAP, Ui.s(4), Ui.s(16), 0, 0));
        Ui.flexV(clock);
        LinearLayout next = Ui.row(c);
        next.setBackground(Ui.round(p.inner, 0, 14));
        next.setPadding(Ui.s(14), 0, Ui.s(14), 0);
        next.addView(new IconView(c, IconView.CAL, p.accent), Ui.lpm(Ui.s(20), Ui.s(20), 0, 0, Ui.s(10), 0));
        next.addView(Ui.text(c, "Sledeće:", 15, p.text, Ui.BOLD), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, Ui.s(8), 0));
        next.addView(Ui.text(c, "nema događaja · kalendar u Fazi 2", 15, p.textDim, Ui.REGULAR), Ui.lpw(0, Ui.WRAP, 1f));
        clock.addView(next, Ui.lp(Ui.MATCH, Ui.s(44)));
        r1.addView(clock, Ui.lpw(0, Ui.MATCH, 1.32f));

        // (2) Vreme Beograd
        WeatherInfo w = WeatherInfo.placeholder();
        LinearLayout weather = card(c);
        LinearLayout wh = Ui.row(c);
        wh.addView(new IconView(c, IconView.PARTLY, p.accent), Ui.lpm(Ui.s(24), Ui.s(24), 0, 0, Ui.s(10), 0));
        wh.addView(Ui.text(c, "Vreme · " + WeatherInfo.PLACE, 17, p.text, Ui.MEDIUM));
        Ui.flex(wh);
        wh.addView(chip(c, "LIVE U FAZI 2"));
        weather.addView(wh, Ui.lp(Ui.MATCH, Ui.WRAP));
        Ui.flexV(weather);
        LinearLayout tw = Ui.row(c);
        temp = new TightText(c, Ui.s(96), Float.isNaN(w.tempC) ? p.textFaint : p.text, Ui.LIGHT);
        temp.setText(w.tempText());
        tw.addView(temp, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, Ui.s(18), 0));
        LinearLayout tc = Ui.col(c);
        cond = Ui.text(c, w.condition(), 18, p.textDim, Ui.MEDIUM);
        tc.addView(cond);
        tc.addView(Ui.text(c, "Osećaj —", 14, p.textFaint, Ui.REGULAR), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(6), 0, 0));
        tw.addView(tc, Ui.lpw(0, Ui.WRAP, 1f));
        weather.addView(tw, Ui.lp(Ui.MATCH, Ui.WRAP));
        Ui.flexV(weather);
        LinearLayout stats = Ui.row(c);
        stats.setBackground(Ui.round(p.inner, 0, 14));
        stats.setPadding(Ui.s(14), 0, Ui.s(14), 0);
        stats.addView(stat(c, "VLAGA", "—"), Ui.lpw(0, Ui.WRAP, 1f));
        stats.addView(stat(c, "VETAR", "—"), Ui.lpw(0, Ui.WRAP, 1f));
        stats.addView(stat(c, "IZLAZAK", "—"), Ui.lpw(0, Ui.WRAP, 1f));
        weather.addView(stats, Ui.lp(Ui.MATCH, Ui.s(58)));
        LayoutParams wlp = Ui.lpw(0, Ui.MATCH, 1f);
        wlp.leftMargin = gap;
        r1.addView(weather, wlp);

        // (3) Obsidian / Dnevna beleška
        LinearLayout note = card(c);
        LinearLayout nh = Ui.row(c);
        nh.addView(new IconView(c, IconView.NOTE, p.accent2), Ui.lpm(Ui.s(22), Ui.s(22), 0, 0, Ui.s(10), 0));
        nh.addView(Ui.text(c, "Dnevna beleška", 17, p.text, Ui.MEDIUM));
        Ui.flex(nh);
        noteFile = Ui.text(c, "", 13, p.textFaint, Ui.MEDIUM);
        nh.addView(noteFile);
        note.addView(nh, Ui.lp(Ui.MATCH, Ui.WRAP));
        note.addView(Ui.text(c, "Obsidian vault · nije povezan", 13, p.accent2, Ui.BOLD), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(14), 0, 0));
        note.addView(Ui.para(c, "Ovde stiže današnja beleška iz vault-a preko PC Bridge-a. Brze beleške se čuvaju lokalno dok PC nije dostupan.",
                16, p.textDim, 3), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(8), 0, 0));
        Ui.flexV(note);
        LinearLayout nb = Ui.row(c);
        TextView quick = button(c, "+  Brza beleška", true);
        quick.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                actions.openNotes();
            }
        });
        nb.addView(quick, Ui.lp(Ui.WRAP, Ui.s(44)));
        Ui.flex(nb);
        nb.addView(Ui.text(c, "0 lokalnih", 13, p.textFaint, Ui.MEDIUM));
        note.addView(nb, Ui.lp(Ui.MATCH, Ui.WRAP));
        r2.addView(note, Ui.lpw(0, Ui.MATCH, 1.32f));

        // (4) Mejlovi & Zadaci + brzi FOKUS
        LinearLayout mail = card(c);
        LinearLayout mh = Ui.row(c);
        mh.addView(new IconView(c, IconView.MAIL, p.accent), Ui.lpm(Ui.s(22), Ui.s(22), 0, 0, Ui.s(10), 0));
        mh.addView(Ui.text(c, "Mejlovi & Zadaci", 17, p.text, Ui.MEDIUM));
        mail.addView(mh, Ui.lp(Ui.MATCH, Ui.WRAP));
        mail.addView(infoRow(c, IconView.MAIL, "Inbox", "čeka PC"), Ui.lpm(Ui.MATCH, Ui.s(40), 0, Ui.s(14), 0, 0));
        mail.addView(infoRow(c, IconView.CHECK, "Zadaci danas", "—"), Ui.lpm(Ui.MATCH, Ui.s(40), 0, Ui.s(8), 0, 0));
        Ui.flexV(mail);
        LinearLayout focus = Ui.row(c);
        focus.setBackground(Ui.pill(Ui.alpha(p.accent, 0x2A), Ui.alpha(p.accent, 0x55), Ui.alpha(p.accent, 0x60), 14));
        focus.setPadding(Ui.s(14), 0, Ui.s(16), 0);
        focus.addView(new IconView(c, IconView.FOCUS, p.accent), Ui.lpm(Ui.s(22), Ui.s(22), 0, 0, Ui.s(10), 0));
        focusLabel = Ui.text(c, "FOKUS", 15, p.text, Ui.BOLD);
        focus.addView(focusLabel);
        Ui.flex(focus);
        focusValue = Ui.text(c, "", 20, p.accent, Ui.BOLD);
        focus.addView(focusValue);
        focus.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                actions.startFocus();
            }
        });
        mail.addView(focus, Ui.lp(Ui.MATCH, Ui.s(48)));
        LayoutParams mlp = Ui.lpw(0, Ui.MATCH, 1f);
        mlp.leftMargin = gap;
        r2.addView(mail, mlp);

        updateClock();
        updateFocus();
    }

    private LinearLayout card(Context c) {
        LinearLayout l = Ui.col(c);
        l.setBackground(Ui.card(p));
        l.setPadding(Ui.s(20), Ui.s(18), Ui.s(20), Ui.s(18));
        return l;
    }

    private TextView chip(Context c, String t) {
        TextView v = Ui.text(c, t, 10.5f, p.textFaint, Ui.BOLD);
        v.setBackground(Ui.round(p.inner, 0, 10));
        v.setPadding(Ui.s(8), Ui.s(5), Ui.s(8), Ui.s(5));
        return v;
    }

    private View stat(Context c, String k, String v) {
        LinearLayout l = Ui.col(c);
        l.addView(Ui.text(c, k, 10.5f, p.textFaint, Ui.BOLD));
        l.addView(Ui.text(c, v, 18, p.text, Ui.MEDIUM), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(5), 0, 0));
        return l;
    }

    private View infoRow(Context c, int icon, String k, String v) {
        LinearLayout r = Ui.row(c);
        r.setBackground(Ui.round(p.inner, 0, 12));
        r.setPadding(Ui.s(12), 0, Ui.s(14), 0);
        r.addView(new IconView(c, icon, p.textDim), Ui.lpm(Ui.s(18), Ui.s(18), 0, 0, Ui.s(10), 0));
        r.addView(Ui.text(c, k, 15, p.text, Ui.MEDIUM));
        Ui.flex(r);
        r.addView(Ui.text(c, v, 14, p.textDim, Ui.MEDIUM));
        return r;
    }

    TextView button(Context c, String t, boolean primary) {
        TextView b = Ui.text(c, t, 15, primary ? p.onAccent : p.text, Ui.BOLD);
        b.setGravity(Gravity.CENTER);
        b.setPadding(Ui.s(20), 0, Ui.s(22), 0);
        if (primary) b.setBackground(Ui.pill(p.accent2, Ui.alpha(p.accent2, 0xB0), 0, 14));
        else b.setBackground(Ui.pill(p.chip, Ui.alpha(p.accent, 0x40), p.cardStroke, 14));
        return b;
    }

    public void updateClock() {
        Calendar c = TimeFmt.now();
        time.setText(TimeFmt.hhmm(c));
        date.setText(TimeFmt.date(c));
        part.setText(TimeFmt.partOfDay(c).toUpperCase());
        noteFile.setText(DailyNote.fileName(c));
    }

    public void updateFocus() {
        if (FocusTimer.isRunning()) {
            focusLabel.setText("FOKUS · u toku");
            focusValue.setText(TimeFmt.mmss(FocusTimer.remaining()));
        } else {
            focusLabel.setText("FOKUS · start");
            focusValue.setText(TimeFmt.mmss(FocusTimer.remaining() > 0 ? FocusTimer.remaining() : FocusTimer.duration()));
        }
    }
}
