package app.mahmoud.kora;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Search teams and competitions, straight from what the app already knows. */
public class SearchActivity extends Activity {

    private LinearLayout results;
    private EditText input;
    private final Map<String, String[]> teams = new LinkedHashMap<>(); // name -> {slug, color}

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Net.init(this);
        Crests.init(this);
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

        input = new EditText(this);
        input.setHint("دوّر على فريق أو بطولة");
        input.setHintTextColor(T.INK_MUTE);
        input.setTextColor(T.INK);
        input.setTextSize(14f);
        input.setTypeface(T.font(this, T.W_MED));
        input.setSingleLine(true);
        input.setBackground(T.round(T.CARD, 16, this));
        input.setPadding(T.dp(this, 14), T.dp(this, 8), T.dp(this, 14), T.dp(this, 8));
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        ilp.setMargins(T.dp(this, 8), 0, T.dp(this, 4), 0);
        bar.addView(input, ilp);
        root.addView(bar);

        ScrollView scroll = Ui.scroll(this);
        results = Ui.col(this);
        results.setPadding(T.dp(this, 16), T.dp(this, 8), T.dp(this, 16), T.dp(this, 24));
        scroll.addView(results);
        root.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.setLayoutDirection(android.view.View.LAYOUT_DIRECTION_RTL);
        setContentView(root);

        input.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {
            }

            public void onTextChanged(CharSequence s, int a, int b, int c) {
                show(s.toString().trim());
            }

            public void afterTextChanged(Editable s) {
            }
        });

        show("");
        loadTeams();
    }

    private void loadTeams() {
        Bg.run(() -> {
            for (int d = -2; d <= 2; d++) {
                try {
                    for (Api.Match m : Api.matches(d, false)) {
                        teams.put(m.home, new String[]{m.homeSlug, m.homeColor});
                        teams.put(m.away, new String[]{m.awaySlug, m.awayColor});
                    }
                } catch (Exception ignored) {
                }
            }
            for (String f : Store.favourites(this)) {
                String n = Store.favName(f);
                if (!teams.containsKey(n)) teams.put(n, new String[]{Store.favSlug(f), Store.favColor(f)});
            }
            Bg.ui(() -> show(input.getText().toString().trim()));
        });
    }

    private void show(String q) {
        results.removeAllViews();
        results.addView(Ui.text(this, q.length() == 0 ? "البطولات" : "النتايج", 12f, T.INK_MUTE, T.W_BOLD));
        results.addView(Ui.space(this, 8));

        int hits = 0;
        for (Api.Comp comp : Api.COMPS) {
            if (q.length() > 0 && !comp.name.contains(q)) continue;
            if (q.length() == 0 && !comp.table) continue;
            results.addView(compRow(comp));
            results.addView(Ui.space(this, 6));
            hits++;
        }
        if (q.length() > 0) {
            results.addView(Ui.space(this, 10));
            results.addView(Ui.text(this, "الفرق", 12f, T.INK_MUTE, T.W_BOLD));
            results.addView(Ui.space(this, 8));
            for (Map.Entry<String, String[]> e : teams.entrySet()) {
                if (!e.getKey().contains(q)) continue;
                results.addView(teamRow(e.getKey(), e.getValue()[0], e.getValue()[1]));
                results.addView(Ui.space(this, 6));
                hits++;
            }
        }
        if (hits == 0) results.addView(Ui.empty(this, "مفيش نتايج", "جرّب اسم تاني", null, null));
    }

    private View compRow(final Api.Comp comp) {
        LinearLayout row = Ui.row(this);
        row.setPadding(T.dp(this, 14), T.dp(this, 12), T.dp(this, 14), T.dp(this, 12));
        row.setBackground(T.pressable(T.round(T.CARD, T.R_MD, this), 0x22FFFFFF));
        row.addView(Ui.icon(this, R.drawable.ic_trophy, T.GOLD, 20, 0));
        row.addView(Ui.hspace(this, 10));
        row.addView(Ui.text(this, comp.name, 13f, T.INK, T.W_MED));
        row.addView(Ui.flex(this));
        row.addView(Ui.text(this, comp.group, 10.5f, T.INK_MUTE, T.W_REG));
        row.setOnClickListener(v -> {
            Intent i = new Intent(this, MainActivity.class);
            i.putExtra("tab", MainActivity.TAB_TABLE);
            i.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(i);
            finish();
        });
        return row;
    }

    private View teamRow(final String name, final String slug, final String color) {
        LinearLayout row = Ui.row(this);
        row.setPadding(T.dp(this, 14), T.dp(this, 10), T.dp(this, 14), T.dp(this, 10));
        row.setBackground(T.pressable(T.round(T.CARD, T.R_MD, this), 0x22FFFFFF));
        row.addView(Crests.view(this, name, slug, color, 26));
        row.addView(Ui.hspace(this, 10));
        row.addView(Ui.text(this, name, 13f, T.INK, T.W_MED));
        row.addView(Ui.flex(this));
        row.addView(Ui.icon(this, R.drawable.ic_chevron, T.INK_MUTE, 16, 0));
        row.setOnClickListener(v -> {
            Intent i = new Intent(this, TeamActivity.class);
            i.putExtra("name", name);
            i.putExtra("slug", slug);
            i.putExtra("color", color);
            startActivity(i);
        });
        return row;
    }
}
