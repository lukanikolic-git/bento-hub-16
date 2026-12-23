package io.github.bentohub.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Calendar;

import io.github.bentohub.R;
import io.github.bentohub.data.DailyNote;
import io.github.bentohub.data.FocusTimer;
import io.github.bentohub.sync.PcBridge;
import io.github.bentohub.util.Lang;
import io.github.bentohub.views.IconView;
import io.github.bentohub.views.TightText;
import io.github.bentohub.views.WeatherChartView;
import io.github.bentohub.weather.Forecast;
import io.github.bentohub.weather.WeatherAdvice;
import io.github.bentohub.weather.WeatherInfo;
import io.github.bentohub.weather.WeatherStore;

/** Glance HUB: 2x2 Bento (sat | vreme / beleška | mejlovi+zadaci+FOKUS). Čitljiv sa 3–4 m. */
public class HubScreen extends LinearLayout {
    public interface Actions {
        void openNotes();

        void startFocus();
    }

    private final Palette p;
    private final TightText time, temp;
    private final TextView date, part, noteFile, noteState, noteBody, noteCount, focusValue, focusLabel;
    private final TextView nextText, cond, feels, wChip, wTitle, zone;
    private final TextView advice;
    private final WeatherChartView chart;
    private final IconView wIcon;
    private final TextView mailVal, mailSub, taskVal, taskSub;

    public HubScreen(Context c, Palette pal, final Actions actions) {
        super(c);
        p = pal;
        setOrientation(VERTICAL);
        Ui.padScreen(this);
        int gap = Ui.gutter();

        LinearLayout r1 = new LinearLayout(c);
        LinearLayout r2 = new LinearLayout(c);
        addView(r1, Ui.lpw(Ui.MATCH, 0, Ui.portrait ? 2.4f : 1.18f));
        LayoutParams r2lp = Ui.lpw(Ui.MATCH, 0, 1f);
        r2lp.topMargin = gap;
        addView(r2, r2lp);

        // (1) Sat + datum + "Sledeće:"
        LinearLayout clock = card(c);
        if (p.bento) clock.setBackground(null); // sat je heroj po tipografiji, bez kutije
        LinearLayout head = Ui.row(c);
        part = Ui.text(c, "", 12.5f, p.textFaint, Ui.BOLD);
        head.addView(part);
        Ui.flex(head);
        zone = Ui.text(c, "", 12.5f, p.textFaint, Ui.BOLD); // mesto sa PC-a + vremenska zona uređaja
        head.addView(zone);
        clock.addView(head, Ui.lp(Ui.MATCH, Ui.WRAP));
        Ui.flexV(clock);
        time = new TightText(c, Ui.s(140), p.text, Ui.DISPLAY); // Inter Display; uži ekran: TightText se sam smanji
        clock.addView(time, Ui.lp(Ui.MATCH, Ui.WRAP));
        date = Ui.text(c, "", 24, p.textDim, Ui.MEDIUM);
        clock.addView(date, Ui.lpm(Ui.WRAP, Ui.WRAP, Ui.s(4), Ui.s(16), 0, 0));
        Ui.flexV(clock);
        LinearLayout next = Ui.row(c);
        if (!p.bento) {
            next.setBackground(Ui.round(p.inner, 0, 14));
            next.setPadding(Ui.s(16), 0, Ui.s(16), 0);
        } else next.setPadding(Ui.s(4), 0, 0, 0);
        next.addView(new IconView(c, IconView.CAL, p.accent), Ui.lpm(Ui.s(20), Ui.s(20), 0, 0, Ui.s(8), 0));
        next.addView(Ui.text(c, c.getString(R.string.next_colon), 15, p.text, Ui.BOLD), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, Ui.s(8), 0));
        nextText = Ui.text(c, "", 15, p.textDim, Ui.REGULAR);
        next.addView(nextText, Ui.lpw(0, Ui.WRAP, 1f));
        next.setOnClickListener(open(actions));
        clock.addView(next, Ui.lp(Ui.MATCH, Ui.s(44)));
        r1.addView(clock, Ui.lpw(0, Ui.MATCH, Ui.portrait ? 1f : 1.4f)); // mreža 7/5; uspravno prognoza dobija ≥ polovinu

