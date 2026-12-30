package app.mahmoud.kora;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** League tables for every competition the app covers, with form and qualification zones. */
public class TableView {

    private final MainActivity act;
    private final LinearLayout root;
    private final HorizontalScrollView chipScroll;
    private final LinearLayout chips;
    private final ListView list;
    private final TextView meta;
    private final LinearLayout headHolder;
    private int compId = 552;
    private long loadedAt;
    private boolean loading;
    private Api.Table table;
    private View header;
    private TextView star;

    public TableView(MainActivity act) {
        this.act = act;
        Context c = act;
        root = Ui.col(c);

        chipScroll = Ui.hscroll(c);
        chips = Ui.row(c);
        chips.setPadding(T.dp(c, 16), T.dp(c, 8), T.dp(c, 16), T.dp(c, 6));
        chipScroll.addView(chips);
        root.addView(chipScroll);

        LinearLayout metaRow = Ui.row(c);
        metaRow.setPadding(T.dp(c, 18), 0, T.dp(c, 12), T.dp(c, 4));
        metaRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        meta = Ui.text(c, "", 11f, T.INK_MUTE, T.W_REG);
        metaRow.addView(meta, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        star = Ui.text(c, "★", 15f, T.INK_DIM, T.W_BOLD);
        star.setGravity(android.view.Gravity.CENTER);
        star.setPadding(T.dp(c, 10), T.dp(c, 5), T.dp(c, 10), T.dp(c, 5));
        star.setBackground(T.pressable(T.round(T.CARD, T.R_SM, c), 0x1AFFFFFF));
        star.setOnClickListener(v -> toggleFollow());
        metaRow.addView(star);
        root.addView(metaRow);
        syncStar();

        headHolder = Ui.col(c);
        root.addView(headHolder);
        buildHead();

        header = headerRow(c);
        root.addView(header);

        list = new ListView(c);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setClipToPadding(false);
        list.setPadding(T.dp(c, 12), 0, T.dp(c, 12), T.dp(c, 16));
        list.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        buildChips();
    }

    public View root() {
        return root;
    }

    /** Jump to another competition from outside the tab. */
    public void setComp(int id) {
        if (id == compId) return;
        compId = id;
        buildChips();
        buildHead();
        syncStar();
        refresh(true);
    }

    private void toggleFollow() {
        Api.Comp comp = Api.comp(compId);
        String name = comp != null ? comp.name : "البطولة";
        if (Store.isCompFollowed(act, compId)) {
            Store.unfollowComp(act, compId);
            act.showToast("شيلنا " + name + " من المتابعة");
        } else {
            Store.followComp(act, compId, name);
            act.showToast("بقيت بتتابع " + name);
        }
        syncStar();
    }

    private void syncStar() {
        if (star == null) return;
        boolean on = Store.isCompFollowed(act, compId);
        star.setTextColor(on ? T.GOLD : T.INK_DIM);
    }

    /** League crest and name, plus the one real action: the same competition's fixtures. */
    private void buildHead() {
        Context c = act;
        headHolder.removeAllViews();
        Api.Comp comp = Api.comp(compId);
        if (comp == null) return;
        LinearLayout row = Ui.row(c);
        row.setPadding(T.dp(c, 16), T.dp(c, 4), T.dp(c, 16), T.dp(c, 4));
        row.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.ImageView crest = new android.widget.ImageView(c);
        String u = Crests.compUrl(compId);
        if (u != null) Crests.loadInto(crest, u, 0);
        row.addView(crest, new LinearLayout.LayoutParams(T.dp(c, 26), T.dp(c, 26)));
        row.addView(Ui.hspace(c, 8));
        row.addView(Ui.text(c, comp.name, 16f, T.INK, T.W_BLACK), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        headHolder.addView(row);

        // two tabs, the same shape the rest of the app uses: the table is here, the fixtures are one tap away
        LinearLayout tabs = Ui.row(c);
        tabs.setPadding(T.dp(c, 16), T.dp(c, 2), T.dp(c, 16), T.dp(c, 6));
        TextView here = Ui.text(c, "الترتيب", 12f, T.BG, T.W_BOLD);
        here.setPadding(T.dp(c, 16), T.dp(c, 7), T.dp(c, 16), T.dp(c, 7));
        here.setBackground(T.pressableGradient(T.GOLD, T.GOLD_DEEP, 13, c));
        tabs.addView(here);
        tabs.addView(Ui.hspace(c, 8));
        TextView matches = Ui.text(c, "مباريات", 12f, T.INK_DIM, T.W_MED);
        matches.setPadding(T.dp(c, 16), T.dp(c, 7), T.dp(c, 16), T.dp(c, 7));
        matches.setBackground(T.pressable(T.round(T.CARD, 13, c), 0x1A000000));
        matches.setOnClickListener(v -> act.openMatchesForComp(comp.name));
        tabs.addView(matches);
        headHolder.addView(tabs);

        // only the numbers the source really gives: teams and matches played. No invented goals/cards.
        if (table != null && table.rows != null && !table.rows.isEmpty()) {
            int played = 0;
            for (Api.Row r : table.rows) played += r.played;
            LinearLayout stats = Ui.row(c);
            stats.setPadding(T.dp(c, 16), 0, T.dp(c, 16), T.dp(c, 4));
            stats.addView(statCard(c, String.valueOf(table.rows.size()), "فريق"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            stats.addView(Ui.hspace(c, 8));
            stats.addView(statCard(c, String.valueOf(played / 2), "مباراة"), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            headHolder.addView(stats);
        }
    }

    private View statCard(Context c, String value, String label) {
        LinearLayout card = Ui.col(c);
        card.setGravity(Gravity.CENTER);
        card.setPadding(T.dp(c, 8), T.dp(c, 10), T.dp(c, 8), T.dp(c, 10));
        card.setBackground(T.round(T.CARD, T.R_MD, c));
        TextView v = Ui.text(c, value, 20f, T.INK, T.W_BLACK);
        v.setGravity(Gravity.CENTER);
        card.addView(v);
        TextView l = Ui.text(c, label, 11f, T.INK_MUTE, T.W_REG);
        l.setGravity(Gravity.CENTER);
        card.addView(l);
        return card;
    }

    private void buildChips() {
        Context c = act;
        chips.removeAllViews();
        for (final Api.Comp comp : Api.COMPS) {
            if (!comp.table) continue;
            boolean on = comp.id == compId;
            TextView chip = Ui.text(c, comp.name, 12.5f, on ? T.BG : T.INK_DIM, on ? T.W_BOLD : T.W_MED);
            chip.setPadding(T.dp(c, 14), T.dp(c, 7), T.dp(c, 14), T.dp(c, 7));
            chip.setBackground(on ? T.pressableGradient(T.GOLD, T.GOLD_DEEP, 15, c)
                    : T.pressable(T.round(T.CARD, 15, c), 0x1A000000));
            chip.setOnClickListener(v -> {
                if (compId == comp.id) return;
                compId = comp.id;
                buildChips();
                buildHead();
                syncStar();
                refresh(true);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(T.dp(c, 8));
            chips.addView(chip, lp);
        }
    }

    private View headerRow(Context c) {
        LinearLayout wrap = Ui.col(c);
        wrap.setPadding(T.dp(c, 12), T.dp(c, 4), T.dp(c, 12), T.dp(c, 6));
        LinearLayout h = Ui.row(c);
        h.setPadding(T.dp(c, 12), T.dp(c, 8), T.dp(c, 12), T.dp(c, 8));
        h.setBackground(T.round(T.CARD, 14, c));
        String[] cols = {"#", "الفريق", "لعب", "ف", "ت", "خ", "+/-", "نقاط"};
        for (int i = 0; i < cols.length; i++) {
            TextView t = Ui.text(c, cols[i], 10.5f, T.INK_MUTE, T.W_BOLD);
            t.setGravity(i == 1 ? Gravity.START : Gravity.CENTER);
            h.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, i == 1 ? 4.4f : 0.8f));
        }
        wrap.addView(h);
        return wrap;
    }

    public void refresh(boolean force) {
        if (loading) return;
        if (!force && System.currentTimeMillis() - loadedAt < 5 * 60_000L && table != null) return;
        loading = true;
        meta.setText("بيحمّل الترتيب…");
        final int want = compId;
        Bg.run(() -> {
            try {
                final Api.Table t = Api.table(want, force);
                Bg.ui(() -> {
                    if (want != compId) return;
                    table = t;
                    loadedAt = System.currentTimeMillis();
                    loading = false;
                    meta.setText(t.name + " · " + t.rows.size() + " فريق");
                    buildHead();
                    list.setAdapter(new RowAdapter(t.rows));
                    list.setAlpha(0f);
                    list.animate().alpha(1f).setDuration(200).start();
                });
            } catch (Exception e) {
                Bg.ui(() -> {
                    loading = false;
                    meta.setText("مفيش ترتيب متاح");
                    if (table == null || table.compId != want) {
                        List<Api.Row> empty = new ArrayList<>();
                        list.setAdapter(new RowAdapter(empty));
                        meta.setText("مفيش جدول للبطولة دي — جرّب تاني");
                    }
                });
            }
        });
    }

    private class RowAdapter extends BaseAdapter {
        private final List<Api.Row> rows;

        RowAdapter(List<Api.Row> rows) {
            this.rows = rows;
        }

        public int getCount() {
            return rows.size();
        }

        public Object getItem(int i) {
            return rows.get(i);
        }

        public long getItemId(int i) {
            return i;
        }

        public View getView(int i, View convert, ViewGroup parent) {
            Context c = act;
            final Api.Row r = rows.get(i);
            boolean leader = r.pos == 1;
            int ink = leader ? 0xFFFFFFFF : T.INK;
            int inkDim = leader ? 0xFFD9CFEA : T.INK_DIM;
            LinearLayout row = Ui.row(c);
            row.setPadding(T.dp(c, 12), T.dp(c, 11), T.dp(c, 12), T.dp(c, 11));
            int zone = zoneColor(r.pos);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(leader ? T.HEADER : (i % 2 == 0 ? T.CARD : T.CARD_SOFT));
            bg.setCornerRadius(T.dpf(c, 14));
            row.setBackground(bg);
            row.setOnClickListener(v -> act.openTeam(r.team, r.slug, r.color, r.teamId));

            LinearLayout pos = Ui.row(c);
            pos.setGravity(Gravity.CENTER);
            if (zone != 0) {
                View bar = new View(c);
                bar.setBackground(T.round(zone, 2, c));
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(T.dp(c, 3), T.dp(c, 16));
                blp.setMarginEnd(T.dp(c, 4));
                pos.addView(bar, blp);
            }
            pos.addView(Ui.text(c, String.valueOf(r.pos), 12f, inkDim, T.W_BOLD));
            row.addView(pos, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.8f));

            LinearLayout team = Ui.row(c);
            team.addView(Crests.view(c, r.team, r.slug, r.color, 22));
            team.addView(Ui.hspace(c, 8));
            TextView name = Ui.text(c, r.team, 12f, ink, T.W_BOLD);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            team.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(team, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 4.4f));

            int[] nums = {r.played, r.win, r.draw, r.loss, r.gd, r.points};
            for (int k = 0; k < nums.length; k++) {
                String s = k == 4 && nums[k] > 0 ? "+" + nums[k] : String.valueOf(nums[k]);
                TextView t = Ui.text(c, s, 11.5f, k == 5 ? (leader ? T.GOLD : T.INK) : inkDim, k == 5 ? T.W_BOLD : T.W_REG);
                t.setGravity(Gravity.CENTER);
                row.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.8f));
            }

            LinearLayout holder = Ui.col(c);
            holder.setPadding(0, 0, 0, T.dp(c, 5));
            holder.addView(row);
            return holder;
        }
    }

    private int zoneColor(int pos) {
        if (pos <= 2) return T.WIN;
        if (pos <= 4) return T.GOLD;
        if (pos >= 16) return T.LOSS;
        return 0;
    }
}
