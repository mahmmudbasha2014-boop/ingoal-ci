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
    private FrameLayout drawerWrap;
    private View drawerPanel;
    private TextView lastSync;
    private View toast;

    private HomeView home;
    private MatchesView matches;
    private TableView table;
    private TransfersView transfers;
    private MyTeamView myTeam;

    private int tab = TAB_HOME;

    private static final String[] LABELS = {"الرئيسية", "المباريات", "الترتيب", "الانتقالات", "فريقي"};
    private static final int[] ICONS = {R.drawable.ic_home, R.drawable.ic_matches, R.drawable.ic_table,
            R.drawable.ic_transfer, R.drawable.ic_star};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init(this);
        if (getIntent() != null && getIntent().getBooleanExtra("bogus", false)) {
            Net.hostOverride = "kora-offline-test.invalid";
        }
        Crests.init(this);
        getWindow().setStatusBarColor(0xFF2A1745);
        getWindow().setNavigationBarColor(T.PAGE);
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
        root.setBackgroundColor(T.PAGE);

        FrameLayout outer = new FrameLayout(this);

        root.addView(topBar(), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        content = new FrameLayout(this);
        content.setBackgroundColor(T.PAGE);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        content.setLayoutParams(clp);
        root.addView(content);

        outer.addView(root, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        outer.addView(buildDrawer(), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return outer;
    }

    private View topBar() {
        LinearLayout bar = Ui.col(this);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF2E1A4E, 0xFF22123A});
        bar.setBackground(g);
        bar.setPadding(0, Ui.statusBarHeight(this) + T.dp(this, 6), 0, T.dp(this, 8));

        LinearLayout line = Ui.row(this);
        line.setGravity(Gravity.CENTER_VERTICAL);
        line.setPadding(T.dp(this, 10), 0, T.dp(this, 10), 0);

        final FrameLayout menu = Ui.iconButton(this, R.drawable.ic_menu, 40, this::openDrawer);
        line.addView(menu);
        line.addView(Ui.flex(this));

        LinearLayout mark = Ui.col(this);
        mark.setGravity(Gravity.CENTER);
        SpannableString word = new SpannableString("IN GOAL");
        word.setSpan(new ForegroundColorSpan(T.GOLD), 3, 7, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView logo = Ui.text(this, "", 20f, T.TEXT, T.W_BLACK);
        logo.setText(word);
        logo.setLetterSpacing(0.06f);
        logo.setGravity(Gravity.CENTER);
        mark.addView(logo);
        TextView sub = Ui.text(this, "أخبار الكورة · مصر والعالم", 10f, T.TEXT_MUTE, T.W_REG);
        sub.setGravity(Gravity.CENTER);
        mark.addView(sub);
        line.addView(mark);
        line.addView(Ui.flex(this));

        final FrameLayout refresh = Ui.iconButton(this, R.drawable.ic_refresh, 40, null);
        refresh.setOnClickListener(v -> {
            v.animate().rotationBy(360f).setDuration(600).start();
            refreshAll(true);
        });
        line.addView(refresh);
        line.addView(Ui.hspace(this, 4));
        line.addView(Ui.iconButton(this, R.drawable.ic_search, 40, () ->
                startActivity(new Intent(this, SearchActivity.class))));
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

    private View buildDrawer() {
        drawerWrap = new FrameLayout(this);
        drawerWrap.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        drawerWrap.setVisibility(View.GONE);

        View scrim = new View(this);
        scrim.setBackgroundColor(0xE6000000);
        scrim.setOnClickListener(v -> closeDrawer());
        drawerWrap.addView(scrim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        final LinearLayout panel = Ui.col(this);
        panel.setBackgroundColor(0xFF17101F);
        panel.setPadding(0, 0, 0, T.dp(this, 16));
        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT);
        plp.gravity = Gravity.RIGHT;
        drawerWrap.addView(panel, plp);
        drawerPanel = panel;

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(T.dp(this, 14), Ui.statusBarHeight(this) + T.dp(this, 10), T.dp(this, 14), T.dp(this, 10));
        head.addView(Ui.iconButton(this, R.drawable.ic_close, 38, this::closeDrawer));
        head.addView(Ui.flex(this));
        TextView logo = Ui.text(this, "IN GOAL", 18f, T.TEXT, T.W_BLACK);
        logo.setLetterSpacing(0.06f);
        head.addView(logo);
        panel.addView(head);

        panel.addView(drawerLabel("اكتشف الجديد"));
        LinearLayout quick = Ui.row(this);
        quick.setPadding(T.dp(this, 12), 0, T.dp(this, 12), T.dp(this, 6));
        quick.setGravity(Gravity.CENTER_VERTICAL);
        int[] qIcons = {R.drawable.ic_search, R.drawable.ic_table, R.drawable.ic_transfer, R.drawable.ic_star, R.drawable.ic_info};
        String[] qLabels = {"بحث", "الترتيب", "الانتقالات", "فريقي", "تشخيص"};
        Runnable[] qActions = {
                () -> startActivity(new Intent(this, SearchActivity.class)),
                () -> select(TAB_TABLE, true),
                () -> select(TAB_TRANSFERS, true),
                () -> select(TAB_TEAM, true),
                () -> startActivity(new Intent(this, DiagnosticsActivity.class))};
        for (int i = 0; i < qIcons.length; i++) {
            final Runnable run = qActions[i];
            LinearLayout tile = Ui.col(this);
            tile.setGravity(Gravity.CENTER);
            tile.setBackground(T.round(0xFF221830, 14, this));
            ImageView ic = Ui.icon(this, qIcons[i], T.GOLD, 20, 0);
            tile.addView(ic, new LinearLayout.LayoutParams(T.dp(this, 20), T.dp(this, 20)));
            tile.addView(Ui.space(this, 5));
            tile.addView(Ui.text(this, qLabels[i], 9.5f, T.TEXT_DIM, T.W_REG));
            tile.setOnClickListener(v -> run.run());
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, T.dp(this, 62), 1f);
            tlp.setMargins(T.dp(this, 3), 0, T.dp(this, 3), 0);
            quick.addView(tile, tlp);
        }
        panel.addView(quick);

        panel.addView(drawerLabel("محتوى إخباري"));
        int[] icons = {R.drawable.ic_home, R.drawable.ic_matches, R.drawable.ic_table,
                R.drawable.ic_transfer, R.drawable.ic_star, R.drawable.ic_search};
        String[] labels = {"الرئيسية", "المباريات", "الترتيب", "الانتقالات", "فريقي", "بحث"};
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            final boolean isTab = i < 5;
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(T.dp(this, 18), T.dp(this, 12), T.dp(this, 18), T.dp(this, 12));
            row.addView(Ui.icon(this, icons[i], T.TEXT_DIM, 18, 0), new LinearLayout.LayoutParams(T.dp(this, 18), T.dp(this, 18)));
            row.addView(Ui.hspace(this, 12));
            row.addView(Ui.text(this, labels[i], 13f, T.TEXT, T.W_REG));
            row.addView(Ui.flex(this));
            row.setOnClickListener(v -> {
                closeDrawer();
                if (isTab) select(idx, true);
                else startActivity(new Intent(this, SearchActivity.class));
            });
            panel.addView(row);
            View hair = new View(this);
            hair.setBackgroundColor(0xFF241A33);
            panel.addView(hair, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, T.dp(this, 0.6f))));
        }

        panel.addView(Ui.flex(this));
        TextView about = Ui.text(this, "الشعارات ملك أنديتها · المصادر في ملف LICENSES", 9.5f, T.TEXT_MUTE, T.W_REG);
        about.setPadding(T.dp(this, 18), T.dp(this, 10), T.dp(this, 18), T.dp(this, 4));
        panel.addView(about);
        panel.post(() -> {
            panel.getLayoutParams().width = Math.min(T.dp(this, 300), (int) (getResources().getDisplayMetrics().widthPixels * 0.86f));
            panel.requestLayout();
        });
        return drawerWrap;
    }

    private View drawerLabel(String text) {
        TextView t = Ui.text(this, text, 11f, T.TEXT_MUTE, T.W_REG);
        t.setPadding(T.dp(this, 18), T.dp(this, 14), T.dp(this, 18), T.dp(this, 8));
        return t;
    }

    public void openDrawer() {
        if (drawerWrap == null || drawerPanel == null) return;
        drawerWrap.setVisibility(View.VISIBLE);
        drawerPanel.post(() -> {
            drawerPanel.setTranslationX(drawerPanel.getWidth());
            drawerPanel.animate().translationX(0f).setDuration(220).start();
        });
    }

    public void closeDrawer() {
        if (drawerWrap == null || drawerPanel == null) return;
        drawerPanel.animate().translationX(drawerPanel.getWidth()).setDuration(180)
                .withEndAction(() -> drawerWrap.setVisibility(View.GONE)).start();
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
        // the previous toast may already have removed itself, which leaves its parent null;
        // casting null to ViewGroup and calling removeView on it crashed the app on the second refresh
        if (toast != null) {
            android.view.ViewParent parent = toast.getParent();
            if (parent instanceof ViewGroup) ((ViewGroup) parent).removeView(toast);
            toast = null;
        }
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
            android.view.ViewParent parent = t.getParent();
            if (parent instanceof ViewGroup) ((ViewGroup) parent).removeView(t);
            if (toast == t) toast = null;
        }).start(), 1600);
    }

    public void openMatch(long id) {
        Intent i = new Intent(this, MatchActivity.class);
        i.putExtra("gameId", id);
        startActivity(i);
    }

    /** Opens the tables tab on a specific competition (used by the followed-leagues list). */
    public void openMatchesForComp(String compName) {
        select(TAB_MATCHES, true);
        if (matches != null && compName != null) matches.focusComp(compName);
    }

    public void openTable(int compId) {
        select(TAB_TABLE, true);
        if (table != null) table.setComp(compId);
    }

    public void openTeam(String name, String slug, String color, int id) {
        Intent i = new Intent(this, TeamActivity.class);
        i.putExtra("name", name);
        i.putExtra("slug", slug);
        i.putExtra("color", color);
        i.putExtra("id", id);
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
            openTeam(u.getQueryParameter("name"), u.getQueryParameter("slug"), u.getQueryParameter("color"), 0);
        } else if ("menu".equals(to)) {
            openDrawer();
        } else if ("diag".equals(to)) {
            startActivity(new Intent(this, DiagnosticsActivity.class));
        } else if ("search".equals(to)) {
            startActivity(new Intent(this, SearchActivity.class));
        } else if ("article".equals(to)) {
            Intent a = new Intent(this, ArticleActivity.class);
            a.putExtra("url", u.getQueryParameter("url"));
            a.putExtra("title", u.getQueryParameter("title"));
            a.putExtra("source", u.getQueryParameter("source"));
            try {
                a.putExtra("section", Integer.parseInt(u.getQueryParameter("section")));
            } catch (Exception ignored) {
            }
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
