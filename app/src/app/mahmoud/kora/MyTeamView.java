package app.mahmoud.kora;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Your teams: next match, last result, and goal alerts. */
public class MyTeamView {

    private final MainActivity act;
    private final ScrollView scroll;
    private final LinearLayout body;
    private long loadedAt;
    private boolean loading;
    private boolean showingComps;

    public MyTeamView(MainActivity act) {
        this.act = act;
        Context c = act;
        body = Ui.col(c);
        scroll = Ui.scroll(c);
        scroll.addView(body);
        render();
    }

    public View root() {
        return scroll;
    }

    public void refresh(boolean force) {
        if (loading) return;
        if (!force && System.currentTimeMillis() - loadedAt < 60_000L) return;
        loading = true;
        Bg.run(() -> {
            try {
                final List<Api.Match> around = new ArrayList<>();
                for (int d = -1; d <= 3; d++) {
                    try {
                        around.addAll(Api.matches(d, force));
                    } catch (Exception ignored) {
                    }
                }
                Bg.ui(() -> {
                    matches = around;
                    loadedAt = System.currentTimeMillis();
                    loading = false;
                    render();
                });
            } catch (Exception e) {
                Bg.ui(() -> loading = false);
            }
        });
    }

    private List<Api.Match> matches = new ArrayList<>();

