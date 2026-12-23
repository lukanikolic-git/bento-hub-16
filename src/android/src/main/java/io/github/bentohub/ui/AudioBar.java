package io.github.bentohub.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.github.bentohub.R;
import io.github.bentohub.audio.AudioController;
import io.github.bentohub.audio.TabAudio;
import io.github.bentohub.sync.PcBridge;
import io.github.bentohub.views.IconView;
import io.github.bentohub.views.LevelBar;

/** Stalna donja traka: 1-tap izvor PC ↔ TAB; daljinski za PC ili kontrole tablet plejera. */
public class AudioBar extends LinearLayout {
    private final Palette p;
    private final PcBridge bridge;
    private final TabAudio tab;
    private final TextView title, sub, srcChip;
    private final IconView play, speaker;
    private final LevelBar vol;
    private final View[] pcOnly;
    private boolean tabMode;
    private Runnable onModeToggle;

    public AudioBar(Context c, Palette pal, PcBridge b, final OnClickListener openAudio) {
        super(c);
        p = pal;
        bridge = b;
        tab = TabAudio.get(c);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setBackground(Ui.glassBar(p, Ui.s(36))); // plutajuća Z2 kapsula
        setPadding(Ui.s(12), 0, Ui.s(20), 0);

        srcChip = Ui.text(c, "PC", 14, p.accent, Ui.BOLD);
        srcChip.setGravity(Gravity.CENTER);
        srcChip.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (onModeToggle != null) onModeToggle.run();
            }
        });
        addView(srcChip, Ui.lpm(Ui.s(56), Ui.s(48), 0, 0, Ui.s(12), 0));
        if (Ui.portrait) srcChip.setVisibility(GONE); // uspravno: mesto za naslov (izvor se vidi u naslovu)

        LinearLayout info = Ui.col(c);
        title = Ui.text(c, "", 16, p.text, Ui.MEDIUM);
        if (Ui.portrait) { // uspravno je dok uži: naslov do 2 reda umesto „Tablet: ništa ne s…"
            title.setSingleLine(false);
            title.setMaxLines(2);
        }
        info.addView(title);
        sub = Ui.text(c, "", 12.5f, p.textDim, Ui.REGULAR);
        info.addView(sub, Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(4), 0, 0));
        info.setOnClickListener(openAudio);
        addView(info, Ui.lpw(0, Ui.WRAP, 1.3f));

        View prev = control(c, IconView.PREV, false, 0);
        play = (IconView) control(c, IconView.PLAY, true, 1);
        View next = control(c, IconView.NEXT, false, 2);
        addView(prev, Ui.lp(Ui.s(44), Ui.s(44)));
        addView(play, Ui.lpm(Ui.s(48), Ui.s(48), Ui.s(12), 0, Ui.s(12), 0));
        addView(next, Ui.lp(Ui.s(44), Ui.s(44)));
        Ui.flex(this);

        speaker = new IconView(c, IconView.SPEAKER, p.textDim);
        speaker.setBackground(Ui.pressable(Ui.oval(0), Ui.oval(p.chip)));
        int sp = Ui.s(8);
        speaker.setPadding(sp, sp, sp, sp);
        speaker.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (tabMode) {
                    float l = AudioScreen.tabVolume(getContext());
                    AudioScreen.setTabVolume(getContext(), l > 0 ? 0f : 0.6f);
                    setTabState();
                } else bridge.command("mute");
            }
        });
        addView(speaker, Ui.lpm(Ui.s(40), Ui.s(40), 0, 0, Ui.s(8), 0));
        vol = new LevelBar(c, Ui.alpha(p.text, 0x22), p.textDim, -1);
        Ui.slider(vol, p);
        vol.setListener(new LevelBar.Listener() {
            @Override
            public void onLevelPicked(float level) {
                if (tabMode) AudioScreen.setTabVolume(getContext(), level);
                else bridge.setVolume(Math.round(level * 100));
            }
        });
        addView(vol, Ui.lp(Ui.s(150), Ui.s(30)));
        if (Ui.compact) vol.setVisibility(GONE); // telefon: mesto za naslov; zvučnik i dalje utišava
        pcOnly = new View[]{prev, play, next, speaker, vol};
        tabMode = c.getSharedPreferences("bento", Context.MODE_PRIVATE).getBoolean("audio_tab", false);
        refresh();
    }

    public void setOnModeToggle(Runnable r) {
        onModeToggle = r;
    }

    public void setMode(boolean tab) {
        tabMode = tab;
        refresh();
    }

    public void refresh() {
        srcChip.setText(tabMode ? getContext().getString(R.string.tablet) : "PC"); // jasnije od „TAB"
        if (p.bento) srcChip.setBackground(Ui.pressable(Ui.round(0, 0, 10), Ui.round(p.chip, 0, 10))); // izvor kao tekst
        else srcChip.setBackground(Ui.pill(Ui.alpha(tabMode ? p.ok : p.accent, 0x22), Ui.alpha(tabMode ? p.ok : p.accent, 0x50),
                Ui.alpha(tabMode ? p.ok : p.accent, 0x70), 12));
        srcChip.setTextColor(p.accent); // boja teme (ranije zelena i u Graphite/Mocha)
        if (tabMode) setTabState();
        else set(PcBridge.status());
    }

    private View control(Context c, int type, boolean primary, final int k) {
        IconView v = new IconView(c, type, primary ? (p.bento ? p.accent : p.onAccent) : p.textDim);
        // Na Mali-400 (HWUI 4.1) uspravno ispune trouglova u donjoj traci ne stižu na ekran.
        // Softverski sloj (3 ikonice, ~7 KB svaka) zaobilazi GPU keš putanja; crta se samo kad se ikonica promeni.
        v.setLayerType(View.LAYER_TYPE_SOFTWARE, null);
        Ui.pressFx(v);
        if (primary && p.bento) { // Bento dok: plej bez diska, samo ikonica u akcentu
            v.setBackground(Ui.pressable(Ui.oval(0), Ui.oval(p.chip)));
            int pad = Ui.s(11);
            v.setPadding(pad, pad, pad, pad);
        } else if (primary) {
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
                if (tabMode) {
                    if (k == 0) tab.prev();
                    else if (k == 1) tab.toggle();
                    else tab.next();
                } else bridge.command(k == 0 ? "prev" : (k == 1 ? "playpause" : "next"));
            }
        });
        return v;
    }

    /** PC stanje (ignoriše se u TAB režimu). */
    public void set(PcBridge.Status s) {
        if (tabMode) return;
        setText(title, AudioController.title(s));
        setText(sub, AudioController.subtitle(s));
        setColor(sub, s.online() ? p.textDim : p.textFaint);
        play.setType(s.playing ? IconView.PAUSE : IconView.PLAY);
        boolean on = s.online();
        for (View v : pcOnly) {
            v.setEnabled(on);
            v.setAlpha(on ? 1f : 0.35f);
        }
        speaker.setType(s.muted ? IconView.MUTE : IconView.SPEAKER);
        vol.setLevel(s.volume >= 0 ? s.volume / 100f : -1f);
        vol.setFillColor(s.muted ? p.textFaint : p.textDim);
    }

    public void setTabState() {
        if (!tabMode) return;
        setText(title, tab.title());
        setText(sub, tab.subtitle());
        setColor(sub, tab.error() != null ? p.warn : p.textDim);
        play.setType(tab.isPlaying() && !tab.isPreparing() ? IconView.PAUSE : IconView.PLAY);
        for (View v : pcOnly) {
            v.setEnabled(true);
            v.setAlpha(1f);
        }
        float l = AudioScreen.tabVolume(getContext());
        speaker.setType(l <= 0 ? IconView.MUTE : IconView.SPEAKER);
        vol.setLevel(l);
        vol.setFillColor(p.textDim);
    }

    /** Status PC-a stiže na 2 s: isti tekst ne pravi novi layout teksta ni invalidate. */
    private static void setText(TextView v, String t) {
        if (!android.text.TextUtils.equals(v.getText(), t)) v.setText(t);
    }

    /** setTextColor(int) svaki put pravi ColorStateList; preskoči kad je boja ista. */
    private static void setColor(TextView v, int c) {
        if (v.getCurrentTextColor() != c) v.setTextColor(c);
    }
}
