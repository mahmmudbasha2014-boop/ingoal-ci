package app.mahmoud.kora;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** Home: the match that matters, what is live now, and the news that just landed. */
public class HomeView {

    private final MainActivity act;
    private final ScrollView scroll;
    private final LinearLayout body;
    private final LinearLayout matchesHolder;
    private final FrameLayout heroHolder;
    private final LinearLayout liveHolder;
    private final LinearLayout sliderHolder;
    private final LinearLayout gridHolder;
    private final LinearLayout teamsHolder;
    private final LinearLayout newsHolder;
    private final LinearLayout newsListHolder;
    private final LinearLayout videosHolder;
    private final TextView updated;
    private final java.util.Map<Integer, List<Api.Match>> dayCache = new java.util.HashMap<>();
    private int dayOffset = 0;
    private boolean savedMatches = false;
    private String savedLabel = "";
    private int fSection = 0, fRange = 0;

    private List<Api.Match> today = new ArrayList<>();
    private List<Api.News> news = new ArrayList<>();
    private long loadedAt;
    private boolean loading;
    private final Handler ticker = new Handler(Looper.getMainLooper());
    private TextView countdownView;
    private TextView cdH, cdM, cdS;
    private long heroKickoff;

    public HomeView(MainActivity act) {
        this.act = act;
        Context c = act;
        body = Ui.col(c);
        scroll = Ui.scroll(c);
        scroll.addView(body);

        matchesHolder = Ui.col(c);
        body.addView(matchesHolder);

        heroHolder = new FrameLayout(c);
        body.addView(heroHolder);

        liveHolder = Ui.col(c);
        body.addView(liveHolder);

        sliderHolder = Ui.col(c);
        body.addView(sliderHolder);

        // the spec's 2x2 news grid sits under the slider: the user's slider request and the reference
        // are not in conflict once the grid is the block below it instead of a replacement
        gridHolder = Ui.col(c);
        body.addView(gridHolder);

        teamsHolder = Ui.col(c);
        body.addView(teamsHolder);

        newsHolder = Ui.col(c);
        body.addView(newsHolder);

        newsListHolder = Ui.col(c);

        videosHolder = Ui.col(c);
        body.addView(videosHolder);

        updated = Ui.text(c, "", 11f, T.INK_MUTE, T.W_REG);
        LinearLayout foot = Ui.col(c);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(0, T.dp(c, 18), 0, T.dp(c, 28));
        foot.addView(updated);
        body.addView(foot);

        showSkeleton();
    }

    public View root() {
        return scroll;
    }

    private void showSkeleton() {
        Context c = act;
        heroHolder.removeAllViews();
        LinearLayout s = Ui.col(c);
        s.setPadding(T.dp(c, 16), T.dp(c, 10), T.dp(c, 16), T.dp(c, 10));
        s.addView(Ui.skeleton(c, 150, T.R_LG));
        heroHolder.addView(s);

        liveHolder.removeAllViews();
        sliderHolder.removeAllViews();
        gridHolder.removeAllViews();
        newsHolder.removeAllViews();
        videosHolder.removeAllViews();
        LinearLayout list = Ui.col(c);
        list.setPadding(T.dp(c, 16), T.dp(c, 12), T.dp(c, 16), 0);
        for (int i = 0; i < 4; i++) {
            list.addView(Ui.skeleton(c, 74, T.R_MD));
            list.addView(Ui.space(c, 10));
        }
        newsHolder.addView(list);
    }

    public void refresh(boolean force) {
        if (loading) return;
        if (!force && System.currentTimeMillis() - loadedAt < 90_000L && !today.isEmpty()) return;
        loading = true;
        Bg.run(() -> {
            List<Api.Match> day = null, tomorrow = null;
            Exception matchErr = null;
            boolean savedFlag = false;
            String savedLab = "";
            try {
                day = Api.matches(0, force);
                savedFlag = Api.snapshotUsed;
                savedLab = Api.snapshotLabel;
                try {
                    tomorrow = Api.matches(1, force);
                } catch (Exception ignored) {
                }
            } catch (Exception e) {
                matchErr = e;
                android.util.Log.w("Kora", "home matches failed: " + e);
            }
            List<Api.News> all = null;
            Exception newsErr = null;
            try {
                List<Api.News> local = Api.localNews(force);
                List<Api.News> world = new ArrayList<>();
                try {
                    world = Api.worldNews(force);
                } catch (Exception ignored) {
                }
                all = new ArrayList<>(local);
                for (Api.News n : world) {
                    all.add(n);
                    if (all.size() >= 40) break;
                }
            } catch (Exception e) {
                newsErr = e;
                android.util.Log.w("Kora", "home news failed: " + e);
            }
            if (tomorrow == null) tomorrow = new ArrayList<>();
            final boolean savedFinal = savedFlag;
            final String savedLabFinal = savedLab;
            final List<Api.Match> dayFinal = day;
            final List<Api.Match> tomorrowFinal = tomorrow;
            final List<Api.News> newsFinal = all;
            final Exception matchError = matchErr;
            final Exception newsError = newsErr;
            Bg.ui(() -> {
                loading = false;
                if (dayFinal != null) {
                    today = dayFinal;
                    savedMatches = savedFinal;
                    savedLabel = savedLabFinal;
                    dayCache.put(0, dayFinal);
                    if (tomorrowFinal != null) dayCache.put(1, tomorrowFinal);
                    buildMatchesStrip(dayFinal, dayOffset);
                    buildHero(dayFinal, tomorrowFinal);
                    buildLive(dayFinal);
                    buildTeams(dayFinal);
                } else {
                    heroFailure(matchError);
                }
                loadVideos();
                if (newsFinal != null && !newsFinal.isEmpty()) {
                    news = newsFinal;
                    buildSlider(newsFinal);
                    buildGrid(newsFinal);
                    buildNews(newsFinal);
                    fillImages(newsFinal);
                    Store.markSynced(act);
                    act.setLastSync();
                    loadedAt = System.currentTimeMillis();
                } else {
                    newsFailure(newsError);
                }
            });
        });
    }