    private void render() {
        Context c = act;
        body.removeAllViews();
        Set<String> favs = Store.favourites(c);
        Set<String> comps = Store.comps(c);

        LinearLayout head = Ui.col(c);
        head.setPadding(T.dp(c, 18), T.dp(c, 14), T.dp(c, 18), 0);
        head.addView(Ui.text(c, "فريقي", 19f, T.INK, T.W_BLACK));
        TextView sub = Ui.text(c, countLine(favs.size(), comps.size()), 11.5f, T.INK_MUTE, T.W_REG);
        sub.setPadding(0, T.dp(c, 4), 0, 0);
        head.addView(sub);

        // the spec's preferences screen carries the search field on it; here it opens the same search
        LinearLayout search = Ui.row(c);
        search.setPadding(T.dp(c, 12), T.dp(c, 9), T.dp(c, 12), T.dp(c, 9));
        search.setBackground(T.pressable(T.round(T.CARD, 20, c), 0x14000000));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = T.dp(c, 10);
        search.setLayoutParams(slp);
        search.addView(Ui.icon(c, R.drawable.ic_search, T.INK_MUTE, 16, 0));
        search.addView(Ui.hspace(c, 8));
        search.addView(Ui.text(c, "دوّر على فريق أو بطولة", 12f, T.INK_MUTE, T.W_REG),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        search.setOnClickListener(v -> act.startActivity(new android.content.Intent(act, SearchActivity.class)));
        head.addView(search);
        body.addView(head);

        body.addView(Ui.space(c, 6));
        body.addView(circles(c));
        body.addView(Ui.space(c, 6));

        if (showingComps) {
            if (comps.isEmpty()) {
                body.addView(Ui.empty(c, "مفيش بطولات متابَعة", "افتح الترتيب واضغط ★ جنب اسم البطولة", "افتح الترتيب", () -> act.select(MainActivity.TAB_TABLE, true)));
            } else {
                for (String e : comps) body.addView(compCard(c, Store.compId(e), Store.compName(e)));
            }
        } else if (favs.isEmpty()) {
            body.addView(Ui.empty(c, "مفيش فرق متابَعة", "افتح أي فريق من الماتشات أو الترتيب واضغط ★", "اختار من الترتيب", () -> act.select(MainActivity.TAB_TABLE, true)));
        } else {
            for (String f : favs) body.addView(teamCard(c, Store.favName(f), Store.favSlug(f), Store.favColor(f), Store.favId(f)));
        }

        body.addView(Ui.space(c, 6));

        // alerts toggle
        LinearLayout alerts = Ui.row(c);
        alerts.setPadding(T.dp(c, 16), T.dp(c, 14), T.dp(c, 16), T.dp(c, 14));
        alerts.setBackground(T.round(T.CARD, T.R_MD, c));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.setMargins(T.dp(c, 16), T.dp(c, 8), T.dp(c, 16), T.dp(c, 8));
        alerts.setLayoutParams(alp);
        alerts.addView(Ui.icon(c, R.drawable.ic_bell, T.GOLD, 22, 0));
        alerts.addView(Ui.hspace(c, 10));
        LinearLayout texts = Ui.col(c);
        texts.addView(Ui.text(c, "تنبيهات الأهداف", 13.5f, T.INK, T.W_BOLD));
        texts.addView(Ui.text(c, Store.alerts(c) ? "شغالة لفرقك" : "مقفولة", 11f, T.INK_MUTE, T.W_REG));
        alerts.addView(texts);
        alerts.addView(Ui.flex(c));
        final boolean on = Store.alerts(c);
        TextView toggle = Ui.text(c, on ? "قافل" : "شغّل", 12f, on ? T.INK_DIM : T.BG, T.W_BOLD);
        toggle.setPadding(T.dp(c, 14), T.dp(c, 7), T.dp(c, 14), T.dp(c, 7));
        toggle.setBackground(on ? T.pressable(T.round(0x1AFFFFFF, 14, c), 0x22FFFFFF) : T.pressableGradient(T.GOLD, T.GOLD_DEEP, 14, c));
        toggle.setOnClickListener(v -> {
            Store.setAlerts(act, !Store.alerts(act));
            if (Store.alerts(act)) {
                Alerts.schedule(act);
                if (android.os.Build.VERSION.SDK_INT >= 33
                        && act.checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    act.requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 71);
                }
            }
            render();
        });
        alerts.addView(toggle);
        body.addView(alerts);

        // channel link
        LinearLayout vids = Ui.row(c);
        vids.setPadding(T.dp(c, 16), T.dp(c, 14), T.dp(c, 16), T.dp(c, 14));
        vids.setBackground(T.pressable(T.round(T.CARD, T.R_MD, c), 0x22FFFFFF));
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.setMargins(T.dp(c, 16), 0, T.dp(c, 16), T.dp(c, 8));
        vids.setLayoutParams(vlp);
        vids.addView(Ui.icon(c, R.drawable.ic_video, T.GOLD, 22, 0));
        vids.addView(Ui.hspace(c, 10));
        LinearLayout vt = Ui.col(c);
        vt.addView(Ui.text(c, "نشرة الكورة على يوتيوب", 13.5f, T.INK, T.W_BOLD));
        vt.addView(Ui.text(c, "ملخصات ونتائج كل يوم", 11f, T.INK_MUTE, T.W_REG));
        vids.addView(vt);
        vids.addView(Ui.flex(c));
        vids.addView(Ui.icon(c, R.drawable.ic_chevron, T.INK_MUTE, 18, 0));
        vids.setOnClickListener(v -> act.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/@KoraBulletin"))));
        body.addView(vids);

        LinearLayout about = Ui.col(c);
        about.setGravity(Gravity.CENTER);
        about.setPadding(T.dp(c, 16), T.dp(c, 18), T.dp(c, 16), 0);
        String vn = "2.1";
        int vc = 0;
        try {
            android.content.pm.PackageInfo pi = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            if (pi.versionName != null) vn = pi.versionName;
            vc = pi.versionCode;
        } catch (Exception ignored) {
        }
        about.addView(Ui.text(c, "IN GOAL · " + vn + " (" + vc + ")", 11.5f, T.INK_DIM, T.W_MED));
        TextView src = Ui.text(c, "البيانات: 365scores · اليوم السابع · Google News", 10.5f, T.INK_MUTE, T.W_REG);
        src.setGravity(Gravity.CENTER);
        about.addView(Ui.space(c, 4));
        about.addView(src);
        body.addView(about);

        body.addView(Ui.space(c, 24));
        Ui.enterAll(body, 35);
    }

    private String teamsWord(int n) {
        if (n == 1) return "فريق واحد";
        if (n == 2) return "فريقين";
        if (n <= 10) return n + " فرق";
        return n + " فريق";
    }

    private String compsWord(int n) {
        if (n == 1) return "بطولة واحدة";
        if (n == 2) return "بطولتين";
        if (n <= 10) return n + " بطولات";
        return n + " بطولة";
    }

    private String countLine(int teams, int comps) {
        if (teams == 0 && comps == 0) return "ضيف فرقك وبطولاتك عشان تتابعها من هنا";
        StringBuilder sb = new StringBuilder();
        if (teams > 0) sb.append(teamsWord(teams)).append(" في المتابعة");
        if (comps > 0) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(compsWord(comps));
        }
        return sb.toString();
    }

