package io.github.bentohub.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Set;

import io.github.bentohub.R;
import io.github.bentohub.sync.PcBridge;
import io.github.bentohub.util.Lang;
import io.github.bentohub.views.IconView;
import io.github.bentohub.views.SwipeRow;

/**
 * ZADACI: zadaci iz Obsidiana (desno = urađeno, levo = odloži 1 h) + Gmail (desno = pročitano ako je dozvoljeno,
 * levo = sakrij). Svaka akcija čeka 5 s ("Poništi") pa ide u Outbox (radi i kad je PC ugašen).
 */
public class TasksScreen extends FrameLayout {
    private static final long UNDO_MS = 5000, SNOOZE_MS = 60 * 60 * 1000L;
    private final Palette p;
    private final PcBridge bridge;
    private final SharedPreferences sp;
    private final Handler h = new Handler();
    private final LinearLayout taskList, mailList;
    private final TextView taskHead, mailHead, undoText, undoBtn;
    private TextView lastHint, taskHint, mailHint;
    private final LinearLayout undoBar;
    private final Set<String> pending = new HashSet<String>();
    private JSONArray tasks = new JSONArray();
    private JSONObject mail = new JSONObject();
    private Runnable commit;
    private String undoId;

    public TasksScreen(Context c, Palette pal, PcBridge b) {
        super(c);
        p = pal;
        bridge = b;
        sp = c.getSharedPreferences("bento", Context.MODE_PRIVATE);
        LinearLayout row = Ui.row(c);
        row.setGravity(Gravity.TOP);
        Ui.padScreen(row);
        addView(row, new LayoutParams(Ui.MATCH, Ui.MATCH));

        LinearLayout left = column(c);
        left.setBackground(Ui.hero(p)); // glavna zona ekrana (Tokyo: fokus okvir, Bento: staklo)
        taskHead = header(c, left, IconView.CHECK, c.getString(R.string.tab_tasks), c.getString(R.string.tasks_swipe_hint));
        taskHint = lastHint;
        taskList = list(c, left);
        row.addView(left, Ui.lpw(0, Ui.MATCH, 1f)); // Zadaci: 50/50 (jedini izuzetak od mreže 7/5)

        LinearLayout right = column(c);
        mailHead = header(c, right, IconView.MAIL, "Gmail", c.getString(R.string.mail_swipe_hint));
        mailHint = lastHint;
        mailList = list(c, right);
        LinearLayout.LayoutParams rlp = Ui.lpw(0, Ui.MATCH, 1f);
        rlp.leftMargin = Ui.gutter();
        row.addView(right, rlp);
        Ui.flip(row);

        undoBar = Ui.row(c);
        undoBar.setBackground(Ui.glassBar(p, Ui.s(16)));
        undoBar.setPadding(Ui.s(20), 0, Ui.s(8), 0);
        undoText = Ui.text(c, "", 15, p.text, Ui.MEDIUM);
        undoBar.addView(undoText, Ui.lpw(0, Ui.WRAP, 1f));
        undoBtn = Ui.text(c, c.getString(R.string.undo_caps), 15, p.accent, Ui.BOLD);
        undoBtn.setGravity(Gravity.CENTER);
        undoBtn.setPadding(Ui.s(16), 0, Ui.s(16), 0);
        undoBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                undo();
            }
        });
        undoBar.addView(undoBtn, Ui.lp(Ui.WRAP, Ui.MATCH));
        undoBar.setVisibility(GONE);
        LayoutParams ulp = new LayoutParams(Ui.fitW(Ui.s(560)), Ui.s(54), Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        ulp.bottomMargin = Ui.s(24);
        addView(undoBar, ulp);
    }

    private LinearLayout column(Context c) {
        LinearLayout l = Ui.col(c);
        l.setBackground(Ui.cardDense(p));
        Ui.padCard(l);
        return l;
    }

    private TextView header(Context c, LinearLayout parent, int icon, String title, String hint) {
        LinearLayout hd = Ui.row(c);
        hd.addView(new IconView(c, icon, p.accent), Ui.lpm(Ui.s(22), Ui.s(22), 0, 0, Ui.s(8), 0));
        TextView t = Ui.text(c, title, 20, p.text, Ui.MEDIUM);
        hd.addView(t);
        Ui.flex(hd);
        lastHint = Ui.text(c, hint, 12, p.textFaint, Ui.MEDIUM);
        hd.addView(lastHint);
        parent.addView(hd, Ui.lpm(Ui.MATCH, Ui.WRAP, 0, 0, 0, Ui.s(12)));
        return t;
    }

    private LinearLayout list(Context c, LinearLayout parent) {
        ScrollView sv = new ScrollView(c);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout l = Ui.col(c);
        sv.addView(l);
        parent.addView(sv, Ui.lpw(Ui.MATCH, 0, 1f));
        return l;
    }

    // ------------------------------------------------------------ podaci
    public void setTasks(JSONArray t, boolean online) {
        tasks = t != null ? t : new JSONArray();
        renderTasks(online);
    }

    public void setMail(JSONObject m, boolean online) {
        mail = m != null ? m : new JSONObject();
        renderMail(online);
    }

    private JSONObject prefsObj(String key) {
        try {
            return new JSONObject(sp.getString(key, "{}"));
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    private void renderTasks(boolean online) {
        Context c = getContext();
        taskList.removeAllViews();
        renderDeadlines(c);
        JSONObject snoozed = prefsObj("task_snooze");
        long now = System.currentTimeMillis();
        int shown = 0;
        for (int i = 0; i < tasks.length(); i++) {
            JSONObject t = tasks.optJSONObject(i);
            if (t == null) continue;
            String id = t.optString("id");
            if (pending.contains(id) || snoozed.optLong(id, 0) > now) continue;
            View front = rowFront(c, t.optString("text"), t.optString("file"), null);
            SwipeRow r = swipe(c, front, c.getString(R.string.swipe_done), p.ok, c.getString(R.string.swipe_snooze), p.accent2);
            r.tag2 = t;
            r.setListener(new SwipeRow.Listener() {
                @Override
                public void onSwiped(SwipeRow row, boolean right) {
                    onTaskSwiped((JSONObject) row.tag2, right);
                }
            });
            taskList.addView(r, Ui.lpm(Ui.MATCH, Ui.s(64), 0, 0, 0, Ui.s(8)));
            shown++;
        }
        taskHead.setText(c.getString(R.string.tab_tasks) + " · " + shown + (online ? "" : " " + c.getString(R.string.cached_paren)));
        taskHint.setVisibility(shown == 0 ? GONE : VISIBLE); // uputstvo za prevlačenje samo kad ima šta da se prevuče
        if (shown == 0) empty(taskList, c.getString(tasks.length() == 0 ? (online ? R.string.tasks_empty : R.string.tasks_from_pc)
                : R.string.tasks_all_snoozed));
    }

    /** Rokovi iz celog vault-a (zadaci sa datumom: 📅 / due:: / rok:). Samo prikaz; štiklira se na PC-u. */
    private void renderDeadlines(Context c) {
        PcBridge.Hub h = PcBridge.hub();
        if (h == null || h.dlDate.length == 0) return;
        TextView t = Ui.text(c, c.getString(R.string.deadlines_caps), 11, p.textFaint, Ui.BOLD);
        taskList.addView(t, Ui.lpm(Ui.WRAP, Ui.WRAP, Ui.s(4), 0, 0, Ui.s(8)));
        java.util.Calendar now = TimeFmt.now();
        for (int i = 0; i < h.dlDate.length && i < 5; i++) {
            int d = daysUntil(h.dlDate[i], now);
            String when = d == Integer.MIN_VALUE ? h.dlDate[i] : d < 0 ? c.getString(R.string.due_late, -d)
                    : d == 0 ? c.getString(R.string.due_today) : d == 1 ? c.getString(R.string.due_tomorrow) : c.getString(R.string.due_in, d);
            LinearLayout r = Ui.row(c);
            if (p.bento) taskList.addView(Ui.hairline(c, p), Ui.lp(Ui.MATCH, 1)); // rokovi bez kutija
            else r.setBackground(Ui.round(p.inner, p.cardStroke, 12));
            r.setPadding(Ui.s(16), 0, Ui.s(16), 0);
            TextView w = Ui.text(c, when, 13, d <= 0 && d != Integer.MIN_VALUE ? p.warn : (d <= 2 ? p.accent : p.textDim), Ui.BOLD);
            r.addView(w, Ui.lp(Ui.s(78), Ui.WRAP));
            r.addView(Ui.text(c, h.dlText[i], 15, p.text, Ui.MEDIUM), Ui.lpw(0, Ui.WRAP, 1f));
            taskList.addView(r, Ui.lpm(Ui.MATCH, Ui.s(44), 0, 0, 0, Ui.s(8)));
        }
        TextView t2 = Ui.text(c, c.getString(R.string.today_caps), 11, p.textFaint, Ui.BOLD);
        taskList.addView(t2, Ui.lpm(Ui.WRAP, Ui.WRAP, Ui.s(4), Ui.s(8), 0, Ui.s(8)));
    }

    /** Broj dana od danas do "YYYY-MM-DD" (negativno = prošlo), MIN_VALUE ako datum nije ispravan. */
    private static int daysUntil(String iso, java.util.Calendar now) {
        try {
            java.util.Calendar d = (java.util.Calendar) now.clone();
            d.set(Integer.parseInt(iso.substring(0, 4)), Integer.parseInt(iso.substring(5, 7)) - 1,
                    Integer.parseInt(iso.substring(8, 10)), 12, 0, 0);
            java.util.Calendar n = (java.util.Calendar) now.clone();
            n.set(java.util.Calendar.HOUR_OF_DAY, 12);
            n.set(java.util.Calendar.MINUTE, 0);
            n.set(java.util.Calendar.SECOND, 0);
            return Math.round((d.getTimeInMillis() - n.getTimeInMillis()) / 86400000f);
        } catch (Exception e) {
            return Integer.MIN_VALUE;
        }
    }

    private void renderMail(boolean online) {
        Context c = getContext();
        mailList.removeAllViews();
        JSONArray items = mail.optJSONArray("items");
        JSONObject hidden = prefsObj("mail_hidden");
        int shown = 0;
        if (items != null) {
            for (int i = 0; i < items.length(); i++) {
                JSONObject m = items.optJSONObject(i);
                if (m == null) continue;
                String uid = m.optString("uid");
                if (pending.contains("m" + uid) || hidden.has(uid)) continue;
                String subj = m.optString("subject");
                View front = rowFront(c, m.optString("from") + " · " + age(m.optLong("ts", 0)),
                        subj.length() > 0 ? subj : c.getString(R.string.no_subject), m.optString("snippet"));
                SwipeRow r = swipe(c, front, c.getString(R.string.swipe_read), p.accent, c.getString(R.string.swipe_hide), p.textDim);
                r.tag2 = m;
                r.setListener(new SwipeRow.Listener() {
                    @Override
                    public void onSwiped(SwipeRow row, boolean right) {
                        onMailSwiped(row, (JSONObject) row.tag2, right);
                    }
                });
                mailList.addView(r, Ui.lpm(Ui.MATCH, Ui.s(80), 0, 0, 0, Ui.s(8)));
                shown++;
            }
        }
        int unread = mail.optInt("unread", 0);
        String cached = online ? "" : " " + c.getString(R.string.cached_paren);
        mailHead.setText(mail.optBoolean("ok", false) ? "Gmail · " + c.getResources().getQuantityString(R.plurals.n_unread, unread, unread)
                + cached : "Gmail" + cached);
        mailHint.setVisibility(shown == 0 ? GONE : VISIBLE);
        if (shown == 0) {
            String st = mail.optString("status", ""), code = mail.optString("code", "");
            empty(mailList, !mail.optBoolean("configured", true) || "not_configured".equals(code) || "nije podešen".equals(st)
                    ? c.getString(R.string.mail_empty_not_set)
                    : (mail.optBoolean("ok", false) ? c.getString(R.string.inbox_clear_dot) : (online
                    ? "Gmail: " + PcBridge.mailStatusText(code, st, mail.optString("error_type", ""))
                    : c.getString(R.string.mail_from_pc))));
        }
    }

    private void empty(LinearLayout l, String msg) {
        // prazno stanje: centrirano, malo niže od vrha, čitljiv ton (ne siva rečenica u uglu)
        TextView t = Ui.para(getContext(), msg, 16, p.textDim, 3);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        t.setPadding(Ui.s(Ui.SP_XL), Ui.s(Ui.SP_XXL * 2), Ui.s(Ui.SP_XL), 0);
        l.addView(t, Ui.lp(Ui.MATCH, Ui.WRAP));
    }

    private View rowFront(Context c, String title, String sub, String snippet) {
        LinearLayout f = Ui.col(c);
        f.setGravity(Gravity.CENTER_VERTICAL);
        f.setBackground(Ui.round(p.inner, p.bento ? 0 : p.cardStroke, 12)); // Bento: ravna podloga (potrebna za prevlačenje)
        f.setPadding(Ui.s(16), 0, Ui.s(16), 0);
        f.addView(Ui.text(c, title, 15.5f, p.text, Ui.MEDIUM));
        if (sub != null && sub.length() > 0) f.addView(Ui.text(c, sub, 13, p.textDim, Ui.REGULAR), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(4), 0, 0));
        if (snippet != null && snippet.length() > 0) f.addView(Ui.text(c, snippet, 12, p.textFaint, Ui.REGULAR), Ui.lpm(Ui.MATCH, Ui.WRAP, 0, Ui.s(3), 0, 0));
        return f;
    }

    private SwipeRow swipe(Context c, View front, String rightLabel, int rightColor, String leftLabel, int leftColor) {
        TextView r = Ui.text(c, rightLabel, 15, rightColor, Ui.BOLD);
        r.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        r.setPadding(Ui.s(16), 0, 0, 0);
        r.setBackground(Ui.round(Ui.alpha(rightColor, 0x30), 0, 12));
        TextView l = Ui.text(c, leftLabel, 15, leftColor, Ui.BOLD);
        l.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        l.setPadding(0, 0, Ui.s(16), 0);
        l.setBackground(Ui.round(Ui.alpha(leftColor, 0x30), 0, 12));
        return new SwipeRow(c, r, l, front);
    }

    private static String age(long ts) {
        if (ts <= 0) return "";
        long m = (System.currentTimeMillis() / 1000 - ts) / 60;
        if (m < 60) return Lang.f(R.string.age_min, Math.max(1, m));
        if (m < 1440) return Lang.f(R.string.age_h, m / 60);
        return Lang.f(R.string.age_d, m / 1440);
    }

    // ------------------------------------------------------------ akcije + poništavanje
    private void onTaskSwiped(final JSONObject t, final boolean right) {
        final String id = t.optString("id");
        pending.add(id);
        renderTasks(true);
        showUndo(getContext().getString(right ? R.string.undo_marked_done : R.string.undo_snoozed), id, new Runnable() {
            @Override
            public void run() {
                if (right) {
                    try {
                        JSONObject b = new JSONObject();
                        b.put("id", id);
                        b.put("file", t.optString("file"));
                        b.put("text", t.optString("text"));
                        b.put("done", true);
                        bridge.enqueue("/api/tasks/toggle", b, false);
                    } catch (Exception ignored) {
                    }
                } else {
                    JSONObject s = prefsObj("task_snooze");
                    try {
                        s.put(id, System.currentTimeMillis() + SNOOZE_MS);
                    } catch (Exception ignored) {
                    }
                    sp.edit().putString("task_snooze", s.toString()).apply();
                    pending.remove(id);
                }
            }
        });
    }

    private void onMailSwiped(SwipeRow row, final JSONObject m, final boolean right) {
        final String uid = m.optString("uid");
        if (right && !mail.optBoolean("allow_mark_read", false)) {
            row.settle();
            showInfo(getContext().getString(R.string.mark_read_disabled));
            return;
        }
        pending.add("m" + uid);
        renderMail(true);
        showUndo(getContext().getString(right ? R.string.undo_marked_read : R.string.undo_mail_hidden), "m" + uid, new Runnable() {
            @Override
            public void run() {
                if (right) {
                    try {
                        JSONObject b = new JSONObject();
                        b.put("uid", uid);
                        bridge.enqueue("/api/mail/seen", b, false);
                    } catch (Exception ignored) {
                    }
                } else {
                    JSONObject hd = prefsObj("mail_hidden");
                    try {
                        hd.put(uid, System.currentTimeMillis());
                    } catch (Exception ignored) {
                    }
                    sp.edit().putString("mail_hidden", hd.toString()).apply();
                    pending.remove("m" + uid);
                }
            }
        });
    }

    private void showUndo(String msg, String id, Runnable action) {
        flushPending();
        undoId = id;
        commit = action;
        undoText.setText(msg);
        undoBtn.setVisibility(VISIBLE);
        undoBar.setVisibility(VISIBLE);
        h.postDelayed(finish, UNDO_MS);
    }

    private void showInfo(String msg) {
        h.removeCallbacks(finish);
        flushPending();
        undoText.setText(msg);
        undoBtn.setVisibility(GONE);
        undoBar.setVisibility(VISIBLE);
        h.postDelayed(finish, 3500);
    }

    private final Runnable finish = new Runnable() {
        @Override
        public void run() {
            flushPending();
            undoBar.setVisibility(GONE);
        }
    };

    /** Primeni prethodnu akciju odmah (kada stigne nova ili istekne 5 s). */
    private void flushPending() {
        h.removeCallbacks(finish);
        if (commit != null) {
            Runnable r = commit;
            commit = null;
            undoId = null;
            r.run();
        }
    }

    private void undo() {
        h.removeCallbacks(finish);
        if (undoId != null) pending.remove(undoId);
        commit = null;
        undoId = null;
        undoBar.setVisibility(GONE);
        renderTasks(PcBridge.status().online());
        renderMail(PcBridge.status().online());
    }

    /** Pri izlasku sa ekrana: primeni akciju na čekanju. */
    public void onHide() {
        flushPending();
        undoBar.setVisibility(GONE);
    }
}
