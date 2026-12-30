package app.mahmoud.kora;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;

/** One match in full: score, timeline, lineups, numbers and the small print. */
public class MatchActivity extends Activity {

    private long gameId;
    private Api.Detail detail;
    private FrameLayout savedBtn;
    private LinearLayout body;
    private ScrollView scroll;
    private TextView title;
    private int tabIndex = 0;
    private LinearLayout tabRow;
    // the three tabs the spec puts on a match page: overview, the match's events, and what came after
    private final String[] TABS = {"نظرة عامة", "أحداث المباراة", "بعد المباراة"};
    private Api.Lineups lineups;
    private Api.Extra extra;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init(this);
        Crests.init(this);
        gameId = getIntent().getLongExtra("gameId", 0);
        getWindow().setStatusBarColor(0xFF2A1745);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(T.PAGE);
        root.addView(header());

        scroll = Ui.scroll(this);
        body = Ui.col(this);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
        setContentView(root);

        showSkeleton();
        load();
    }

    private View header() {
        LinearLayout bar = Ui.row(this);
        GradientDrawable hg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF2E1A4E, 0xFF22123A});
        bar.setBackground(hg);
        bar.setPadding(T.dp(this, 12), Ui.statusBarHeight(this) + T.dp(this, 8), T.dp(this, 12), T.dp(this, 10));
        FrameLayout back = Ui.iconButton(this, R.drawable.ic_back, 38, this::finish);
        bar.addView(back);
        title = Ui.text(this, "الماتش", 14f, T.TEXT, T.W_BOLD);
        title.setGravity(Gravity.CENTER);
        bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        FrameLayout share = Ui.iconButton(this, R.drawable.ic_share, 38, this::shareMatch);
        share.setContentDescription("مشاركة");
        bar.addView(share);
        savedBtn = Ui.iconButton(this, R.drawable.ic_star, 38, this::toggleSaved);
        savedBtn.setContentDescription("مفضلة");
        bar.addView(savedBtn);
        FrameLayout refresh = Ui.iconButton(this, R.drawable.ic_refresh, 38, this::refreshNow);
        refresh.setContentDescription("تحديث");
        bar.addView(refresh);
        updateSavedIcon();
        return bar;
    }

    /** The star keeps this match; the refresh reloads it; share is the same bar the article has. */
    private void toggleSaved() {
        if (gameId <= 0) return;
        if (Store.isSavedMatch(this, gameId)) {
            Store.removeSavedMatch(this, gameId);
            Toast.makeText(this, "اتشال من المفضلة", Toast.LENGTH_SHORT).show();
        } else {
            String home = detail != null ? detail.m.home : "";
            String away = detail != null ? detail.m.away : "";
            long kick = detail != null ? detail.m.kickoff : 0;
            Store.addSavedMatch(this, gameId, home, away, kick);
            Toast.makeText(this, "اتحفظ في المفضلة", Toast.LENGTH_SHORT).show();
        }
        updateSavedIcon();
    }

    private void updateSavedIcon() {
        if (savedBtn == null) return;
        savedBtn.setAlpha(Store.isSavedMatch(this, gameId) ? 1f : 0.5f);
    }

    private void refreshNow() {
        showSkeleton();
        load();
        Toast.makeText(this, "بيتم التحديث", Toast.LENGTH_SHORT).show();
    }

    private void shareMatch() {
        if (detail == null) return;
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, detail.m.home + " × " + detail.m.away + " — "
                + detail.m.compName + " · " + Ui2.clockAr(detail.m.kickoff) + "\nمن تطبيق IN GOAL");
        startActivity(Intent.createChooser(i, "شارك الماتش"));
    }

    private void showSkeleton() {
        body.removeAllViews();
        LinearLayout s = Ui.col(this);
        s.setPadding(T.dp(this, 16), T.dp(this, 12), T.dp(this, 16), T.dp(this, 12));
        s.addView(Ui.skeleton(this, 150, T.R_LG));
        s.addView(Ui.space(this, 12));
        for (int i = 0; i < 5; i++) {
            s.addView(Ui.skeleton(this, 56, T.R_MD));
            s.addView(Ui.space(this, 8));
        }
        body.addView(s);
    }

    private void load() {
        Bg.run(() -> {
            try {
                final Api.Detail d = Api.detail(gameId, true);
                final Api.Extra ex = Api.filgoalExtra(d.m, true);
                if ((d.venue == null || d.venue.length() == 0) && ex.stadium.length() > 0) d.venue = ex.stadium;
                if ((d.referee == null || d.referee.length() == 0) && ex.referee.length() > 0) d.referee = ex.referee;
                final Api.Lineups lu = Api.lineups(d.m, true);
                if (d.tv == null || d.tv.trim().length() == 0) {
                    // FilGoal is the only source that names the Arabic broadcaster, so the channel comes from there
                    try {
                        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US);
                        f.setTimeZone(java.util.TimeZone.getTimeZone("Africa/Cairo"));
                        String day = f.format(new java.util.Date(d.m.kickoff));
                        java.util.Map<String, String> ch = Api.channels(day, false);
                        String v = Api.channelFor(ch, d.m.home, d.m.away);
                        if (v != null) d.tv = v;
                    } catch (Exception ignore) {
                    }
                }
                Bg.ui(() -> {
                    detail = d;
                    extra = ex;
                    lineups = lu;
                    title.setText(d.m.compName);
                    render();
                });
            } catch (Exception e) {
                Bg.ui(() -> {
                    body.removeAllViews();
                    body.addView(Ui.empty(this, "مش قادر يجيب الماتش", "جرّب تاني بعد شوية", "جرّب تاني", this::load));
                });
            }
        });
    }

    private void render() {
        body.removeAllViews();
        final Api.Match m = detail.m;

        // scoreboard
        LinearLayout head = Ui.col(this);
        head.setPadding(T.dp(this, 16), T.dp(this, 16), T.dp(this, 16), T.dp(this, 18));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF31194F, 0xFF20122F});
        bg.setCornerRadius(T.dpf(this, T.R_LG));
        bg.setStroke(T.dp(this, 1), T.withAlpha(T.GOLD, 0.3f));
        head.setBackground(bg);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hlp.setMargins(T.dp(this, 16), 0, T.dp(this, 16), T.dp(this, 10));
        head.setLayoutParams(hlp);

        LinearLayout top = Ui.row(this);
        top.setGravity(Gravity.CENTER);
        top.addView(Ui.pill(this, m.compName, T.BG, T.GOLD));
        // the feed sometimes sends the round as the literal word "الجولة", which says nothing next to the pill
        String round = m.round == null ? "" : m.round.trim();
        if (round.length() > 0
                && !Api.foldName(round).equals(Api.foldName("الجولة"))
                && !Api.foldName(round).equals(Api.foldName(m.compName))) {
            top.addView(Ui.hspace(this, 8));
            top.addView(Ui.text(this, round, 11f, T.TEXT_DIM, T.W_REG));
        }
        head.addView(top);
        head.addView(Ui.space(this, 16));

        LinearLayout line = Ui.row(this);
        line.addView(scoreTeam(m.home, m.homeSlug, m.homeColor, true,
                extra != null ? extra.coachHome : ""), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        LinearLayout mid = Ui.col(this);
        mid.setGravity(Gravity.CENTER);
        if (m.hasScore()) {
            LinearLayout sc = Ui.row(this);
            sc.addView(Ui.text(this, String.valueOf(m.hs), 34f, T.TEXT, T.W_BLACK));
            sc.addView(Ui.text(this, " : ", 24f, T.TEXT_MUTE, T.W_MED));
            sc.addView(Ui.text(this, String.valueOf(m.as), 34f, T.TEXT, T.W_BLACK));
            mid.addView(sc);
        } else {
            mid.addView(Ui.text(this, Ui2.clock(m.kickoff), 22f, T.TEXT, T.W_BLACK));
        }
        TextView st = Ui.text(this, Ui2.statusLine(m), 11.5f, m.live ? T.LIVE : T.TEXT_DIM, T.W_BOLD);
        st.setGravity(Gravity.CENTER);
        mid.addView(Ui.space(this, 2));
        mid.addView(st);
        line.addView(mid, new LinearLayout.LayoutParams(T.dp(this, 110), ViewGroup.LayoutParams.WRAP_CONTENT));
        line.addView(scoreTeam(m.away, m.awaySlug, m.awayColor, false,
                extra != null ? extra.coachAway : ""), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        head.addView(line);

        head.addView(Ui.space(this, 14));
        LinearLayout when = Ui.row(this);
        when.setGravity(Gravity.CENTER);
        when.addView(Ui.text(this, Ui2.weekday(m.kickoff) + " · " + Ui2.dateShort(m.kickoff) + " · " + Ui2.clockAr(m.kickoff), 11.5f, T.TEXT_DIM, T.W_MED));
        head.addView(when);
        body.addView(head);
        factsBlock();

        // favourite action
        LinearLayout actions = Ui.row(this);
        actions.setPadding(T.dp(this, 16), 0, T.dp(this, 16), T.dp(this, 8));
        actions.addView(actionChip(Store.isFavourite(this, m.home, m.homeId) ? "★ " + m.home : "☆ تابع " + m.home, () -> {
            if (Store.isFavourite(this, m.home, m.homeId)) Store.removeFavourite(this, m.home, m.homeId);
            else Store.addFavourite(this, m.home, m.homeSlug, m.homeColor, m.homeId);
            render();
        }));
        actions.addView(Ui.hspace(this, 8));
        actions.addView(actionChip(Store.isFavourite(this, m.away, m.awayId) ? "★ " + m.away : "☆ تابع " + m.away, () -> {
            if (Store.isFavourite(this, m.away, m.awayId)) Store.removeFavourite(this, m.away, m.awayId);
            else Store.addFavourite(this, m.away, m.awaySlug, m.awayColor, m.awayId);
            render();
        }));
        body.addView(actions);

        // tabs
        tabRow = Ui.row(this);
        tabRow.setPadding(T.dp(this, 16), T.dp(this, 6), T.dp(this, 16), T.dp(this, 10));
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            boolean on = tabIndex == i;
            TextView t = Ui.text(this, TABS[i], 12.5f, on ? T.BG : T.INK_DIM, on ? T.W_BOLD : T.W_MED);
            t.setGravity(Gravity.CENTER);
            t.setPadding(T.dp(this, 10), T.dp(this, 8), T.dp(this, 10), T.dp(this, 8));
            t.setBackground(on ? T.pressableGradient(T.GOLD, T.GOLD_DEEP, 14, this)
                    : T.pressable(T.round(T.CARD, 14, this), 0x1A000000));
            t.setOnClickListener(v -> {
                tabIndex = idx;
                render();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            lp.setMarginEnd(T.dp(this, 6));
            tabRow.addView(t, lp);
        }
        body.addView(tabRow);

        LinearLayout content = Ui.col(this);
        content.setPadding(T.dp(this, 16), 0, T.dp(this, 16), T.dp(this, 24));
        switch (tabIndex) {
            case 0:
                infoTab(content);
                break;
            case 1:
                eventsTab(content);
                content.addView(Ui.space(this, 10));
                lineupsTab(content);
                break;
            default:
                statsTab(content);
        }
        body.addView(content);
        Ui.enterAll(content, 25);
    }

    private View scoreTeam(String name, String slug, String color, boolean home, String coach) {
        LinearLayout b = Ui.col(this);
        b.setGravity(Gravity.CENTER);
        b.addView(Crests.view(this, name, slug, color, 52));
        b.addView(Ui.space(this, 8));
        TextView t = Ui.text(this, name, 12.5f, T.TEXT, T.W_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(2);
        b.addView(t);
        // the spec puts the coach right under the club name, not in a facts row further down
        if (coach != null && coach.trim().length() > 0) {
            TextView cch = Ui.text(this, coach.trim(), 10.5f, T.TEXT_DIM, T.W_REG);
            cch.setGravity(Gravity.CENTER);
            cch.setMaxLines(1);
            cch.setEllipsize(android.text.TextUtils.TruncateAt.END);
            b.addView(cch);
        }
        b.setOnClickListener(v -> {
            Intent i = new Intent(this, TeamActivity.class);
            i.putExtra("name", name);
            i.putExtra("slug", slug);
            i.putExtra("color", color);
            startActivity(i);
        });
        return b;
    }

    private TextView actionChip(String label, Runnable r) {
        TextView t = Ui.text(this, label, 11.5f, T.INK_DIM, T.W_MED);
        t.setGravity(Gravity.CENTER);
        t.setPadding(T.dp(this, 12), T.dp(this, 7), T.dp(this, 12), T.dp(this, 7));
        t.setBackground(T.pressable(T.round(T.CARD, 14, this), 0x1A000000));
        t.setOnClickListener(v -> r.run());
        return t;
    }

    private void eventsTab(LinearLayout parent) {
        if (detail.events.isEmpty()) {
            parent.addView(Ui.empty(this, "مفيش أحداث لسه", "الأحداث بتظهر أول ما الماتش يبدأ", null, null));
            return;
        }
        for (Api.Ev e : detail.events) {
            LinearLayout row = Ui.row(this);
            row.setPadding(T.dp(this, 12), T.dp(this, 10), T.dp(this, 12), T.dp(this, 10));
            row.setBackground(T.round(T.CARD, 16, this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = T.dp(this, 6);
            row.setLayoutParams(lp);

            TextView min = Ui.text(this, e.minute, 11.5f, T.GOLD, T.W_BOLD);
            min.setLayoutParams(new LinearLayout.LayoutParams(T.dp(this, 40), ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(min);
            TextView icon = Ui.text(this, iconChar(e.icon), 14f, iconColor(e.icon), T.W_BOLD);
            icon.setLayoutParams(new LinearLayout.LayoutParams(T.dp(this, 26), ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(icon);
            LinearLayout txt = Ui.col(this);
            txt.addView(Ui.text(this, e.type, 12.5f, T.TEXT, T.W_MED));
            if (e.player != null && e.player.length() > 0)
                txt.addView(Ui.text(this, e.player, 11f, T.TEXT_MUTE, T.W_REG));
            row.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            String teamName = e.compSide == 0 ? detail.m.home : detail.m.away;
            row.addView(Ui.text(this, teamName, 11f, T.TEXT_DIM, T.W_REG));
            parent.addView(row);
        }
    }

    private String iconChar(String icon) {
        switch (icon) {
            case "goal":
                return "⚽";
            case "yellow":
                return "▮";
            case "red":
                return "▮";
            case "sub":
                return "⇄";
            case "pen":
                return "⚽";
            default:
                return "•";
        }
    }

    private int iconColor(String icon) {
        if ("yellow".equals(icon)) return 0xFFFFD54A;
        if ("red".equals(icon)) return T.LOSS;
        return T.TEXT;
    }

    /** Stadium, the two coaches, and the shape once the source publishes it: lines on the page, not a tab. */
    private void factsBlock() {
        if (extra == null) return;
        java.util.List<String[]> rows = new java.util.ArrayList<>();
        if (extra.stadium != null && extra.stadium.length() > 0) rows.add(new String[]{"الملعب", extra.stadium});
        // the coaches moved up under the club names, so they are not repeated here
        if (lineups == null && extra.formationHome != null && extra.formationHome.length() > 0) {
            rows.add(new String[]{"خطة " + detail.m.home, extra.formationHome});
        }
        if (lineups == null && extra.formationAway != null && extra.formationAway.length() > 0) {
            rows.add(new String[]{"خطة " + detail.m.away, extra.formationAway});
        }
        if (rows.isEmpty()) return;
        LinearLayout card = Ui.col(this);
        card.setPadding(T.dp(this, 14), T.dp(this, 10), T.dp(this, 14), T.dp(this, 10));
        card.setBackground(T.round(T.CARD, 16, this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(T.dp(this, 16), T.dp(this, 4), T.dp(this, 16), T.dp(this, 6));
        card.setLayoutParams(lp);
        for (String[] r : rows) {
            LinearLayout row = Ui.row(this);
            row.setPadding(0, T.dp(this, 3), 0, T.dp(this, 3));
            row.addView(Ui.text(this, r[0], 11.5f, T.INK_MUTE, T.W_REG));
            row.addView(Ui.flex(this));
            row.addView(Ui.text(this, r[1], 12f, T.INK, T.W_MED));
            card.addView(row);
        }
        body.addView(card);
    }

    private void lineupsTab(LinearLayout parent) {
        if (lineups != null) {
            parent.addView(xiBlock(lineups.home, detail.m.homeColor));
            parent.addView(Ui.space(this, 10));
            parent.addView(xiBlock(lineups.away, detail.m.awayColor));
            return;
        }
        if (detail.homeSquad.isEmpty() && detail.awaySquad.isEmpty()) {
            parent.addView(Ui.empty(this, "التشكيل مش متاح", detail.lineupNote != null && detail.lineupNote.length() > 0 ? detail.lineupNote : "بيظهر قبل الماتش بساعة عادة", null, null));
            return;
        }
        parent.addView(squadBlock(detail.m.home, detail.m.homeSlug, detail.m.homeColor, detail.homeSquad));
        parent.addView(Ui.space(this, 10));
        parent.addView(squadBlock(detail.m.away, detail.m.awaySlug, detail.m.awayColor, detail.awaySquad));
    }

    /** A confirmed XI: the shape first, then the eleven, then the bench. */
    private View xiBlock(Api.Side side, String color) {
        LinearLayout card = Ui.col(this);
        card.setPadding(T.dp(this, 14), T.dp(this, 12), T.dp(this, 14), T.dp(this, 12));
        card.setBackground(T.round(T.CARD, 18, this));
        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(Crests.view(this, side.team, "", color, 26));
        head.addView(Ui.hspace(this, 8));
        head.addView(Ui.text(this, side.team, 13.5f, T.INK, T.W_BOLD));
        head.addView(Ui.flex(this));
        if (side.formation != null && side.formation.length() > 0) {
            TextView f = Ui.text(this, side.formation, 11f, T.GOLD_DEEP, T.W_BOLD);
            f.setBackground(T.round(0x1AF5C451, 10, this));
            f.setPadding(T.dp(this, 8), T.dp(this, 3), T.dp(this, 8), T.dp(this, 3));
            head.addView(f);
        }
        card.addView(head);
        card.addView(Ui.space(this, 8));
        for (Api.Player p : side.starters) card.addView(playerRow(p, true));
        if (!side.bench.isEmpty()) {
            card.addView(Ui.space(this, 6));
            card.addView(Ui.text(this, "البدلاء", 11f, T.INK_MUTE, T.W_MED));
            card.addView(Ui.space(this, 4));
            for (Api.Player p : side.bench) card.addView(playerRow(p, false));
        }
        return card;
    }

    private View playerRow(Api.Player p, boolean starter) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, T.dp(this, 4), 0, T.dp(this, 4));
        TextView num = Ui.text(this, p.number == null || p.number.length() == 0 ? "-" : p.number, 10.5f,
                starter ? T.GOLD_DEEP : T.INK_MUTE, T.W_BOLD);
        num.setGravity(Gravity.CENTER);
        num.setWidth(T.dp(this, 22));
        row.addView(num);
        row.addView(Ui.hspace(this, 8));
        row.addView(Ui.text(this, p.name, 12.5f, starter ? T.INK : T.INK_DIM, starter ? T.W_MED : T.W_REG));
        return row;
    }

    private View squadBlock(String team, String slug, String color, List<Api.Player> squad) {
        LinearLayout card = Ui.col(this);
        card.setPadding(T.dp(this, 14), T.dp(this, 12), T.dp(this, 14), T.dp(this, 12));
        card.setBackground(T.round(T.CARD, 18, this));
        LinearLayout top = Ui.row(this);
        top.addView(Crests.view(this, team, slug, color, 26));
        top.addView(Ui.hspace(this, 8));
        top.addView(Ui.text(this, team, 13.5f, T.TEXT, T.W_BOLD));
        top.addView(Ui.flex(this));
        top.addView(Ui.text(this, squad.size() + " لاعب", 11f, T.TEXT_MUTE, T.W_REG));
        card.addView(top);
        for (Api.Player p : squad) {
            LinearLayout row = Ui.row(this);
            row.setPadding(0, T.dp(this, 6), 0, T.dp(this, 6));
            TextView num = Ui.text(this, p.number, 11f, T.GOLD, T.W_BOLD);
            num.setLayoutParams(new LinearLayout.LayoutParams(T.dp(this, 26), ViewGroup.LayoutParams.WRAP_CONTENT));
            row.addView(num);
            row.addView(Ui.text(this, p.name, 12f, T.TEXT_DIM, T.W_REG));
            card.addView(row);
        }
        return card;
    }

    private void statsTab(LinearLayout parent) {
        if (detail.stats.isEmpty()) {
            Api.Match sm = detail.m;
            if (sm != null && sm.finished) {
                parent.addView(Ui.empty(this, "مفيش أرقام للماتش ده", "المصدر مبعتش أرقام الماتش ده", null, null));
            } else if (sm != null && sm.live) {
                parent.addView(Ui.empty(this, "الأرقام لسه بتوصل", "المصدر بيبعت الأرقام أول بأول", null, null));
            } else {
                parent.addView(Ui.empty(this, "الأرقام مش متاحة", "بتظهر بعد ما الماتش يبدأ", null, null));
            }
            meetingsBlock(parent);
            return;
        }
        for (String[] s : detail.stats) {
            LinearLayout row = Ui.col(this);
            row.setPadding(T.dp(this, 12), T.dp(this, 10), T.dp(this, 12), T.dp(this, 10));
            row.setBackground(T.round(T.CARD, 16, this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = T.dp(this, 6);
            row.setLayoutParams(lp);
            LinearLayout line = Ui.row(this);
            line.addView(Ui.text(this, s[1], 12f, T.INK, T.W_BOLD));
            line.addView(Ui.flex(this));
            line.addView(Ui.text(this, s[0], 11.5f, T.INK_MUTE, T.W_MED));
            line.addView(Ui.flex(this));
            line.addView(Ui.text(this, s[2], 12f, T.INK, T.W_BOLD));
            row.addView(line);

            // two-sided bar: the same two numbers the line above shows, drawn so the gap is visible
            double hv = num(s[1]), av = num(s[2]);
            double total = hv + av;
            LinearLayout bar = Ui.row(this);
            bar.setPadding(0, T.dp(this, 8), 0, 0);
            float hShare = total <= 0 ? 0.5f : (float) (hv / total);
            View left = new View(this);
            left.setBackground(T.round(T.GOLD, 4, this));
            View right = new View(this);
            right.setBackground(T.round(T.GOLD_DEEP, 4, this));
            right.setAlpha(0.35f);
            bar.addView(left, new LinearLayout.LayoutParams(0, T.dp(this, 6), hShare));
            bar.addView(Ui.hspace(this, 3));
            bar.addView(right, new LinearLayout.LayoutParams(0, T.dp(this, 6), 1f - hShare));
            row.addView(bar);
            parent.addView(row);
        }
        meetingsBlock(parent);
    }

    /** The two clubs' earlier meetings, straight from the same page the coaches come from. */
    private void meetingsBlock(LinearLayout parent) {
        if (extra == null || extra.meetings == null || extra.meetings.isEmpty()) return;
        LinearLayout card = Ui.col(this);
        card.setPadding(T.dp(this, 14), T.dp(this, 12), T.dp(this, 14), T.dp(this, 8));
        card.setBackground(T.round(T.CARD, 18, this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = T.dp(this, 8);
        card.setLayoutParams(lp);
        card.addView(Ui.text(this, "أبرز مواجهات الفريقين", 13.5f, T.INK, T.W_BOLD));
        card.addView(Ui.space(this, 4));
        for (Api.Meeting mt : extra.meetings) {
            LinearLayout row = Ui.row(this);
            row.setPadding(0, T.dp(this, 7), 0, T.dp(this, 7));
            row.addView(Crests.view(this, mt.home, slugFor(mt.home), colorFor(mt.home), 20));
            TextView hn = Ui.text(this, mt.home, 11.5f, T.INK, T.W_MED);
            hn.setSingleLine(true);
            hn.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(hn, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            String score = mt.hs >= 0 && mt.as >= 0 ? mt.hs + " - " + mt.as : "—";
            TextView sc = Ui.text(this, score, 13f, T.GOLD_DEEP, T.W_BLACK);
            sc.setPadding(T.dp(this, 8), 0, T.dp(this, 8), 0);
            row.addView(sc);
            TextView an = Ui.text(this, mt.away, 11.5f, T.INK, T.W_MED);
            an.setSingleLine(true);
            an.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(an, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(Crests.view(this, mt.away, slugFor(mt.away), colorFor(mt.away), 20));
            card.addView(row);
            if (mt.comp != null && mt.comp.length() > 0) {
                TextView cp = Ui.text(this, mt.comp, 9.5f, T.INK_MUTE, T.W_REG);
                cp.setGravity(Gravity.CENTER);
                card.addView(cp);
            }
        }
        parent.addView(card);
    }

    /** The two clubs on this page have their own crest and colour; anything else falls back to initials. */
    private String slugFor(String team) {
        if (detail == null) return null;
        Api.Match m = detail.m;
        if (Api.foldName(team).equals(Api.foldName(m.home))) return m.homeSlug;
        if (Api.foldName(team).equals(Api.foldName(m.away))) return m.awaySlug;
        return null;
    }

    private String colorFor(String team) {
        if (detail == null) return null;
        Api.Match m = detail.m;
        if (Api.foldName(team).equals(Api.foldName(m.home))) return m.homeColor;
        if (Api.foldName(team).equals(Api.foldName(m.away))) return m.awayColor;
        return null;
    }

    private static double num(String v) {
        if (v == null) return 0;
        try {
            return Double.parseDouble(v.trim().replace("%", "").replace("٪", ""));
        } catch (Exception e) {
            return 0;
        }
    }

    private void infoTab(LinearLayout parent) {
        addInfo(parent, "الملعب", detail.venue);
        addInfo(parent, "الحكم", detail.referee);
        addInfo(parent, "الجولة", detail.m.round);
        addInfo(parent, "القناة الناقلة", detail.tv);
        if (detail.attendance != null && detail.attendance.length() > 0)
            addInfo(parent, "الحضور", detail.attendance);
        addInfo(parent, "البطولة", detail.m.compName);
        addTwoTeamTable(parent);
    }

    /** The two clubs' places in their own league: same numbers as the table screen, only the two rows. */
    private void addTwoTeamTable(final LinearLayout parent) {
        final Api.Match m = detail.m;
        if (m == null || m.compId <= 0) return;
        Bg.run(() -> {
            Api.Table t = null;
            try {
                t = Api.table(m.compId, false);
            } catch (Exception e) {
                android.util.Log.w("Kora", "match table failed: " + e);
            }
            if (t == null || t.rows == null || t.rows.isEmpty()) return;
            Api.Row home = null, away = null;
            for (Api.Row r : t.rows) {
                if (r.teamId != 0 && r.teamId == m.homeId) home = r;
                if (r.teamId != 0 && r.teamId == m.awayId) away = r;
            }
            if (home == null) for (Api.Row r : t.rows) if (Api.foldName(r.team).equals(Api.foldName(m.home))) home = r;
            if (away == null) for (Api.Row r : t.rows) if (Api.foldName(r.team).equals(Api.foldName(m.away))) away = r;
            if (home == null && away == null) return;
            final Api.Row h = home, a = away;
            Bg.ui(() -> {
                LinearLayout card = Ui.col(this);
                card.setPadding(T.dp(this, 14), T.dp(this, 12), T.dp(this, 14), T.dp(this, 10));
                card.setBackground(T.round(T.CARD, 18, this));
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                lp.topMargin = T.dp(this, 6);
                card.setLayoutParams(lp);
                card.addView(Ui.text(this, "ترتيب الفريقين", 13.5f, T.INK, T.W_BOLD));
                card.addView(Ui.space(this, 6));
                if (h != null) card.addView(tableRow(h));
                if (a != null) card.addView(tableRow(a));
                parent.addView(card);
            });
        });
    }

    private View tableRow(Api.Row r) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, T.dp(this, 6), 0, T.dp(this, 6));
        TextView pos = Ui.text(this, String.valueOf(r.pos), 12f, T.INK_DIM, T.W_BOLD);
        pos.setLayoutParams(new LinearLayout.LayoutParams(T.dp(this, 28), ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(pos);
        row.addView(Crests.view(this, r.team, r.slug, r.color, 20));
        row.addView(Ui.hspace(this, 6));
        row.addView(Ui.text(this, r.team, 12.5f, T.INK, T.W_MED), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.text(this, r.played + " لعب", 10.5f, T.INK_MUTE, T.W_REG));
        row.addView(Ui.hspace(this, 10));
        row.addView(Ui.text(this, r.points + " نقطة", 11.5f, T.GOLD_DEEP, T.W_BOLD));
        return row;
    }

    /** Adds the row only when the source actually gave a value; an empty field is left out, not filled with a stand-in. */
    private void addInfo(android.widget.LinearLayout parent, String label, String value) {
        if (value == null || value.trim().length() == 0) return;
        String v = value.trim();
        // some feeds send the round name as "الجولة", which would print the label twice
        if (Api.foldName(v).equals(Api.foldName(label))) return;
        parent.addView(infoRow(label, v));
    }

    private View infoRow(String label, String value) {
        LinearLayout row = Ui.row(this);
        row.setPadding(T.dp(this, 14), T.dp(this, 12), T.dp(this, 14), T.dp(this, 12));
        row.setBackground(T.round(T.CARD, 16, this));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = T.dp(this, 6);
        row.setLayoutParams(lp);
        row.addView(Ui.text(this, label, 12f, T.INK_MUTE, T.W_MED));
        row.addView(Ui.flex(this));
        row.addView(Ui.text(this, value == null || value.length() == 0 ? "مش متاح" : value, 12.5f, T.INK, T.W_BOLD));
        return row;
    }
}
