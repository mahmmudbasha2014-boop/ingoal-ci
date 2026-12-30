package app.mahmoud.kora;

import android.app.Activity;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The article itself: read in place, in the app's own type, with a way out to the original site. */
public class ArticleActivity extends Activity {

    private String url;
    private static final int HEADER_TITLE_ID = 0x7f0a1234;
    private String title;
    private String source;
    private int section = 0;
    private LinearLayout body;
    private ScrollView scroll;
    private WebView web;
    private ProgressBar progress;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init(this);
        url = getIntent().getStringExtra("url");
        title = getIntent().getStringExtra("title");
        source = getIntent().getStringExtra("source");
        section = getIntent().getIntExtra("section", 0);
        getWindow().setStatusBarColor(0xFF2A1745);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(T.PAGE);

        LinearLayout bar = Ui.row(this);
        GradientDrawable hg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF2E1A4E, 0xFF22123A});
        bar.setBackground(hg);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(T.dp(this, 12), Ui.statusBarHeight(this) + T.dp(this, 8), T.dp(this, 12), T.dp(this, 10));
        bar.addView(Ui.iconButton(this, R.drawable.ic_back, 38, this::finish));
        LinearLayout titles = Ui.col(this);
        TextView t = Ui.text(this, title == null ? "" : title, 12f, T.TEXT, T.W_BOLD);
        t.setId(HEADER_TITLE_ID);
        t.setMaxLines(2);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titles.addView(t);
        if (source != null) titles.addView(Ui.text(this, source, 10f, T.TEXT_DIM, T.W_REG));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tlp.setMargins(T.dp(this, 10), 0, T.dp(this, 10), 0);
        bar.addView(titles, tlp);
        bar.addView(Ui.iconButton(this, R.drawable.ic_share, 38, () -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, (title == null ? "" : title) + "\n" + url);
            startActivity(Intent.createChooser(i, "شارك الخبر"));
        }));
        root.addView(bar);

        if (section != 0) {
            LinearLayout banner = Ui.col(this);
            banner.setBackgroundColor(0xFF1B0F2E);
            banner.setPadding(T.dp(this, 16), T.dp(this, 10), T.dp(this, 16), T.dp(this, 10));
            banner.addView(Ui.text(this, section == 1 ? "أخبار مصر" : "أخبار العالم", 17f, T.TEXT, T.W_BLACK));
            View rule = new View(this);
            rule.setBackgroundColor(T.GOLD);
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(T.dp(this, 44), T.dp(this, 3));
            rlp.topMargin = T.dp(this, 7);
            banner.addView(rule, rlp);
            root.addView(banner);
        }

        LinearLayout shareBar = Ui.row(this);
        shareBar.setBackgroundColor(T.CARD);
        shareBar.setGravity(Gravity.CENTER);
        shareBar.setPadding(T.dp(this, 12), T.dp(this, 8), T.dp(this, 12), T.dp(this, 8));
        TextView shareBtn = Ui.text(this, "شارك الخبر", 11.5f, T.INK_DIM, T.W_MED);
        shareBtn.setPadding(T.dp(this, 18), T.dp(this, 7), T.dp(this, 18), T.dp(this, 7));
        shareBtn.setBackground(T.pressable(T.round(T.CARD_SOFT, 14, this), 0x1A000000));
        shareBtn.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, (title == null ? "" : title) + "\n" + url);
            startActivity(Intent.createChooser(i, "شارك الخبر"));
        });
        TextView copyBtn = Ui.text(this, "انسخ الرابط", 11.5f, T.INK_DIM, T.W_MED);
        copyBtn.setPadding(T.dp(this, 18), T.dp(this, 7), T.dp(this, 18), T.dp(this, 7));
        copyBtn.setBackground(T.pressable(T.round(T.CARD_SOFT, 14, this), 0x1A000000));
        copyBtn.setOnClickListener(v -> {
            android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText("link", url == null ? "" : url));
            android.widget.Toast.makeText(this, "الرابط اتنسخ", android.widget.Toast.LENGTH_SHORT).show();
        });
        shareBar.addView(shareBtn);
        shareBar.addView(Ui.hspace(this, 10));
        shareBar.addView(copyBtn);
        root.addView(shareBar);

        progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(T.GOLD));
        root.addView(progress, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, T.dp(this, 3)));

        scroll = Ui.scroll(this);
        body = Ui.col(this);
        body.setPadding(T.dp(this, 12), T.dp(this, 12), T.dp(this, 12), T.dp(this, 20));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout foot = Ui.row(this);
        foot.setPadding(T.dp(this, 16), T.dp(this, 10), T.dp(this, 16), T.dp(this, 12));
        foot.setBackgroundColor(T.CARD);
        foot.setGravity(Gravity.CENTER);
        TextView open = Ui.text(this, "افتح في المتصفح", 12f, T.GOLD_DEEP, T.W_BOLD);
        open.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))));
        foot.addView(open);
        root.addView(foot);

        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        setContentView(root);
        load();
    }

    private void load() {
        if (url == null) {
            finish();
            return;
        }
        showSkeleton();
        Bg.run(() -> {
            String html = null;
            try {
                html = Net.getLimited(url, 500_000);
            } catch (Exception ignored) {
            }
            final Article a = html == null ? null : parse(html);
            Bg.ui(() -> {
                if (a != null && a.paragraphs.size() > 0) render(a);
                else openWeb();
            });
        });
    }

    private void showSkeleton() {
        body.removeAllViews();
        for (int i = 0; i < 4; i++) {
            View line = new View(this);
            line.setBackground(T.round(T.CARD_SOFT, 6, this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, T.dp(this, i == 0 ? 90 : 14));
            lp.bottomMargin = T.dp(this, 10);
            body.addView(line, lp);
        }
    }

    private static class Article {
        String title;
        String image;
        String meta;
        List<String> paragraphs = new ArrayList<>();
    }

    private static final Pattern P_OGIMG = Pattern.compile("<meta[^>]+property=[\"']og:image[\"'][^>]+content=[\"']([^\"']+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_OGTITLE = Pattern.compile("<meta[^>]+property=[\"']og:title[\"'][^>]+content=[\"']([^\"']+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_TITLE = Pattern.compile("<title[^>]*>(.*?)</title>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern P_P = Pattern.compile("<p[^>]*>(.*?)</p>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern P_TIME = Pattern.compile("<meta[^>]+property=[\"']article:published_time[\"'][^>]+content=[\"']([^\"']+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern P_H1 = Pattern.compile("<h1[^>]*>(.*?)</h1>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern P_BODY = Pattern.compile("<(article|div)[^>]+class=[\"'][^\"']*(article|body|content|story)[^\"']*[\"'][^>]*>(.*?)</\1>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern P_LD = Pattern.compile("<script[^>]+application/ld\\+json[^>]*>(.*?)</script>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern P_LD_BODY = Pattern.compile("\"articleBody\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern P_LD_HEAD = Pattern.compile("\"headline\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern P_LD_IMG = Pattern.compile("\"image\"\\s*:\\s*(?:\"([^\"]+)\"|\\{[^}]*\"url\"\\s*:\\s*\"([^\"]+)\")");
    private static final Pattern P_IMG = Pattern.compile("<img[^>]+src=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);

    /** Reads the article out of the page: its own picture, its title and its paragraphs. */
    private static final String[] MONTHS_AR = {"يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};

    /** "2026-12-21T06:00:00" reads as a machine stamp; the screen shows "21 ديسمبر 2026 · 6:00 ص". */
    private static String prettyDate(String iso) {
        if (iso == null) return "";
        String v = iso.trim();
        if (v.length() < 10) return "";
        try {
            int y = Integer.parseInt(v.substring(0, 4));
            int mo = Integer.parseInt(v.substring(5, 7));
            int d = Integer.parseInt(v.substring(8, 10));
            StringBuilder sb = new StringBuilder();
            sb.append(d).append(" ").append(MONTHS_AR[Math.max(0, Math.min(11, mo - 1))]).append(" ").append(y);
            if (v.length() >= 16 && v.charAt(10) == 'T') {
                int h = Integer.parseInt(v.substring(11, 13));
                int mi = Integer.parseInt(v.substring(14, 16));
                String suffix = h < 12 ? "ص" : "م";
                int h12 = h % 12;
                if (h12 == 0) h12 = 12;
                sb.append(" · ").append(h12).append(":").append(mi < 10 ? "0" + mi : String.valueOf(mi)).append(" ").append(suffix);
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private static String unescapeJson(String v) {
        StringBuilder b = new StringBuilder(v.length());
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            if (c != '\\' || i + 1 >= v.length()) { b.append(c); continue; }
            char n = v.charAt(++i);
            switch (n) {
                case 'n': b.append('\n'); break;
                case 't': b.append(' '); break;
                case 'r': break;
                case 'u':
                    if (i + 4 < v.length()) {
                        try {
                            b.append((char) Integer.parseInt(v.substring(i + 1, i + 5), 16));
                            i += 4;
                        } catch (NumberFormatException e) { }
                    }
                    break;
                default: b.append(n);
            }
        }
        return b.toString();
    }

    private static Article parse(String html) {
        Article a = new Article();
        Matcher m = P_OGTITLE.matcher(html);
        if (m.find()) a.title = clean(m.group(1));
        m = P_H1.matcher(html);
        if (m.find()) {
            String h1 = clean(m.group(1));
            if (h1.length() > 12) a.title = h1;
        }
        if (a.title == null) {
            m = P_TITLE.matcher(html);
            if (m.find()) a.title = clean(m.group(1));
        }
        m = P_TIME.matcher(html);
        if (m.find()) a.meta = m.group(1);

        // structured data first: the page states its own headline, body and picture there
        Matcher ld = P_LD.matcher(html);
        while (ld.find()) {
            String json = ld.group(1);
            Matcher lb = P_LD_BODY.matcher(json);
            if (lb.find()) {
                String body = unescapeJson(lb.group(1));
                for (String part : body.split("\\r?\\n+")) {
                    String text = clean(part);
                    if (text.length() >= 20) a.paragraphs.add(text);
                }
                Matcher lh = P_LD_HEAD.matcher(json);
                if (lh.find()) a.title = clean(unescapeJson(lh.group(1)));
                Matcher li = P_LD_IMG.matcher(json);
                if (li.find()) a.image = li.group(1) != null ? li.group(1) : li.group(2);
                break;
            }
        }
        if (!a.paragraphs.isEmpty()) return a;

        // the article block itself, so the page's "most read" list is not mistaken for the story
        String block = html;
        Matcher b = P_BODY.matcher(html);
        String best = null;
        while (b.find()) {
            String candidate = b.group(3);
            if (best == null || candidate.length() > best.length()) best = candidate;
        }
        if (best != null && best.length() > 300) block = best;

        m = P_P.matcher(block);
        while (m.find()) {
            String text = clean(m.group(1));
            if (text.length() < 40) continue;
            if (text.contains("حقوق النشر") || text.contains("جميع الحقوق")) continue;
            a.paragraphs.add(text);
        }

        // a picture from the story itself beats the site's logo in og:image
        m = P_IMG.matcher(block);
        while (m.find()) {
            String src = m.group(1);
            String low = src.toLowerCase();
            if (low.contains("logo") || low.contains("icon") || low.endsWith(".gif")) continue;
            a.image = src;
            break;
        }
        if (a.image == null) {
            m = P_OGIMG.matcher(html);
            if (m.find()) a.image = m.group(1);
        }
        return a;
    }

    private static String clean(String raw) {
        String s = raw.replaceAll("(?is)<script.*?</script>", " ")
                .replaceAll("(?is)<style.*?</style>", " ")
                .replaceAll("(?s)<[^>]+>", " ")
                .replace("&nbsp;", " ").replace("&quot;", "\"").replace("&#39;", "'")
                .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&ldquo;", "\u201C").replace("&rdquo;", "\u201D")
                .replace("&hellip;", "…").replace("&mdash;", "—").replace("&ndash;", "–");
        s = s.replaceAll("&#\\d+;", "").replaceAll("&[a-zA-Z]+;", " ");
        s = s.replaceAll("\\s+([،,.!؟?:؛])", "$1").replaceAll("\\s{2,}", " ").trim();
        return s.replaceAll("\\s+", " ").trim();
    }

    private void render(Article a) {
        progress.setVisibility(View.GONE);
        body.removeAllViews();

        LinearLayout card = Ui.col(this);
        card.setBackground(T.round(T.CARD, T.R_CARD, this));
        card.setElevation(T.dpf(this, 1.2f));
        card.setPadding(T.dp(this, 14), T.dp(this, 14), T.dp(this, 14), T.dp(this, 18));

        if (a.image != null && a.image.startsWith("http")) {
            FrameLayout pic = new FrameLayout(this);
            pic.setBackgroundColor(T.CARD_SOFT);
            pic.setClipToOutline(true);
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            pic.addView(iv, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            Crests.loadInto(iv, a.image, 14);
            card.addView(pic, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, T.dp(this, 190)));
            card.addView(Ui.space(this, 12));
        }

        if (a.title != null && a.title.length() > 12) {
            TextView barTitle = findViewById(HEADER_TITLE_ID);
            if (barTitle != null) barTitle.setText(a.title);
        }
        TextView head = Ui.text(this, a.title != null && a.title.length() > 0 ? a.title : (title == null ? "" : title),
                17f, T.INK, T.W_BOLD);
        card.addView(head);
        card.addView(Ui.space(this, 8));

        LinearLayout meta = Ui.row(this);
        meta.setGravity(Gravity.CENTER_VERTICAL);
        TextView src = Ui.text(this, source == null ? "IN GOAL" : source, 10f, T.INK, T.W_BOLD);
        src.setPadding(T.dp(this, 8), T.dp(this, 3), T.dp(this, 8), T.dp(this, 3));
        src.setBackground(T.round(T.GOLD, 9, this));
        meta.addView(src);
        meta.addView(Ui.hspace(this, 8));
        meta.addView(Ui.text(this, prettyDate(a.meta), 10f, T.INK_MUTE, T.W_REG));
        card.addView(meta);

        View rule = new View(this);
        rule.setBackgroundColor(T.LINE);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, T.dp(this, 0.8f)));
        rlp.topMargin = T.dp(this, 12);
        rlp.bottomMargin = T.dp(this, 4);
        card.addView(rule, rlp);

        for (String p : a.paragraphs) {
            TextView tv = Ui.text(this, p, 15f, T.INK, T.W_REG);
            tv.setLineSpacing(T.dpf(this, 8), 1f);
            tv.setPadding(0, T.dp(this, 10), 0, 0);
            card.addView(tv);
        }

        body.addView(card);
        addTags(a);
        addRelated();
        scroll.scrollTo(0, 0);
    }

    /** Tags come from the article itself: its section and any competition its headline names. */
    private void addTags(Article a) {
        java.util.LinkedHashSet<String> tags = new java.util.LinkedHashSet<>();
        if (section == 1) tags.add("أخبار مصر");
        else if (section == 2) tags.add("أخبار العالم");
        String text = a.title == null ? "" : a.title;
        for (Api.Comp c : Api.COMPS) {
            if (tags.size() >= 3) break;
            if (c.name != null && c.name.length() > 2 && text.contains(c.name)) tags.add(c.name);
        }
        if (tags.isEmpty()) return;
        LinearLayout wrap = Ui.row(this);
        wrap.setPadding(T.dp(this, 4), T.dp(this, 14), T.dp(this, 4), 0);
        for (String t : tags) {
            TextView chip = Ui.text(this, t, 11f, T.GOLD_DEEP, T.W_MED);
            chip.setPadding(T.dp(this, 10), T.dp(this, 5), T.dp(this, 10), T.dp(this, 5));
            chip.setBackground(T.round(0x00FFFFFF, 10, T.GOLD_DEEP, 1, this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(T.dp(this, 6));
            chip.setLayoutParams(lp);
            wrap.addView(chip);
        }
        body.addView(wrap);
    }

    /** Other headlines from the same feeds, so the reader has somewhere to go after the last line. */
    private void addRelated() {
        Bg.run(() -> {
            List<Api.News> pool = new ArrayList<>();
            try {
                pool.addAll(Api.localNews(false));
            } catch (Exception ignored) {
            }
            try {
                pool.addAll(Api.worldNews(false));
            } catch (Exception ignored) {
            }
            final List<Api.News> picks = new ArrayList<>();
            for (Api.News n : pool) {
                if (n == null || n.title == null || n.title.length() < 10) continue;
                if (url != null && url.equals(n.link)) continue;
                picks.add(n);
                if (picks.size() == 3) break;
            }
            if (picks.isEmpty()) return;
            Bg.ui(() -> {
                body.addView(Ui.space(this, 18));
                LinearLayout head = Ui.row(this);
                head.setPadding(T.dp(this, 4), 0, T.dp(this, 4), T.dp(this, 8));
                head.addView(Ui.text(this, "نرشح لكم", 14f, T.INK, T.W_BOLD));
                body.addView(head);
                for (final Api.News n : picks) {
                    LinearLayout row = Ui.row(this);
                    row.setPadding(T.dp(this, 8), T.dp(this, 8), T.dp(this, 8), T.dp(this, 8));
                    row.setBackground(T.pressable(T.round(T.CARD, 18, this), 0x1A000000));
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                    lp.bottomMargin = T.dp(this, 8);
                    row.setLayoutParams(lp);
                    android.widget.FrameLayout thumb = new android.widget.FrameLayout(this);
                    thumb.setBackground(T.round(T.CARD_SOFT, 12, this));
                    thumb.setClipToOutline(true);
                    android.widget.ImageView iv = new android.widget.ImageView(this);
                    iv.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
                    thumb.addView(iv, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                    row.addView(thumb, new LinearLayout.LayoutParams(T.dp(this, 92), T.dp(this, 66)));
                    if (n.image != null && n.image.startsWith("http")) Crests.loadInto(iv, n.image, 12);
                    TextView t = Ui.text(this, n.title, 12.5f, T.INK, T.W_BOLD);
                    t.setMaxLines(3);
                    t.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
                    tlp.setMarginStart(T.dp(this, 10));
                    row.addView(t, tlp);
                    row.setOnClickListener(v -> {
                        Intent i = new Intent(this, ArticleActivity.class);
                        i.putExtra("url", n.link);
                        i.putExtra("title", n.title);
                        i.putExtra("source", n.source);
                        i.putExtra("section", n.local ? 1 : 2);
                        startActivity(i);
                        finish();
                    });
                    body.addView(row);
                }
            });
        });
    }

    /** Anything the reader could not pull out of the page falls back to the page itself. */
    private void openWeb() {
        progress.setVisibility(View.GONE);
        body.removeAllViews();
        if (web == null) {
            web = new WebView(this);
            WebSettings s = web.getSettings();
            s.setJavaScriptEnabled(true);
            s.setLoadWithOverviewMode(true);
            s.setUseWideViewPort(true);
            s.setDomStorageEnabled(true);
            s.setUserAgentString(Api.DESKTOP_UA);
            web.setBackgroundColor(T.CARD);
            web.setWebViewClient(new WebViewClient());
            web.setWebChromeClient(new WebChromeClient() {
                @Override
                public void onProgressChanged(WebView view, int newProgress) {
                    progress.setProgress(newProgress);
                    progress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
                }
            });
        }
        body.addView(web, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, getResources().getDisplayMetrics().heightPixels - T.dp(this, 180)));
        web.loadUrl(url);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