    private View circles(Context c) {
        LinearLayout row = Ui.row(c);
        row.setGravity(Gravity.CENTER);
        row.setPadding(T.dp(c, 18), T.dp(c, 4), T.dp(c, 18), T.dp(c, 4));
        row.addView(circle(c, R.drawable.ic_star, "فرق", !showingComps, () -> {
            if (!showingComps) return;
            showingComps = false;
            render();
        }));
        row.addView(Ui.hspace(c, 30));
        row.addView(circle(c, R.drawable.ic_trophy, "بطولات", showingComps, () -> {
            if (showingComps) return;
            showingComps = true;
            render();
        }));
        return row;
    }

    private View circle(Context c, int icon, String label, boolean on, final Runnable tap) {
        LinearLayout col = Ui.col(c);
        col.setGravity(Gravity.CENTER);
        FrameLayout disc = new FrameLayout(c);
        int d = T.dp(c, 58);
        disc.setLayoutParams(new LinearLayout.LayoutParams(d, d));
        disc.setBackground(on ? T.pressableGradient(T.GOLD, T.GOLD_DEEP, 29, c)
                : T.pressable(T.round(T.CARD, 29, c), 0x1AFFFFFF));
        ImageView ic = Ui.icon(c, icon, on ? T.BG : T.INK_DIM, 24, 0);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ilp.gravity = Gravity.CENTER;
        disc.addView(ic, ilp);
        disc.setOnClickListener(v -> tap.run());
        col.addView(disc);
        TextView t = Ui.text(c, label, 11.5f, on ? T.INK : T.INK_MUTE, on ? T.W_BOLD : T.W_MED);
        t.setPadding(0, T.dp(c, 6), 0, 0);
        col.addView(t);
        col.setOnClickListener(v -> tap.run());
        return col;
    }

