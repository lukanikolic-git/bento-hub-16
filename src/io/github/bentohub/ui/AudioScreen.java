package io.github.bentohub.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.github.bentohub.audio.AudioController;
import io.github.bentohub.sync.PcBridge;
import io.github.bentohub.views.IconView;
import io.github.bentohub.views.LevelBar;

/** AUDIO tab: izvori na PC-u (Spotify, YouTube, lokalna muzika) + "Sada svira" daljinski. */
public class AudioScreen extends LinearLayout {
    private static final int SPOTIFY_GREEN = 0xFF1ED760, YT_RED = 0xFFFF4E45;

    private final Palette p;
    private final PcBridge bridge;
    private final TextView source, title, artist, hint, volText;
    private final IconView play, mute;
    private final LevelBar vol;
    private final View[] needOnline;

    public AudioScreen(Context c, Palette pal, PcBridge b) {
        super(c);
        p = pal;
        bridge = b;
        setOrientation(HORIZONTAL);
        setPadding(Ui.s(16), Ui.s(10), Ui.s(16), Ui.s(16));

        // Levo: izvori
        LinearLayout left = Ui.col(c);
        left.setBackground(Ui.card(p));
        left.setPadding(Ui.s(20), Ui.s(18), Ui.s(20), Ui.s(18));
        left.addView(Ui.text(c, "Izvori na PC-u", 17, p.text, Ui.MEDIUM));
        left.addView(Ui.text(c, "Zvuk ide sa računara", 13, p.textFaint, Ui.MEDIUM), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(6), 0, Ui.s(6)));
        View sp = sourceRow(c, IconView.WAVE, SPOTIFY_GREEN, "Spotify", "Otvori aplikaciju na PC-u", "spotify");
        View yt = sourceRow(c, IconView.PLAY, YT_RED, "YouTube", "Otvori u pregledaču", "youtube");
        View lm = sourceRow(c, IconView.MUSIC, p.accent2, "Lokalna muzika", "Plejlista iz foldera Music", "music");
        left.addView(sp);
        left.addView(yt);
        left.addView(lm);
        addView(left, Ui.lpw(0, Ui.MATCH, 0.85f));

