package io.github.bentohub.ui;

import android.content.Context;
import android.media.AudioManager;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.github.bentohub.R;
import io.github.bentohub.audio.AudioController;
import io.github.bentohub.audio.TabAudio;
import io.github.bentohub.sync.PcBridge;
import io.github.bentohub.views.IconView;
import io.github.bentohub.util.Compat;
import io.github.bentohub.views.LevelBar;

/** AUDIO: PC (Spotify/YouTube/PC muzika + Mini PC Deck) ili TAB (muzika, radio, keš, ambijent, sleep). */
public class AudioScreen extends LinearLayout {
    private static final int SPOTIFY_GREEN = 0xFF1ED760, YT_RED = 0xFFFF4E45;
    private final Palette p;
    private final PcBridge bridge;
    private final TabAudio tab;
    private final Runnable onTyping;
    private final TextView segPc, segTab;
    private final View pcView, tabView;
    // PC
    private final TextView source, title, artist, volText, deckStats, sleepConfirm;
    private final IconView play, mute;
    private final LevelBar vol, pcSeek;
    private final LinearLayout pcList;
    private final EditText ytQuery;
    private JSONArray pcPaths = new JSONArray();
    private PcBridge.Status lastStatus;
    private long sleepArmed;
    // TAB
    private final TextView tTitle, tSub, sleepLeft, ambLabel, shuffleBtn;
    private final TextView[] tabSegs = new TextView[3];
    private final IconView tPlay;
    private final LevelBar tSeek, ambRain, ambBrown, ambWind;
    private final LinearLayout tabList;
    private int tabListMode;
    private JSONObject lib = new JSONObject();
    private final Map<String, String> dlState = new HashMap<String, String>();

    public interface ModeListener {
        void onAudioMode(boolean tab);
    }

    private ModeListener modeListener;

    public AudioScreen(Context c, Palette pal, PcBridge b, Runnable typing) {
        super(c);
        p = pal;
        bridge = b;
        tab = TabAudio.get(c);
        onTyping = typing;
        setOrientation(VERTICAL);
        Ui.padScreen(this);

        LinearLayout seg = Ui.row(c);
        segPc = segButton(c, c.getString(R.string.seg_pc), false);
        segTab = segButton(c, c.getString(R.string.seg_tab), true);
        if (Ui.compact) { // telefon: dva jednaka dugmeta preko cele širine, bez pomoćnog teksta
            seg.addView(segPc, Ui.lpw(0, Ui.s(44), 1f));
            LinearLayout.LayoutParams tlp = Ui.lpw(0, Ui.s(44), 1f);
            tlp.leftMargin = Ui.s(8);
            seg.addView(segTab, tlp);
        } else {
            seg.addView(segPc, Ui.lp(Ui.s(190), Ui.s(40)));
            seg.addView(segTab, Ui.lpm(Ui.s(190), Ui.s(40), Ui.s(8), 0, 0, 0));
            Ui.flex(seg);
            seg.addView(Ui.text(c, c.getString(R.string.tab_works_without_pc), 12.5f, p.textFaint, Ui.MEDIUM));
        }
        addView(seg, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, Ui.gutter()));

        FrameLayout body = new FrameLayout(c);
        addView(body, Ui.lpw(Ui.MATCH, 0, 1f));