    private View compCard(Context c, final int id, final String name) {
        LinearLayout card = Ui.row(c);
        card.setPadding(T.dp(c, 16), T.dp(c, 12), T.dp(c, 14), T.dp(c, 12));
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(T.pressable(T.round(T.CARD, T.R_LG, c), 0x22FFFFFF));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(T.dp(c, 16), T.dp(c, 4), T.dp(c, 16), T.dp(c, 8));
        card.setLayoutParams(lp);

        FrameLayout crest = new FrameLayout(c);
        ImageView badge = new ImageView(c);
        badge.setImageDrawable(Crests.badge(name, compColor(id)));
        crest.addView(badge, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        ImageView logo = new ImageView(c);
        crest.addView(logo, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        Crests.load(logo, Crests.compUrl(id));
        card.addView(crest, new LinearLayout.LayoutParams(T.dp(c, 40), T.dp(c, 40)));
        card.addView(Ui.hspace(c, 12));

        LinearLayout texts = Ui.col(c);
        texts.addView(Ui.text(c, name, 14.5f, T.INK, T.W_BOLD));
        Api.Comp comp = Api.comp(id);
        if (comp != null && comp.group != null && comp.group.length() > 0) {
            texts.addView(Ui.text(c, comp.group, 11f, T.INK_MUTE, T.W_REG));
        }
        card.addView(texts);
        card.addView(Ui.flex(c));

        TextView open = Ui.text(c, "الترتيب", 11.5f, T.GOLD, T.W_BOLD);
        open.setPadding(T.dp(c, 12), T.dp(c, 6), T.dp(c, 12), T.dp(c, 6));
        open.setBackground(T.round(0xFF170F26, T.R_SM, c));
        open.setOnClickListener(v -> act.openTable(id));
        card.addView(open);

        TextView star = Ui.text(c, "★", 17f, T.GOLD, T.W_BOLD);
        star.setPadding(T.dp(c, 10), 0, T.dp(c, 2), 0);
        star.setOnClickListener(v -> {
            Store.unfollowComp(act, id);
            act.showToast("شيلنا " + name + " من المتابعة");
            render();
        });
        card.addView(star);

        card.setOnClickListener(v -> act.openTable(id));
        return card;
    }

    private String compColor(int id) {
        Api.Comp comp = Api.comp(id);
        String g = comp != null ? comp.group : "";
        if ("مصري".equals(g)) return "#D32F2F";
        if ("أفريقي".equals(g)) return "#2E7D32";
        if ("أوروبي".equals(g)) return "#3F51B5";
        if ("عربي".equals(g)) return "#00897B";
        if ("عالمي".equals(g)) return "#6A1B9A";
        return "#6B3FA0";
    }

    private View teamCard(Context c, final String name, final String slug, final String color, final int id) {
        LinearLayout card = Ui.col(c);
        card.setPadding(T.dp(c, 16), T.dp(c, 14), T.dp(c, 16), T.dp(c, 14));
        card.setBackground(T.pressable(T.round(T.CARD, T.R_LG, c), 0x22FFFFFF));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(T.dp(c, 16), T.dp(c, 4), T.dp(c, 16), T.dp(c, 10));
        card.setLayoutParams(lp);

        LinearLayout top = Ui.row(c);
        top.addView(Crests.view(c, name, slug, color, 40));
        top.addView(Ui.hspace(c, 10));
        LinearLayout names = Ui.col(c);
        names.addView(Ui.text(c, name, 15f, T.INK, T.W_BOLD));
        Api.Match next = nextFor(name, slug, id);
        Api.Match last = lastFor(name, slug, id);
        names.addView(Ui.text(c, next != null ? "الجاية: " + next.compName : "مفيش ماتش قريب", 11f, T.INK_MUTE, T.W_REG));
        top.addView(names);
        top.addView(Ui.flex(c));
        TextView star = Ui.text(c, "★", 18f, T.GOLD, T.W_BOLD);
        star.setPadding(T.dp(c, 8), 0, T.dp(c, 8), 0);
        star.setOnClickListener(v -> {
            Store.removeFavourite(act, name, id);
            render();
        });
        top.addView(star);
        card.addView(top);

        if (next != null) {
            card.addView(Ui.space(c, 10));
            card.addView(matchLine(c, next, "الماتش الجاي"));
        }
        if (last != null) {
            card.addView(Ui.space(c, 6));
            card.addView(matchLine(c, last, "آخر نتيجة"));
        }
        card.setOnClickListener(v -> act.openTeam(name, slug, color, id));
        return card;
    }

    private View matchLine(Context c, final Api.Match m, String label) {
        LinearLayout row = Ui.row(c);
        row.setPadding(T.dp(c, 10), T.dp(c, 8), T.dp(c, 10), T.dp(c, 8));
        row.setBackground(T.round(0xFF170F26, T.R_SM, c));
        TextView tag = Ui.text(c, label, 10f, T.INK_MUTE, T.W_MED);
        tag.setLayoutParams(new LinearLayout.LayoutParams(T.dp(c, 66), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(tag);
        row.addView(Crests.view(c, m.home, m.homeSlug, m.homeColor, 18));
        row.addView(Ui.hspace(c, 5));
        TextView hn = Ui.text(c, m.home, 11.5f, T.INK, T.W_MED);
        hn.setSingleLine(true);
        row.addView(hn);
        row.addView(Ui.flex(c));
        TextView score = Ui.text(c, m.hasScore() ? m.hs + " - " + m.as : Ui2.clock(m.kickoff), 12f, m.live ? T.LIVE : T.GOLD, T.W_BOLD);
        row.addView(score);
        row.addView(Ui.flex(c));
        TextView an = Ui.text(c, m.away, 11.5f, T.INK, T.W_MED);
        an.setSingleLine(true);
        row.addView(an);
        row.addView(Ui.hspace(c, 5));
        row.addView(Crests.view(c, m.away, m.awaySlug, m.awayColor, 18));
        row.setOnClickListener(v -> act.openMatch(m.id));
        return row;
    }

    private Api.Match nextFor(String team, String slug, int id) {
        Api.Match best = null;
        for (Api.Match m : matches) {
            if (!Api.isSide(m, team, slug, id)) continue;
            if (m.finished) continue;
            if (best == null || m.kickoff < best.kickoff) best = m;
        }
        return best;
    }

    private Api.Match lastFor(String team, String slug, int id) {
        Api.Match best = null;
        for (Api.Match m : matches) {
            if (!Api.isSide(m, team, slug, id)) continue;
            if (!m.finished) continue;
            if (best == null || m.kickoff > best.kickoff) best = m;
        }
        return best;
    }
}
