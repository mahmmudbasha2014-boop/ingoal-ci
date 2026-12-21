package app.mahmoud.kora;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** The transfer wire: who moved where, newest first. */
public class TransfersView {

    private final MainActivity act;
    private final LinearLayout root;
    private final ListView list;
    private final TextView meta;
    private List<Api.Transfer> data = new ArrayList<>();
    private long loadedAt;
    private boolean loading;

    public TransfersView(MainActivity act) {
        this.act = act;
        Context c = act;
        root = Ui.col(c);
        TextView head = Ui.text(c, "الانتقالات", 19f, T.INK, T.W_BLACK);
        head.setPadding(T.dp(c, 18), T.dp(c, 14), T.dp(c, 18), 0);
        root.addView(head);
        meta = Ui.text(c, "أحدث الانتقالات في الدوريات المتابَعة", 11.5f, T.INK_MUTE, T.W_REG);
        meta.setPadding(T.dp(c, 18), T.dp(c, 4), T.dp(c, 18), T.dp(c, 8));
        root.addView(meta);

        list = new ListView(c);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setPadding(T.dp(c, 12), 0, T.dp(c, 12), T.dp(c, 16));
        list.setClipToPadding(false);
        list.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        List<View> skel = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            LinearLayout s = Ui.col(c);
            s.setPadding(0, T.dp(c, 6), 0, T.dp(c, 6));
            s.addView(Ui.skeleton(c, 64, T.R_MD));
            skel.add(s);
        }
        list.setAdapter(new ViewAdapter(skel));
    }

    public View root() {
        return root;
    }

    public void refresh(boolean force) {
        if (loading) return;
        if (!force && System.currentTimeMillis() - loadedAt < 10 * 60_000L && !data.isEmpty()) return;
        loading = true;
        Bg.run(() -> {
            try {
                final List<Api.Transfer> t = Api.transfers(force);
                Bg.ui(() -> {
                    data = t;
                    loadedAt = System.currentTimeMillis();
                    loading = false;
                    meta.setText(t.size() + " انتقال · محدث " + Ui2.ago(loadedAt));
                    list.setAdapter(new TransferAdapter(t));
                    list.setAlpha(0f);
                    list.animate().alpha(1f).setDuration(200).start();
                });
            } catch (Exception e) {
                Bg.ui(() -> {
                    loading = false;
                    if (data.isEmpty()) {
                        List<View> one = new ArrayList<>();
                        one.add(Ui.empty(act, "مفيش انتقالات دلوقتي", "جرّب تحديث بعد شوية", "جرّب تاني", () -> refresh(true)));
                        list.setAdapter(new ViewAdapter(one));
                    }
                });
            }
        });
    }

    /** A real crest or nothing: a club's name is written next to it, and initials read as broken words. */
    private void addCrest(LinearLayout row, String club, int sizeDp) {
        if (club == null || club.trim().length() == 0) return;
        if (!Crests.has("", club.trim())) return;
        row.addView(Crests.view(act, club.trim(), "", "#6B3FA0", sizeDp));
    }

    private class TransferAdapter extends BaseAdapter {
        private final List<Api.Transfer> items;

        TransferAdapter(List<Api.Transfer> items) {
            this.items = items;
        }

        public int getCount() {
            return items.size();
        }

        public Object getItem(int i) {
            return items.get(i);
        }

        public long getItemId(int i) {
            return i;
        }

        public View getView(int i, View convert, ViewGroup parent) {
            Context c = act;
            Api.Transfer t = items.get(i);
            LinearLayout row = Ui.col(c);
            row.setPadding(T.dp(c, 14), T.dp(c, 12), T.dp(c, 14), T.dp(c, 12));
            row.setBackground(T.round(T.CARD, T.R_MD, c));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = T.dp(c, 8);
            row.setLayoutParams(lp);

            LinearLayout top = Ui.row(c);
            addCrest(top, t.from, 24);
            top.addView(Ui.hspace(c, 8));
            TextView name = Ui.text(c, t.player, 13.5f, T.INK, T.W_BOLD);
            top.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (t.time > 0) top.addView(Ui.text(c, Ui2.ago(t.time), 10.5f, T.INK_MUTE, T.W_REG));
            row.addView(top);

            row.addView(Ui.space(c, 6));
            LinearLayout move = Ui.row(c);
            addCrest(move, t.from, 20);
            move.addView(Ui.hspace(c, 6));
            TextView from = Ui.text(c, t.from, 12f, T.INK_DIM, T.W_MED);
            move.addView(from);
            TextView arrow = Ui.text(c, "  ←  ", 13f, T.GOLD, T.W_BOLD);
            arrow.setGravity(Gravity.CENTER);
            move.addView(arrow);
            TextView to = Ui.text(c, t.to, 12f, T.GOLD, T.W_MED);
            move.addView(to);
            move.addView(Ui.hspace(c, 6));
            addCrest(move, t.to, 20);
            row.addView(move);
            return row;
        }
    }

    private class ViewAdapter extends BaseAdapter {
        private final List<View> views;

        ViewAdapter(List<View> views) {
            this.views = views;
        }

        public int getCount() {
            return views.size();
        }

        public Object getItem(int i) {
            return views.get(i);
        }

        public long getItemId(int i) {
            return i;
        }

        public View getView(int i, View convert, ViewGroup parent) {
            return views.get(i);
        }
    }
}
