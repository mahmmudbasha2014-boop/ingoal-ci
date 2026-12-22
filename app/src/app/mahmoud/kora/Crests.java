package app.mahmoud.kora;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;

import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Club badges: a real crest when one is known, otherwise a drawn badge in the club's own colour. */
public final class Crests {

    private static final Map<String, String> URLS = new HashMap<>();
    private static final Map<String, Bitmap> MEM = new HashMap<>();
    private static LruCache<String, Bitmap> cache;
    private static ExecutorService pool = Executors.newFixedThreadPool(4);
    private static Handler main = new Handler(Looper.getMainLooper());
    private static File dir;

    public static void init(Context c) {
        if (cache != null) return;
        cache = new LruCache<String, Bitmap>((int) (Runtime.getRuntime().maxMemory() / 1024 / 6)) {
            @Override
            protected int sizeOf(String k, Bitmap b) {
                return b.getByteCount() / 1024;
            }
        };
        dir = new File(c.getCacheDir(), "crests");
        if (!dir.exists()) dir.mkdirs();
        try {
            java.io.InputStream in = c.getAssets().open("crests.json");
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
            JSONObject root = new JSONObject(new String(bos.toByteArray(), "UTF-8"));
            Iterator<String> keys = root.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                URLS.put(k, root.optString(k));
            }
        } catch (Exception ignored) {
        }
    }

    private static String norm(String s) {
        if (s == null) return "";
        String t = s.toLowerCase(Locale.US).replace('_', ' ');
        t = t.replaceAll("[^a-z0-9 ]", " ");
        t = t.replaceAll("\\b(fc|sc|cf|afc|ac|club|the)\\b", " ");
        return t.replaceAll("\\s+", " ").trim();
    }

    public static String url(String slug, String nameAr) {
        String u = URLS.get(norm(slug));
        if (u == null && nameAr != null) u = URLS.get(norm(nameAr));
        if (u == null) {
            String n = norm(slug);
            if (n.startsWith("al ")) u = URLS.get(n.substring(3));
            if (u == null) u = URLS.get("al " + n);
        }
        return u;
    }

    public static boolean has(String slug, String nameAr) {
        return url(slug, nameAr) != null;
    }

    // ---- drawn badge --------------------------------------------------------
    public static String initials(String name) {
        if (name == null) return "?";
        String clean = name.replaceAll("[\\p{Punct}]", " ").trim();
        if (clean.length() == 0) return "?";
        if (clean.startsWith("ال") && clean.length() > 4) clean = clean.substring(2);
        if (clean.length() == 0) return "?";
        String[] parts = clean.split("\\s+");
        StringBuilder sb = new StringBuilder();
        if (parts.length == 0 || parts[0].length() == 0) return "?";
        if (parts.length == 1) {
            String w = parts[0];
            sb.append(w.charAt(0));
            if (w.length() > 1) sb.append(w.charAt(1));
        } else {
            for (int i = 0; i < Math.min(2, parts.length); i++) if (parts[i].length() > 0) sb.append(parts[i].charAt(0));
        }
        return sb.toString();
    }

    public static Drawable badge(final String name, final String colorHex) {
        final int color;
        try {
            color = Color.parseColor(colorHex);
        } catch (Exception e) {
            return circleBadge(name, T.PURPLE);
        }
        return circleBadge(name, color);
    }

    private static Drawable circleBadge(final String name, final int color) {
        final String text = initials(name);
        return new Drawable() {
            final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
            final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
            final Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            public void draw(Canvas canvas) {
                Rect b = getBounds();
                float cx = b.exactCenterX(), cy = b.exactCenterY();
                float r = Math.min(b.width(), b.height()) / 2f;
                int light = T.mix(color, Color.WHITE, 0.28f);
                int dark = T.mix(color, Color.BLACK, 0.45f);
                fill.setShader(new LinearGradient(cx - r, cy - r, cx + r, cy + r,
                        new int[]{light, color, dark}, null, Shader.TileMode.CLAMP));
                canvas.drawCircle(cx, cy, r, fill);
                stroke.setStyle(Paint.Style.STROKE);
                stroke.setStrokeWidth(Math.max(1f, r * 0.06f));
                stroke.setColor(0x33FFFFFF);
                canvas.drawCircle(cx, cy, r - stroke.getStrokeWidth() / 2f, stroke);
                tp.setColor(luminance(color) > 0.62f ? 0xFF1A1024 : Color.WHITE);
                tp.setTextSize(r * 0.95f);
                tp.setTextAlign(Paint.Align.CENTER);
                tp.setFakeBoldText(true);
                Paint.FontMetrics fm = tp.getFontMetrics();
                canvas.drawText(text, cx, cy - (fm.ascent + fm.descent) / 2f, tp);
            }

            @Override
            public void setAlpha(int alpha) {
            }

            @Override
            public void setColorFilter(android.graphics.ColorFilter cf) {
            }

            @Override
            public int getOpacity() {
                return android.graphics.PixelFormat.TRANSLUCENT;
            }
        };
    }

    /** Circular badge view: crest image when available, drawn badge otherwise. */
    public static FrameLayout view(Context c, String nameAr, String slug, String colorHex, int sizeDp) {
        FrameLayout box = new FrameLayout(c);
        int s = T.dp(c, sizeDp);
        box.setLayoutParams(new ViewGroup.LayoutParams(s, s));
        box.setBackground(circleBadge(nameAr, parseColor(colorHex)));
        String u = url(slug, nameAr);
        if (u != null) {
            ImageView iv = new ImageView(c);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int pad = T.dp(c, Math.max(2, sizeDp / 12));
            iv.setPadding(pad, pad, pad, pad);
            box.addView(iv, new FrameLayout.LayoutParams(s, s, Gravity.CENTER));
            load(iv, u);
        }
        return box;
    }

    private static float luminance(int color) {
        float r = Color.red(color) / 255f, g = Color.green(color) / 255f, b = Color.blue(color) / 255f;
        return 0.299f * r + 0.587f * g + 0.114f * b;
    }

    private static int parseColor(String hex) {
        try {
            return Color.parseColor(hex);
        } catch (Exception e) {
            return T.PURPLE;
        }
    }

    // ---- image loading ------------------------------------------------------
    /** Competition crest, from the same image host the team crests come from. */
    public static String compUrl(int compId) {
        return "https://imagecache.365scores.com/image/upload/f_png,w_160,h_160,c_limit,q_auto:eco/v1/Competitions/" + compId;
    }

    public static void load(final ImageView view, final String url) {
        final String key = Integer.toHexString(url.hashCode());
        Bitmap mem = cache.get(key);
        if (mem != null) {
            view.setImageBitmap(mem);
            return;
        }
        view.setTag(key);
        view.setAlpha(0f);
        pool.execute(() -> {
            final Bitmap b = fetch(url, key);
            if (b == null) return;
            main.post(() -> {
                if (key.equals(view.getTag())) {
                    view.setImageBitmap(b);
                    view.animate().alpha(1f).setDuration(180).start();
                }
            });
        });
    }

    public static void loadInto(final ImageView view, final String url, final int cornerRadiusDp) {
        loadInto(view, url, cornerRadiusDp, null);
    }

    /** Same, but tells the caller when the picture could not be fetched, so it can try another source. */
    public static void loadInto(final ImageView view, final String url, final int cornerRadiusDp, final Runnable onFail) {
        final String key = Integer.toHexString(url.hashCode());
        Bitmap mem = cache.get(key);
        if (mem != null) {
            view.setImageBitmap(mem);
            return;
        }
        view.setTag(key);
        pool.execute(() -> {
            final Bitmap b = fetch(url, key);
            if (b == null) {
                if (onFail != null) main.post(onFail);
                return;
            }
            main.post(() -> {
                if (key.equals(view.getTag())) {
                    view.setImageBitmap(b);
                    view.setAlpha(0f);
                    view.animate().alpha(1f).setDuration(220).start();
                }
            });
        });
    }

    private static String refererFor(String url) {
        try {
            java.net.URI u = java.net.URI.create(url);
            return u.getScheme() + "://" + u.getHost() + "/";
        } catch (Exception e) {
            return "https://www.youm7.com/";
        }
    }

    private static Bitmap fetch(String url, String key) {
        Bitmap cached = cache.get(key);
        if (cached != null) return cached;
        try {
            File f = new File(dir, key);
            if (f.exists() && f.length() > 0) {
                Bitmap b = BitmapFactory.decodeFile(f.getAbsolutePath());
                if (b != null) {
                    cache.put(key, b);
                    return b;
                }
                f.delete();
            }
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(10000);
            c.setReadTimeout(14000);
            c.setRequestProperty("User-Agent", Net.UA);
            c.setRequestProperty("Accept", "image/*,*/*;q=0.8");
            c.setRequestProperty("Referer", refererFor(url));
            int code = c.getResponseCode();
            if (code >= 400) {
                android.util.Log.w("Kora", "img HTTP " + code + " " + url);
                return null;
            }
            InputStream in = c.getInputStream();
            FileOutputStream out = new FileOutputStream(f);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.close();
            in.close();
            c.disconnect();
            Bitmap b = BitmapFactory.decodeFile(f.getAbsolutePath());
            if (b == null) {
                f.delete();
                return null;
            }
            cache.put(key, b);
            return b;
        } catch (Exception e) {
            android.util.Log.w("Kora", "img fail " + e + " " + url);
            return null;
        }
    }
}
