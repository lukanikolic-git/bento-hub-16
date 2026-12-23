package io.github.bentohub.ui;

import android.content.Context;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import io.github.bentohub.R;
import io.github.bentohub.sync.PcBridge;
import io.github.bentohub.views.IconView;

/** BELEŠKE: današnja Obsidian dnevna beleška (levo) + brza beleška u inbox (desno). */
public class NotesScreen extends LinearLayout {
    private final Palette p;
    private final PcBridge bridge;
    private final Runnable onTyping;
    private final TextView file, body, status, quickList, create;
    private final EditText input;
    private final ScrollView scroll;

    public NotesScreen(Context c, Palette pal, PcBridge b, Runnable typing) {
        super(c);
        p = pal;
        bridge = b;
        onTyping = typing;
        setOrientation(HORIZONTAL);
        Ui.padScreen(this);

        // Levo: dnevna beleška
        LinearLayout left = Ui.col(c);
        left.setBackground(Ui.cardDense(p));
        Ui.padCard(left);
        LinearLayout h = Ui.row(c);
        h.addView(new IconView(c, IconView.NOTE, p.accent), Ui.lpm(Ui.s(24), Ui.s(24), 0, 0, Ui.s(12), 0));
        h.addView(Ui.text(c, c.getString(R.string.daily_note), 20, p.text, Ui.MEDIUM));
        Ui.flex(h);
        file = Ui.text(c, "", 13, p.textFaint, Ui.MEDIUM);
        h.addView(file, Ui.lpm(Ui.WRAP, Ui.WRAP, Ui.s(Ui.SP_M), 0, Ui.s(Ui.SP_S), 0)); // ne lepi se uz naslov
        create = Ui.text(c, c.getString(R.string.create_today), 14, p.onAccent, Ui.BOLD);
        create.setGravity(Gravity.CENTER);
        create.setPadding(Ui.s(16), 0, Ui.s(16), 0);
        if (p.bento) { // mirna radnja kao tekst
            create.setTextColor(p.accent);
            create.setBackground(Ui.pressable(Ui.round(0, 0, 10), Ui.round(p.chip, 0, 10)));
        } else create.setBackground(Ui.pill(p.accent2, Ui.alpha(p.accent2, 0xB0), 0, 14));
        create.setVisibility(GONE);
        create.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                // Outbox (UUID): radi i kad je PC trenutno nedostupan; bridge postojeću belešku nikad ne menja
                PcBridge.get(getContext()).enqueue("/api/daily/create", new org.json.JSONObject(), true);
                create.setText(R.string.creating);
                create.setEnabled(false);
            }
        });
        h.addView(create, Ui.lp(Ui.WRAP, Ui.s(38)));
        left.addView(h, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, Ui.s(16)));
        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(true);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        body = Ui.para(c, "", 17, p.textDim, 400);
        body.setPadding(0, 0, Ui.s(12), Ui.s(12));
        scroll.addView(body);
        left.addView(scroll, Ui.lpw(Ui.MATCH, 0, 1f));
        addView(left, Ui.lpw(0, Ui.MATCH, 1.4f));

        // Desno: brza beleška
        LinearLayout right = Ui.col(c);
        right.setBackground(Ui.cardDense(p));
        Ui.padCard(right);
        LinearLayout qh = Ui.row(c);
        qh.addView(Ui.text(c, c.getString(R.string.quick_note), 20, p.text, Ui.MEDIUM));
        Ui.flex(qh);
        TextView save = Ui.text(c, c.getString(R.string.save), 15, p.onAccent, Ui.BOLD);
        save.setGravity(Gravity.CENTER);
        save.setPadding(Ui.s(16), 0, Ui.s(16), 0);
        save.setBackground(Ui.pill(p.accent2, Ui.alpha(p.accent2, 0xB0), 0, 14));
        save.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                save();
            }
        });
        qh.addView(save, Ui.lp(Ui.WRAP, Ui.s(42)));
        right.addView(qh, Ui.lp(Ui.MATCH, Ui.WRAP));

        input = new EditText(c);
        input.setTextSize(TypedValue.COMPLEX_UNIT_PX, Ui.s(17));
        input.setTypeface(Ui.REGULAR);
        input.setTextColor(p.text);
        input.setHintTextColor(p.textFaint);
        input.setHint(R.string.quick_note_hint);
        input.setGravity(Gravity.TOP | Gravity.LEFT);
        input.setMinLines(3);
        input.setMaxLines(4);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_FLAG_NO_FULLSCREEN);
        input.setBackground(Ui.round(p.inner, p.cardStroke, 14));
        input.setPadding(Ui.s(16), Ui.s(12), Ui.s(16), Ui.s(12));
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int a, int b, int d) {
            }

            @Override
            public void onTextChanged(CharSequence s, int a, int b, int d) {
                onTyping.run();
            }

            @Override
            public void afterTextChanged(Editable e) {
            }
        });
        right.addView(input, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(16), 0, 0));
        status = Ui.text(c, "", 13, p.textFaint, Ui.MEDIUM);
        right.addView(status, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(12), 0, 0));
        right.addView(Ui.text(c, c.getString(R.string.today_from_tablet_caps), 11, p.textFaint, Ui.BOLD),
                Ui.lpm(Ui.WRAP, Ui.WRAP, 0, Ui.s(24), 0, Ui.s(8)));
        quickList = Ui.para(c, "", 15, p.textDim, 8);
        right.addView(quickList, Ui.lp(Ui.MATCH, Ui.WRAP));
        LayoutParams rlp = Ui.lpw(0, Ui.MATCH, 1f);
        rlp.leftMargin = Ui.gutter();
        addView(right, rlp);

        body.setText(R.string.loading);
    }

    private void save() {
        String t = input.getText().toString().trim();
        if (t.length() == 0) return;
        bridge.addQuickNote(t);
        input.setText("");
        hideKeyboard();
        status.setText(PcBridge.status().online() ? R.string.sending_to_inbox : R.string.pc_away_saved_on_tablet);
        status.setTextColor(p.textDim);
    }

    public void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
        input.clearFocus();
    }

    public void setNote(PcBridge.Note n) {
        if (n.ok) {
            file.setText(n.file);
            body.setText(n.exists ? render(n.text) : getContext().getString(R.string.no_daily_note_file, n.file));
            body.setTextColor(n.exists ? p.text : p.textDim);
            create.setVisibility(n.exists ? GONE : VISIBLE);
            create.setText(R.string.create_today);
            create.setEnabled(true);
        } else {
            file.setText("");
            create.setVisibility(GONE);
            Context c = getContext();
            body.setText(!PcBridge.status().online() ? c.getString(R.string.notes_pc_offline)
                    : ("vault_not_found".equals(n.errorCode) || n.error == null ? c.getString(R.string.notes_vault_missing)
                    : c.getString(R.string.notes_vault_missing_detail, n.error)));
            body.setTextColor(p.textDim);
        }
        StringBuilder q = new StringBuilder();
        for (int i = n.quick.length - 1; i >= 0; i--) {
            if (q.length() > 0) q.append('\n');
            q.append("· ").append(n.quick[i]);
        }
        quickList.setText(q.length() > 0 ? q.toString() : getContext().getString(R.string.nothing_yet_today));
        if (n.pending > 0) {
            status.setText(getResources().getQuantityString(R.plurals.pending_to_pc, n.pending, n.pending));
            status.setTextColor(p.warn);
        } else if (n.ok) {
            status.setText(R.string.connected_to_obsidian); // stanje, ne radnja (ranije „Sačuvano" pre ičeg sačuvanog)
            status.setTextColor(p.textDim);
        }
    }

    private static String render(String t) {
        StringBuilder b = new StringBuilder();
        for (String line : t.split("\n")) {
            String s = line.replace("\t", "    ");
            String tr = s.trim();
            if (tr.startsWith("#")) {
                while (tr.startsWith("#")) tr = tr.substring(1);
                s = tr.trim().toUpperCase();
                if (b.length() > 0) b.append('\n');
            } else if (tr.startsWith("- [ ]")) {
                s = "•  " + tr.substring(5).trim();
            } else if (tr.startsWith("- [x]") || tr.startsWith("- [X]")) {
                s = "–  " + tr.substring(5).trim();
            } else if (tr.startsWith("- ") || tr.startsWith("* ")) {
                s = "·  " + tr.substring(2);
            }
            b.append(s).append('\n');
        }
        return b.toString().trim();
    }
}
