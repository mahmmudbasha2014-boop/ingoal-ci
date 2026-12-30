package app.mahmoud.kora;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Shared widgets and motion. Every screen is built from these, so nothing drifts. */
public final class Ui {

    public static TextView text(Context c, String s, float size, int color, int weight) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(T.font(c, weight));
        t.setIncludeFontPadding(false);
        return t;
    }

    public static TextView body(Context c, String s) {
        return text(c, s, 14f, T.TEXT_DIM, T.W_REG);
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static View space(Context c, int dp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, T.dp(c, dp)));
        return v;
    }

    public static View hspace(Context c, int dp) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(T.dp(c, dp), 1));
        return v;
    }

    public static View flex(Context c) {
        View v = new View(c);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
        return v;
    }

    public static TextView pill(Context c, String s, int fg, int bg) {
        TextView t = text(c, s, 11f, fg, T.W_BOLD);
        t.setBackground(T.round(bg, 9, c));
        t.setPadding(T.dp(c, 9), T.dp(c, 4), T.dp(c, 9), T.dp(c, 4));
        return t;
    }

    /** Gold section header with a short accent bar, the app's recurring rhythm. */
    public static LinearLayout sectionHeader(Context c, String title, String action) {
        LinearLayout wrap = col(c);
        wrap.setPadding(T.dp(c, 18), T.dp(c, 18), T.dp(c, 18), T.dp(c, 8));

        LinearLayout row = row(c);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        row.addView(text(c, title, 16f, T.INK, T.W_BOLD));
        row.addView(flex(c));
        if (action != null) {
            TextView a = text(c, action, 11.5f, T.GOLD_DEEP, T.W_MED);
            a.setPadding(T.dp(c, 8), T.dp(c, 4), 0, T.dp(c, 4));
            row.addView(a);
        }
        wrap.addView(row);

        View rule = new View(c);
        rule.setBackgroundColor(T.GOLD);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(T.dp(c, 34), T.dp(c, 3));
        rlp.topMargin = T.dp(c, 6);
        wrap.addView(rule, rlp);
        return wrap;
    }

    public static ImageView icon(Context c, int res, int tint, int sizeDp, int paddingDp) {
        ImageView v = new ImageView(c);
        v.setImageResource(res);
        v.setColorFilter(tint);
        v.setPadding(T.dp(c, paddingDp), T.dp(c, paddingDp), T.dp(c, paddingDp), T.dp(c, paddingDp));
        v.setLayoutParams(new LinearLayout.LayoutParams(T.dp(c, sizeDp), T.dp(c, sizeDp)));
        return v;
    }

    /**
     * A picture slot that never looks broken: when there is no photo, or the photo fails, the block is
     * the app's own purple-to-gold gradient with the IN GOAL mark, not an empty grey rectangle.
     */
    public static FrameLayout photo(Context c, int heightDp) {
        FrameLayout box = new FrameLayout(c);
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF3A2158, 0xFF231334});
        box.setBackground(g);
        TextView mark = text(c, "IN GOAL", 13f, T.withAlpha(T.GOLD, 0.5f), T.W_BLACK);
        mark.setGravity(Gravity.CENTER);
        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT);
        mp.gravity = Gravity.CENTER;
        box.addView(mark, mp);
        ImageView iv = new ImageView(c);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        box.addView(iv, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT));
        box.setTag(iv);
        return box;
    }

    /** Puts a URL in a box made by photo(); an empty URL leaves the branded block showing. */
    public static void fillPhoto(FrameLayout box, String url) {
        Object t = box.getTag();
        if (!(t instanceof ImageView)) return;
        ImageView iv = (ImageView) t;
        if (url == null || !url.startsWith("http")) {
            iv.setImageDrawable(null);
            return;
        }
        Crests.loadInto(iv, url, 0);
    }

    public static FrameLayout iconButton(Context c, int res, int sizeDp, Runnable onClick) {
        FrameLayout f = new FrameLayout(c);
        f.setBackground(T.pressable(T.round(0x1AFFFFFF, 50, c), 0x33FFFFFF));
        f.setLayoutParams(new LinearLayout.LayoutParams(T.dp(c, sizeDp), T.dp(c, sizeDp)));
        ImageView iv = icon(c, res, T.TEXT, sizeDp - 10, 6);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(T.dp(c, sizeDp - 10), T.dp(c, sizeDp - 10));
        lp.gravity = Gravity.CENTER;
        f.addView(iv, lp);
        if (onClick != null) f.setOnClickListener(v -> onClick.run());
        return f;
    }

    // ---- motion -------------------------------------------------------------
    public static void enter(View v, int delayMs) {
        v.setAlpha(0f);
        v.setTranslationY(T.dpf(v.getContext(), 14));
        v.animate().alpha(1f).translationY(0f).setStartDelay(delayMs)
                .setDuration(260).setInterpolator(new DecelerateInterpolator(1.6f)).start();
    }

    public static void enterAll(ViewGroup group, int stepMs) {
        int i = 0;
        for (int k = 0; k < group.getChildCount(); k++) {
            View ch = group.getChildAt(k);
            if (ch.getVisibility() != View.VISIBLE) continue;
            enter(ch, Math.min(i * stepMs, 320));
            i++;
        }
    }

    public static void countTo(final TextView tv, int from, final int to) {
        if (from == to) {
            tv.setText(String.valueOf(to));
            return;
        }
        ValueAnimator a = ValueAnimator.ofInt(from, to);
        a.setDuration(420);
        a.setInterpolator(new DecelerateInterpolator());
        a.addUpdateListener(an -> tv.setText(String.valueOf(an.getAnimatedValue())));
        a.start();
    }

    public static void press(View v) {
        v.setOnTouchListener((view, e) -> {
            if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(90).start();
            else if (e.getAction() == android.view.MotionEvent.ACTION_UP || e.getAction() == android.view.MotionEvent.ACTION_CANCEL)
                view.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
            return false;
        });
    }

    // ---- states -------------------------------------------------------------
    public static LinearLayout empty(Context c, String title, String sub, String action, Runnable onAction) {
        LinearLayout box = col(c);
        box.setGravity(Gravity.CENTER);
        box.setPadding(T.dp(c, 24), T.dp(c, 44), T.dp(c, 24), T.dp(c, 44));
        TextView mark = text(c, "⚽", 34f, T.withAlpha(T.GOLD, 0.85f), T.W_REG);
        mark.setGravity(Gravity.CENTER);
        box.addView(mark);
        box.addView(space(c, 10));
        TextView t = text(c, title, 15f, T.INK, T.W_BOLD);
        t.setGravity(Gravity.CENTER);
        box.addView(t);
        if (sub != null) {
            box.addView(space(c, 6));
            TextView s = text(c, sub, 13f, T.INK_MUTE, T.W_REG);
            s.setGravity(Gravity.CENTER);
            box.addView(s);
        }
        if (action != null) {
            box.addView(space(c, 16));
            TextView b = text(c, action, 13.5f, T.BG, T.W_BOLD);
            b.setGravity(Gravity.CENTER);
            b.setBackground(T.pressableGradient(T.GOLD, T.GOLD_DEEP, 14, c));
            b.setPadding(T.dp(c, 22), T.dp(c, 10), T.dp(c, 22), T.dp(c, 10));
            if (onAction != null) b.setOnClickListener(v -> onAction.run());
            box.addView(b);
        }
        return box;
    }

    /** Shimmering placeholder block: the app never shows a bare empty rectangle while loading. */
    public static class Skeleton extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float x = -1f;
        private ValueAnimator anim;
        private int radiusDp = 14;

        public Skeleton(Context c) {
            super(c);
            p.setColor(T.SURFACE2);
        }

        public Skeleton radius(int r) {
            radiusDp = r;
            return this;
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            super.onSizeChanged(w, h, ow, oh);
            p.setShader(new LinearGradient(0, 0, w, 0,
                    new int[]{T.SURFACE2, T.SURFACE3, T.SURFACE2},
                    new float[]{0.25f, 0.5f, 0.75f}, Shader.TileMode.CLAMP));
            start();
        }

        private void start() {
            if (anim != null) anim.cancel();
            anim = ValueAnimator.ofFloat(-1f, 1f);
            anim.setDuration(1150);
            anim.setRepeatCount(ValueAnimator.INFINITE);
            anim.addUpdateListener(a -> {
                x = (float) a.getAnimatedValue();
                invalidate();
            });
            anim.start();
        }

        @Override
        protected void onDetachedFromWindow() {
            super.onDetachedFromWindow();
            if (anim != null) anim.cancel();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth();
            p.setShader(new LinearGradient(x * w - w, 0, x * w, 0,
                    new int[]{T.SURFACE2, T.SURFACE3, T.SURFACE2},
                    new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(0, 0, w, getHeight(), T.dpf(getContext(), radiusDp), T.dpf(getContext(), radiusDp), p);
        }
    }

    public static Skeleton skeleton(Context c, int heightDp, int radius) {
        Skeleton s = new Skeleton(c);
        s.radius(radius);
        s.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, T.dp(c, heightDp)));
        return s;
    }

    public static ScrollView scroll(Context c) {
        ScrollView s = new ScrollView(c);
        s.setFillViewport(true);
        s.setClipToPadding(false);
        s.setOverScrollMode(View.OVER_SCROLL_NEVER);
        return s;
    }

    public static HorizontalScrollView hscroll(Context c) {
        HorizontalScrollView h = new HorizontalScrollView(c);
        h.setHorizontalScrollBarEnabled(false);
        h.setOverScrollMode(View.OVER_SCROLL_NEVER);
        h.setClipToPadding(false);
        return h;
    }

    public static int screenWidth(Context c) {
        return c.getResources().getDisplayMetrics().widthPixels;
    }

    public static int statusBarHeight(Context c) {
        int id = c.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? c.getResources().getDimensionPixelSize(id) : T.dp(c, 24);
    }

    public static void hairline(Context c, LinearLayout parent) {
        View line = new View(c);
        line.setBackgroundColor(T.withAlpha(T.STROKE, 0.9f));
        parent.addView(line, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, T.dp(c, 0.6f))));
    }

    public static TextView dot(Context c, int color) {
        TextView t = new TextView(c);
        t.setBackground(T.circle(color));
        t.setLayoutParams(new LinearLayout.LayoutParams(T.dp(c, 7), T.dp(c, 7)));
        return t;
    }
}