    /** One section down is not the app down: the rest of the screen keeps working. */
    private void heroFailure(Exception e) {
        Context c = act;
        heroHolder.removeAllViews();
        LinearLayout box = Ui.col(c);
        box.setPadding(T.dp(c, 18), T.dp(c, 16), T.dp(c, 18), T.dp(c, 16));
        box.setBackground(T.round(T.CARD, T.R_LG, c));
        box.setElevation(T.dpf(c, 1.5f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(T.dp(c, 16), T.dp(c, 8), T.dp(c, 16), T.dp(c, 8));
        box.setLayoutParams(lp);
        box.addView(Ui.text(c, "مش قادر أجيب ماتشات النهاردة", 14f, T.INK, T.W_BOLD));
        box.addView(Ui.space(c, 4));
        box.addView(Ui.text(c, reason(e), 11.5f, T.INK_DIM, T.W_REG));
        for (String line : new java.util.LinkedHashSet<>(Api.MATCH_ERRORS)) {
            TextView r = Ui.text(c, "· " + line, 10.5f, T.LOSS, T.W_REG);
            r.setPadding(0, T.dp(c, 3), 0, 0);
            box.addView(r);
        }
        dataHint(box);
        box.addView(Ui.space(c, 10));
        LinearLayout actions = Ui.row(c);
        TextView retry = Ui.text(c, "جرّب تاني", 12f, T.BG, T.W_BOLD);
        retry.setPadding(T.dp(c, 16), T.dp(c, 8), T.dp(c, 16), T.dp(c, 8));
        retry.setBackground(T.pressableGradient(T.GOLD, T.GOLD_DEEP, 13, c));
        retry.setOnClickListener(v -> refresh(true));
        actions.addView(retry);
        actions.addView(Ui.hspace(c, 8));
        TextView diag = Ui.text(c, "تشخيص الشبكة", 12f, T.GOLD_DEEP, T.W_MED);
        diag.setPadding(T.dp(c, 14), T.dp(c, 8), T.dp(c, 14), T.dp(c, 8));
        diag.setBackground(T.pressable(T.round(0x1AF5C451, 13, c), 0x33F5C451));
        diag.setOnClickListener(v -> act.startActivity(new Intent(act, DiagnosticsActivity.class)));
        actions.addView(diag);
        box.addView(actions);
        heroHolder.addView(box);
    }

    private void newsFailure(Exception e) {
        Context c = act;
        newsHolder.removeAllViews();
        newsHolder.addView(Ui.sectionHeader(c, "آخر أخبار الكورة", null));
        LinearLayout box = Ui.col(c);
        box.setPadding(T.dp(c, 16), T.dp(c, 14), T.dp(c, 16), T.dp(c, 14));
        box.setBackground(T.round(T.CARD, T.R_MD, c));
        box.setElevation(T.dpf(c, 1.5f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(T.dp(c, 16), 0, T.dp(c, 16), T.dp(c, 8));
        box.setLayoutParams(lp);
        box.addView(Ui.text(c, "مش قادر أجيب الأخبار", 13.5f, T.INK, T.W_BOLD));
        box.addView(Ui.space(c, 4));
        box.addView(Ui.text(c, reason(e), 11.5f, T.INK_DIM, T.W_REG));
        for (String line : new java.util.LinkedHashSet<>(Api.NEWS_ERRORS)) {
            TextView r = Ui.text(c, "· " + line, 10.5f, T.LOSS, T.W_REG);
            r.setPadding(0, T.dp(c, 3), 0, 0);
            box.addView(r);
        }
        for (String line : new java.util.LinkedHashSet<>(Api.MATCH_ERRORS)) {
            TextView r = Ui.text(c, "· " + line, 10.5f, T.LOSS, T.W_REG);
            r.setPadding(0, T.dp(c, 3), 0, 0);
            box.addView(r);
        }
        dataHint(box);
        box.addView(Ui.space(c, 10));
        LinearLayout actions = Ui.row(c);
        TextView retry = Ui.text(c, "جرّب تاني", 12f, T.BG, T.W_BOLD);
        retry.setPadding(T.dp(c, 16), T.dp(c, 8), T.dp(c, 16), T.dp(c, 8));
        retry.setBackground(T.pressableGradient(T.GOLD, T.GOLD_DEEP, 13, c));
        retry.setOnClickListener(v -> refresh(true));
        actions.addView(retry);
        actions.addView(Ui.hspace(c, 8));
        TextView diag = Ui.text(c, "تشخيص الشبكة", 12f, T.GOLD_DEEP, T.W_MED);
        diag.setPadding(T.dp(c, 14), T.dp(c, 8), T.dp(c, 14), T.dp(c, 8));
        diag.setBackground(T.pressable(T.round(0x1AF5C451, 13, c), 0x33F5C451));
        diag.setOnClickListener(v -> act.startActivity(new Intent(act, DiagnosticsActivity.class)));
        actions.addView(diag);
        box.addView(actions);
        newsHolder.addView(box);
    }

    /** Shown only when the phone is online yet every source failed: MIUI can switch a single app's data off. */
    private void dataHint(LinearLayout box) {
        Context c = act;
        if (!Diag.connected(c)) return;
        TextView line = Ui.text(c, Diag.HINT_LINE, 11f, T.INK_DIM, T.W_BOLD);
        line.setPadding(0, T.dp(c, 8), 0, 0);
        box.addView(line);
        TextView steps = Ui.text(c, Diag.HINT_STEPS, 10.5f, T.INK_MUTE, T.W_REG);
        steps.setPadding(0, T.dp(c, 2), 0, 0);
        box.addView(steps);
    }

    /** The sentence the phone shows, so a failure is never just "no connection". */
    private String reason(Exception e) {
        if (e == null) return "المصدر رجّع بيانات فاضية";
        String m = String.valueOf(e.getMessage());
        if (e instanceof java.net.UnknownHostException) return "اسم الموقع مش بيتحل (DNS) — الشبكة بتحجبه";
        if (e instanceof java.net.SocketTimeoutException) return "الموقع مش بيرد في الوقت (بطء أو حجب)";
        if (e instanceof javax.net.ssl.SSLException) return "اتصال مشفر مرفوض (SSL)";
        if (m.contains("HTTP 403")) return "الموقع رفض الطلب (403) — غالبًا حجب من الشبكة";
        if (m.contains("HTTP 4")) return "الموقع رفض الطلب (" + m.replace("HTTP ", "") + ")";
        if (m.contains("HTTP 5")) return "الموقع عنده مشكلة دلوقتي (" + m.replace("HTTP ", "") + ")";
        if (m.startsWith("HTTP")) return "الموقع رد بـ " + m.replace("HTTP ", "");
        return "مش قادر يوصل للسيرفر";
    }

    private void errorState() {
        Context c = act;
        newsHolder.removeAllViews();
        newsHolder.addView(Ui.empty(c, "مفيش اتصال بالنت", "البيانات اللي تحتاج إنترنت مش راضية تجي", "جرّب تاني", () -> refresh(true)));
    }

    // ---- hero ---------------------------------------------------------------
    private void buildHero(List<Api.Match> day, List<Api.Match> tomorrow) {
        Context c = act;
        Api.Match best = pickHero(day, tomorrow);
        heroHolder.removeAllViews();
        if (best == null) return;

        LinearLayout card = Ui.col(c);
        card.setPadding(T.dp(c, 18), T.dp(c, 16), T.dp(c, 18), T.dp(c, 16));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF31194F, 0xFF22123A, 0xFF1B0F2E});
        bg.setCornerRadius(T.dpf(c, T.R_LG));
        bg.setStroke(T.dp(c, 1), T.withAlpha(T.GOLD, 0.35f));
        card.setBackground(T.pressable(bg, 0x22FFFFFF));
        card.setElevation(T.dpf(c, 3));
        card.setOnClickListener(v -> act.openMatch(best.id));
        Ui.press(card);

        LinearLayout top = Ui.row(c);
        top.addView(Ui.pill(c, "المباراة المهمة", T.BG, T.GOLD));
        top.addView(Ui.hspace(c, 8));
        TextView comp = Ui.text(c, best.compName, 11.5f, T.TEXT_DIM, T.W_MED);
        top.addView(comp);
        top.addView(Ui.flex(c));
        if (best.live) top.addView(livePill(c, best));
        card.addView(top);
        card.addView(Ui.space(c, 14));

        LinearLayout teams = Ui.row(c);
        LinearLayout right = teamBlock(c, best.home, best.homeSlug, best.homeColor, best.homeId);
        LinearLayout left = teamBlock(c, best.away, best.awaySlug, best.awayColor, best.awayId);
        teams.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        LinearLayout mid = Ui.col(c);
        mid.setGravity(Gravity.CENTER);
        if (best.hasScore()) {
            LinearLayout score = Ui.row(c);
            TextView h = Ui.text(c, String.valueOf(best.hs), 30f, T.TEXT, T.W_BLACK);
            TextView dash = Ui.text(c, " - ", 22f, T.TEXT_MUTE, T.W_MED);
            TextView a = Ui.text(c, String.valueOf(best.as), 30f, T.TEXT, T.W_BLACK);
            score.addView(h);
            score.addView(dash);
            score.addView(a);
            mid.addView(score);
        } else {
            TextView label = Ui.text(c, "باقي على المباراة", 9.5f, T.TEXT_MUTE, T.W_REG);
            label.setGravity(Gravity.CENTER);
            mid.addView(label);
            mid.addView(Ui.space(c, 5));
            LinearLayout boxes = Ui.row(c);
            boxes.setGravity(Gravity.CENTER);
            long remain = Math.max(0, best.kickoff - System.currentTimeMillis());
            cdH = countdownBox(c, boxes, String.format(java.util.Locale.US, "%02d", remain / 3_600_000L), "ساعة");
            boxes.addView(Ui.hspace(c, 5));
            cdM = countdownBox(c, boxes, String.format(java.util.Locale.US, "%02d", (remain / 60_000L) % 60), "دقيقة");
            boxes.addView(Ui.hspace(c, 5));
            cdS = countdownBox(c, boxes, String.format(java.util.Locale.US, "%02d", (remain / 1000L) % 60), "ثانية");
            mid.addView(boxes);
            heroKickoff = best.kickoff;
            startTicker();
        }
        if (best.live || best.finished) {
            TextView status = Ui.text(c, Ui2.statusLine(best), 11.5f, best.live ? T.LIVE : T.TEXT_DIM, T.W_MED);
            status.setGravity(Gravity.CENTER);
            mid.addView(Ui.space(c, 4));
            mid.addView(status);
        }
        teams.addView(mid, new LinearLayout.LayoutParams(T.dp(c, 112), ViewGroup.LayoutParams.WRAP_CONTENT));
        teams.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        card.addView(teams);

        card.addView(Ui.space(c, 12));
        LinearLayout foot = Ui.row(c);
        TextView when = Ui.text(c, Ui2.weekday(best.kickoff) + " · " + Ui2.clockAr(best.kickoff), 11.5f, T.TEXT_MUTE, T.W_REG);
        foot.addView(when);
        foot.addView(Ui.flex(c));
        TextView more = Ui.text(c, "التفاصيل", 12f, T.GOLD, T.W_BOLD);
        foot.addView(more);
        ImageView chev = Ui.icon(c, R.drawable.ic_chevron, T.GOLD, 14, 0);
        chev.setScaleX(-1f);
        foot.addView(chev);
        card.addView(foot);

        LinearLayout wrap = Ui.col(c);
        wrap.setPadding(T.dp(c, 16), T.dp(c, 8), T.dp(c, 16), T.dp(c, 6));
        wrap.addView(card);
        heroHolder.addView(wrap);
        Ui.enter(wrap, 0);
    }

    private LinearLayout teamBlock(Context c, String name, String slug, String color, int id) {
        LinearLayout b = Ui.col(c);
        b.setGravity(Gravity.CENTER);
        FrameLayout crest = Crests.view(c, name, slug, color, 58);
        b.addView(crest);
        b.addView(Ui.space(c, 8));
        TextView t = Ui.text(c, name, 13f, T.TEXT, T.W_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(2);
        b.addView(t);
        b.setOnClickListener(v -> act.openTeam(name, slug, color, id));
        return b;
    }

    private TextView livePill(Context c, Api.Match m) {
        TextView t = Ui.text(c, "● " + (m.minute == null || m.minute.length() == 0 ? "مباشر" : m.minute), 10.5f, Color.WHITE, T.W_BOLD);
        t.setBackground(T.round(T.LIVE, 8, c));
        t.setPadding(T.dp(c, 8), T.dp(c, 3), T.dp(c, 8), T.dp(c, 3));
        t.setAlpha(0.9f);
        t.animate().alpha(1f).setDuration(700).setStartDelay(0);
        return t;
    }

    private Api.Match pickHero(List<Api.Match> day, List<Api.Match> tomorrow) {
        Api.Match best = null;
        int bestScore = Integer.MIN_VALUE;
        for (List<Api.Match> list : new List[]{day, tomorrow}) {
            if (list == null) continue;
            for (Api.Match m : list) {
                int s = importance(m);
                if (s > bestScore) {
                    bestScore = s;
                    best = m;
                }
            }
        }
        return best;
    }

    private int importance(Api.Match m) {
        int s = 0;
        if (m.live) s += 40;
        if (Store.isFavourite(act, m.home, m.homeId) || Store.isFavourite(act, m.away, m.awayId)) s += 30;
        String[] big = {"الأهلي", "الزمالك", "بيراميدز", "ريال مدريد", "برشلونة", "ليفربول", "مانشستر سيتي",
                "مانشستر يونايتد", "أرسنال", "تشيلسي", "بايرن ميونخ", "باريس سان جيرمان", "إنتر", "ميلان",
                "يوفنتوس", "الهلال", "النصر", "الاتحاد"};
        for (String b : big) {
            if (m.home.contains(b) || m.away.contains(b)) {
                s += 12;
                break;
            }
        }
        switch (m.compId) {
            case 552:
                s += 16;
                break;
            case 572:
                s += 18;
                break;
            case 624:
                s += 14;
                break;
            case 7:
            case 11:
                s += 12;
                break;
            case 17:
            case 25:
            case 35:
            case 649:
                s += 9;
                break;
            default:
                s += 4;
        }
        if (m.round != null && (m.round.contains("نهائي") || m.round.contains("نصف"))) s += 8;
        if (m.finished) s -= 25;
        return s;
    }

    private TextView countdownBox(Context c, LinearLayout into, String text, String label) {
        LinearLayout box = Ui.col(c);
        box.setGravity(Gravity.CENTER);
        box.setBackground(T.round(0x26FFFFFF, 9, c));
        box.setPadding(T.dp(c, 6), T.dp(c, 4), T.dp(c, 6), T.dp(c, 4));
        TextView t = Ui.text(c, text, 14f, T.TEXT, T.W_BOLD);
        t.setGravity(Gravity.CENTER);
        box.addView(t);
        TextView u = Ui.text(c, label, 8f, T.TEXT_MUTE, T.W_REG);
        u.setGravity(Gravity.CENTER);
        box.addView(u);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(T.dp(c, 42), ViewGroup.LayoutParams.WRAP_CONTENT);
        into.addView(box, lp);
        return t;
    }

    private void startTicker() {
        ticker.removeCallbacksAndMessages(null);
        if (cdH == null || heroKickoff <= 0) return;
        ticker.postDelayed(new Runnable() {
            public void run() {
                if (cdH == null) return;
                long left = Math.max(0, heroKickoff - System.currentTimeMillis());
                cdH.setText(String.format(java.util.Locale.US, "%02d", left / 3_600_000L));
                cdM.setText(String.format(java.util.Locale.US, "%02d", (left / 60_000L) % 60));
                cdS.setText(String.format(java.util.Locale.US, "%02d", (left / 1000L) % 60));
                ticker.postDelayed(this, 1000);
            }
        }, 1000);
    }

    // ---- live strip ---------------------------------------------------------
    private void buildLive(List<Api.Match> day) {
        Context c = act;
        liveHolder.removeAllViews();
        List<Api.Match> live = new ArrayList<>();
        for (Api.Match m : day) if (m.live) live.add(m);
        if (live.isEmpty()) return;

        liveHolder.addView(Ui.sectionHeader(c, "جارية الآن", String.valueOf(live.size())));
        HorizontalScrollView h = Ui.hscroll(c);
        LinearLayout strip = Ui.row(c);
        strip.setPadding(T.dp(c, 16), 0, T.dp(c, 16), T.dp(c, 4));
        int i = 0;
        for (Api.Match m : live) {
            strip.addView(liveCard(c, m));
            strip.addView(Ui.hspace(c, 10));
            i++;
        }
        h.addView(strip);
        liveHolder.addView(h);
        Ui.enterAll(strip, 40);
    }

    private View liveCard(Context c, final Api.Match m) {
        LinearLayout card = Ui.col(c);
        card.setPadding(T.dp(c, 14), T.dp(c, 12), T.dp(c, 14), T.dp(c, 12));
        card.setBackground(T.pressable(T.round(T.CARD, T.R_MD, c), 0x1A000000));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(T.dp(c, 210), ViewGroup.LayoutParams.WRAP_CONTENT);
        card.setLayoutParams(lp);
        card.setOnClickListener(v -> act.openMatch(m.id));
        Ui.press(card);

        LinearLayout top = Ui.row(c);
        top.addView(Ui.pill(c, "● " + (m.minute.length() == 0 ? "مباشر" : m.minute), Color.WHITE, T.LIVE));
        top.addView(Ui.hspace(c, 6));
        TextView comp = Ui.text(c, m.compName, 10.5f, T.INK_MUTE, T.W_REG);
        top.addView(comp);
        card.addView(top);
        card.addView(Ui.space(c, 10));

        LinearLayout line = Ui.row(c);
        line.addView(Crests.view(c, m.home, m.homeSlug, m.homeColor, 26));
        TextView hn = Ui.text(c, m.home, 12f, T.INK, T.W_MED);
        hn.setSingleLine(true);
        hn.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        hlp.setMarginStart(T.dp(c, 6));
        line.addView(hn, hlp);
        TextView sc = Ui.text(c, (m.hs >= 0 ? m.hs : 0) + " - " + (m.as >= 0 ? m.as : 0), 15f, T.GOLD, T.W_BLACK);
        sc.setPadding(T.dp(c, 8), 0, T.dp(c, 8), 0);
        line.addView(sc);
        TextView an = Ui.text(c, m.away, 12f, T.INK, T.W_MED);
        an.setSingleLine(true);
        an.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        alp.setMarginEnd(T.dp(c, 6));
        line.addView(an, alp);
        line.addView(Crests.view(c, m.away, m.awaySlug, m.awayColor, 26));
        card.addView(line);
        return card;
    }

    // ---- videos -------------------------------------------------------------
    private void loadVideos() {
        Bg.run(() -> {
            List<Api.Video> vids = null;
            try {
                vids = Api.videos(false);
            } catch (Exception e) {
                android.util.Log.w("Kora", "videos failed: " + e);
            }
            final List<Api.Video> got = vids;
            Bg.ui(() -> buildVideos(got));
        });
    }

    private void buildVideos(List<Api.Video> vids) {
        Context c = act;
        videosHolder.removeAllViews();
        if (vids == null || vids.isEmpty()) return;
        videosHolder.addView(Ui.sectionHeader(c, "فيديوهات", null));
        HorizontalScrollView h = Ui.hscroll(c);
        LinearLayout strip = Ui.row(c);
        strip.setPadding(T.dp(c, 16), 0, T.dp(c, 16), T.dp(c, 6));
        for (final Api.Video v : vids) {
            LinearLayout card = Ui.col(c);
            card.setBackground(T.pressable(T.round(T.CARD, T.R_MD, c), 0x1A000000));
            card.setElevation(T.dpf(c, 1.2f));
            card.setClipToOutline(true);
            card.setLayoutParams(new LinearLayout.LayoutParams(T.dp(c, 210), ViewGroup.LayoutParams.WRAP_CONTENT));
            FrameLayout thumb = new FrameLayout(c);
            thumb.setBackground(T.round(T.CARD_SOFT, 0, c));
            ImageView iv = new ImageView(c);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumb.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            card.addView(thumb, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, T.dp(c, 112)));
            Crests.loadInto(iv, v.thumb(), 0);
            TextView t = Ui.text(c, v.title, 11.5f, T.INK, T.W_BOLD);
            t.setMaxLines(3);
            t.setEllipsize(android.text.TextUtils.TruncateAt.END);
            t.setPadding(T.dp(c, 10), T.dp(c, 8), T.dp(c, 10), T.dp(c, 10));
            card.addView(t);
            card.setOnClickListener(x -> {
                try {
                    act.startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.youtube.com/watch?v=" + v.id)));
                } catch (Exception ignored) {
                }
            });
            Ui.press(card);
            strip.addView(card);
            strip.addView(Ui.hspace(c, 10));
        }
        h.addView(strip);
        videosHolder.addView(h);
        Ui.enterAll(strip, 30);
    }

    // ---- news slider --------------------------------------------------------
    /**
     * One news source carries the pictures. When it is unreachable the page still has 300+ headlines
     * and no image at all, so the slider and the grid disappear. This asks each of the first few
     * articles for its own og:image (cached for a day) and rebuilds the two blocks when it gets some.
     */
    private void fillImages(final List<Api.News> items) {
        Bg.run(() -> {
            int got = 0;
            boolean any = false;
            for (Api.News n : items) {
                if (got >= 8) break;
                if (n.image != null && n.image.startsWith("http")) continue;
                if (n.link == null || !n.link.startsWith("http")) continue;
                String img = Api.ogImage(n.link);
                if (img != null && img.startsWith("http")) {
                    n.image = img;
                    got++;
                    any = true;
                }
            }
            if (!any) return;
            Bg.ui(() -> {
                buildSlider(items);
                buildGrid(items);
            });
        });
    }

    /** Two by two, under the slider: same list, the items the slider did not use. */
    private void buildGrid(List<Api.News> items) {
        Context c = act;
        gridHolder.removeAllViews();
        java.util.List<Api.News> picks = new ArrayList<>();
        int seen = 0;
        for (Api.News n : items) {
            if (n.image == null || !n.image.startsWith("http")) continue;
            seen++;
            if (seen <= 5) continue; // those five are the slider
            picks.add(n);
            if (picks.size() == 4) break;
        }
        // a day with no pictures must not remove the grid: the cards fall back to a plain block
        if (picks.size() < 4) {
            picks.clear();
            for (Api.News n : items) {
                picks.add(n);
                if (picks.size() == 4) break;
            }
        }
        if (picks.size() < 4) return;
        gridHolder.addView(Ui.sectionHeader(c, "أخبار مصوّرة", null));
        LinearLayout wrap = Ui.col(c);
        wrap.setPadding(T.dp(c, 16), 0, T.dp(c, 16), T.dp(c, 4));
        for (int r = 0; r < 2; r++) {
            LinearLayout row = Ui.row(c);
            row.setGravity(Gravity.TOP);
            for (int k = 0; k < 2; k++) {
                final Api.News n = picks.get(r * 2 + k);
                LinearLayout card = Ui.col(c);
                card.setBackground(T.pressable(T.round(T.CARD, T.R_MD, c), 0x1A000000));
                card.setElevation(T.dpf(c, 1.2f));
                card.setClipToOutline(true);
                FrameLayout photo = Ui.photo(c, 84);
                card.addView(photo, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, T.dp(c, 84)));
                Ui.fillPhoto(photo, n.image);
                TextView t = Ui.text(c, n.title, 11f, T.INK, T.W_BOLD);
                t.setMaxLines(3);
                t.setEllipsize(android.text.TextUtils.TruncateAt.END);
                t.setPadding(T.dp(c, 9), T.dp(c, 7), T.dp(c, 9), T.dp(c, 9));
                card.addView(t);
                card.setOnClickListener(x -> act.startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(n.link))));
                Ui.press(card);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                if (k == 0) lp.setMarginEnd(T.dp(c, 10));
                row.addView(card, lp);
            }
            wrap.addView(row);
            wrap.addView(Ui.space(c, 10));
        }
        gridHolder.addView(wrap);
        Ui.enterAll(wrap, 40);
    }

    private void buildSlider(List<Api.News> items) {
        Context c = act;
        sliderHolder.removeAllViews();
        List<Api.News> top = new ArrayList<>();
        for (Api.News n : items) {
            if (n.image != null && n.image.startsWith("http")) top.add(n);
            if (top.size() == 5) break;
        }
        if (top.size() < 3) return;
        sliderHolder.addView(Ui.sectionHeader(c, "أهم الأخبار", null));
        HorizontalScrollView h = Ui.hscroll(c);
        h.setPadding(0, 0, 0, 0);
        LinearLayout strip = Ui.row(c);
        strip.setPadding(T.dp(c, 16), 0, T.dp(c, 16), T.dp(c, 4));
        for (Api.News n : top) {
            strip.addView(sliderCard(c, n));
            strip.addView(Ui.hspace(c, 12));
        }
        h.addView(strip);
        sliderHolder.addView(h);
        Ui.enterAll(strip, 50);
    }

    private View sliderCard(Context c, final Api.News n) {
        LinearLayout card = Ui.col(c);
        card.setBackground(T.pressable(T.round(T.CARD, T.R_CARD, c), 0x1A000000));
        card.setElevation(T.dpf(c, 1.5f));
        card.setClipToOutline(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(T.dp(c, 250), ViewGroup.LayoutParams.WRAP_CONTENT);
        card.setLayoutParams(lp);

        FrameLayout pic = new FrameLayout(c);
        pic.setBackgroundColor(T.CARD_SOFT);
        ImageView img = new ImageView(c);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        pic.addView(img, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        fillImage(img, n, 0);
        card.addView(pic, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, T.dp(c, 140)));

        TextView chip = Ui.text(c, n.source, 9.5f, T.INK, T.W_BOLD);
        chip.setPadding(T.dp(c, 8), T.dp(c, 3), T.dp(c, 8), T.dp(c, 3));
        chip.setBackground(T.round(T.GOLD, 9, c));
        FrameLayout.LayoutParams clp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.gravity = Gravity.BOTTOM | Gravity.RIGHT;
        clp.setMargins(0, 0, T.dp(c, 8), T.dp(c, 8));
        pic.addView(chip, clp);

        LinearLayout body = Ui.col(c);
        body.setPadding(T.dp(c, 10), T.dp(c, 9), T.dp(c, 10), T.dp(c, 11));
        TextView title = Ui.text(c, n.title, 12.5f, T.INK, T.W_BOLD);
        title.setMaxLines(3);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        body.addView(title);
        body.addView(Ui.space(c, 5));
        String ago = Ui2.ago(n.time);
        body.addView(Ui.text(c, "الآن".equals(ago) ? "" : ago, 9.5f, T.INK_DIM, T.W_REG));
        card.addView(body);

        card.setOnClickListener(v -> openArticle(n));
        return card;
    }

    // ---- news list ----------------------------------------------------------
    private void buildNews(List<Api.News> items) {
        Context c = act;
        news = items;
        newsHolder.removeAllViews();
        newsHolder.addView(Ui.sectionHeader(c, "آخر أخبار الكورة", null));
        buildFilterBar(c);
        newsHolder.addView(newsListHolder);
        renderNews();
    }

    private void buildFilterBar(Context c) {
        LinearLayout wrap = Ui.col(c);
        wrap.setPadding(T.dp(c, 16), 0, T.dp(c, 16), T.dp(c, 4));
        String[] secs = {"كل الأخبار", "مصر", "العالم"};
        LinearLayout row1 = Ui.row(c);
        for (int i = 0; i < secs.length; i++) {
            final int idx = i;
            row1.addView(chip(c, secs[i], fSection == idx, () -> { fSection = idx; renderNews(); }));
        }
        wrap.addView(row1);
        wrap.addView(Ui.space(c, 6));
        String[] ranges = {"كل الفترات", "اليوم", "الأسبوع", "الشهر"};
        LinearLayout row2 = Ui.row(c);
        for (int i = 0; i < ranges.length; i++) {
            final int idx = i;
            row2.addView(chip(c, ranges[i], fRange == idx, () -> { fRange = idx; renderNews(); }));
        }
        HorizontalScrollView hs = Ui.hscroll(c);
        hs.addView(row2);
        wrap.addView(hs);
        newsHolder.addView(wrap);
    }

    private View chip(Context c, String label, boolean on, Runnable click) {
        TextView t = Ui.text(c, label, 11.5f, on ? T.BG : T.INK_DIM, on ? T.W_BOLD : T.W_MED);
        t.setPadding(T.dp(c, 12), T.dp(c, 6), T.dp(c, 12), T.dp(c, 6));
        if (on) t.setBackground(T.pressableGradient(T.GOLD, T.GOLD_DEEP, 12, c));
        else t.setBackground(T.pressable(T.round(T.CARD_SOFT, 12, c), 0x1A000000));
        t.setOnClickListener(v -> click.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMarginEnd(T.dp(c, 6));
        t.setLayoutParams(lp);
        return t;
    }

    private void renderNews() {
        Context c = act;
        newsListHolder.removeAllViews();
        long now = System.currentTimeMillis();
        List<Api.News> items = new ArrayList<>();
        for (Api.News n : news) {
            if (fSection == 1 && !n.local) continue;
            if (fSection == 2 && n.local) continue;
            if (fRange > 0) {
                long age = now - n.time;
                long limit = fRange == 1 ? 24L * 3600_000 : fRange == 2 ? 7L * 24 * 3600_000 : 30L * 24 * 3600_000;
                if (age > limit) continue;
            }
            items.add(n);
        }
        List<Api.News> ordered = new ArrayList<>();
        for (Api.News n : items) if (n.image != null && n.image.startsWith("http")) ordered.add(n);
        for (Api.News n : items) if (n.image == null || !n.image.startsWith("http")) ordered.add(n);
        if (ordered.isEmpty()) {
            newsListHolder.addView(Ui.empty(c, "مفيش أخبار في الفلتر ده", "جرّب فلتر أوسع أو ارجع لكل الأخبار", "اعرض الكل", () -> { fSection = 0; fRange = 0; buildNews(news); }));
            return;
        }
        LinearLayout list = Ui.col(c);
        list.setPadding(T.dp(c, 16), 0, T.dp(c, 16), 0);
        int shown = 0;
        for (final Api.News n : ordered) {
            if (shown >= 14) break;
            // the spec's feed leads with a big 16:9 card, then the rest as rows
            if (shown < 2) list.addView(newsBigCard(c, n));
            else list.addView(newsRow(c, n));
            list.addView(Ui.space(c, 10));
            shown++;
        }
        newsListHolder.addView(list);
        Ui.enterAll(list, 30);
    }

    // ---- day strip ----------------------------------------------------------
    private void loadStrip(final int off) {
        dayOffset = off;
        List<Api.Match> cached = dayCache.get(off);
        buildMatchesStrip(cached, off);
        if (cached != null) return;
        Bg.run(() -> {
            List<Api.Match> got = null;
            try {
                got = Api.matches(off, false);
            } catch (Exception e) {
                android.util.Log.w("Kora", "day strip failed: " + e);
            }
            final List<Api.Match> res = got;
            Bg.ui(() -> {
                if (res != null) dayCache.put(off, res);
                if (dayOffset == off) buildMatchesStrip(res, off);
            });
        });
    }

    private void buildMatchesStrip(List<Api.Match> day, int offset) {
        Context c = act;
        matchesHolder.removeAllViews();
        LinearLayout head = Ui.row(c);
        head.setPadding(T.dp(c, 16), T.dp(c, 10), T.dp(c, 16), T.dp(c, 6));
        for (int i = -1; i <= 1; i++) {
            final int off = i;
            boolean on = off == offset;
            TextView tab = Ui.text(c, Ui2.dayTab(i), 12f, on ? T.BG : T.TEXT_DIM, on ? T.W_BOLD : T.W_MED);
            tab.setPadding(T.dp(c, 16), T.dp(c, 7), T.dp(c, 16), T.dp(c, 7));
            if (on) tab.setBackground(T.pressableGradient(T.GOLD, T.GOLD_DEEP, 13, c));
            else tab.setBackground(T.pressable(T.round(0x14FFFFFF, 13, c), 0x22FFFFFF));
            tab.setOnClickListener(v -> loadStrip(off));
            head.addView(tab);
            head.addView(Ui.hspace(c, 8));
        }
        matchesHolder.addView(head);

        LinearLayout card = Ui.col(c);
        card.setBackground(T.round(T.CARD, T.R_LG, c));
        card.setElevation(T.dpf(c, 1.2f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(T.dp(c, 16), 0, T.dp(c, 16), T.dp(c, 6));
        card.setLayoutParams(lp);

        if (day == null) {
            TextView wait = Ui.text(c, "بيتحمّل…", 12f, T.INK_MUTE, T.W_REG);
            wait.setPadding(T.dp(c, 14), T.dp(c, 14), T.dp(c, 14), T.dp(c, 14));
            card.addView(wait);
        } else if (day.isEmpty()) {
            TextView none = Ui.text(c, "مفيش مباريات في اليوم ده", 12f, T.INK_MUTE, T.W_REG);
            none.setPadding(T.dp(c, 14), T.dp(c, 14), T.dp(c, 14), T.dp(c, 14));
            card.addView(none);
        } else {
            int shown = 0;
            for (final Api.Match m : day) {
                if (shown == 3) break;
                card.addView(matchStripRow(c, m));
                if (shown < 2) Ui.hairline(c, card);
                shown++;
            }
            if (savedMatches) {
                TextView note = Ui.text(c, "بيانات محفوظة — " + savedLabel + " · المصادر مش راضية ترد دلوقتي", 10.5f, T.INK_MUTE, T.W_REG);
                note.setPadding(T.dp(c, 14), T.dp(c, 2), T.dp(c, 14), T.dp(c, 2));
                card.addView(note);
            }
            TextView all = Ui.text(c, "كل المباريات", 12f, T.GOLD_DEEP, T.W_BOLD);
            all.setPadding(T.dp(c, 14), T.dp(c, 9), T.dp(c, 14), T.dp(c, 11));
            all.setGravity(Gravity.CENTER);
            all.setOnClickListener(v -> act.select(1, true));
            card.addView(all);
        }
        matchesHolder.addView(card);
    }

    private View matchStripRow(Context c, final Api.Match m) {
        LinearLayout row = Ui.row(c);
        row.setPadding(T.dp(c, 12), T.dp(c, 9), T.dp(c, 12), T.dp(c, 9));
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setOnClickListener(v -> act.openMatch(m.id));
        Ui.press(row);

        TextView home = Ui.text(c, m.home, 11.5f, T.INK, T.W_MED);
        home.setSingleLine(true);
        home.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(home, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(Crests.view(c, m.home, m.homeSlug, m.homeColor, 22));

        TextView mid = Ui.text(c, stripMid(m), 12f, m.live ? T.LIVE : T.INK, T.W_BOLD);
        mid.setGravity(Gravity.CENTER);
        mid.setMinWidth(T.dp(c, 58));
        mid.setPadding(T.dp(c, 8), 0, T.dp(c, 8), 0);
        row.addView(mid);

        row.addView(Crests.view(c, m.away, m.awaySlug, m.awayColor, 22));
        TextView away = Ui.text(c, m.away, 11.5f, T.INK, T.W_MED);
        away.setSingleLine(true);
        away.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(away, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private String stripMid(Api.Match m) {
        if (m.live) return m.minute.length() == 0 ? "مباشر" : m.minute;
        if (m.finished && m.hasScore()) return m.hs + " - " + m.as;
        return Ui2.clock(m.kickoff);
    }

    // ---- teams of the day ---------------------------------------------------
    private void buildTeams(List<Api.Match> day) {
        Context c = act;
        teamsHolder.removeAllViews();
        if (day == null || day.isEmpty()) return;
        java.util.LinkedHashMap<Integer, String[]> teams = new java.util.LinkedHashMap<>();
        for (Api.Match m : day) {
            if (!teams.containsKey(m.homeId)) teams.put(m.homeId, new String[]{m.home, m.homeSlug, m.homeColor});
            if (!teams.containsKey(m.awayId)) teams.put(m.awayId, new String[]{m.away, m.awaySlug, m.awayColor});
            if (teams.size() >= 14) break;
        }
        if (teams.size() < 3) return;
        teamsHolder.addView(Ui.sectionHeader(c, "فرق اليوم", null));
        HorizontalScrollView h = Ui.hscroll(c);
        LinearLayout strip = Ui.row(c);
        strip.setPadding(T.dp(c, 16), 0, T.dp(c, 16), T.dp(c, 6));
        for (java.util.Map.Entry<Integer, String[]> e : teams.entrySet()) {
            final String[] t = e.getValue();
            final int id = e.getKey();
            LinearLayout cell = Ui.col(c);
            cell.setGravity(Gravity.CENTER);
            cell.setLayoutParams(new LinearLayout.LayoutParams(T.dp(c, 68), ViewGroup.LayoutParams.WRAP_CONTENT));
            cell.addView(Crests.view(c, t[0], t[1], t[2], 46));
            TextView nm = Ui.text(c, t[0], 9.5f, T.INK_DIM, T.W_MED);
            nm.setGravity(Gravity.CENTER);
            nm.setSingleLine(true);
            nm.setEllipsize(android.text.TextUtils.TruncateAt.END);
            nm.setPadding(T.dp(c, 2), T.dp(c, 4), T.dp(c, 2), 0);
            cell.addView(nm, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            cell.setOnClickListener(v -> act.openTeam(t[0], t[1], t[2], id));
            Ui.press(cell);
            strip.addView(cell);
            strip.addView(Ui.hspace(c, 4));
        }
        h.addView(strip);
        teamsHolder.addView(h);
        Ui.enterAll(strip, 25);
    }

    /** The lead card of the news feed: picture first, then the headline, the source and the time. */
    private View newsBigCard(Context c, final Api.News n) {
        LinearLayout card = Ui.col(c);
        card.setBackground(T.pressable(T.round(T.CARD, T.R_MD, c), 0x1A000000));
        card.setElevation(T.dpf(c, 1.4f));
        card.setClipToOutline(true);
        FrameLayout photo = Ui.photo(c, 190);
        card.addView(photo, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, T.dp(c, 190)));
        Ui.fillPhoto(photo, n.image);
        TextView t = Ui.text(c, n.title, 14.5f, T.INK, T.W_BOLD);
        t.setMaxLines(3);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(T.dp(c, 12), T.dp(c, 10), T.dp(c, 12), T.dp(c, 4));
        card.addView(t);
        String ago = Ui2.ago(n.time);
        TextView meta = Ui.text(c, (n.source == null || n.source.length() == 0 ? "أخبار" : n.source)
                + (n.local ? " · مصري" : "") + ("الآن".equals(ago) ? "" : " · " + ago), 10.5f, T.INK_MUTE, T.W_REG);
        meta.setPadding(T.dp(c, 12), 0, T.dp(c, 12), T.dp(c, 12));
        card.addView(meta);
        card.setOnClickListener(v -> openArticle(n));
        Ui.press(card);
        return card;
    }

    private View newsRow(Context c, final Api.News n) {
        boolean hasPicture = n.image != null && n.image.startsWith("http");
        LinearLayout row = Ui.row(c);

        if (!hasPicture) {
            // no picture in the feed: a plain line, upgraded in place if the article page has one
            row.setPadding(T.dp(c, 10), T.dp(c, 12), T.dp(c, 10), T.dp(c, 12));
            final FrameLayout thumb = new FrameLayout(c);
            GradientDrawable ph = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{T.CARD_SOFT, 0xFFE7E7EA});
            ph.setCornerRadius(T.dpf(c, 14));
            thumb.setBackground(ph);
            thumb.setClipToOutline(true);
            thumb.setVisibility(View.GONE);
            final ImageView iv = new ImageView(c);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumb.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            row.addView(thumb, new LinearLayout.LayoutParams(T.dp(c, 104), T.dp(c, 78)));

            LinearLayout textOnly = Ui.col(c);
            TextView head = Ui.text(c, n.title, 13.5f, T.INK, T.W_BOLD);
            head.setMaxLines(3);
            head.setEllipsize(android.text.TextUtils.TruncateAt.END);
            textOnly.addView(head);
            textOnly.addView(Ui.space(c, 5));
            String ago0 = Ui2.ago(n.time);
            textOnly.addView(Ui.text(c, n.source + (n.local ? " · مصري" : "") + ("الآن".equals(ago0) ? "" : " · " + ago0),
                    10.5f, T.INK_MUTE, T.W_REG));
            LinearLayout.LayoutParams tlp0 = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            tlp0.setMarginStart(T.dp(c, 10));
            row.addView(textOnly, tlp0);
            row.setOnClickListener(v -> openArticle(n));

            Bg.run(() -> {
                final String alt = Api.ogImage(n.link);
                if (alt == null || !alt.startsWith("http")) return;
                Bg.ui(() -> {
                    thumb.setVisibility(View.VISIBLE);
                    row.setBackground(T.pressable(T.round(T.CARD, 20, c), 0x1A000000));
                    row.setElevation(T.dpf(c, 1.2f));
                    row.setPadding(T.dp(c, 10), T.dp(c, 10), T.dp(c, 10), T.dp(c, 10));
                    Crests.loadInto(iv, alt, 14);
                });
            });
            return row;
        }

        row.setPadding(T.dp(c, 10), T.dp(c, 10), T.dp(c, 10), T.dp(c, 10));
        row.setBackground(T.pressable(T.round(T.CARD, 20, c), 0x1A000000));
        row.setElevation(T.dpf(c, 1.2f));
        row.setOnClickListener(v -> openArticle(n));

        FrameLayout thumb = new FrameLayout(c);
        GradientDrawable ph = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{T.CARD_SOFT, 0xFFE7E7EA});
        ph.setCornerRadius(T.dpf(c, 14));
        thumb.setBackground(ph);
        thumb.setClipToOutline(true);
        ImageView iv = new ImageView(c);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumb.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        fillImage(iv, n, 14);
        row.addView(thumb, new LinearLayout.LayoutParams(T.dp(c, 104), T.dp(c, 78)));

        LinearLayout text = Ui.col(c);
        TextView title = Ui.text(c, n.title, 13f, T.INK, T.W_BOLD);
        title.setMaxLines(3);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        text.addView(title);
        text.addView(Ui.space(c, 6));
        String ago = Ui2.ago(n.time);
        text.addView(Ui.text(c, n.source + (n.local ? " · مصري" : "") + ("الآن".equals(ago) ? "" : " · " + ago),
                10.5f, T.INK_DIM, T.W_REG));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart(T.dp(c, 10));
        row.addView(text, tlp);
        return row;
    }

    /** Article image when the feed carries one, otherwise the page's own og:image. */
    private void fillImage(final ImageView iv, final Api.News n, final int radius) {
        if (n.image != null && n.image.startsWith("http")) {
            Crests.loadInto(iv, n.image, radius, () -> Bg.run(() -> {
                final String alt = Api.ogImage(n.link);
                if (alt != null && !alt.equals(n.image)) Bg.ui(() -> Crests.loadInto(iv, alt, radius));
            }));
            return;
        }
        Bg.run(() -> {
            final String u = Api.ogImage(n.link);
            if (u != null) Bg.ui(() -> Crests.loadInto(iv, u, radius));
        });
    }

    /** No picture from the source: a designed source block, so the row reads as a choice, not a hole. */
    private View sourceBlock(Context c, String source) {
        int[][] palettes = {
                {0xFF2B1846, 0xFF3E2062}, {0xFF1D2747, 0xFF27406B}, {0xFF3A1B33, 0xFF50224A}, {0xFF2A2418, 0xFF463A1F}};
        int idx = Math.abs((source == null ? "" : source).hashCode()) % palettes.length;
        FrameLayout box = new FrameLayout(c);
        GradientDrawable g = T.gradient(palettes[idx][0], palettes[idx][1], T.R_SM, c);
        g.setStroke(T.dp(c, 1), T.withAlpha(T.GOLD, 0.22f));
        box.setBackground(g);
        TextView t = Ui.text(c, source == null || source.length() == 0 ? "أخبار" : source, 9.5f, T.GOLD, T.W_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(2);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.CENTER;
        lp.setMargins(T.dp(c, 6), 0, T.dp(c, 6), 0);
        box.addView(t, lp);
        return box;
    }

    private void openArticle(Api.News n) {
        Intent i = new Intent(act, ArticleActivity.class);
        i.putExtra("url", n.link);
        i.putExtra("title", n.title);
        i.putExtra("source", n.source);
        i.putExtra("section", n.local ? 1 : 2);
        act.startActivity(i);
    }
}