        // (2) Vreme (lokacija sa PC-a)
        LinearLayout weather = card(c);
        if (p.bento) weather.setBackground(Ui.hero(p)); // nivo 1: jedina staklena zona na HUB-u
        LinearLayout wh = Ui.row(c);
        wIcon = new IconView(c, IconView.PARTLY, p.accent);
        wh.addView(wIcon, Ui.lpm(Ui.s(24), Ui.s(24), 0, 0, Ui.s(12), 0));
        wTitle = Ui.text(c, WeatherStore.title(), 20, p.text, Ui.MEDIUM);
        wh.addView(wTitle, Ui.lpw(0, Ui.WRAP, 1f));
        wChip = chip(c, "");
        wh.addView(wChip);
        weather.addView(wh, Ui.lp(Ui.MATCH, Ui.WRAP));
        Ui.flexV(weather);
        LinearLayout tw = Ui.row(c);
        temp = new TightText(c, Ui.s(72), p.text, Ui.DISPLAY); // sat ~140 vodi, temperatura 72 (odnos 2:1)
        tw.addView(temp, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, 0, Ui.s(16), 0));
        LinearLayout tc = Ui.col(c);
        cond = Ui.text(c, "", 18, p.textDim, Ui.MEDIUM);
        tc.addView(cond);
        feels = Ui.text(c, "", 13.5f, p.textFaint, Ui.REGULAR);
        tc.addView(feels, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(4), 0, 0));
        tw.addView(tc, Ui.lpw(0, Ui.WRAP, 1f));
        weather.addView(tw, Ui.lp(Ui.MATCH, Ui.WRAP));
        // v0.8.1: savet je najvažniji red — puna širina, do 2 reda (ranije odsečen „ponesi j…")
        advice = Ui.para(c, "", 15, p.accent, 2);
        advice.setTypeface(Ui.BOLD);
        weather.addView(advice, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(Ui.SP_S), 0, 0));
        Ui.flexV(weather);
        chart = new WeatherChartView(c, p.lq.chart, p.lq.chart, p.textFaint, Ui.MEDIUM, Ui.s(11.5f));
        if (!p.bento) chart.setBackground(Ui.round(p.inner, 0, 12));
        chart.setPadding(Ui.s(8), Ui.s(4), Ui.s(8), Ui.s(2));
        weather.addView(chart, Ui.lp(Ui.MATCH, Ui.s(Ui.portrait ? 64 : 86))); // uspravno: grafikon ne guta karticu
        LayoutParams wlp = Ui.lpw(0, Ui.MATCH, Ui.portrait ? 1.1f : 1f);
        wlp.leftMargin = gap;
        r1.addView(weather, wlp);
        Ui.flip(r1); // uspravno: sat iznad prognoze, obe preko cele širine (beleška i mejl ostaju u dve kolone)

        // (3) Obsidian / Dnevna beleška
        LinearLayout note = card(c);
        LinearLayout nh = Ui.row(c);
        nh.addView(new IconView(c, IconView.NOTE, p.accent), Ui.lpm(Ui.s(22), Ui.s(22), 0, 0, Ui.s(8), 0));
        nh.addView(Ui.text(c, c.getString(R.string.daily_note), 20, p.text, Ui.MEDIUM));
        Ui.flex(nh);
        noteFile = Ui.text(c, "", 13, p.textFaint, Ui.MEDIUM);
        nh.addView(noteFile);
        note.addView(nh, Ui.lp(Ui.MATCH, Ui.WRAP));
        noteState = Ui.text(c, "", 13, p.accent2, Ui.BOLD);
        note.addView(noteState, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(16), 0, 0));
        noteBody = Ui.para(c, "", 16, p.textDim, 3);
        note.addView(noteBody, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(8), 0, 0));
        Ui.flexV(note);
        LinearLayout nb = Ui.row(c);
        String qn = c.getString(R.string.quick_note_add);
        TextView quick = p.bento ? link(c, qn) : button(c, qn, true);
        quick.setOnClickListener(open(actions));
        nb.addView(quick, Ui.lp(Ui.WRAP, Ui.s(44)));
        Ui.flex(nb);
        noteCount = Ui.text(c, "", 13, p.textFaint, Ui.MEDIUM);
        nb.addView(noteCount);
        note.addView(nb, Ui.lp(Ui.MATCH, Ui.WRAP));
        note.setOnClickListener(open(actions));
        r2.addView(note, Ui.lpw(0, Ui.MATCH, 1.4f));

        // (4) Mejlovi & Zadaci + brzi FOKUS
        LinearLayout mail = card(c);
        LinearLayout mh = Ui.row(c);
        mh.addView(new IconView(c, IconView.MAIL, p.accent), Ui.lpm(Ui.s(22), Ui.s(22), 0, 0, Ui.s(8), 0));
        mh.addView(Ui.text(c, c.getString(R.string.today), 20, p.text, Ui.MEDIUM)); // mejl, zadaci i FOKUS = „Danas"
        mail.addView(mh, Ui.lp(Ui.MATCH, Ui.WRAP));
        int gmailFrom = mail.getChildCount();
        TextView[] mr = infoRow(c, mail, IconView.MAIL, "Gmail", Ui.s(12));
        gmailViews = new View[mail.getChildCount() - gmailFrom];
        for (int i = 0; i < gmailViews.length; i++) gmailViews[i] = mail.getChildAt(gmailFrom + i);
        mailVal = mr[0];
        mailSub = mr[1];
        TextView[] tr = infoRow(c, mail, IconView.CHECK, c.getString(R.string.tasks_today), Ui.s(8));
        taskVal = tr[0];
        taskSub = tr[1];
        Ui.flexV(mail);
        LinearLayout focus = Ui.row(c);
        if (p.bento) {
            mail.addView(Ui.hairline(c, p), Ui.lp(Ui.MATCH, 1));
            focus.setPadding(Ui.s(2), 0, Ui.s(2), 0);
        } else {
            focus.setBackground(Ui.pill(Ui.alpha(p.accent, 0x2A), Ui.alpha(p.accent, 0x55), Ui.alpha(p.accent, 0x60), 14));
            focus.setPadding(Ui.s(16), 0, Ui.s(16), 0);
        }
        focus.addView(new IconView(c, IconView.FOCUS, p.accent), Ui.lpm(Ui.s(22), Ui.s(22), 0, 0, Ui.s(8), 0));
        focusLabel = Ui.text(c, c.getString(R.string.focus_caps), 15, p.text, Ui.BOLD);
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
        Ui.flipCompact(r2); // telefon uspravno: i beleška i „Danas" preko cele širine

        updateClock();
        updateFocus();
        setHub(PcBridge.hub(), PcBridge.status().online());
    }

    private static OnClickListener open(final Actions a) {
        return new OnClickListener() {
            @Override
            public void onClick(View v) {
                a.openNotes();
            }
        };
    }

    private LinearLayout card(Context c) {
        LinearLayout l = Ui.col(c);
        l.setBackground(Ui.card(p));
        Ui.padCard(l);
        return l;
    }

    private TextView chip(Context c, String t) {
        TextView v = Ui.text(c, t, 10.5f, p.textFaint, Ui.BOLD);
        if (!p.bento) v.setBackground(Ui.round(p.inner, 0, 10));
        v.setPadding(Ui.s(8), Ui.s(4), Ui.s(8), Ui.s(4));
        return v;
    }

    private TextView stat(Context c, LinearLayout parent, String k) {
        LinearLayout l = Ui.col(c);
        l.addView(Ui.text(c, k, 10.5f, p.textFaint, Ui.BOLD));
        TextView v = Ui.text(c, "—", 17, p.text, Ui.MEDIUM);
        l.addView(v, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(4), 0, 0));
        parent.addView(l, Ui.lpw(0, Ui.WRAP, k.length() > 8 ? 1.5f : 1f));
        return v;
    }

    /** Red sa ikonicom, nazivom, vrednošću i podnaslovom; vraća {vrednost, podnaslov}. */
    private View[] gmailViews = new View[0];

    private TextView[] infoRow(Context c, LinearLayout parent, int icon, String k, int top) {
        LinearLayout r = Ui.row(c);
        if (p.bento) { // bez kutija: linija od 1 px iznad reda
            parent.addView(Ui.hairline(c, p), Ui.lpm(Ui.MATCH, 1, 0, top, 0, 0));
            top = 0;
            r.setPadding(Ui.s(2), 0, Ui.s(2), 0);
        } else {
            r.setBackground(Ui.round(p.inner, 0, 12));
            r.setPadding(Ui.s(12), 0, Ui.s(16), 0);
        }
        r.addView(new IconView(c, icon, p.textDim), Ui.lpm(Ui.s(18), Ui.s(18), 0, 0, Ui.s(8), 0));
        LinearLayout col = Ui.col(c);
        LinearLayout line = Ui.row(c);
        line.addView(Ui.text(c, k, 15, p.text, Ui.MEDIUM));
        Ui.flex(line);
        TextView v = Ui.text(c, "—", 14, p.textDim, Ui.BOLD);
        line.addView(v);
        col.addView(line, Ui.lp(Ui.MATCH, Ui.WRAP));
        TextView sub = Ui.text(c, "", 12.5f, p.textFaint, Ui.REGULAR);
        col.addView(sub, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(4), 0, 0));
        r.addView(col, Ui.lpw(0, Ui.WRAP, 1f));
        parent.addView(r, Ui.lpm(Ui.MATCH, Ui.s(56), 0, top, 0, 0));
        return new TextView[]{v, sub};
    }

    /** Mirna radnja kao tekst (Bento): bez pilule, akcent boja, pritisak blago zatamni. */
    private TextView link(Context c, String t) {
        TextView b = Ui.text(c, t, 15, p.accent, Ui.MEDIUM);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setPadding(Ui.s(2), 0, Ui.s(12), 0);
        b.setBackground(Ui.pressable(Ui.round(0, 0, 10), Ui.round(p.chip, 0, 10)));
        return b;
    }

    TextView button(Context c, String t, boolean primary) {
        TextView b = Ui.text(c, t, 15, primary ? p.onAccent : p.text, Ui.BOLD);
        b.setGravity(Gravity.CENTER);
        b.setPadding(Ui.s(20), 0, Ui.s(24), 0);
        if (primary) b.setBackground(Ui.pill(p.accent2, Ui.alpha(p.accent2, 0xB0), 0, 14));
        else b.setBackground(Ui.pill(p.chip, Ui.alpha(p.accent, 0x40), p.cardStroke, 14));
        return b;
    }

    public void updateClock() {
        Calendar c = TimeFmt.now();
        time.setText(TimeFmt.hhmm(c));
        date.setText(TimeFmt.date(c));
        part.setText(TimeFmt.partOfDay(c).toUpperCase());
        String pl = WeatherStore.place();
        String tz = TimeFmt.zoneLabel(c);
        zone.setText(pl != null ? pl.toUpperCase() + " · " + tz : tz);
        PcBridge.Hub h = PcBridge.hub();
        if (h == null || h.noteFile == null) noteFile.setText(DailyNote.fileName(c));
        wChip.setText(weatherChip(WeatherStore.current()));
        advice.setText(WeatherAdvice.of(WeatherStore.current()));
    }

    private static String age(long epochSec) {
        if (epochSec <= 0) return "";
        long min = (System.currentTimeMillis() / 1000 - epochSec) / 60;
        if (min < 1) return Lang.s(R.string.age_now_caps);
        if (min < 60) return Lang.f(R.string.age_min_caps, min);
        return Lang.f(R.string.age_h_caps, min / 60);
    }

    /** Podaci sa PC-a (h može biti null). online=false -> prikaz iz keša sa oznakom. */
    public void setHub(PcBridge.Hub h, boolean online) {
        setWeather(online);
        // Obsidian
        if (h != null && h.vaultOk) {
            noteFile.setText(h.noteFile);
            noteState.setText(Lang.s(online ? R.string.vault_connected : R.string.vault_cached));
            noteBody.setText(h.noteExists ? cleanPreview(h.preview) : Lang.s(R.string.no_daily_note_yet));
            noteCount.setText(h.quickCount > 0 ? Lang.q(R.plurals.quick_today, h.quickCount) : "");
            if (h.nextTime != null) {
                nextText.setText(h.nextTime + "  " + h.nextText);
                nextText.setTextColor(p.text);
            } else {
                nextText.setText(Lang.s(h.tasksOpen > 0 ? R.string.next_none_timed : R.string.next_free_today));
                nextText.setTextColor(p.textDim);
            }
            taskVal.setText(h.tasksTotal == 0 ? "0" : h.tasksOpen + " / " + h.tasksTotal);
            taskSub.setText(h.taskTop != null ? h.taskTop : Lang.s(h.tasksTotal > 0 ? R.string.all_done : R.string.no_tasks_in_note));
        } else {
            noteState.setText(Lang.s(online ? R.string.vault_not_found_state : R.string.vault_waiting_state));
            noteBody.setText(Lang.s(R.string.daily_note_from_pc));
            noteCount.setText("");
            nextText.setText(Lang.s(online ? R.string.vault_not_found : R.string.waiting_pc));
            nextText.setTextColor(p.textDim);
            taskVal.setText("—");
            taskSub.setText(Lang.s(R.string.from_obsidian_note));
        }
        // Gmail (nije u kešu)
        if (h != null && h.mailOk && online) {
            mailVal.setText(h.unread == 0 ? Lang.s(R.string.mail_none_new) : Lang.q(R.plurals.mail_new, h.unread));
            mailVal.setTextColor(h.unread > 0 ? p.accent : p.textDim);
            mailSub.setText(h.mailTop != null ? h.mailTop : Lang.s(R.string.inbox_clear));
        } else {
            mailVal.setText("—");
            mailVal.setTextColor(p.textDim);
            String ms = h != null ? PcBridge.mailStatusText(h.mailCode, h.mailStatus, h.mailErrorType) : "";
            mailSub.setText(online ? (ms.length() > 0 ? ms : Lang.s(R.string.connecting)) : Lang.s(R.string.waiting_pc));
        }
        boolean showGmail = !(h != null && online && !h.mailConfigured); // nepovezan Gmail = red se ne prikazuje
        for (View v : gmailViews) v.setVisibility(showGmail ? VISIBLE : GONE);
    }

    /** Vreme iz WeatherStore-a (PC ili direktno sa Open-Meteo kada PC nije dostupan > 30 min). */
    public void setWeather(boolean online) {
        Forecast f = WeatherStore.current();
        wTitle.setText(WeatherStore.title());
        if (f != null && f.ok()) {
            temp.setColor(p.text);
            temp.setText(WeatherInfo.deg(f.temp));
            String range = Float.isNaN(f.tmax) ? "" : " · " + WeatherInfo.deg(f.tmax) + " / " + WeatherInfo.deg(f.tmin);
            cond.setText(WeatherInfo.describe(f.code) + range);
            feels.setText(Lang.f(R.string.feels_like, WeatherInfo.deg(f.feels)) + " · " + (f.humidity >= 0 ? f.humidity + "%" : "—")
                    + " · " + "↓ " + f.sunset); // samo zalazak (bitan uveče); kraće = bez odsecanja
            advice.setText(WeatherAdvice.of(f));
            wIcon.setType(WeatherInfo.icon(f.code, f.isDay));
            chart.setData(f);
        } else {
            temp.setColor(p.textFaint);
            temp.setText("—");
            boolean loc = WeatherStore.hasLocation() || WeatherStore.place() != null;
            cond.setText(Lang.s(!loc ? R.string.location_not_set : (online ? R.string.downloading : R.string.waiting_pc_or_internet)));
            feels.setText(loc ? Lang.f(R.string.feels_like, "—") : Lang.s(R.string.set_place_in_bridge));
            advice.setText("");
            chart.setData(null);
        }
        wChip.setText(weatherChip(f));
    }

    private static String weatherChip(Forecast f) {
        if (f == null || f.updated <= 0) return "";
        String a = age(f.updated);
        return "direktno".equals(f.src) ? Lang.s(R.string.direct_caps) + " · " + a : a;
    }

    private static String cleanPreview(String t) {
        StringBuilder b = new StringBuilder();
        for (String line : t.split("\n")) {
            String s = line.trim();
            if (s.length() == 0) continue;
            while (s.startsWith("#")) s = s.substring(1).trim();
            if (s.startsWith("- [ ]")) s = "• " + s.substring(5).trim();
            else if (s.startsWith("- [x]") || s.startsWith("- [X]")) s = "– " + s.substring(5).trim();
            else if (s.startsWith("- ") || s.startsWith("* ")) s = "· " + s.substring(2);
            if (b.length() > 0) b.append('\n');
            b.append(s);
            if (b.length() > 240) break;
        }
        return b.length() == 0 ? Lang.s(R.string.note_empty) : b.toString();
    }

    public void updateFocus() {
        if (FocusTimer.isRunning()) {
            focusLabel.setText(Lang.s(R.string.focus_running_caps));
            focusValue.setText(TimeFmt.mmss(FocusTimer.remaining()));
        } else {
            focusLabel.setText(Lang.s(R.string.focus_start_caps));
            focusValue.setText(TimeFmt.mmss(FocusTimer.remaining() > 0 ? FocusTimer.remaining() : FocusTimer.duration()));
        }
    }
}
