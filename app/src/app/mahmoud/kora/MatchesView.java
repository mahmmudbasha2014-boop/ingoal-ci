package app.mahmoud.kora;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.HorizontalScrollView;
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
    private final LinearLayout filters;
    private final ListView list;
    private final TextView meta;
    private int day = 0;
    private boolean onlyMine = false;
    private boolean liveOnly = false;
    private String compFilter = null;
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

        filters = Ui.row(c);
        filters.setPadding(T.dp(c, 10), 0, T.dp(c, 10), T.dp(c, 2));
        HorizontalScrollView fscroll = Ui.hscroll(c);
        fscroll.addView(filters);
        root.addView(fscroll);

        meta = Ui.text(c, "", 11f, T.INK_MUTE, T.W_REG);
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

    private static final String[] WEEK = {"الأحد", "الاثنين", "الثلاثاء", "الأربعاء", "الخميس", "الجمعة", "السبت"};

    private void buildChips() {
        Context c = act;
        chips.removeAllViews();
        chips.setPadding(T.dp(c, 10), T.dp(c, 8), T.dp(c, 10), T.dp(c, 6));
        for (int d = -3; d <= 3; d++) {
            final int off = d;
            boolean on = day == d;
            java.util.Calendar cal = java.util.Calendar.getInstance();
            cal.add(java.util.Calendar.DAY_OF_MONTH, d);
            int dow = cal.get(java.util.Calendar.DAY_OF_WEEK) - 1;

            LinearLayout cell = Ui.col(c);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(0, T.dp(c, 6), 0, T.dp(c, 6));
            cell.setBackground(on ? T.pressableGradient(T.GOLD, T.GOLD_DEEP, 14, c)
                    : T.pressable(T.round(T.CARD, 14, c), 0x1A000000));
            String label = d == 0 ? "اليوم" : WEEK[dow];
            cell.addView(Ui.text(c, label, 9.5f, on ? T.BG : T.INK_MUTE, T.W_REG));
            cell.addView(Ui.space(c, 2));
            TextView num = Ui.text(c, String.valueOf(cal.get(java.util.Calendar.DAY_OF_MONTH)), 15f, on ? T.BG : T.INK, T.W_BOLD);
            num.setGravity(Gravity.CENTER);
            cell.addView(num);
            cell.setOnClickListener(v -> {
                if (day == off) return;
                day = off;
                buildChips();
                refresh(true);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, T.dp(c, 52), 1f);
            lp.setMargins(T.dp(c, 3), 0, T.dp(c, 3), 0);
            chips.addView(cell, lp);
        }
    }

    private List<Api.Match> raw = new ArrayList<>();

    /** Opened from the league screen: land on that competition's fixtures. */
    public void focusComp(String compName) {
        compFilter = compName;
        liveOnly = false;
        buildFilters();
        refresh(true);
    }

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

    private void buildFilters() {
        Context c = act;
        filters.removeAllViews();
        java.util.LinkedHashMap<String, Boolean> comps = new java.util.LinkedHashMap<>();
        for (Api.Match m : raw) {
            if (m.compName != null && m.compName.length() > 0) comps.put(m.compName, true);
            if (comps.size() >= 10) break;
        }
        filters.addView(filterChip("كل البطولات", compFilter == null, () -> { compFilter = null; buildFilters(); applyFilter(); }));
        filters.addView(filterChip("مباشر فقط", liveOnly, () -> { liveOnly = !liveOnly; buildFilters(); applyFilter(); }));
        if (comps.size() > 1) {
            for (final String name : comps.keySet()) {
                filters.addView(filterChip(name, name.equals(compFilter), () -> { compFilter = name; buildFilters(); applyFilter(); }));
            }
        }
    }

    private View filterChip(String label, boolean on, Runnable click) {
        Context c = act;
        TextView t = Ui.text(c, label, 11f, on ? T.BG : T.INK_DIM, on ? T.W_BOLD : T.W_MED);
        t.setPadding(T.dp(c, 11), T.dp(c, 5), T.dp(c, 11), T.dp(c, 5));
        if (on) t.setBackground(T.pressableGradient(T.GOLD, T.GOLD_DEEP, 11, c));
        else t.setBackground(T.pressable(T.round(T.CARD, 11, c), 0x1A000000));
        t.setOnClickListener(v -> click.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(T.dp(c, 6));
        t.setLayoutParams(lp);
        return t;
    }

    private void applyFilter() {
        Context c = act;
        buildFilters();
        List<Api.Match> filtered = new ArrayList<>();
        for (Api.Match m : raw) {
            if (onlyMine && !(Store.isFavourite(c, m.home, m.homeId) || Store.isFavourite(c, m.away, m.awayId))) continue;
            if (compFilter != null && !compFilter.equals(m.compName)) continue;
            if (liveOnly && !m.live) continue;
            filtered.add(m);
        }
        items = new ArrayList<>();
        if (filtered.isEmpty()) {
            List<View> one = new ArrayList<>();
            boolean filteredOut = compFilter != null || liveOnly;
            if (filteredOut) {
                one.add(Ui.empty(c, "مفيش ماتشات في الفلتر ده", "جرّب فلتر أوسع", "امسح الفلتر",
                        () -> { compFilter = null; liveOnly = false; buildFilters(); applyFilter(); }));
            } else {
                one.add(Ui.empty(c, onlyMine ? "مفيش ماتشات لفريقك" : "مفيش ماتشات النهاردة",
                        onlyMine ? "ضيف فرقك من تبويب فريقي" : "جرّب يوم تاني", null, null));
            }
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
        String saved = Api.snapshotUsed ? "بيانات محفوظة — " + Api.snapshotLabel + " · " : "";
        meta.setText(saved + filtered.size() + " ماتش" + (live > 0 ? " · " + live + " مباشر" : "") + " · " + Ui2.dayTab(day));
        // 300+ matches on a busy day: paint the first screenful, then append the rest in chunks
        final java.util.List<Object> shown = new ArrayList<>(items.subList(0, Math.min(40, items.size())));
        final MatchAdapter adapter = new MatchAdapter(shown);
        list.setAdapter(adapter);
        if (items.size() > shown.size()) {
            final java.util.List<Object> rest = new ArrayList<>(items.subList(shown.size(), items.size()));
            list.postDelayed(new Runnable() {
                public void run() {
                    int take = Math.min(40, rest.size());
                    shown.addAll(rest.subList(0, take));
                    rest.subList(0, take).clear();
                    adapter.notifyDataSetChanged();
                    if (!rest.isEmpty()) list.postDelayed(this, 16);
                }
            }, 16);
        }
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
                LinearLayout head = Ui.col(c);
                head.setPadding(T.dp(c, 8), T.dp(c, 14), T.dp(c, 8), T.dp(c, 8));
                TextView title = Ui.text(c, (String) o, 12f, T.INK_MUTE, T.W_MED);
                title.setGravity(Gravity.CENTER);
                head.addView(title);
                return head;
            }
            return matchRow(c, (Api.Match) o);
        }
    }

    private View matchRow(Context c, final Api.Match m) {
        LinearLayout card = Ui.col(c);
        card.setPadding(T.dp(c, 12), T.dp(c, 14), T.dp(c, 12), T.dp(c, 12));
        card.setBackground(T.pressable(T.round(T.CARD, T.R_CARD, c), 0x1A000000));
        card.setElevation(T.dpf(c, 1.5f));
        card.setOnClickListener(v -> act.openMatch(m.id));

        LinearLayout top = Ui.row(c);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.addView(teamColumn(c, m.home, m.homeSlug, m.homeColor));

        LinearLayout mid = Ui.col(c);
        mid.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(T.dp(c, 96), ViewGroup.LayoutParams.WRAP_CONTENT);
        if (m.hasScore()) {
            TextView score = Ui.text(c, m.hs + " - " + m.as, 22f, T.INK, T.W_BOLD);
            score.setGravity(Gravity.CENTER);
            mid.addView(score);
        } else {
            TextView time = Ui.text(c, Ui2.clock(m.kickoff), 15f, T.INK, T.W_BOLD);
            time.setGravity(Gravity.CENTER);
            mid.addView(time);
        }
        mid.addView(Ui.space(c, 6));
        if (m.live) {
            TextView live = Ui.text(c, "مباشر", 10f, 0xFFFFFFFF, T.W_BOLD);
            live.setPadding(T.dp(c, 10), T.dp(c, 3), T.dp(c, 10), T.dp(c, 3));
            live.setBackground(T.round(T.RED, 10, c));
            mid.addView(live);
            mid.addView(Ui.space(c, 3));
            TextView min = Ui.text(c, Ui2.statusLine(m), 10.5f, T.RED, T.W_MED);
            min.setGravity(Gravity.CENTER);
            mid.addView(min);
        } else if (m.finished) {
            TextView done = Ui.text(c, "انتهت", 10f, T.INK_MUTE, T.W_MED);
            done.setPadding(T.dp(c, 10), T.dp(c, 3), T.dp(c, 10), T.dp(c, 3));
            done.setBackground(T.round(0x14000000, 10, c));
            mid.addView(done);
        } else {
            TextView soon = Ui.text(c, "لم تبدأ", 10f, T.INK_DIM, T.W_MED);
            soon.setPadding(T.dp(c, 10), T.dp(c, 3), T.dp(c, 10), T.dp(c, 3));
            soon.setBackground(T.round(T.CARD_SOFT, 10, c));
            mid.addView(soon);
        }
        top.addView(mid, mlp);
        top.addView(teamColumn(c, m.away, m.awaySlug, m.awayColor));
        card.addView(top);

        LinearLayout holder = Ui.col(c);
        holder.setPadding(0, 0, 0, T.dp(c, 10));
        holder.addView(card);
        return holder;
    }

    private LinearLayout teamColumn(Context c, String name, String slug, String color) {
        LinearLayout side = Ui.col(c);
        side.setGravity(Gravity.CENTER);
        View crest = Crests.view(c, name, slug, color, 50);
        side.addView(crest, new LinearLayout.LayoutParams(T.dp(c, 50), T.dp(c, 50)));
        side.addView(Ui.space(c, 6));
        TextView t = Ui.text(c, name, 11.5f, T.INK, T.W_BOLD);
        t.setMaxLines(2);
        t.setGravity(Gravity.CENTER);
        side.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        side.setLayoutParams(lp);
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
