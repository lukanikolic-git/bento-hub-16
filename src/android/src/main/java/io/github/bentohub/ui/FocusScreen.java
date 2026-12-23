package io.github.bentohub.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.github.bentohub.R;
import io.github.bentohub.audio.TabAudio;
import io.github.bentohub.data.FocusTimer;
import io.github.bentohub.sync.PcBridge;
import io.github.bentohub.views.FocusWeekView;
import io.github.bentohub.views.RingView;
import io.github.bentohub.views.TightText;

/** FOKUS: prsten + tajmer (25 min podrazumevano). Dok tajmer traje, nema auto-povratka u HUB. */
public class FocusScreen extends LinearLayout {
    public interface Listener {
        void onFocusChanged();
    }

    private final Palette p;
    private final RingView ring;
    private final TightText time;
    private final TextView status, startBtn, reset;
    private final TextView[] presets = new TextView[3];
    private final FocusWeekView week;
    private final TextView taskChip, ambRain, ambBrown;
    private int taskIdx;
    private static final int[] PRESET_MIN = {15, 25, 50};

    public FocusScreen(Context c, Palette pal, final Listener l) {
        super(c);
        p = pal;
        setOrientation(HORIZONTAL);
        Ui.padScreen(this);

        FrameLayout left = new FrameLayout(c);
        left.setBackground(p.bento ? null : Ui.card(p)); // Bento: prsten bez kutije, iznad pozadine
        ring = new RingView(c, p.lq.sliderTrack, p.lq.mode == Palette.MODE_DARK ? p.accent2 : p.accent);
        ring.setDragListener(new RingView.DragListener() {
            @Override
            public void onRingDrag(float f, boolean done) {
                if (FocusTimer.isRunning()) return;
                int m = Math.max(5, Math.min(90, Math.round(f * 90f / 5f) * 5));
                if (m != FocusTimer.minutes()) {
                    FocusTimer.setMinutes(m);
                    update();
                }
                if (done) l.onFocusChanged();
            }
        });
        int ringPx = Math.min(Ui.s(400), Ui.fitW(Ui.s(400)) - 2 * Ui.s(Ui.SP_CARD)); // telefon: prsten u širinu ekrana
        FrameLayout.LayoutParams rlp = new FrameLayout.LayoutParams(ringPx, ringPx, Gravity.CENTER);
        left.addView(ring, rlp);
        LinearLayout center = Ui.col(c);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView lbl = Ui.text(c, c.getString(R.string.focus_caps), 13, p.textFaint, Ui.BOLD);
        lbl.setGravity(Gravity.CENTER);
        center.addView(lbl, Ui.lp(Ui.MATCH, Ui.WRAP));
        time = new TightText(c, Ui.s(92), p.text, Ui.DISPLAY);
        time.setGravity(Gravity.CENTER_HORIZONTAL);
        center.addView(time, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(16), 0, Ui.s(16)));
        status = Ui.text(c, "", 15, p.textDim, Ui.MEDIUM);
        status.setGravity(Gravity.CENTER);
        center.addView(status, Ui.lp(Ui.MATCH, Ui.WRAP));
        left.addView(center, new FrameLayout.LayoutParams(Math.min(Ui.s(300), ringPx * 3 / 4), Ui.WRAP, Gravity.CENTER));
        // uspravno prsten dobija manje visine, da kartica sa dugmadima Start/Reset stane cela
        addView(left, Ui.lpw(0, Ui.MATCH, Ui.portrait ? 0.72f : 1.4f));

