package app.mahmoud.kora;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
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

        LinearLayout head = Ui.col(c);
        head.setPadding(T.dp(c, 18), T.dp(c, 14), T.dp(c, 18), 0);
        head.addView(Ui.text(c, "فريقي", 19f, T.TEXT, T.W_BLACK));
        TextView sub = Ui.text(c, favs.isEmpty() ? "ضيف فرقك عشان تتابعها من هنا" : favs.size() + " فريق في المتابعة", 11.5f, T.TEXT_MUTE, T.W_REG);
        sub.setPadding(0, T.dp(c, 4), 0, 0);
        head.addView(sub);
        body.addView(head);

        body.addView(Ui.space(c, 10));

        if (favs.isEmpty()) {
            body.addView(Ui.empty(c, "مفيش فرق متابَعة", "افتح أي فريق من الماتشات أو الترتيب واضغط ★", "اختار من الترتيب", () -> act.select(MainActivity.TAB_TABLE, true)));
        } else {
            for (String f : favs) body.addView(teamCard(c, Store.favName(f), Store.favSlug(f), Store.favColor(f)));
        }

        body.addView(Ui.space(c, 6));

        // alerts toggle
        LinearLayout alerts = Ui.row(c);
        alerts.setPadding(T.dp(c, 16), T.dp(c, 14), T.dp(c, 16), T.dp(c, 14));
        alerts.setBackground(T.round(T.SURFACE, T.R_MD, T.STROKE, 1, c));
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        alp.setMargins(T.dp(c, 16), T.dp(c, 8), T.dp(c, 16), T.dp(c, 8));
        alerts.setLayoutParams(alp);
        alerts.addView(Ui.icon(c, R.drawable.ic_bell, T.GOLD, 22, 0));
        alerts.addView(Ui.hspace(c, 10));
        LinearLayout texts = Ui.col(c);
        texts.addView(Ui.text(c, "تنبيهات الأهداف", 13.5f, T.TEXT, T.W_BOLD));
        texts.addView(Ui.text(c, Store.alerts(c) ? "شغالة لفرقك" : "مقفولة", 11f, T.TEXT_MUTE, T.W_REG));
        alerts.addView(texts);
        alerts.addView(Ui.flex(c));
        final boolean on = Store.alerts(c);
        TextView toggle = Ui.text(c, on ? "قافل" : "شغّل", 12f, on ? T.TEXT_DIM : T.BG, T.W_BOLD);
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
        vids.setBackground(T.pressable(T.round(T.SURFACE, T.R_MD, T.STROKE, 1, c), 0x22FFFFFF));
        LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        vlp.setMargins(T.dp(c, 16), 0, T.dp(c, 16), T.dp(c, 8));
        vids.setLayoutParams(vlp);
        vids.addView(Ui.icon(c, R.drawable.ic_video, T.GOLD, 22, 0));
        vids.addView(Ui.hspace(c, 10));
        LinearLayout vt = Ui.col(c);
        vt.addView(Ui.text(c, "نشرة الكورة على يوتيوب", 13.5f, T.TEXT, T.W_BOLD));
        vt.addView(Ui.text(c, "ملخصات ونتائج كل يوم", 11f, T.TEXT_MUTE, T.W_REG));
        vids.addView(vt);
        vids.addView(Ui.flex(c));
        vids.addView(Ui.icon(c, R.drawable.ic_chevron, T.TEXT_MUTE, 18, 0));
        vids.setOnClickListener(v -> act.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/@KoraBulletin"))));
        body.addView(vids);

        LinearLayout about = Ui.col(c);
        about.setGravity(Gravity.CENTER);
        about.setPadding(T.dp(c, 16), T.dp(c, 18), T.dp(c, 16), 0);
        about.addView(Ui.text(c, "IN GOAL · نسخة 2.0 (30)", 11.5f, T.TEXT_DIM, T.W_MED));
        TextView src = Ui.text(c, "البيانات: 365scores · اليوم السابع · Google News", 10.5f, T.TEXT_MUTE, T.W_REG);
        src.setGravity(Gravity.CENTER);
        about.addView(Ui.space(c, 4));
        about.addView(src);
        body.addView(about);

        body.addView(Ui.space(c, 24));
        Ui.enterAll(body, 35);
    }

    private View teamCard(Context c, final String name, final String slug, final String color) {
        LinearLayout card = Ui.col(c);
        card.setPadding(T.dp(c, 16), T.dp(c, 14), T.dp(c, 16), T.dp(c, 14));
        card.setBackground(T.pressable(T.round(T.SURFACE, T.R_LG, T.STROKE, 1, c), 0x22FFFFFF));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(T.dp(c, 16), T.dp(c, 4), T.dp(c, 16), T.dp(c, 10));
        card.setLayoutParams(lp);

        LinearLayout top = Ui.row(c);
        top.addView(Crests.view(c, name, slug, color, 40));
        top.addView(Ui.hspace(c, 10));
        LinearLayout names = Ui.col(c);
        names.addView(Ui.text(c, name, 15f, T.TEXT, T.W_BOLD));
        Api.Match next = nextFor(name);
        Api.Match last = lastFor(name);
        names.addView(Ui.text(c, next != null ? "الجاية: " + next.compName : "مفيش ماتش قريب", 11f, T.TEXT_MUTE, T.W_REG));
        top.addView(names);
        top.addView(Ui.flex(c));
        TextView star = Ui.text(c, "★", 18f, T.GOLD, T.W_BOLD);
        star.setPadding(T.dp(c, 8), 0, T.dp(c, 8), 0);
        star.setOnClickListener(v -> {
            Store.removeFavourite(act, name);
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
        card.setOnClickListener(v -> act.openTeam(name, slug, color));
        return card;
    }

    private View matchLine(Context c, final Api.Match m, String label) {
        LinearLayout row = Ui.row(c);
        row.setPadding(T.dp(c, 10), T.dp(c, 8), T.dp(c, 10), T.dp(c, 8));
        row.setBackground(T.round(0xFF170F26, T.R_SM, c));
        TextView tag = Ui.text(c, label, 10f, T.TEXT_MUTE, T.W_MED);
        tag.setLayoutParams(new LinearLayout.LayoutParams(T.dp(c, 66), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(tag);
        row.addView(Crests.view(c, m.home, m.homeSlug, m.homeColor, 18));
        row.addView(Ui.hspace(c, 5));
        TextView hn = Ui.text(c, m.home, 11.5f, T.TEXT, T.W_MED);
        hn.setSingleLine(true);
        row.addView(hn);
        row.addView(Ui.flex(c));
        TextView score = Ui.text(c, m.hasScore() ? m.hs + " - " + m.as : Ui2.clock(m.kickoff), 12f, m.live ? T.LIVE : T.GOLD, T.W_BOLD);
        row.addView(score);
        row.addView(Ui.flex(c));
        TextView an = Ui.text(c, m.away, 11.5f, T.TEXT, T.W_MED);
        an.setSingleLine(true);
        row.addView(an);
        row.addView(Ui.hspace(c, 5));
        row.addView(Crests.view(c, m.away, m.awaySlug, m.awayColor, 18));
        row.setOnClickListener(v -> act.openMatch(m.id));
        return row;
    }

    private Api.Match nextFor(String team) {
        Api.Match best = null;
        for (Api.Match m : matches) {
            if (!m.home.equals(team) && !m.away.equals(team)) continue;
            if (m.finished) continue;
            if (best == null || m.kickoff < best.kickoff) best = m;
        }
        return best;
    }

    private Api.Match lastFor(String team) {
        Api.Match best = null;
        for (Api.Match m : matches) {
            if (!m.home.equals(team) && !m.away.equals(team)) continue;
            if (!m.finished) continue;
            if (best == null || m.kickoff > best.kickoff) best = m;
        }
        return best;
    }
}
