package io.github.bentohub.ui;

import android.content.Context;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.github.bentohub.views.IconView;

/** Prazan ali stilizovan tab (BELEŠKE, AUDIO): skeleton lista levo, prazno stanje desno. */
public class PlaceholderScreen extends LinearLayout {

    public PlaceholderScreen(Context c, Palette p, int icon, int iconColor, String listTitle,
                             String emptyTitle, String emptyText, String phase) {
        super(c);
        setOrientation(HORIZONTAL);
        setPadding(Ui.s(16), Ui.s(10), Ui.s(16), Ui.s(16));

        // Leva kolona: skeleton lista
        LinearLayout list = Ui.col(c);
        list.setBackground(Ui.card(p));
        list.setPadding(Ui.s(20), Ui.s(18), Ui.s(20), Ui.s(18));
        list.addView(Ui.text(c, listTitle, 17, p.text, Ui.MEDIUM));
        list.addView(Ui.text(c, "Prazno", 13, p.textFaint, Ui.MEDIUM), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(6), 0, Ui.s(12)));
        for (int i = 0; i < 5; i++) {
            LinearLayout r = Ui.row(c);
            r.setBackground(Ui.round(p.inner, 0, 12));
            r.setPadding(Ui.s(12), 0, Ui.s(12), 0);
            r.addView(new android.view.View(c), Ui.lpm(Ui.s(28), Ui.s(28), 0, 0, Ui.s(12), 0));
            r.getChildAt(0).setBackground(Ui.round(Ui.alpha(iconColor, 0x22 - i * 3), 0, 8));
            LinearLayout bars = Ui.col(c);
            android.view.View b1 = new android.view.View(c);
            b1.setBackground(Ui.round(Ui.alpha(p.text, 0x16 - i * 2), 0, 4));
            bars.addView(b1, Ui.lp(Ui.s(150 - i * 14), Ui.s(9)));
            android.view.View b2 = new android.view.View(c);
            b2.setBackground(Ui.round(Ui.alpha(p.text, 0x0C - i), 0, 4));
            bars.addView(b2, Ui.lpm(Ui.s(96 + i * 10), Ui.s(7), 0, Ui.s(7), 0, 0));
            r.addView(bars);
            list.addView(r, Ui.lpm(Ui.MATCH, 0, 0, Ui.s(8), 0, 0));
            ((LayoutParams) r.getLayoutParams()).weight = 1f;
        }
        addView(list, Ui.lpw(0, Ui.MATCH, 0.85f));

        // Desna kolona: prazno stanje
        LinearLayout empty = Ui.col(c);
        empty.setGravity(Gravity.CENTER);
        empty.setBackground(Ui.card(p));
        empty.setPadding(Ui.s(40), Ui.s(24), Ui.s(40), Ui.s(24));
        IconView iv = new IconView(c, icon, iconColor);
        iv.setBackground(Ui.oval(Ui.alpha(iconColor, 0x1E)));
        int pad = Ui.s(30);
        iv.setPadding(pad, pad, pad, pad);
        empty.addView(iv, Ui.lp(Ui.s(124), Ui.s(124)));
        TextView t = Ui.text(c, emptyTitle, 30, p.text, Ui.MEDIUM);
        t.setGravity(Gravity.CENTER);
        empty.addView(t, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(26), 0, 0));
        TextView d = Ui.para(c, emptyText, 17, p.textDim, 3);
        d.setGravity(Gravity.CENTER);
        empty.addView(d, Ui.lpm(Ui.s(460), Ui.WRAP, 0, Ui.s(12), 0, 0));
        TextView chip = Ui.text(c, phase, 12, iconColor, Ui.BOLD);
        chip.setBackground(Ui.round(Ui.alpha(iconColor, 0x1A), Ui.alpha(iconColor, 0x45), 12));
        chip.setPadding(Ui.s(12), Ui.s(7), Ui.s(12), Ui.s(7));
        empty.addView(chip, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(22), 0, 0));
        LayoutParams elp = Ui.lpw(0, Ui.MATCH, 1.45f);
        elp.leftMargin = Ui.s(14);
        addView(empty, elp);
    }
}
