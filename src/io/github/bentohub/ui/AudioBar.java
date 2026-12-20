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

/** Stalna donja traka: daljinski za PC (play/pauza, napred/nazad, jačina, mute). */
public class AudioBar extends LinearLayout {
    private final Palette p;
    private final PcBridge bridge;
    private final TextView title, sub;
    private final IconView play, speaker;
    private final LevelBar vol;
    private final View[] controls;

    public AudioBar(Context c, Palette pal, PcBridge b, final OnClickListener openAudio) {
        super(c);
        p = pal;
        bridge = b;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setBackground(Ui.card(p));
        setPadding(Ui.s(14), 0, Ui.s(20), 0);

        IconView art = new IconView(c, IconView.WAVE, p.accent);
        art.setBackground(Ui.round(Ui.alpha(p.accent, 0x22), Ui.alpha(p.accent, 0x40), 12));
        int pad = Ui.s(11);
        art.setPadding(pad, pad, pad, pad);
        art.setOnClickListener(openAudio);
        addView(art, Ui.lpm(Ui.s(46), Ui.s(46), 0, 0, Ui.s(14), 0));

        LinearLayout info = Ui.col(c);
        title = Ui.text(c, "", 16, p.text, Ui.MEDIUM);
        info.addView(title);
        sub = Ui.text(c, "", 12.5f, p.textDim, Ui.REGULAR);
        info.addView(sub, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(5), 0, 0));
        info.setOnClickListener(openAudio);
        addView(info, Ui.lpw(0, Ui.WRAP, 1.3f));

        View prev = control(c, IconView.PREV, false, "prev");
        play = (IconView) control(c, IconView.PLAY, true, "playpause");
        View next = control(c, IconView.NEXT, false, "next");
        addView(prev, Ui.lp(Ui.s(44), Ui.s(44)));
        addView(play, Ui.lpm(Ui.s(52), Ui.s(52), Ui.s(10), 0, Ui.s(10), 0));
        addView(next, Ui.lp(Ui.s(44), Ui.s(44)));

        Ui.flex(this);

        speaker = new IconView(c, IconView.SPEAKER, p.textDim);
        speaker.setBackground(Ui.pressable(Ui.oval(0), Ui.oval(p.chip)));
        int sp = Ui.s(8);
        speaker.setPadding(sp, sp, sp, sp);
        speaker.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                bridge.command("mute");
            }
        });
        addView(speaker, Ui.lpm(Ui.s(38), Ui.s(38), 0, 0, Ui.s(6), 0));
        vol = new LevelBar(c, Ui.alpha(p.text, 0x22), p.textDim, -1);
        vol.setListener(new LevelBar.Listener() {
            @Override
            public void onLevelPicked(float level) {
                bridge.setVolume(Math.round(level * 100));
            }
        });
        addView(vol, Ui.lp(Ui.s(150), Ui.s(30)));
        controls = new View[]{prev, play, next, speaker, vol};
        set(PcBridge.status());
    }

    private View control(Context c, int type, boolean primary, final String cmd) {
        IconView v = new IconView(c, type, primary ? p.onAccent : p.textDim);
        if (primary) {
            v.setBackground(Ui.pressable(Ui.oval(p.accent), Ui.oval(Ui.alpha(p.accent, 0xB0))));
            int pad = Ui.s(15);
            v.setPadding(pad, pad, pad, pad);
        } else {
            v.setBackground(Ui.pressable(Ui.oval(0), Ui.oval(p.chip)));
            int pad = Ui.s(12);
            v.setPadding(pad, pad, pad, pad);
        }
        v.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                bridge.command(cmd);
            }
        });
        return v;
    }

    public void set(PcBridge.Status s) {
        title.setText(AudioController.title(s));
        sub.setText(AudioController.subtitle(s));
        sub.setTextColor(s.online() ? p.textDim : p.textFaint);
        play.setType(s.playing ? IconView.PAUSE : IconView.PLAY);
        boolean on = s.online();
        for (View v : controls) {
            v.setEnabled(on);
            v.setAlpha(on ? 1f : 0.35f);
        }
        speaker.setType(s.muted ? IconView.MUTE : IconView.SPEAKER);
        vol.setLevel(s.volume >= 0 ? s.volume / 100f : -1f);
        vol.setFillColor(s.muted ? p.textFaint : p.textDim);
    }
}
