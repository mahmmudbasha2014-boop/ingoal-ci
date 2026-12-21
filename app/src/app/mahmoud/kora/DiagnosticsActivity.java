package app.mahmoud.kora;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** Shows which host failed, in Arabic, with one button to send the report. */
public class DiagnosticsActivity extends Activity {

    private LinearLayout body;
    private List<Diag.Probe> probes;
    private TextView summary;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init(this);
        getWindow().setStatusBarColor(T.BG);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(T.BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout bar = Ui.row(this);
        bar.setPadding(T.dp(this, 12), Ui.statusBarHeight(this) + T.dp(this, 8), T.dp(this, 12), T.dp(this, 8));
        bar.addView(Ui.iconButton(this, R.drawable.ic_back, 38, this::finish));
        TextView t = Ui.text(this, "تشخيص الشبكة", 15f, T.TEXT, T.W_BOLD);
        t.setGravity(Gravity.CENTER);
        bar.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(Ui.iconButton(this, R.drawable.ic_refresh, 38, this::runProbes));
        root.addView(bar);

        summary = Ui.text(this, "بيفحص…", 12.5f, T.TEXT_DIM, T.W_MED);
        summary.setPadding(T.dp(this, 18), T.dp(this, 4), T.dp(this, 18), T.dp(this, 8));
        root.addView(summary);

        ScrollView scroll = Ui.scroll(this);
        body = Ui.col(this);
        body.setPadding(T.dp(this, 16), 0, T.dp(this, 16), T.dp(this, 16));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout foot = Ui.row(this);
        foot.setGravity(Gravity.CENTER);
        foot.setPadding(T.dp(this, 16), T.dp(this, 10), T.dp(this, 16), T.dp(this, 16));
        TextView send = Ui.text(this, "ابعت التقرير", 13f, T.BG, T.W_BOLD);
        send.setPadding(T.dp(this, 20), T.dp(this, 10), T.dp(this, 20), T.dp(this, 10));
        send.setBackground(T.pressableGradient(T.GOLD, T.GOLD_DEEP, 14, this));
        send.setOnClickListener(v -> share());
        foot.addView(send);
        root.addView(foot);

        setContentView(root);
        runProbes();
    }

    private void runProbes() {
        body.removeAllViews();
        summary.setText("بيفحص…");
        Bg.run(() -> {
            final List<Diag.Probe> ps = Diag.probes();
            Diag.run(ps);
            Bg.ui(() -> {
                probes = ps;
                render();
            });
        });
    }

    private void render() {
        body.removeAllViews();
        int ok = 0;
        for (Diag.Probe p : probes) if (p.ok) ok++;
        summary.setText(ok + " من " + probes.size() + " مصادر شغالة من الشبكة الحالية");
        TextView dev = Ui.text(this, "IN GOAL " + Diag.version(this) + " · أندرويد " + android.os.Build.VERSION.RELEASE
                + " · " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL + "\n" + Diag.deviceLine(this),
                10.5f, T.TEXT_MUTE, T.W_REG);
        dev.setPadding(T.dp(this, 18), 0, T.dp(this, 18), T.dp(this, 8));
        ((android.view.ViewGroup) summary.getParent()).addView(dev, ((android.view.ViewGroup) summary.getParent()).indexOfChild(summary) + 1);
        for (Diag.Probe p : probes) {
            LinearLayout row = Ui.row(this);
            row.setPadding(T.dp(this, 12), T.dp(this, 10), T.dp(this, 12), T.dp(this, 10));
            row.setBackground(T.round(T.SURFACE, T.R_SM, this));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = T.dp(this, 6);
            row.setLayoutParams(lp);
            row.addView(Ui.dot(this, p.ok ? T.WIN : T.LOSS));
            row.addView(Ui.hspace(this, 8));
            LinearLayout txt = Ui.col(this);
            txt.addView(Ui.text(this, p.label, 12.5f, T.TEXT, T.W_MED));
            String sub = p.result + (p.ms > 0 ? " · " + p.ms + "ms" : "");
            if (!p.ok && p.detail != null && p.detail.length() > 0) sub += " · " + p.detail;
            TextView d = Ui.text(this, sub, 10.5f, p.ok ? T.TEXT_MUTE : T.LOSS, T.W_REG);
            d.setMaxLines(2);
            txt.addView(d);
            row.addView(txt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            body.addView(row);
        }
        TextView note = Ui.text(this, "لو كل المصادر فاشلة، المشكلة في الشبكة أو في حجب من المشغّل. لو بعضها شغال وبعضها لأ، ابعت التقرير وهنعرف بالظبط إيه اللي بيتحجب.", 11f, T.TEXT_MUTE, T.W_REG);
        note.setPadding(0, T.dp(this, 10), 0, 0);
        body.addView(note);
    }

    private void share() {
        if (probes == null) return;
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, Diag.report(this, probes));
        startActivity(Intent.createChooser(i, "ابعت تقرير التشخيص"));
    }
}
