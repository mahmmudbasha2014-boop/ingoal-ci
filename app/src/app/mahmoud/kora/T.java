package app.mahmoud.kora;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.View;

/** Design system: one place for colour, type, radius, spacing and the shapes every screen uses. */
public final class T {

    // ---- colour -------------------------------------------------------------
    public static final int BG = 0xFF0E0818;
    public static final int BG2 = 0xFF150D24;
    public static final int SURFACE = 0xFF1B1129;
    public static final int SURFACE2 = 0xFF241735;
    public static final int SURFACE3 = 0xFF2E1E44;
    public static final int STROKE = 0xFF342350;
    public static final int GOLD = 0xFFF5C451;
    public static final int GOLD_DEEP = 0xFFC99A2E;
    public static final int TEXT = 0xFFFDFBFF;
    public static final int TEXT_DIM = 0xFFB7A9CE;
    public static final int TEXT_MUTE = 0xFF7C6E96;
    public static final int LIVE = 0xFFFF4D6A;
    public static final int WIN = 0xFF35C46A;
    public static final int DRAW = 0xFFF0A93B;
    public static final int LOSS = 0xFFFF5C6C;
    public static final int PURPLE = 0xFF6B3FA0;

    // FilGoal-shaped surfaces: white cards on the dark wash, ink text inside them.
    public static final int CARD = 0xFFFFFFFF;
    public static final int INK = 0xFF2E2F31;
    public static final int INK_DIM = 0xFF525252;
    public static final int INK_MUTE = 0xFF8C8D8E;
    public static final int CARD_SOFT = 0xFFF5F5F7;
    public static final int RED = 0xFFE8494A;
    public static final int HEADER = 0xFF2A1745;
    public static final int LEAGUE_LABEL = 0xFF7C6E96;
    public static final int R_CARD = 22;

    // Light page under a dark header, the way FilGoal lays out every content screen.
    public static final int PAGE = 0xFFF3F3F4;
    public static final int PAGE_ALT = 0xFFECECEE;
    public static final int LINE = 0xFFE3E3E6;

    // ---- type ---------------------------------------------------------------
    private static Typeface regular, medium, bold, black;

    public static Typeface font(Context c, int weight) {
        if (regular == null) {
            try {
                regular = Typeface.createFromAsset(c.getAssets(), "Almarai-Regular.ttf");
                medium = Typeface.createFromAsset(c.getAssets(), "Almarai-Regular.ttf");
                bold = Typeface.createFromAsset(c.getAssets(), "Almarai-Bold.ttf");
                black = Typeface.createFromAsset(c.getAssets(), "Almarai-Bold.ttf");
            } catch (Exception e) {
                regular = Typeface.DEFAULT;
                medium = Typeface.DEFAULT_BOLD;
                bold = Typeface.DEFAULT_BOLD;
                black = Typeface.DEFAULT_BOLD;
            }
        }
        switch (weight) {
            case 2: return black;
            case 1: return bold;
            case 0: return regular;
            default: return medium;
        }
    }

    public static final int W_REG = 0, W_BOLD = 1, W_BLACK = 2, W_MED = 3;

    // ---- metrics ------------------------------------------------------------
    public static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    public static float dpf(Context c, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    public static int sp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, c.getResources().getDisplayMetrics());
    }

    public static final int R_SM = 12, R_MD = 18, R_LG = 24, R_XL = 28;

    // ---- shapes -------------------------------------------------------------
    public static GradientDrawable round(int color, int radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dpf(c, radiusDp));
        return d;
    }

    public static GradientDrawable round(int color, int radiusDp, int strokeColor, int strokeDp, Context c) {
        GradientDrawable d = round(color, radiusDp, c);
        d.setStroke(dp(c, strokeDp), strokeColor);
        return d;
    }

    public static GradientDrawable gradient(int from, int to, int radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{from, to});
        d.setCornerRadius(dpf(c, radiusDp));
        return d;
    }

    public static GradientDrawable gradientV(int from, int to, int radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{from, to});
        d.setCornerRadius(dpf(c, radiusDp));
        return d;
    }

    /** Ripple wrapper so every tappable surface answers the finger. */
    public static Drawable pressable(Drawable base, int rippleColor) {
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), base, null);
    }

    public static Drawable pressable(int fill, int radiusDp, Context c) {
        return pressable(round(fill, radiusDp, c), 0x33FFFFFF);
    }

    public static Drawable pressableGradient(int from, int to, int radiusDp, Context c) {
        return pressable(gradient(from, to, radiusDp, c), 0x33FFFFFF);
    }

    public static Drawable circle(int color) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(color);
        return d;
    }

    /** Soft shadow drawn behind cards without needing a real elevation pass. */
    public static void card(View v, Context c) {
        v.setBackground(pressable(round(SURFACE, R_MD, STROKE, 1, c), 0x22FFFFFF));
        v.setElevation(dpf(c, 2));
    }

    public static int withAlpha(int color, float a) {
        return Color.argb((int) (255 * a), Color.red(color), Color.green(color), Color.blue(color));
    }

    public static int mix(int a, int b, float t) {
        return Color.rgb(
                (int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }
}