        // Desno: sada svira
        LinearLayout right = Ui.col(c);
        right.setBackground(Ui.card(p));
        right.setPadding(Ui.s(30), Ui.s(24), Ui.s(30), Ui.s(24));
        LinearLayout head = Ui.row(c);
        head.addView(Ui.text(c, "SADA SVIRA", 12, p.textFaint, Ui.BOLD));
        Ui.flex(head);
        source = Ui.text(c, "", 12, p.accent, Ui.BOLD);
        source.setPadding(Ui.s(10), Ui.s(6), Ui.s(10), Ui.s(6));
        source.setBackground(Ui.round(Ui.alpha(p.accent, 0x1A), Ui.alpha(p.accent, 0x45), 12));
        head.addView(source);
        right.addView(head, Ui.lp(Ui.MATCH, Ui.WRAP));
        Ui.flexV(right);
        title = Ui.text(c, "", 30, p.text, Ui.MEDIUM);
        title.setSingleLine(false);
        title.setMaxLines(2);
        title.setLineSpacing(0f, 1.1f);
        right.addView(title, Ui.lp(Ui.MATCH, Ui.WRAP));
        artist = Ui.text(c, "", 18, p.textDim, Ui.MEDIUM);
        right.addView(artist, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(10), 0, 0));
        hint = Ui.para(c, "", 15, p.textFaint, 2);
        right.addView(hint, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(10), 0, 0));
        Ui.flexV(right);

        LinearLayout ctl = Ui.row(c);
        ctl.setGravity(Gravity.CENTER);
        View prev = round(c, IconView.PREV, false, "prev", 64);
        play = (IconView) round(c, IconView.PLAY, true, "playpause", 88);
        View next = round(c, IconView.NEXT, false, "next", 64);
        ctl.addView(prev, Ui.lp(Ui.s(64), Ui.s(64)));
        ctl.addView(play, Ui.lpm(Ui.s(88), Ui.s(88), Ui.s(28), 0, Ui.s(28), 0));
        ctl.addView(next, Ui.lp(Ui.s(64), Ui.s(64)));
        right.addView(ctl, Ui.lp(Ui.MATCH, Ui.WRAP));
        Ui.flexV(right);

        LinearLayout vr = Ui.row(c);
        vr.setBackground(Ui.round(p.inner, 0, 14));
        vr.setPadding(Ui.s(10), 0, Ui.s(16), 0);
        mute = new IconView(c, IconView.SPEAKER, p.textDim);
        mute.setBackground(Ui.pressable(Ui.oval(0), Ui.oval(p.chip)));
        int mp = Ui.s(10);
        mute.setPadding(mp, mp, mp, mp);
        mute.setOnClickListener(cmd("mute"));
        vr.addView(mute, Ui.lp(Ui.s(44), Ui.s(44)));
        View minus = round(c, IconView.MINUS, false, "voldown", 40);
        vr.addView(minus, Ui.lpm(Ui.s(40), Ui.s(40), Ui.s(4), 0, Ui.s(8), 0));
        vol = new LevelBar(c, Ui.alpha(p.text, 0x22), p.accent, -1);
        vol.setListener(new LevelBar.Listener() {
            @Override
            public void onLevelPicked(float level) {
                bridge.setVolume(Math.round(level * 100));
            }
        });
        vr.addView(vol, Ui.lpw(0, Ui.s(36), 1f));
        View plus = round(c, IconView.PLUS, false, "volup", 40);
        vr.addView(plus, Ui.lpm(Ui.s(40), Ui.s(40), Ui.s(8), 0, Ui.s(10), 0));
        volText = Ui.text(c, "—", 15, p.text, Ui.BOLD);
        volText.setGravity(Gravity.RIGHT);
        vr.addView(volText, Ui.lp(Ui.s(48), Ui.WRAP));
        right.addView(vr, Ui.lp(Ui.MATCH, Ui.s(60)));

        LayoutParams rlp = Ui.lpw(0, Ui.MATCH, 1.45f);
        rlp.leftMargin = Ui.s(14);
        addView(right, rlp);

        needOnline = new View[]{sp, yt, lm, prev, play, next, mute, minus, vol, plus};
        set(PcBridge.status());
    }

    private OnClickListener cmd(final String c) {
        return new OnClickListener() {
            @Override
            public void onClick(View v) {
                bridge.command(c);
            }
        };
    }

    private View sourceRow(Context c, int icon, int color, String name, String sub, final String src) {
        LinearLayout r = Ui.row(c);
        r.setBackground(Ui.pill(p.inner, Ui.alpha(color, 0x30), 0, 14));
        r.setPadding(Ui.s(14), 0, Ui.s(12), 0);
        IconView iv = new IconView(c, icon, color);
        iv.setBackground(Ui.round(Ui.alpha(color, 0x22), Ui.alpha(color, 0x50), 12));
        int pad = Ui.s(11);
        iv.setPadding(pad, pad, pad, pad);
        r.addView(iv, Ui.lpm(Ui.s(48), Ui.s(48), 0, 0, Ui.s(14), 0));
        LinearLayout t = Ui.col(c);
        t.addView(Ui.text(c, name, 18, p.text, Ui.MEDIUM));
        t.addView(Ui.text(c, sub, 13, p.textDim, Ui.REGULAR), Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(5), 0, 0));
        r.addView(t, Ui.lpw(0, Ui.WRAP, 1f));
        r.addView(new IconView(c, IconView.ARROW, p.textFaint), Ui.lp(Ui.s(20), Ui.s(20)));
        r.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                bridge.open(src);
            }
        });
        LayoutParams lp = Ui.lpw(Ui.MATCH, 0, 1f);
        lp.topMargin = Ui.s(10);
        r.setLayoutParams(lp);
        return r;
    }

    private View round(Context c, int type, boolean primary, String command, int size) {
        IconView v = new IconView(c, type, primary ? p.onAccent : p.text);
        if (primary) v.setBackground(Ui.pressable(Ui.oval(p.accent), Ui.oval(Ui.alpha(p.accent, 0xB0))));
        else v.setBackground(Ui.pressable(Ui.oval(p.chip), Ui.oval(Ui.alpha(p.accent, 0x40))));
        int pad = Ui.s(size * (primary ? 0.3f : 0.28f));
        v.setPadding(pad, pad, pad, pad);
        v.setOnClickListener(cmd(command));
        return v;
    }

    public void set(PcBridge.Status s) {
        boolean on = s.online();
        title.setText(AudioController.title(s));
        if (on && s.hasMedia) {
            artist.setText(s.artist != null && s.artist.length() > 0 ? s.artist : "");
            source.setText((s.source != null && s.source.length() > 0 ? s.source : "PC").toUpperCase());
            hint.setText(s.playing ? "" : "Pauzirano");
        } else if (on) {
            artist.setText("Izaberi izvor levo ili pusti nešto na PC-u");
            source.setText((s.pcName != null ? s.pcName : "PC").toUpperCase());
            hint.setText("");
        } else {
            artist.setText(AudioController.subtitle(s));
            source.setText("OFFLINE");
            hint.setText("Na računaru: dupli klik na Downloads\\BentoHub16\\PCBridge.bat. Tablet i PC moraju biti na istoj Wi-Fi mreži.");
        }
        play.setType(s.playing ? IconView.PAUSE : IconView.PLAY);
        mute.setType(s.muted ? IconView.MUTE : IconView.SPEAKER);
        vol.setLevel(s.volume >= 0 ? s.volume / 100f : -1f);
        volText.setText(s.volume >= 0 ? (s.muted ? "mute" : s.volume + "%") : "—");
        for (View v : needOnline) {
            v.setEnabled(on);
            v.setAlpha(on ? 1f : 0.35f);
        }
    }
}
