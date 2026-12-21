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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Matches by day, grouped by competition, with the live state on every row. */
public class MatchesView {

    private final MainActivity act;
    private final LinearLayout root;
    private final LinearLayout chips;
    private final ListView list;
    private final TextView meta;
    private int day = 0;
    private boolean onlyMine = false;
    private long loadedAt;
    private boolean loading;
    private List<Object> items = new ArrayList<>();

    public MatchesView(MainActivity act) {
        this.act = act;
        Context c = act;
        root = Ui.col(c);
        root.setBackgroundColor(Color.TRANSPARENT);

        chips = Ui.row(c);
        chips.setPadding(T.dp(c, 16), T.dp(c, 8), T.dp(c, 16), T.dp(c, 4));
        root.addView(chips);

        meta = Ui.text(c, "", 11f, T.TEXT_MUTE, T.W_REG);
        meta.setPadding(T.dp(c, 18), 0, T.dp(c, 18), T.dp(c, 6));
        root.addView(meta);

        list = new ListView(c);
        list.setDivider(null);
        list.setDividerHeight(0);
        list.setClipToPadding(false);
        list.setPadding(T.dp(c, 12), 0, T.dp(c, 12), T.dp(c, 16));
        list.setSelector(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
        list.setOverScrollMode(View.OVER_SCROLL_NEVER);
        root.addView(list, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        buildChips();
    }

    public View root() {
        return root;
    }

    private void buildChips() {
        Context c = act;
        chips.removeAllViews();
        final int[] days = {-1, 0, 1};
        for (int i = 0; i < days.length; i++) {
            final int d = days[i];
            boolean on = day == d;
            TextView chip = Ui.text(c, Ui2.dayTab(d), 13f, on ? T.BG : T.TEXT_DIM, on ? T.W_BOLD : T.W_MED);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(T.dp(c, 18), T.dp(c, 8), T.dp(c, 18), T.dp(c, 8));
            chip.setBackground(on ? T.pressableGradient(T.GOLD, T.GOLD_DEEP, 16, c)
                    : T.pressable(T.round(0x14FFFFFF, 16, c), 0x22FFFFFF));
            chip.setOnClickListener(v -> {
                if (day == d) return;
                day = d;
                buildChips();
                refresh(true);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMarginEnd(i < 2 ? T.dp(c, 8) : 0);
            chips.addView(chip, lp);
        }
        TextView mine = Ui.text(c, onlyMine ? "★ فريقي" : "☆ فريقي", 13f, onlyMine ? T.BG : T.GOLD, T.W_BOLD);
        mine.setGravity(Gravity.CENTER);
        mine.setPadding(T.dp(c, 14), T.dp(c, 8), T.dp(c, 14), T.dp(c, 8));
        mine.setBackground(onlyMine ? T.pressableGradient(T.GOLD, T.GOLD_DEEP, 16, c)
                : T.pressable(T.round(0x22F5C451, 16, c), 0x22FFFFFF));
        mine.setOnClickListener(v -> {
            onlyMine = !onlyMine;
            buildChips();
            applyFilter();
        });
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        mlp.setMarginStart(T.dp(c, 8));
        chips.addView(mine, mlp);
    }

    private List<Api.Match> raw = new ArrayList<>();

    public void refresh(boolean force) {
        if (loading) return;
        if (!force && System.currentTimeMillis() - loadedAt < 60_000L && !raw.isEmpty()) return;
        loading = true;
        meta.setText("بيحمّل…");
        Bg.run(() -> {
            try {
                final List<Api.Match> data = Api.matches(day, force);
                Bg.ui(() -> {
                    raw = data;
                    loadedAt = System.currentTimeMillis();
                    Store.markSynced(act);
                    act.setLastSync();
                    loading = false;
                    applyFilter();
                });
            } catch (Exception e) {
                Bg.ui(() -> {
                    loading = false;
                    meta.setText("مش قادر يجيب الماتشات");
                    if (raw.isEmpty()) {
                        items = new ArrayList<>();
                        items.add(Ui.empty(act, "مفيش ماتشات", "النت مش راضي يجيب بيانات " + Ui2.dayTab(day), "جرّب تاني", () -> refresh(true)));
                        list.setAdapter(new SimpleAdapter(items));
                    }
                });
            }
        });
    }

    private void applyFilter() {
        Context c = act;
        List<Api.Match> filtered = new ArrayList<>();
        for (Api.Match m : raw) {
            if (onlyMine && !(Store.isFavourite(c, m.home) || Store.isFavourite(c, m.away))) continue;
            filtered.add(m);
        }
        items = new ArrayList<>();
        if (filtered.isEmpty()) {
            List<View> one = new ArrayList<>();
            one.add(Ui.empty(c, onlyMine ? "مفيش ماتشات لفريقك" : "مفيش ماتشات النهاردة",
                    onlyMine ? "ضيف فرقك من تبويب فريقي" : "جرّب يوم تاني", null, null));
            meta.setText(Ui2.dayTab(day));
            list.setAdapter(new ViewOnlyAdapter(one));
            return;
        } else {
            Map<String, List<Api.Match>> byComp = new LinkedHashMap<>();
            for (Api.Match m : filtered) {
                List<Api.Match> l = byComp.get(m.compName);
                if (l == null) {
                    l = new ArrayList<>();
                    byComp.put(m.compName, l);
                }
                l.add(m);
            }
            for (Map.Entry<String, List<Api.Match>> e : byComp.entrySet()) {
                items.add(e.getKey());
                items.addAll(e.getValue());
            }
        }
        int live = 0;
        for (Api.Match m : filtered) if (m.live) live++;
        meta.setText(filtered.size() + " ماتش" + (live > 0 ? " · " + live + " مباشر" : "") + " · " + Ui2.dayTab(day));
        list.setAdapter(new MatchAdapter(items));
        list.setAlpha(0f);
        list.animate().alpha(1f).setDuration(220).start();
    }

    // ---- adapter ------------------------------------------------------------
    private class MatchAdapter extends BaseAdapter {
        private final List<Object> data;

        MatchAdapter(List<Object> data) {
            this.data = data;
        }

        @Override
        public int getCount() {
            return data.size();
        }

        @Override
        public Object getItem(int i) {
            return data.get(i);
        }

        @Override
        public long getItemId(int i) {
            return i;
        }

        @Override
        public int getViewTypeCount() {
            return 2;
        }

        @Override
        public int getItemViewType(int i) {
            return data.get(i) instanceof String ? 0 : 1;
        }

        @Override
        public boolean isEnabled(int i) {
            return getItemViewType(i) == 1;
        }

        @Override
        public View getView(int i, View convert, ViewGroup parent) {
            Context c = act;
            Object o = data.get(i);
            if (o instanceof String) {
                LinearLayout head = Ui.row(c);
                head.setPadding(T.dp(c, 8), T.dp(c, 16), T.dp(c, 8), T.dp(c, 8));
                View bar = new View(c);
                bar.setBackground(T.round(T.GOLD, 2, c));
                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(T.dp(c, 3), T.dp(c, 13));
                blp.setMarginEnd(T.dp(c, 7));
                head.addView(bar, blp);
                head.addView(Ui.text(c, (String) o, 13.5f, T.TEXT, T.W_BOLD));
                head.addView(Ui.flex(c));
                int n = 0;
                for (Object x : data) if (x instanceof Api.Match && ((Api.Match) x).compName.equals(o)) n++;
                head.addView(Ui.pill(c, n + " ماتش", T.TEXT_DIM, 0x14FFFFFF));
                return head;
            }
            return matchRow(c, (Api.Match) o);
        }
    }

    private View matchRow(Context c, final Api.Match m) {
        LinearLayout row = Ui.row(c);
        row.setPadding(T.dp(c, 10), T.dp(c, 12), T.dp(c, 10), T.dp(c, 12));
        row.setBackground(T.pressable(T.round(T.SURFACE, T.R_MD, T.STROKE, 1, c), 0x22FFFFFF));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = T.dp(c, 8);
        row.setLayoutParams(lp);
        row.setOnClickListener(v -> act.openMatch(m.id));
        Ui.press(row);

        LinearLayout home = teamSide(c, m.home, m.homeSlug, m.homeColor, true);
        LinearLayout away = teamSide(c, m.away, m.awaySlug, m.awayColor, false);
        row.addView(home, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout mid = Ui.col(c);
        mid.setGravity(Gravity.CENTER);
        mid.setMinimumWidth(T.dp(c, 66));
        if (m.hasScore()) {
            TextView score = Ui.text(c, m.hs + " - " + m.as, 17f, m.live ? T.GOLD : T.TEXT, T.W_BLACK);
            mid.addView(score);
        } else {
            mid.addView(Ui.text(c, Ui2.clock(m.kickoff), 14f, T.TEXT, T.W_BOLD));
        }
        String second = m.live || m.finished ? Ui2.statusLine(m)
                : (m.round != null && m.round.length() > 0 ? m.round : "لم تبدأ");
        TextView st = Ui.text(c, second, 10f, m.live ? T.LIVE : (m.finished ? T.TEXT_MUTE : T.TEXT_DIM), T.W_MED);
        st.setGravity(Gravity.CENTER);
        mid.addView(Ui.space(c, 3));
        mid.addView(st);
        row.addView(mid, new LinearLayout.LayoutParams(T.dp(c, 74), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(away, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private LinearLayout teamSide(Context c, String name, String slug, String color, boolean home) {
        LinearLayout side = Ui.row(c);
        side.setGravity(home ? Gravity.START : Gravity.END);
        TextView t = Ui.text(c, name, 13f, T.TEXT, T.W_MED);
        t.setMaxLines(2);
        t.setGravity(home ? Gravity.START : Gravity.END);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (home) tlp.setMarginStart(T.dp(c, 8));
        else tlp.setMarginEnd(T.dp(c, 8));
        View crest = Crests.view(c, name, slug, color, 26);
        if (home) {
            side.addView(t, tlp);
            side.addView(crest);
        } else {
            side.addView(crest);
            side.addView(t, tlp);
        }
        return side;
    }

    private class ViewOnlyAdapter extends BaseAdapter {
        private final List<View> views;
        ViewOnlyAdapter(List<View> v) { views = v; }
        public int getCount() { return views.size(); }
        public Object getItem(int i) { return views.get(i); }
        public long getItemId(int i) { return i; }
        public View getView(int i, View c, ViewGroup p) { return views.get(i); }
    }

    /** Adapter used when the only thing on screen is a state message. */
    private class SimpleAdapter extends BaseAdapter {
        private final List<Object> data;

        SimpleAdapter(List<Object> data) {
            this.data = data;
        }

        public int getCount() {
            return data.size();
        }

        public Object getItem(int i) {
            return data.get(i);
        }

        public long getItemId(int i) {
            return i;
        }

        public View getView(int i, View v, ViewGroup p) {
            return (View) data.get(i);
        }
    }
}
