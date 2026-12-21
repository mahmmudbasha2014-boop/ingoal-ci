package app.mahmoud.kora;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** The shell: brand bar, five sections, one refresh path. */
public class MainActivity extends Activity {

    public static final int TAB_HOME = 0, TAB_MATCHES = 1, TAB_TABLE = 2, TAB_TRANSFERS = 3, TAB_TEAM = 4;

    private FrameLayout content;
    private LinearLayout nav;
    private View[] navItems = new View[5];
    private View[] navIcons = new View[5];
    private TextView[] navLabels = new TextView[5];
    private TextView lastSync;
    private View indicator;
    private View toast;

    private HomeView home;
    private MatchesView matches;
    private TableView table;
    private TransfersView transfers;
    private MyTeamView myTeam;

    private int tab = TAB_HOME;
    private int indicatorWidth;

    private static final String[] LABELS = {"الرئيسية", "المباريات", "الترتيب", "الانتقالات", "فريقي"};
    private static final int[] ICONS = {R.drawable.ic_home, R.drawable.ic_matches, R.drawable.ic_table,
            R.drawable.ic_transfer, R.drawable.ic_star};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init(this);
        Crests.init(this);
        getWindow().setStatusBarColor(T.BG);
        getWindow().setNavigationBarColor(T.BG2);
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            getWindow().getDecorView().setSystemUiVisibility(0);
        }
        View shell = build();
        shell.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        setContentView(shell);
        select(getIntent().getIntExtra("tab", TAB_HOME), false);
        if (Store.alerts(this)) Alerts.schedule(this);
        handleDeepLink(getIntent());
    }

    private View build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(T.BG);

        // backdrop wash behind the header
        FrameLayout outer = new FrameLayout(this);
        View wash = new View(this);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF2A1846, 0xFF170E27, T.BG});
        wash.setBackground(g);
        outer.addView(wash, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, T.dp(this, 260)));

        root.addView(topBar(), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        content = new FrameLayout(this);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        content.setLayoutParams(clp);
        root.addView(content);

        root.addView(bottomNav(), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, T.dp(this, 64)));

        outer.addView(root, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return outer;
    }

    private View topBar() {
        LinearLayout bar = Ui.col(this);
        bar.setPadding(0, Ui.statusBarHeight(this) + T.dp(this, 6), 0, T.dp(this, 4));

        LinearLayout line = Ui.row(this);
        line.setPadding(T.dp(this, 18), 0, T.dp(this, 14), 0);

        LinearLayout mark = Ui.col(this);
        SpannableString word = new SpannableString("IN GOAL");
        word.setSpan(new ForegroundColorSpan(T.GOLD), 3, 7, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView logo = Ui.text(this, "", 21f, T.TEXT, T.W_BLACK);
        logo.setText(word);
        logo.setLetterSpacing(0.06f);
        mark.addView(logo);
        TextView sub = Ui.text(this, "أخبار الكورة · مصر والعالم", 11f, T.TEXT_MUTE, T.W_MED);
        mark.addView(sub);
        line.addView(mark);

        line.addView(Ui.flex(this));

        FrameLayout search = Ui.iconButton(this, R.drawable.ic_search, 38, () ->
                startActivity(new Intent(this, SearchActivity.class)));
        line.addView(search);
        line.addView(Ui.hspace(this, 8));
        final FrameLayout refresh = Ui.iconButton(this, R.drawable.ic_refresh, 38, null);
        refresh.setOnClickListener(v -> {
            v.animate().rotationBy(360f).setDuration(600).start();
            refreshAll(true);
        });
        line.addView(refresh);
        bar.addView(line);

        LinearLayout meta = Ui.row(this);
        meta.setPadding(T.dp(this, 18), T.dp(this, 8), T.dp(this, 18), T.dp(this, 6));
        TextView date = Ui.text(this, Ui2.todayLine(), 11.5f, T.TEXT_DIM, T.W_MED);
        meta.addView(date);
        meta.addView(Ui.hspace(this, 10));
        View dot = Ui.dot(this, T.GOLD);
        meta.addView(dot);
        meta.addView(Ui.hspace(this, 6));
        lastSync = Ui.text(this, Store.lastSyncText(this), 11.5f, T.TEXT_MUTE, T.W_REG);
        meta.addView(lastSync);
        bar.addView(meta);
        return bar;
    }

    private View bottomNav() {
        FrameLayout wrap = new FrameLayout(this);
        wrap.setBackgroundColor(T.BG2);

        View hair = new View(this);
        hair.setBackgroundColor(T.STROKE);
        wrap.addView(hair, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, T.dp(this, 0.7f))));

        nav = Ui.row(this);
        nav.setPadding(T.dp(this, 6), 0, T.dp(this, 6), 0);
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            LinearLayout item = Ui.col(this);
            item.setGravity(Gravity.CENTER);
            item.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
            ImageView icon = Ui.icon(this, ICONS[i], T.TEXT_MUTE, 22, 0);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(T.dp(this, 22), T.dp(this, 22));
            item.addView(icon, ilp);
            item.addView(Ui.space(this, 3));
            TextView label = Ui.text(this, LABELS[i], 10.5f, T.TEXT_MUTE, T.W_MED);
            item.addView(label);
            item.setOnClickListener(v -> select(idx, true));
            nav.addView(item);
            navItems[i] = item;
            navIcons[i] = icon;
            navLabels[i] = label;
        }
        FrameLayout.LayoutParams nlp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        nlp.topMargin = T.dp(this, 1);
        wrap.addView(nav, nlp);

        indicator = new View(this);
        indicator.setBackground(T.round(T.GOLD, 2, this));
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(T.dp(this, 26), T.dp(this, 3));
        ilp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        wrap.addView(indicator, ilp);
        wrap.post(() -> {
            indicatorWidth = wrap.getWidth() / 5;
            moveIndicator(tab, false);
        });
        return wrap;
    }

    private void moveIndicator(int index, boolean animate) {
        if (indicator == null || nav == null || nav.getWidth() == 0) return;
        float itemW = nav.getWidth() / 5f;
        float x = itemW * index + (itemW - T.dp(this, 26)) / 2f;
        // RTL: index 0 sits at the right edge
        x = nav.getWidth() - x - T.dp(this, 26);
        if (animate) indicator.animate().translationX(x).setDuration(220).start();
        else indicator.setTranslationX(x);
    }

    public void select(int index, boolean animate) {
        tab = index;
        content.removeAllViews();
        View v;
        switch (index) {
            case TAB_MATCHES:
                if (matches == null) matches = new MatchesView(this);
                v = matches.root();
                break;
            case TAB_TABLE:
                if (table == null) table = new TableView(this);
                v = table.root();
                break;
            case TAB_TRANSFERS:
                if (transfers == null) transfers = new TransfersView(this);
                v = transfers.root();
                break;
            case TAB_TEAM:
                if (myTeam == null) myTeam = new MyTeamView(this);
                v = myTeam.root();
                break;
            default:
                if (home == null) home = new HomeView(this);
                v = home.root();
        }
        content.addView(v, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (animate) {
            v.setAlpha(0f);
            v.setTranslationY(T.dpf(this, 10));
            v.animate().alpha(1f).translationY(0f).setDuration(200).start();
        }
        for (int i = 0; i < 5; i++) {
            boolean on = i == index;
            ((ImageView) navIcons[i]).setColorFilter(on ? T.GOLD : T.TEXT_MUTE);
            navLabels[i].setTextColor(on ? T.GOLD : T.TEXT_MUTE);
            navLabels[i].setTypeface(T.font(this, on ? T.W_BOLD : T.W_MED));
        }
        moveIndicator(index, animate);
        refreshSection(index, false);
    }

    private void refreshSection(int index, boolean force) {
        switch (index) {
            case TAB_MATCHES:
                if (matches != null) matches.refresh(force);
                break;
            case TAB_TABLE:
                if (table != null) table.refresh(force);
                break;
            case TAB_TRANSFERS:
                if (transfers != null) transfers.refresh(force);
                break;
            case TAB_TEAM:
                if (myTeam != null) myTeam.refresh(force);
                break;
            default:
                if (home != null) home.refresh(force);
        }
    }

    public void refreshAll(boolean force) {
        refreshSection(tab, force);
        if (tab == TAB_HOME) {
            if (matches != null) matches.refresh(force);
        }
        Bg.ui(() -> {
            lastSync.setText(Store.lastSyncText(this));
            showToast(force ? "اتحدث" : Store.lastSyncText(this));
        }, force ? 900 : 0);
    }

    public void showToast(String msg) {
        if (toast != null) ((ViewGroup) toast.getParent()).removeView(toast);
        TextView t = Ui.text(this, msg, 12.5f, T.BG, T.W_BOLD);
        t.setBackground(T.round(T.GOLD, 14, this));
        t.setPadding(T.dp(this, 16), T.dp(this, 8), T.dp(this, 16), T.dp(this, 8));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lp.bottomMargin = T.dp(this, 84);
        toast = t;
        ((ViewGroup) getWindow().getDecorView()).addView(t, lp);
        t.setAlpha(0f);
        t.animate().alpha(1f).setDuration(160).start();
        Bg.ui(() -> t.animate().alpha(0f).setDuration(300).withEndAction(() -> {
            ViewGroup p = (ViewGroup) t.getParent();
            if (p != null) p.removeView(t);
        }).start(), 1600);
    }

    public void openMatch(long id) {
        Intent i = new Intent(this, MatchActivity.class);
        i.putExtra("gameId", id);
        startActivity(i);
    }

    public void openTeam(String name, String slug, String color) {
        Intent i = new Intent(this, TeamActivity.class);
        i.putExtra("name", name);
        i.putExtra("slug", slug);
        i.putExtra("color", color);
        startActivity(i);
    }

    public void setLastSync() {
        if (lastSync != null) lastSync.setText(Store.lastSyncText(this));
    }

    /** ingoal://open?to=match&id=… · ?to=team&name=… · ?to=search · ?to=article&url=… */
    private void handleDeepLink(Intent intent) {
        if (intent == null || intent.getData() == null) return;
        android.net.Uri u = intent.getData();
        String to = u.getQueryParameter("to");
        if (to == null) return;
        if ("match".equals(to)) {
            try {
                openMatch(Long.parseLong(u.getQueryParameter("id")));
            } catch (Exception ignored) {
            }
        } else if ("team".equals(to)) {
            openTeam(u.getQueryParameter("name"), u.getQueryParameter("slug"), u.getQueryParameter("color"));
        } else if ("diag".equals(to)) {
            startActivity(new Intent(this, DiagnosticsActivity.class));
        } else if ("search".equals(to)) {
            startActivity(new Intent(this, SearchActivity.class));
        } else if ("article".equals(to)) {
            Intent a = new Intent(this, ArticleActivity.class);
            a.putExtra("url", u.getQueryParameter("url"));
            a.putExtra("title", u.getQueryParameter("title"));
            a.putExtra("source", u.getQueryParameter("source"));
            startActivity(a);
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleDeepLink(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (lastSync != null) lastSync.setText(Store.lastSyncText(this));
        if (tab == TAB_TEAM && myTeam != null) myTeam.refresh(false);
    }
}