        LinearLayout right = Ui.col(c);
        right.setBackground(Ui.card(p));
        Ui.padCard(right);
        right.addView(Ui.text(c, c.getString(R.string.deep_work), 28, p.text, Ui.MEDIUM));
        right.addView(Ui.para(c, c.getString(R.string.deep_work_info),
                16, p.textDim, 3), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(12), 0, 0));
        right.addView(Ui.text(c, c.getString(R.string.duration_caps), 11, p.textFaint, Ui.BOLD), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(24), 0, Ui.s(12)));
        LinearLayout pr = Ui.row(c);
        for (int i = 0; i < 3; i++) {
            TextView t = Ui.text(c, c.getString(R.string.n_min, PRESET_MIN[i]), 15, p.text, Ui.BOLD);
            t.setGravity(Gravity.CENTER);
            final int m = PRESET_MIN[i];
            t.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    FocusTimer.setMinutes(m);
                    update();
                    l.onFocusChanged();
                }
            });
            presets[i] = t;
            LayoutParams plp = Ui.lpw(0, Ui.s(46), 1f);
            if (i > 0) plp.leftMargin = Ui.s(12);
            pr.addView(t, plp);
        }
        right.addView(pr, Ui.lp(Ui.MATCH, Ui.WRAP));
        right.addView(Ui.text(c, c.getString(R.string.now_caps), 11, p.textFaint, Ui.BOLD), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(20), 0, Ui.s(8)));
        taskChip = Ui.text(c, "", 16, p.text, Ui.MEDIUM);
        taskChip.setPadding(Ui.s(16), 0, Ui.s(16), 0);
        taskChip.setGravity(Gravity.CENTER_VERTICAL);
        taskChip.setBackground(Ui.pill(p.inner, Ui.alpha(p.accent, 0x30), p.cardStroke, 12));
        taskChip.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                taskIdx++;
                pickTask();
            }
        });
        right.addView(taskChip, Ui.lp(Ui.MATCH, Ui.s(46)));
        LinearLayout amb = Ui.row(c);
        ambRain = ambChip(c, c.getString(R.string.amb_rain), 0);
        ambBrown = ambChip(c, c.getString(R.string.amb_brown), 1);
        amb.addView(ambRain, Ui.lpw(0, Ui.s(44), 1f));
        LayoutParams alp = Ui.lpw(0, Ui.s(44), 1f);
        alp.leftMargin = Ui.s(12);
        amb.addView(ambBrown, alp);
        right.addView(amb, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(12), 0, 0));
        week = new FocusWeekView(c, p.accent, Ui.alpha(p.textDim, 0xB0), Ui.alpha(p.text, 0x14), p.textDim,
                Ui.MEDIUM, Ui.BOLD, Ui.S);
        PcBridge.Hub hb = PcBridge.hub();
        week.setWeek(hb != null ? hb.focusWeek : null);
        right.addView(week, Ui.lpm(Ui.MATCH, 0, 0, Ui.s(12), 0, Ui.s(12)));
        ((LayoutParams) week.getLayoutParams()).weight = 1f;
        startBtn = Ui.text(c, "", 18, p.onAccent, Ui.BOLD);
        startBtn.setGravity(Gravity.CENTER);
        startBtn.setBackground(Ui.pill(p.accent, Ui.alpha(p.accent, 0xB0), 0, 16));
        startBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (FocusTimer.isRunning()) FocusTimer.pause();
                else FocusTimer.start();
                update();
                l.onFocusChanged();
            }
        });
        right.addView(startBtn, Ui.lp(Ui.MATCH, Ui.s(58)));
        reset = Ui.text(c, c.getString(R.string.reset), 16, p.text, Ui.BOLD);
        reset.setGravity(Gravity.CENTER);
        reset.setBackground(Ui.pill(p.chip, Ui.alpha(p.accent, 0x40), p.cardStroke, 16));
        reset.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                FocusTimer.reset();
                update();
                l.onFocusChanged();
            }
        });
        right.addView(reset, Ui.lpm(Ui.MATCH, Ui.s(48), 0, Ui.s(12), 0, 0));
        LayoutParams rlp2 = Ui.lpw(0, Ui.MATCH, 1f);
        rlp2.leftMargin = Ui.gutter();
        addView(right, rlp2);

        update();
    }

    private TextView ambChip(Context c, String t, final int kind) {
        TextView v = Ui.text(c, t, 14, p.textDim, Ui.BOLD);
        v.setGravity(Gravity.CENTER);
        v.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                TabAudio ta = TabAudio.get(getContext());
                boolean on = ta.ambient().isRunning() && (kind == 0 ? ta.ambient().rain : ta.ambient().brown) > 0.01f;
                if (on) ta.setAmbient(kind == 0 ? 0 : ta.ambient().rain, kind == 1 ? 0 : ta.ambient().brown, ta.ambient().wind);
                else ta.setAmbient(kind == 0 ? 0.6f : ta.ambient().rain, kind == 1 ? 0.6f : ta.ambient().brown, ta.ambient().wind);
                update();
            }
        });
        return v;
    }

    /** Zadatak za blok: otvoreni zadaci iz keša (ZADACI) ili prvi sa HUB-a. */
    private void pickTask() {
        java.util.List<String> open = new java.util.ArrayList<String>();
        try {
            org.json.JSONArray t = new org.json.JSONArray(getContext().getSharedPreferences("bento", Context.MODE_PRIVATE)
                    .getString("tasks_cache", "[]"));
            for (int i = 0; i < t.length() && open.size() < 20; i++) open.add(t.getJSONObject(i).optString("text"));
        } catch (Exception ignored) {
        }
        PcBridge.Hub h = PcBridge.hub();
        if (open.isEmpty() && h != null && h.taskTop != null) open.add(h.taskTop);
        if (open.isEmpty()) {
            FocusTimer.task = null;
            taskChip.setText(R.string.free_focus);
        } else {
            FocusTimer.task = open.get(taskIdx % open.size());
            taskChip.setText(FocusTimer.task);
        }
    }

    public void update() {
        if (FocusTimer.task == null) pickTask();
        else taskChip.setText(FocusTimer.task);
        TabAudio ta = TabAudio.get(getContext());
        boolean run = ta.ambient().isRunning();
        styleAmb(ambRain, run && ta.ambient().rain > 0.01f);
        styleAmb(ambBrown, run && ta.ambient().brown > 0.01f);
        long rem = FocusTimer.remaining();
        boolean run2 = FocusTimer.isRunning();
        ring.setEnabled(!run2);
        time.setText(TimeFmt.mmss(rem));
        ring.setProgress(FocusTimer.progress());
        Context c = getContext();
        if (run2) status.setText(c.getString(R.string.focus_running_min, FocusTimer.minutes()));
        else if (rem == 0) status.setText(R.string.focus_done_rest);
        else if (rem < FocusTimer.duration()) status.setText(R.string.paused);
        else status.setText(c.getString(R.string.n_min, FocusTimer.minutes()));
        startBtn.setText(run2 ? R.string.pause : (rem < FocusTimer.duration() && rem > 0 ? R.string.resume : R.string.start));
        reset.setVisibility(run2 || rem < FocusTimer.duration() ? VISIBLE : INVISIBLE); // Reset samo kad ima šta da se poništi
        for (int i = 0; i < 3; i++) {
            boolean a = PRESET_MIN[i] == FocusTimer.minutes();
            presets[i].setBackground(a ? Ui.round(p.accent, 0, 14) : Ui.pill(p.chip, Ui.alpha(p.accent, 0x40), p.cardStroke, 14));
            presets[i].setTextColor(a ? p.onAccent : p.text); // izabrano: puna akcent boja (WCAG 1.4.11 ≥ 3:1)
            presets[i].setTextColor(a ? p.text : p.textDim);
        }
    }

    private void styleAmb(TextView v, boolean on) {
        v.setBackground(on ? Ui.round(Ui.alpha(p.ok, 0x30), Ui.alpha(p.ok, 0x80), 12)
                : Ui.pill(p.chip, Ui.alpha(p.ok, 0x30), p.cardStroke, 12));
        v.setTextColor(on ? p.text : p.textDim);
    }

    /** Nedeljni FOKUS (minuti po danu) iz vault-a, stiže sa hub podacima. */
    public void setWeek(int[] m) {
        week.setWeek(m);
    }
}
