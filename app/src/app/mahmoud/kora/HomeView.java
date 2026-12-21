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
    private final FrameLayout heroHolder;
    private final LinearLayout liveHolder;
    private final LinearLayout sliderHolder;
    private final LinearLayout newsHolder;
    private final TextView updated;

    private List<Api.Match> today = new ArrayList<>();
    private List<Api.News> news = new ArrayList<>();
    private long loadedAt;
    private boolean loading;
    private final Handler ticker = new Handler(Looper.getMainLooper());
    private TextView countdownView;
    private long heroKickoff;

    public HomeView(MainActivity act) {
        this.act = act;
        Context c = act;
        body = Ui.col(c);
        scroll = Ui.scroll(c);
        scroll.addView(body);

        heroHolder = new FrameLayout(c);
        body.addView(heroHolder);

        liveHolder = Ui.col(c);
        body.addView(liveHolder);

        sliderHolder = Ui.col(c);
        body.addView(sliderHolder);

        newsHolder = Ui.col(c);
        body.addView(newsHolder);

        updated = Ui.text(c, "", 11f, T.TEXT_MUTE, T.W_REG);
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
        newsHolder.removeAllViews();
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
            try {
                day = Api.matches(0, force);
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
            final List<Api.Match> dayFinal = day;
            final List<Api.Match> tomorrowFinal = tomorrow;
            final List<Api.News> newsFinal = all;
            final Exception matchError = matchErr;
            final Exception newsError = newsErr;
            Bg.ui(() -> {
                loading = false;
                if (dayFinal != null) {
                    today = dayFinal;
                    buildHero(dayFinal, tomorrowFinal);
                    buildLive(dayFinal);
                } else {
                    heroFailure(matchError);
                }
                if (newsFinal != null && !newsFinal.isEmpty()) {
                    news = newsFinal;
                    buildSlider(newsFinal);
                    buildNews(newsFinal);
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
        box.setBackground(T.round(T.SURFACE, T.R_LG, T.STROKE, 1, c));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(T.dp(c, 16), T.dp(c, 8), T.dp(c, 16), T.dp(c, 8));
        box.setLayoutParams(lp);
        box.addView(Ui.text(c, "مش قادر أجيب ماتشات النهاردة", 14f, T.TEXT, T.W_BOLD));
        box.addView(Ui.space(c, 4));
        box.addView(Ui.text(c, reason(e), 11.5f, T.TEXT_MUTE, T.W_REG));
        for (String line : Api.MATCH_ERRORS) {
            TextView r = Ui.text(c, "· " + line, 10.5f, T.LOSS, T.W_REG);
            r.setPadding(0, T.dp(c, 3), 0, 0);
            box.addView(r);
        }
        box.addView(Ui.space(c, 10));
        LinearLayout actions = Ui.row(c);
        TextView retry = Ui.text(c, "جرّب تاني", 12f, T.BG, T.W_BOLD);
        retry.setPadding(T.dp(c, 16), T.dp(c, 8), T.dp(c, 16), T.dp(c, 8));
        retry.setBackground(T.pressableGradient(T.GOLD, T.GOLD_DEEP, 13, c));
        retry.setOnClickListener(v -> refresh(true));
        actions.addView(retry);
        actions.addView(Ui.hspace(c, 8));
        TextView diag = Ui.text(c, "تشخيص الشبكة", 12f, T.GOLD, T.W_MED);
        diag.setPadding(T.dp(c, 14), T.dp(c, 8), T.dp(c, 14), T.dp(c, 8));
        diag.setBackground(T.pressable(T.round(0x22F5C451, 13, c), 0x22FFFFFF));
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
        box.setBackground(T.round(T.SURFACE, T.R_MD, T.STROKE, 1, c));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(T.dp(c, 16), 0, T.dp(c, 16), T.dp(c, 8));
        box.setLayoutParams(lp);
        box.addView(Ui.text(c, "مش قادر أجيب الأخبار", 13.5f, T.TEXT, T.W_BOLD));
        box.addView(Ui.space(c, 4));
        box.addView(Ui.text(c, reason(e), 11.5f, T.TEXT_MUTE, T.W_REG));
        for (String line : Api.NEWS_ERRORS) {
            TextView r = Ui.text(c, "· " + line, 10.5f, T.LOSS, T.W_REG);
            r.setPadding(0, T.dp(c, 3), 0, 0);
            box.addView(r);
        }
        for (String line : Api.MATCH_ERRORS) {
            TextView r = Ui.text(c, "· " + line, 10.5f, T.LOSS, T.W_REG);
            r.setPadding(0, T.dp(c, 3), 0, 0);
            box.addView(r);
        }
        box.addView(Ui.space(c, 10));
        LinearLayout actions = Ui.row(c);
        TextView retry = Ui.text(c, "جرّب تاني", 12f, T.BG, T.W_BOLD);
        retry.setPadding(T.dp(c, 16), T.dp(c, 8), T.dp(c, 16), T.dp(c, 8));
        retry.setBackground(T.pressableGradient(T.GOLD, T.GOLD_DEEP, 13, c));
        retry.setOnClickListener(v -> refresh(true));
        actions.addView(retry);
        actions.addView(Ui.hspace(c, 8));
        TextView diag = Ui.text(c, "تشخيص الشبكة", 12f, T.GOLD, T.W_MED);
        diag.setPadding(T.dp(c, 14), T.dp(c, 8), T.dp(c, 14), T.dp(c, 8));
        diag.setBackground(T.pressable(T.round(0x22F5C451, 13, c), 0x22FFFFFF));
        diag.setOnClickListener(v -> act.startActivity(new Intent(act, DiagnosticsActivity.class)));
        actions.addView(diag);
        box.addView(actions);
        newsHolder.addView(box);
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
        return e.getClass().getSimpleName() + ": " + m;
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
        LinearLayout right = teamBlock(c, best.home, best.homeSlug, best.homeColor);
        LinearLayout left = teamBlock(c, best.away, best.awaySlug, best.awayColor);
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
            countdownView = Ui.text(c, Ui2.countdown(best.kickoff), 15f, T.GOLD, T.W_BOLD);
            countdownView.setGravity(Gravity.CENTER);
            countdownView.setSingleLine(true);
            mid.addView(countdownView);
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

    private LinearLayout teamBlock(Context c, String name, String slug, String color) {
        LinearLayout b = Ui.col(c);
        b.setGravity(Gravity.CENTER);
        FrameLayout crest = Crests.view(c, name, slug, color, 58);
        b.addView(crest);
        b.addView(Ui.space(c, 8));
        TextView t = Ui.text(c, name, 13f, T.TEXT, T.W_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(2);
        b.addView(t);
        b.setOnClickListener(v -> act.openTeam(name, slug, color));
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
        if (Store.isFavourite(act, m.home) || Store.isFavourite(act, m.away)) s += 30;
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

    private void startTicker() {
        ticker.removeCallbacksAndMessages(null);
        if (countdownView == null || heroKickoff <= 0) return;
        ticker.postDelayed(new Runnable() {
            public void run() {
                if (countdownView == null) return;
                countdownView.setText(Ui2.countdown(heroKickoff));
                ticker.postDelayed(this, 30_000);
            }
        }, 30_000);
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
        card.setBackground(T.pressable(T.round(T.SURFACE, T.R_MD, T.STROKE, 1, c), 0x22FFFFFF));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(T.dp(c, 210), ViewGroup.LayoutParams.WRAP_CONTENT);
        card.setLayoutParams(lp);
        card.setOnClickListener(v -> act.openMatch(m.id));
        Ui.press(card);

        LinearLayout top = Ui.row(c);
        top.addView(Ui.pill(c, "● " + (m.minute.length() == 0 ? "مباشر" : m.minute), Color.WHITE, T.LIVE));
        top.addView(Ui.hspace(c, 6));
        TextView comp = Ui.text(c, m.compName, 10.5f, T.TEXT_MUTE, T.W_REG);
        top.addView(comp);
        card.addView(top);
        card.addView(Ui.space(c, 10));

        LinearLayout line = Ui.row(c);
        line.addView(Crests.view(c, m.home, m.homeSlug, m.homeColor, 26));
        TextView hn = Ui.text(c, m.home, 12f, T.TEXT, T.W_MED);
        hn.setSingleLine(true);
        hn.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        hlp.setMarginStart(T.dp(c, 6));
        line.addView(hn, hlp);
        TextView sc = Ui.text(c, (m.hs >= 0 ? m.hs : 0) + " - " + (m.as >= 0 ? m.as : 0), 15f, T.GOLD, T.W_BLACK);
        sc.setPadding(T.dp(c, 8), 0, T.dp(c, 8), 0);
        line.addView(sc);
        TextView an = Ui.text(c, m.away, 12f, T.TEXT, T.W_MED);
        an.setSingleLine(true);
        an.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        alp.setMarginEnd(T.dp(c, 6));
        line.addView(an, alp);
        line.addView(Crests.view(c, m.away, m.awaySlug, m.awayColor, 26));
        card.addView(line);
        return card;
    }

    // ---- news slider --------------------------------------------------------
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
        FrameLayout card = new FrameLayout(c);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(T.dp(c, 268), T.dp(c, 168));
        card.setLayoutParams(lp);
        GradientDrawable base = new GradientDrawable();
        base.setColor(T.SURFACE2);
        base.setCornerRadius(T.dpf(c, T.R_MD));
        card.setBackground(base);
        card.setClipToOutline(true);

        ImageView img = new ImageView(c);
        img.setScaleType(ImageView.ScaleType.CENTER_CROP);
        card.addView(img, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        fillImage(img, n, T.R_MD);

        View scrim = new View(c);
        scrim.setBackground(new GradientDrawable(GradientDrawable.Orientation.BOTTOM_TOP,
                new int[]{0xEE0B0614, 0x880B0614, 0x220B0614}));
        card.addView(scrim, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout text = Ui.col(c);
        text.setPadding(T.dp(c, 12), T.dp(c, 12), T.dp(c, 12), T.dp(c, 12));
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.BOTTOM;
        card.addView(text, tlp);

        TextView src = Ui.text(c, n.source, 10f, T.GOLD, T.W_BOLD);
        text.addView(src);
        text.addView(Ui.space(c, 4));
        TextView title = Ui.text(c, n.title, 13.5f, T.TEXT, T.W_BOLD);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        text.addView(title);

        card.setOnClickListener(v -> openArticle(n));
        return card;
    }

    // ---- news list ----------------------------------------------------------
    private void buildNews(List<Api.News> items) {
        Context c = act;
        newsHolder.removeAllViews();
        newsHolder.addView(Ui.sectionHeader(c, "آخر أخبار الكورة", "كل الأخبار"));
        LinearLayout list = Ui.col(c);
        list.setPadding(T.dp(c, 16), 0, T.dp(c, 16), 0);
        List<Api.News> ordered = new ArrayList<>();
        for (Api.News n : items) if (n.image != null && n.image.startsWith("http")) ordered.add(n);
        for (Api.News n : items) if (n.image == null || !n.image.startsWith("http")) ordered.add(n);
        int shown = 0;
        for (final Api.News n : ordered) {
            if (shown >= 14) break;
            list.addView(newsRow(c, n));
            list.addView(Ui.space(c, 10));
            shown++;
        }
        if (shown == 0) {
            newsHolder.addView(Ui.empty(c, "مفيش أخبار دلوقتي", "جرّب تحديث بعد شوية", null, null));
            return;
        }
        newsHolder.addView(list);
        Ui.enterAll(list, 30);
    }

    private View newsRow(Context c, final Api.News n) {
        LinearLayout row = Ui.row(c);
        row.setPadding(T.dp(c, 10), T.dp(c, 10), T.dp(c, 10), T.dp(c, 10));
        row.setBackground(T.pressable(T.round(T.SURFACE, T.R_MD, T.STROKE, 1, c), 0x22FFFFFF));
        row.setOnClickListener(v -> openArticle(n));
        Ui.press(row);

        LinearLayout text = Ui.col(c);
        TextView title = Ui.text(c, n.title, 13.5f, T.TEXT, T.W_MED);
        title.setMaxLines(2);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        text.addView(title);
        text.addView(Ui.space(c, 6));
        LinearLayout meta = Ui.row(c);
        meta.addView(Ui.pill(c, n.local ? "مصري" : "عالمي", n.local ? T.GOLD : T.TEXT_DIM, n.local ? 0x22F5C451 : 0x1AFFFFFF));
        meta.addView(Ui.hspace(c, 6));
        String ago = Ui2.ago(n.time);
        meta.addView(Ui.text(c, "الآن".equals(ago) ? n.source : n.source + " · " + ago, 10.5f, T.TEXT_MUTE, T.W_REG));
        text.addView(meta);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMarginStart(T.dp(c, 10));
        row.addView(text, tlp);

        boolean hasPicture = n.image != null && n.image.startsWith("http");
        if (hasPicture) {
            FrameLayout thumb = new FrameLayout(c);
            GradientDrawable ph = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{T.SURFACE3, T.SURFACE2});
            ph.setCornerRadius(T.dpf(c, T.R_SM));
            thumb.setBackground(ph);
            thumb.setClipToOutline(true);
            ImageView iv = new ImageView(c);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            thumb.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            fillImage(iv, n, T.R_SM);
            row.addView(thumb, new LinearLayout.LayoutParams(T.dp(c, 84), T.dp(c, 66)));
        } else {
            row.addView(sourceBlock(c, n.source), new LinearLayout.LayoutParams(T.dp(c, 84), T.dp(c, 66)));
        }
        return row;
    }

    /** Article image when the feed carries one, otherwise the page's own og:image. */
    private void fillImage(final ImageView iv, final Api.News n, final int radius) {
        if (n.image != null && n.image.startsWith("http")) {
            Crests.loadInto(iv, n.image, radius);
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
        act.startActivity(i);
    }
}
