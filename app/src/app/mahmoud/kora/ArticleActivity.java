package app.mahmoud.kora;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.content.Intent;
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
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** The article itself, opened in place, with a way out to the original site. */
public class ArticleActivity extends Activity {

    private WebView web;
    private String url;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        url = getIntent().getStringExtra("url");
        String title = getIntent().getStringExtra("title");
        String source = getIntent().getStringExtra("source");
        getWindow().setStatusBarColor(0xFF2A1745);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(T.PAGE);

        LinearLayout bar = Ui.row(this);
        GradientDrawable hg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xFF2E1A4E, 0xFF22123A});
        bar.setBackground(hg);
        bar.setPadding(T.dp(this, 12), Ui.statusBarHeight(this) + T.dp(this, 8), T.dp(this, 12), T.dp(this, 10));
        bar.addView(Ui.iconButton(this, R.drawable.ic_back, 38, this::finish));
        LinearLayout titles = Ui.col(this);
        TextView t = Ui.text(this, title == null ? "" : title, 12.5f, T.TEXT, T.W_BOLD);
        t.setMaxLines(2);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titles.addView(t);
        if (source != null) titles.addView(Ui.text(this, source, 10.5f, T.TEXT_DIM, T.W_REG));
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

        ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setMax(100);
        progress.setProgressTintList(android.content.res.ColorStateList.valueOf(T.GOLD));
        root.addView(progress, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, T.dp(this, 3)));

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setDomStorageEnabled(true);
        s.setUserAgentString(Net.UA);
        web.setBackgroundColor(T.CARD);
        web.setWebViewClient(new WebViewClient());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setProgress(newProgress);
                progress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
            }
        });
        web.loadUrl(url == null ? "about:blank" : url);
        root.addView(web, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout foot = Ui.row(this);
        foot.setPadding(T.dp(this, 16), T.dp(this, 10), T.dp(this, 16), T.dp(this, 10));
        foot.setBackgroundColor(T.CARD);
        foot.setGravity(Gravity.CENTER);
        TextView open = Ui.text(this, "افتح في المتصفح", 12f, T.GOLD_DEEP, T.W_BOLD);
        open.setOnClickListener(v -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))));
        foot.addView(open);
        root.addView(foot);

        root.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
        setContentView(root);
    }

    @Override
    public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