        // ===================== PC =====================
        LinearLayout pcRow = new LinearLayout(c);
        LinearLayout left = card(c);
        left.addView(Ui.text(c, c.getString(R.string.pc_sources), 17, p.text, Ui.MEDIUM));
        left.addView(sourceRow(c, IconView.WAVE, SPOTIFY_GREEN, "Spotify", "spotify"), Ui.lpm(Ui.MATCH, Ui.s(48), 0, Ui.s(12), 0, 0));
        LinearLayout yt = Ui.row(c);
        yt.setBackground(Ui.round(p.inner, 0, 12));
        yt.setPadding(Ui.s(12), 0, Ui.s(8), 0);
        yt.addView(new IconView(c, IconView.PLAY, YT_RED), Ui.lpm(Ui.s(22), Ui.s(22), 0, 0, Ui.s(8), 0));
        ytQuery = edit(c, c.getString(R.string.yt_hint));
        yt.addView(ytQuery, Ui.lpw(0, Ui.s(44), 1f));
        TextView go = smallButton(c, c.getString(R.string.play), YT_RED);
        go.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                String q = ytQuery.getText().toString().trim();
                if (q.length() == 0) bridge.open("youtube");
                else bridge.ytPlay(q);
                hideKeyboard();
            }
        });
        yt.addView(go, Ui.lp(Ui.WRAP, Ui.s(38)));
        left.addView(yt, Ui.lpm(Ui.MATCH, Ui.s(48), 0, Ui.s(8), 0, 0));
        LinearLayout ph = Ui.row(c);
        ph.addView(Ui.text(c, c.getString(R.string.pc_music_dir), 13, p.textFaint, Ui.BOLD));
        Ui.flex(ph);
        TextView all = smallButton(c, c.getString(R.string.play_all), p.accent2);
        all.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                bridge.pcPlay(pcPaths, 0);
            }
        });
        ph.addView(all, Ui.lp(Ui.WRAP, Ui.s(44)));
        left.addView(ph, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(12), 0, Ui.s(8)));
        pcList = scrollList(c, left);
        pcRow.addView(left, Ui.lpw(0, Ui.MATCH, 1f)); // 5/7: izvori levo, veliki plejer desno (1,4)

        LinearLayout rcol = Ui.col(c);
        LinearLayout now = card(c);
        if (p.bento) now.setBackground(Ui.hero(p)); // „Sada svira" je heroj (nivo 1)
        LinearLayout nh = Ui.row(c);
        nh.addView(Ui.text(c, c.getString(R.string.now_playing_pc_caps), 11.5f, p.textFaint, Ui.BOLD));
        Ui.flex(nh);
        source = chip(c, "", p.accent);
        nh.addView(source);
        now.addView(nh, Ui.lp(Ui.MATCH, Ui.WRAP));
        title = Ui.text(c, "", 24, p.text, Ui.MEDIUM);
        title.setSingleLine(false);
        title.setMaxLines(2);
        now.addView(title, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(12), 0, 0));
        artist = Ui.text(c, "", 15, p.textDim, Ui.MEDIUM);
        now.addView(artist, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(8), 0, 0));
        Ui.flexV(now);
        LinearLayout ctl = Ui.row(c);
        ctl.addView(round(c, IconView.PREV, false, 50, cmd("prev")), Ui.lp(Ui.s(50), Ui.s(50)));
        play = (IconView) round(c, IconView.PLAY, true, 64, cmd("playpause"));
        ctl.addView(play, Ui.lpm(Ui.s(64), Ui.s(64), Ui.s(16), 0, Ui.s(16), 0));
        ctl.addView(round(c, IconView.NEXT, false, 50, cmd("next")), Ui.lp(Ui.s(50), Ui.s(50)));
        pcSeek = new LevelBar(c, Ui.alpha(p.text, 0x22), p.accent, -1);
        Ui.slider(pcSeek, p);
        pcSeek.setListener(new LevelBar.Listener() {
            @Override
            public void onLevelPicked(float level) {
                if (lastStatus != null && lastStatus.durMs > 0) bridge.seek((int) (lastStatus.durMs * level));
            }
        });
        LayoutParams sk = Ui.lpw(0, Ui.s(30), 1f);
        sk.leftMargin = Ui.s(16);
        ctl.addView(pcSeek, sk);
        now.addView(ctl, Ui.lp(Ui.MATCH, Ui.WRAP));
        LinearLayout vr = Ui.row(c);
        vr.setBackground(Ui.round(p.inner, 0, 14));
        vr.setPadding(Ui.s(8), 0, Ui.s(16), 0);
        mute = new IconView(c, IconView.SPEAKER, p.textDim);
        mute.setBackground(Ui.pressable(Ui.oval(0), Ui.oval(p.chip)));
        int mp = Ui.s(10);
        mute.setPadding(mp, mp, mp, mp);
        mute.setOnClickListener(cmd("mute"));
        vr.addView(mute, Ui.lp(Ui.s(42), Ui.s(42)));
        vr.addView(round(c, IconView.MINUS, false, 36, cmd("voldown")), Ui.lpm(Ui.s(36), Ui.s(36), Ui.s(4), 0, Ui.s(8), 0));
        vol = new LevelBar(c, Ui.alpha(p.text, 0x22), p.accent, -1);
        Ui.slider(vol, p);
        vol.setListener(new LevelBar.Listener() {
            @Override
            public void onLevelPicked(float level) {
                bridge.setVolume(Math.round(level * 100));
            }
        });
        vr.addView(vol, Ui.lpw(0, Ui.s(34), 1f));
        vr.addView(round(c, IconView.PLUS, false, 36, cmd("volup")), Ui.lpm(Ui.s(36), Ui.s(36), Ui.s(8), 0, Ui.s(8), 0));
        volText = Ui.text(c, "—", 14, p.text, Ui.BOLD);
        volText.setGravity(Gravity.RIGHT);
        vr.addView(volText, Ui.lp(Ui.s(46), Ui.WRAP));
        now.addView(vr, Ui.lpm(Ui.MATCH, Ui.s(56), 0, Ui.s(12), 0, 0));
        rcol.addView(now, Ui.lpw(Ui.MATCH, 0, 1.75f));

        LinearLayout deck = card(c);
        LinearLayout dh = Ui.row(c);
        dh.addView(new IconView(c, IconView.PC, p.accent), Ui.lpm(Ui.s(20), Ui.s(20), 0, 0, Ui.s(8), 0));
        dh.addView(Ui.text(c, "Mini PC Deck", 16, p.text, Ui.MEDIUM));
        Ui.flex(dh);
        deckStats = Ui.text(c, "CPU —  ·  RAM —", 14, p.textDim, Ui.BOLD);
        dh.addView(deckStats);
        deck.addView(dh, Ui.lp(Ui.MATCH, Ui.WRAP));
        LinearLayout db = Ui.row(c);
        String[][] btns = {{c.getString(R.string.deck_lock), "lock"}, {c.getString(R.string.deck_screen_off), "screenoff"},
                {c.getString(R.string.deck_sleep), "sleep"}, {c.getString(R.string.deck_mute), "mute"}};
        for (int i = 0; i < btns.length; i++) {
            LayoutParams lp = Ui.lpw(0, Ui.s(46), 1f);
            if (i > 0) lp.leftMargin = Ui.s(8);
            db.addView(deckBtn(c, btns[i][0], btns[i][1]), lp);
        }
        deck.addView(db, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(12), 0, 0));
        sleepConfirm = Ui.text(c, "", 12.5f, p.warn, Ui.MEDIUM);
        deck.addView(sleepConfirm, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(8), 0, 0));
        LayoutParams dlp = Ui.lpw(Ui.MATCH, 0, 1f);
        dlp.topMargin = Ui.gutter();
        rcol.addView(deck, dlp);
        LayoutParams rclp = Ui.lpw(0, Ui.MATCH, 1.4f);
        rclp.leftMargin = Ui.gutter();
        pcRow.addView(rcol, rclp);
        Ui.flip(pcRow);
        pcView = pcRow;
        body.addView(pcRow, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        // ===================== TAB =====================
        LinearLayout tabRow = new LinearLayout(c);
        LinearLayout tl = card(c);
        LinearLayout ts = Ui.row(c);
        String[] names = {c.getString(R.string.tab_music), c.getString(R.string.radio), c.getString(R.string.tab_pc_cache)};
        for (int i = 0; i < 3; i++) {
            final int k = i;
            tabSegs[i] = segButton(c, names[i], false);
            tabSegs[i].setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.s(13));
            tabSegs[i].setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    tabListMode = k;
                    if (k != 1) askStorage(); // lokalna muzika i keš sa PC-a pišu/čitaju memoriju uređaja
                    if (k == 2) bridge.loadMusicList();
                    renderTabList();
                }
            });
            LayoutParams lp = Ui.lpw(0, Ui.s(44), 1f);
            if (i > 0) lp.leftMargin = Ui.s(8);
            ts.addView(tabSegs[i], lp);
        }
        tl.addView(ts, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, Ui.s(12)));
        tabList = scrollList(c, tl);
        tabRow.addView(tl, Ui.lpw(0, Ui.MATCH, p.bento ? 0.8f : 0.9f));

        LinearLayout tr = card(c);
        if (p.bento) tr.setBackground(Ui.hero(p)); // plejer na tabletu je heroj (nivo 1)
        tr.addView(Ui.text(c, c.getString(R.string.playing_on_tablet_caps), 11.5f, p.textFaint, Ui.BOLD));
        tTitle = Ui.text(c, "", 24, p.text, Ui.MEDIUM);
        tr.addView(tTitle, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(12), 0, 0));
        tSub = Ui.text(c, "", 14, p.textDim, Ui.MEDIUM);
        tr.addView(tSub, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(4), 0, 0));
        LinearLayout tc = Ui.row(c);
        tc.addView(round(c, IconView.PREV, false, 48, tabCmd(0)), Ui.lp(Ui.s(48), Ui.s(48)));
        tPlay = (IconView) round(c, IconView.PLAY, true, 60, tabCmd(1));
        tc.addView(tPlay, Ui.lpm(Ui.s(64), Ui.s(64), Ui.s(16), 0, Ui.s(16), 0));
        tc.addView(round(c, IconView.NEXT, false, 48, tabCmd(2)), Ui.lp(Ui.s(48), Ui.s(48)));
        shuffleBtn = smallButton(c, c.getString(R.string.shuffle), p.accent2);
        shuffleBtn.setOnClickListener(tabCmd(3));
        tc.addView(shuffleBtn, Ui.lpm(Ui.WRAP, Ui.s(36), Ui.s(16), 0, 0, 0));
        tSeek = new LevelBar(c, Ui.alpha(p.text, 0x22), p.accent, -1);
        Ui.slider(tSeek, p);
        tSeek.setListener(new LevelBar.Listener() {
            @Override
            public void onLevelPicked(float level) {
                tab.seekFraction(level);
            }
        });
        LayoutParams tsk = Ui.lpw(0, Ui.s(30), 1f);
        tsk.leftMargin = Ui.s(16);
        tc.addView(tSeek, tsk);
        tr.addView(tc, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(12), 0, 0));

        LinearLayout sr = Ui.row(c);
        sr.addView(Ui.text(c, c.getString(R.string.sleep_caps), 12, p.textFaint, Ui.BOLD), Ui.lp(Ui.s(80), Ui.WRAP));
        int[] mins = {15, 30, 60, 0};
        for (int i = 0; i < mins.length; i++) {
            final int m = mins[i];
            TextView s = smallButton(c, m == 0 ? c.getString(R.string.turn_off) : c.getString(R.string.n_min, m), p.accent);
            s.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    tab.sleep(m);
                }
            });
            sr.addView(s, Ui.lpm(Ui.WRAP, Ui.s(44), i == 0 ? 0 : Ui.s(8), 0, 0, 0)); // cilj dodira ≥ 44
        }
        Ui.flex(sr);
        sleepLeft = Ui.text(c, "", 14, p.accent, Ui.BOLD);
        sr.addView(sleepLeft);
        tr.addView(sr, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(16), 0, 0));

        LinearLayout ah = Ui.row(c);
        ah.addView(Ui.text(c, c.getString(R.string.ambient_caps), 11.5f, p.textFaint, Ui.BOLD));
        Ui.flex(ah);
        ambLabel = smallButton(c, c.getString(R.string.turn_on), p.ok);
        ambLabel.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (tab.ambient().isRunning()) tab.ambientOff();
                else tab.ambientOn();
            }
        });
        ah.addView(ambLabel, Ui.lp(Ui.WRAP, Ui.s(32)));
        tr.addView(ah, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(16), 0, Ui.s(4)));
        ambRain = ambRow(c, tr, c.getString(R.string.amb_rain));
        ambBrown = ambRow(c, tr, c.getString(R.string.amb_brown));
        ambWind = ambRow(c, tr, c.getString(R.string.amb_wind));
        LayoutParams trlp = Ui.lpw(0, Ui.MATCH, 1.4f);
        trlp.leftMargin = Ui.gutter();
        tabRow.addView(tr, trlp);
        Ui.flip(tabRow);
        tabView = tabRow;
        body.addView(tabRow, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        segPc.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                setMode(false, true);
            }
        });
        segTab.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                setMode(true, true);
            }
        });
        boolean tabMode = c.getSharedPreferences("bento", Context.MODE_PRIVATE).getBoolean("audio_tab", false);
        setMode(tabMode, false);
        set(PcBridge.status());
        setTab();
    }

    public void setModeListener(ModeListener l) {
        modeListener = l;
    }

    public boolean isTabMode() {
        return tabView.getVisibility() == VISIBLE;
    }

    public void setMode(boolean tabMode, boolean user) {
        pcView.setVisibility(tabMode ? GONE : VISIBLE);
        tabView.setVisibility(tabMode ? VISIBLE : GONE);
        styleSeg(segPc, !tabMode);
        styleSeg(segTab, tabMode);
        if (!tabMode) bridge.loadMusicList();
        else renderTabList();
        getContext().getSharedPreferences("bento", Context.MODE_PRIVATE).edit().putBoolean("audio_tab", tabMode).apply();
        if (user && modeListener != null) modeListener.onAudioMode(tabMode);
    }

    // ------------------------------------------------------------ gradivni blokovi
    private LinearLayout card(Context c) {
        LinearLayout l = Ui.col(c);
        l.setBackground(Ui.cardDense(p));
        Ui.padCard(l);
        return l;
    }

    private TextView segButton(Context c, String t, boolean on) {
        TextView v = Ui.text(c, t, 14, p.textDim, Ui.BOLD);
        v.setGravity(Gravity.CENTER);
        styleSeg(v, on);
        return v;
    }

    private void styleSeg(TextView v, boolean on) {
        v.setBackground(on ? Ui.round(Ui.alpha(p.accent, 0x30), Ui.alpha(p.accent, 0x70), 14)
                : Ui.pill(p.chip, Ui.alpha(p.accent, 0x30), p.cardStroke, 14));
        v.setTextColor(on ? p.text : p.textDim);
    }

    private TextView chip(Context c, String t, int color) {
        TextView v = Ui.text(c, t, 11.5f, color, Ui.BOLD);
        v.setPadding(Ui.s(12), Ui.s(4), Ui.s(12), Ui.s(4));
        v.setBackground(Ui.round(Ui.alpha(color, 0x1A), Ui.alpha(color, 0x45), 12));
        return v;
    }

    private TextView smallButton(Context c, String t, int color) {
        TextView v = Ui.text(c, t, 13, color, Ui.BOLD);
        v.setGravity(Gravity.CENTER);
        v.setPadding(Ui.s(12), 0, Ui.s(12), 0);
        v.setBackground(Ui.pill(Ui.alpha(color, 0x1A), Ui.alpha(color, 0x45), Ui.alpha(color, 0x50), 12));
        return v;
    }

    private TextView deckBtn(Context c, String t, final String action) {
        TextView v = Ui.text(c, t, 14, p.text, Ui.BOLD);
        v.setGravity(Gravity.CENTER);
        v.setBackground(Ui.pill(p.chip, Ui.alpha(p.accent, 0x40), p.cardStroke, 12));
        v.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View view) {
                if ("mute".equals(action)) {
                    bridge.command("mute");
                } else if ("sleep".equals(action) && System.currentTimeMillis() - sleepArmed > 4000) {
                    sleepArmed = System.currentTimeMillis();
                    sleepConfirm.setText(R.string.sleep_confirm);
                } else {
                    sleepArmed = 0;
                    sleepConfirm.setText("");
                    bridge.pcDeck(action);
                }
            }
        });
        return v;
    }

    private EditText edit(Context c, String hint) {
        EditText e = new EditText(c);
        e.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.s(15));
        e.setTypeface(Ui.REGULAR);
        e.setTextColor(p.text);
        e.setHintTextColor(p.textFaint);
        e.setHint(hint);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        e.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN | EditorInfo.IME_ACTION_SEARCH);
        e.setBackground(null);
        e.setPadding(Ui.s(4), 0, Ui.s(4), 0);
        e.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int d) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int d) {
                onTyping.run();
            }

            @Override
            public void afterTextChanged(Editable x) {
            }
        });
        return e;
    }

    public void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(ytQuery.getWindowToken(), 0);
        ytQuery.clearFocus();
    }

    private LinearLayout scrollList(Context c, LinearLayout parent) {
        ScrollView sv = new ScrollView(c);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout l = Ui.col(c);
        sv.addView(l);
        parent.addView(sv, Ui.lpw(Ui.MATCH, 0, 1f));
        return l;
    }

    private View sourceRow(Context c, int icon, int color, String name, final String src) {
        LinearLayout r = Ui.row(c);
        r.setBackground(Ui.pill(p.inner, Ui.alpha(color, 0x30), 0, 12));
        r.setPadding(Ui.s(12), 0, Ui.s(12), 0);
        r.addView(new IconView(c, icon, color), Ui.lpm(Ui.s(22), Ui.s(22), 0, 0, Ui.s(8), 0));
        r.addView(Ui.text(c, name, 16, p.text, Ui.MEDIUM), Ui.lpw(0, Ui.WRAP, 1f));
        r.addView(new IconView(c, IconView.ARROW, p.textFaint), Ui.lp(Ui.s(18), Ui.s(18)));
        r.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                bridge.open(src);
            }
        });
        return r;
    }

    private View round(Context c, int type, boolean primary, int size, OnClickListener l) {
        IconView v = new IconView(c, type, primary ? p.onAccent : p.text);
        v.setBackground(primary ? Ui.pressable(Ui.oval(p.accent), Ui.oval(Ui.alpha(p.accent, 0xB0)))
                : Ui.pressable(Ui.oval(p.chip), Ui.oval(Ui.alpha(p.accent, 0x40))));
        int pad = Ui.s(size * (primary ? 0.3f : 0.28f));
        v.setPadding(pad, pad, pad, pad);
        v.setOnClickListener(l);
        return v;
    }

    private OnClickListener cmd(final String c) {
        return new OnClickListener() {
            @Override
            public void onClick(View v) {
                bridge.command(c);
            }
        };
    }

    private OnClickListener tabCmd(final int k) {
        return new OnClickListener() {
            @Override
            public void onClick(View v) {
                if (k == 0) tab.prev();
                else if (k == 1) tab.toggle();
                else if (k == 2) tab.next();
                else tab.toggleShuffle();
            }
        };
    }

    private LevelBar ambRow(Context c, LinearLayout parent, String label) {
        LinearLayout r = Ui.row(c);
        r.addView(Ui.text(c, label, 14, p.textDim, Ui.MEDIUM), Ui.lp(Ui.s(100), Ui.WRAP));
        LevelBar lb = new LevelBar(c, Ui.alpha(p.text, 0x22), p.ok, 0);
        Ui.slider(lb, p);
        lb.setListener(new LevelBar.Listener() {
            @Override
            public void onLevelPicked(float level) {
                tab.setAmbient(ambRain.getLevel(), ambBrown.getLevel(), ambWind.getLevel());
            }
        });
        r.addView(lb, Ui.lpw(0, Ui.s(32), 1f));
        parent.addView(r, Ui.lp(Ui.MATCH, Ui.WRAP));
        return lb;
    }

    // ------------------------------------------------------------ PC stanje
    public void set(PcBridge.Status s) {
        lastStatus = s;
        boolean on = s.online();
        title.setText(AudioController.title(s));
        if (on && s.hasMedia) {
            artist.setText(s.artist != null ? s.artist : "");
            source.setText((s.source != null && s.source.length() > 0 ? s.source : "PC").toUpperCase());
        } else {
            artist.setText(on ? getContext().getString(R.string.pick_source_hint) : AudioController.subtitle(s));
            source.setText(on ? (s.pcName != null ? s.pcName : "PC").toUpperCase() : "OFFLINE");
        }
        play.setType(s.playing ? IconView.PAUSE : IconView.PLAY);
        mute.setType(s.muted ? IconView.MUTE : IconView.SPEAKER);
        vol.setLevel(s.volume >= 0 ? s.volume / 100f : -1f);
        volText.setText(s.volume >= 0 ? (s.muted ? getContext().getString(R.string.muted) : s.volume + "%") : "—");
        pcSeek.setLevel(s.durMs > 0 ? Math.min(1f, s.posMs / (float) s.durMs) : -1f);
        pcSeek.setVisibility(s.durMs > 0 ? VISIBLE : INVISIBLE); // traka napretka samo kad nešto svira
        deckStats.setText(on && s.pcCpu >= 0 ? "CPU " + s.pcCpu + "%  ·  RAM " + s.pcRam + "%" : (on ? "CPU —  ·  RAM —" : getContext().getString(R.string.pc_offline)));
    }

    public void setMusicList(JSONObject j) {
        lib = j != null ? j : new JSONObject();
        pcList.removeAllViews();
        pcPaths = new JSONArray();
        JSONArray t = lib.optJSONArray("tracks");
        Context c = getContext();
        if (t == null || t.length() == 0) {
            pcList.addView(Ui.para(c, lib.has("dir") ? c.getString(R.string.no_songs_in, lib.optString("dir")) : c.getString(R.string.pc_music_when_bridge),
                    14, p.textFaint, 3));
        } else {
            for (int i = 0; i < t.length(); i++) {
                JSONObject o = t.optJSONObject(i);
                if (o != null && o.optBoolean("pc", true)) pcPaths.put(o.optString("path"));
            }
            for (int i = 0; i < Math.min(pcPaths.length(), 80); i++) {
                final int k = i;
                TextView r = listRow(c, name(pcPaths.optString(i)), null);
                r.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        bridge.pcPlay(pcPaths, k);
                    }
                });
                pcList.addView(r, Ui.lpm(Ui.MATCH, Ui.s(40), 0, 0, 0, Ui.s(4)));
            }
        }
        if (tabListMode == 2) renderTabList();
    }

    private void askStorage() {
        if (getContext() instanceof MainActivity) ((MainActivity) getContext()).ensureStorage();
    }

    private static String name(String path) {
        String n = path.substring(path.lastIndexOf('/') + 1);
        int d = n.lastIndexOf('.');
        return d > 0 ? n.substring(0, d) : n;
    }

    private TextView listRow(Context c, String text, String right) {
        TextView r = Ui.text(c, right != null ? text + "   ·   " + right : text, 14.5f, p.text, Ui.MEDIUM);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(Ui.s(12), 0, Ui.s(12), 0);
        r.setBackground(Ui.pill(p.inner, Ui.alpha(p.accent, 0x30), 0, 10));
        return r;
    }

    // ------------------------------------------------------------ TAB stanje
    public void setTab() {
        tSeek.setVisibility(tab.progress() >= 0f ? VISIBLE : INVISIBLE);
        tTitle.setText(tab.title());
        tSub.setText(tab.subtitle());
        tSub.setTextColor(tab.error() != null ? p.warn : p.textDim);
        tPlay.setType(tab.isPlaying() && !tab.isPreparing() ? IconView.PAUSE : IconView.PLAY);
        shuffleBtn.setText(tab.isShuffle() ? R.string.shuffle_on : R.string.shuffle);
        ambLabel.setText(tab.ambient().isRunning() ? R.string.turn_off : R.string.turn_on);
        ambRain.setLevel(tab.ambient().rain);
        ambBrown.setLevel(tab.ambient().brown);
        ambWind.setLevel(tab.ambient().wind);
        tick();
        if (tabView.getVisibility() == VISIBLE && tabListMode != 2) renderTabList();
    }

    /** Pozicija pesme i sleep odbrojavanje (1 s tik dok tablet svira). */
    public void tick() {
        float pr = tab.progress();
        tSeek.setLevel(pr);
        tSeek.setVisibility(pr >= 0f ? VISIBLE : INVISIBLE); // traka napretka samo kad pesma svira
        long sl = tab.sleepLeftMs();
        sleepLeft.setText(sl > 0 ? getContext().getString(R.string.time_left, TimeFmt.mmss(sl)) : "");
    }

    private void renderTabList() {
        for (int i = 0; i < 3; i++) styleSeg(tabSegs[i], i == tabListMode);
        Context c = getContext();
        tabList.removeAllViews();
        if (tabListMode != 1 && !Compat.hasStorage(c)) {
            TextView ask = listRow(c, c.getString(R.string.allow_music_access), null);
            ask.setTextColor(p.accent);
            ask.setOnClickListener(new OnClickListener() {
                @Override
                public void onClick(View v) {
                    askStorage();
                }
            });
            tabList.addView(ask, Ui.lpm(Ui.MATCH, Ui.s(44), 0, 0, 0, Ui.s(4)));
            return;
        }
        if (tabListMode == 0) {
            List<File> tr = tab.tracks();
            if (tr.isEmpty()) {
                tabList.addView(Ui.para(c, c.getString(R.string.no_songs_on_tablet),
                        14, p.textFaint, 4));
            }
            for (int i = 0; i < Math.min(tr.size(), 120); i++) {
                final int k = i;
                TextView r = listRow(c, name(tr.get(i).getName()), null);
                r.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        tab.playLocal(k);
                    }
                });
                tabList.addView(r, Ui.lpm(Ui.MATCH, Ui.s(40), 0, 0, 0, Ui.s(4)));
            }
        } else if (tabListMode == 1) {
            List<TabAudio.Station> st = tab.stations();
            for (int i = 0; i < st.size(); i++) {
                final int k = i;
                TabAudio.Station si = st.get(i);
                TextView r = listRow(c, si.name, si.dead ? c.getString(R.string.station_down_now) : si.genre());
                if (si.dead) r.setAlpha(0.45f);
                r.setOnClickListener(new OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        tab.playRadio(k);
                    }
                });
                tabList.addView(r, Ui.lpm(Ui.MATCH, Ui.s(44), 0, 0, 0, Ui.s(4)));
            }
            tabList.addView(Ui.para(c, c.getString(R.string.custom_stream_in_settings), 12.5f, p.textFaint, 2));
        } else {
            JSONArray t = lib.optJSONArray("tracks");
            if (t == null || t.length() == 0) {
                tabList.addView(Ui.para(c, c.getString(PcBridge.status().online() ? R.string.loading_pc_list : R.string.pc_not_connected_dot), 14, p.textFaint, 2));
                return;
            }
            File dir = tab.musicDir();
            for (int i = 0; i < Math.min(t.length(), 120); i++) {
                JSONObject o = t.optJSONObject(i);
                if (o == null) continue;
                final String rel = o.optString("path");
                String base = rel.substring(rel.lastIndexOf('/') + 1);
                boolean have = new File(dir, base).exists();
                String st = dlState.containsKey(rel) ? dlState.get(rel) : (have ? c.getString(R.string.on_tablet) : (o.optLong("size") / 1048576 + " MB"));
                TextView r = listRow(c, name(rel), st);
                if (!have) {
                    r.setOnClickListener(new OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            dlState.put(rel, getContext().getString(R.string.downloading_lc));
                            bridge.download(rel, tab.musicDir());
                            renderTabList();
                        }
                    });
                } else {
                    r.setTextColor(p.textDim);
                }
                tabList.addView(r, Ui.lpm(Ui.MATCH, Ui.s(40), 0, 0, 0, Ui.s(4)));
            }
        }
    }

    public void onDownload(String rel, int pct, boolean done, boolean failed) {
        if (done) {
            dlState.remove(rel);
            tab.rescan();
        } else dlState.put(rel, failed ? getContext().getString(R.string.error) : getContext().getString(R.string.downloading_pct, pct));
        if (tabListMode == 2 && tabView.getVisibility() == VISIBLE) renderTabList();
    }

    /** Za AudioBar jačinu u TAB režimu (sistemska jačina STREAM_MUSIC). */
    public static float tabVolume(Context c) {
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        return max > 0 ? am.getStreamVolume(AudioManager.STREAM_MUSIC) / (float) max : -1f;
    }

    public static void setTabVolume(Context c, float level) {
        AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
        am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.round(level * max), 0);
    }
}
