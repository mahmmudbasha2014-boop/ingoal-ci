package app.mahmoud.kora;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** One team: its next matches, its last results, and a star to follow it. */
public class TeamActivity extends Activity {

    private String name = "", slug = "", color = "#6B3FA0";
    private int teamId;
    private LinearLayout body;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init(this);
        Crests.init(this);
        name = getIntent().getStringExtra("name");
        slug = getIntent().getStringExtra("slug");
        color = getIntent().getStringExtra("color");
        teamId = getIntent().getIntExtra("id", 0);
        if (name == null || name.trim().length() == 0) {
            finish();
            return;
        }
        if (slug == null) slug = "";
        if (color == null) color = "#6B3FA0";
        getWindow().setStatusBarColor(T.BG);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(T.BG);
        root.addView(header());
        ScrollView scroll = Ui.scroll(this);
        body = Ui.col(this);
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
        setContentView(root);
        render(new ArrayList<>());
        load();
    }

    private View header() {
        LinearLayout bar = Ui.row(this);
        bar.setPadding(T.dp(this, 12), Ui.statusBarHeight(this) + T.dp(this, 8), T.dp(this, 12), T.dp(this, 8));
        bar.addView(Ui.iconButton(this, R.drawable.ic_back, 38, this::finish));
        TextView t = Ui.text(this, name, 14f, T.TEXT, T.W_BOLD);
        t.setGravity(Gravity.CENTER);
        bar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return bar;
    }

    private void load() {
        Bg.run(() -> {
            final List<Api.Match> all = new ArrayList<>();
            for (int d = -4; d <= 5; d++) {
                try {
                    all.addAll(Api.matches(d, false));
                } catch (Exception ignored) {
                }
            }
            final List<Api.Match> mine = new ArrayList<>();
            for (Api.Match m : all) if (Api.isSide(m, name, slug, teamId)) mine.add(m);
            Bg.ui(() -> render(mine));
        });
    }

    private void render(List<Api.Match> mine) {
        body.removeAllViews();
        LinearLayout head = Ui.col(this);
        head.setGravity(Gravity.CENTER);
        head.setPadding(T.dp(this, 16), T.dp(this, 10), T.dp(this, 16), T.dp(this, 18));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{T.withAlpha(parse(color), 0.55f), T.BG});
        head.setBackground(bg);
        head.addView(Crests.view(this, name, slug, color, 76));
        head.addView(Ui.space(this, 10));
        head.addView(Ui.text(this, name, 19f, T.TEXT, T.W_BLACK));
        head.addView(Ui.space(this, 10));
        if (teamId > 0) Store.pinFavouriteId(this, name, teamId);
        final boolean fav = Store.isFavourite(this, name, teamId);
        TextView star = Ui.text(this, fav ? "★ في المتابعة" : "☆ تابع الفريق", 12f, fav ? T.BG : T.GOLD, T.W_BOLD);
        star.setPadding(T.dp(this, 16), T.dp(this, 8), T.dp(this, 16), T.dp(this, 8));
        star.setBackground(fav ? T.pressableGradient(T.GOLD, T.GOLD_DEEP, 14, this)
                : T.pressable(T.round(0x22F5C451, 14, this), 0x22FFFFFF));
        star.setOnClickListener(v -> {
            if (Store.isFavourite(this, name, teamId)) Store.removeFavourite(this, name, teamId);
            else Store.addFavourite(this, name, slug, color, teamId);
            render(mine);
        });
        head.addView(star);
        body.addView(head);

        List<Api.Match> upcoming = new ArrayList<>();
        List<Api.Match> past = new ArrayList<>();
        for (Api.Match m : mine) {
            if (m.finished) past.add(m);
            else upcoming.add(m);
        }
        body.addView(Ui.sectionHeader(this, "الماتشات الجاية", null));
        if (upcoming.isEmpty()) body.addView(Ui.empty(this, "مفيش ماتشات قريبة", "الجدول بيتحدث أول ما البطولة تحدد المواعيد", null, null));
        else for (Api.Match m : upcoming) body.addView(row(m));

        body.addView(Ui.sectionHeader(this, "آخر النتائج", null));
        if (past.isEmpty()) body.addView(Ui.empty(this, "مفيش نتائج قريبة", null, null, null));
        else for (Api.Match m : past) body.addView(row(m));
        body.addView(Ui.space(this, 24));
        Ui.enterAll(body, 30);
    }

    private int parse(String hex) {
        try {
            return android.graphics.Color.parseColor(hex);
        } catch (Exception e) {
            return T.PURPLE;
        }
    }

    private View row(final Api.Match m) {
        LinearLayout row = Ui.row(this);
        row.setPadding(T.dp(this, 14), T.dp(this, 12), T.dp(this, 14), T.dp(this, 12));
        row.setBackground(T.pressable(T.round(T.SURFACE, T.R_MD, T.STROKE, 1, this), 0x22FFFFFF));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(T.dp(this, 16), 0, T.dp(this, 16), T.dp(this, 8));
        row.setLayoutParams(lp);
        row.setOnClickListener(v -> {
            android.content.Intent i = new android.content.Intent(this, MatchActivity.class);
            i.putExtra("gameId", m.id);
            startActivity(i);
        });

        LinearLayout left = Ui.col(this);
        left.addView(Ui.text(this, Ui2.dateShort(m.kickoff), 11f, T.TEXT_MUTE, T.W_REG));
        left.addView(Ui.text(this, m.compName, 10f, T.TEXT_MUTE, T.W_REG));
        row.addView(left);

        row.addView(Ui.hspace(this, 10));
        LinearLayout mid = Ui.col(this);
        mid.addView(Ui.text(this, m.home + " × " + m.away, 12.5f, T.TEXT, T.W_MED));
        mid.addView(Ui.text(this, Ui2.statusLine(m), 10.5f, m.live ? T.LIVE : T.TEXT_MUTE, T.W_REG));
        row.addView(mid, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Ui.text(this, m.hasScore() ? m.hs + " - " + m.as : Ui2.clock(m.kickoff), 13f, m.live ? T.GOLD : T.TEXT, T.W_BOLD));
        return row;
    }
}
