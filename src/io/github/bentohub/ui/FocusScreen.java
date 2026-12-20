package io.github.bentohub.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.github.bentohub.data.FocusTimer;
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
    private final TextView status, startBtn;
    private final TextView[] presets = new TextView[3];
    private static final int[] PRESET_MIN = {15, 25, 50};

    public FocusScreen(Context c, Palette pal, final Listener l) {
        super(c);
        p = pal;
        setOrientation(HORIZONTAL);
        setPadding(Ui.s(16), Ui.s(10), Ui.s(16), Ui.s(16));

        FrameLayout left = new FrameLayout(c);
        left.setBackground(Ui.card(p));
        ring = new RingView(c, Ui.alpha(p.text, 0x1A), p.accent);
        FrameLayout.LayoutParams rlp = new FrameLayout.LayoutParams(Ui.s(400), Ui.s(400), Gravity.CENTER);
        left.addView(ring, rlp);
        LinearLayout center = Ui.col(c);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView lbl = Ui.text(c, "FOKUS", 13, p.textFaint, Ui.BOLD);
        lbl.setGravity(Gravity.CENTER);
        center.addView(lbl, Ui.lp(Ui.MATCH, Ui.WRAP));
        time = new TightText(c, Ui.s(92), p.text, Ui.LIGHT);
        time.setGravity(Gravity.CENTER_HORIZONTAL);
        center.addView(time, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(14), 0, Ui.s(14)));
        status = Ui.text(c, "", 15, p.textDim, Ui.MEDIUM);
        status.setGravity(Gravity.CENTER);
        center.addView(status, Ui.lp(Ui.MATCH, Ui.WRAP));
        left.addView(center, new FrameLayout.LayoutParams(Ui.s(300), Ui.WRAP, Gravity.CENTER));
        addView(left, Ui.lpw(0, Ui.MATCH, 1.25f));

        LinearLayout right = Ui.col(c);
        right.setBackground(Ui.card(p));
        right.setPadding(Ui.s(28), Ui.s(26), Ui.s(28), Ui.s(26));
        right.addView(Ui.text(c, "Duboki rad", 30, p.text, Ui.MEDIUM));
        right.addView(Ui.para(c, "Jedan zadatak, bez prekida. Dok tajmer traje, ekran se ne vraća automatski u HUB.",
                16, p.textDim, 3), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(10), 0, 0));
        right.addView(Ui.text(c, "TRAJANJE", 11, p.textFaint, Ui.BOLD), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(28), 0, Ui.s(10)));
        LinearLayout pr = Ui.row(c);
        for (int i = 0; i < 3; i++) {
            TextView t = Ui.text(c, PRESET_MIN[i] + " min", 15, p.text, Ui.BOLD);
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
            if (i > 0) plp.leftMargin = Ui.s(10);
            pr.addView(t, plp);
        }
        right.addView(pr, Ui.lp(Ui.MATCH, Ui.WRAP));
        Ui.flexV(right);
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
        TextView reset = Ui.text(c, "Reset", 16, p.text, Ui.BOLD);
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
        right.addView(reset, Ui.lpm(Ui.MATCH, Ui.s(50), 0, Ui.s(10), 0, 0));
        LayoutParams rlp2 = Ui.lpw(0, Ui.MATCH, 1f);
        rlp2.leftMargin = Ui.s(14);
        addView(right, rlp2);

        update();
    }

    public void update() {
        long rem = FocusTimer.remaining();
        boolean run = FocusTimer.isRunning();
        time.setText(TimeFmt.mmss(rem));
        ring.setProgress(FocusTimer.progress());
        if (run) status.setText("U toku · " + FocusTimer.minutes() + " min");
        else if (rem == 0) status.setText("Gotovo. Odmori 5 min.");
        else if (rem < FocusTimer.duration()) status.setText("Pauzirano");
        else status.setText("Spremno · " + FocusTimer.minutes() + " min");
        startBtn.setText(run ? "Pauza" : (rem < FocusTimer.duration() && rem > 0 ? "Nastavi" : "Start"));
        for (int i = 0; i < 3; i++) {
            boolean a = PRESET_MIN[i] == FocusTimer.minutes();
            presets[i].setBackground(a ? Ui.round(Ui.alpha(p.accent, 0x30), Ui.alpha(p.accent, 0x70), 14)
                    : Ui.pill(p.chip, Ui.alpha(p.accent, 0x40), p.cardStroke, 14));
            presets[i].setTextColor(a ? p.text : p.textDim);
        }
    }
}
