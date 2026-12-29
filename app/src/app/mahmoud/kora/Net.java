package app.mahmoud.kora;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * HTTP with a disk cache in front of it. Every feed the app reads goes through here, so a cold
 * start shows yesterday's numbers instantly and a refresh replaces them.
 */
public final class Net {

    public static final String UA =
            "Mozilla/5.0 (Linux; Android 13; Pixel 6) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/121.0.0.0 Mobile Safari/537.36";

    private static final Map<String, String> MEM = new HashMap<>();
    private static final Map<String, Long> MEM_AT = new HashMap<>();
    private static Context ctx;

    public static Context ctx() {
        return ctx;
    }

    public static void init(Context c) {
        ctx = c.getApplicationContext();
    }

    private static File dir() {
        File d = new File(ctx.getCacheDir(), "api");
        if (!d.exists()) d.mkdirs();
        return d;
    }

    private static File fileFor(String url) {
        return new File(dir(), Integer.toHexString(url.hashCode()) + ".txt");
    }

    /** Cached body, or null when missing/expired. */
    public static String cached(String url, long ttlMs) {
        String mem = MEM.get(url);
        Long at = MEM_AT.get(url);
        if (mem != null && at != null && System.currentTimeMillis() - at < ttlMs) return mem;
        File f = fileFor(url);
        if (!f.exists()) return null;
        try {
            long age = System.currentTimeMillis() - f.lastModified();
            if (age > ttlMs) return null;
            byte[] b = new byte[(int) f.length()];
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            int off = 0, n;
            while (off < b.length && (n = in.read(b, off, b.length - off)) > 0) off += n;
            in.close();
            String s = new String(b, "UTF-8");
            MEM.put(url, s);
            MEM_AT.put(url, f.lastModified());
            return s;
        } catch (Exception e) {
            return null;
        }
    }

    /** Stale copy is better than an empty screen: used when a refresh fails. */
    public static String anyCached(String url) {
        String mem = MEM.get(url);
        if (mem != null) return mem;
        File f = fileFor(url);
        if (!f.exists()) return null;
        try {
            byte[] b = new byte[(int) f.length()];
            java.io.FileInputStream in = new java.io.FileInputStream(f);
            int off = 0, n;
            while (off < b.length && (n = in.read(b, off, b.length - off)) > 0) off += n;
            in.close();
            return new String(b, "UTF-8");
        } catch (Exception e) {
            return null;
        }
    }

    public static String get(String url) throws Exception {
        return get(url, null);
    }

    public static String get(String url, Map<String, String> headers) throws Exception {
        Exception last = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                String body = once(url, headers);
                store(url, body);
                return body;
            } catch (Retry r) {
                last = r;
                sleep(900L + attempt * 800L);
            } catch (Exception e) {
                last = e;
                sleep(400L);
            }
        }
        throw last != null ? last : new RuntimeException("HTTP failed");
    }

    public static void put(String url, String body) {
        store(url, body);
    }

    /** Reads only the head of a page: enough for og:image, cheap on a phone connection. */
    public static String getLimited(String url, int maxBytes) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(9000);
        c.setRequestProperty("User-Agent", UA);
        c.setRequestProperty("Accept-Encoding", "identity");
        try {
            InputStream in = c.getInputStream();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) {
                bos.write(buf, 0, n);
                if (bos.size() >= maxBytes) break;
            }
            in.close();
            return new String(bos.toByteArray(), "UTF-8");
        } finally {
            c.disconnect();
        }
    }

    private static void store(String url, String body) {
        MEM.put(url, body);
        MEM_AT.put(url, System.currentTimeMillis());
        try {
            FileOutputStream out = new FileOutputStream(fileFor(url));
            out.write(body.getBytes("UTF-8"));
            out.close();
        } catch (Exception ignored) {
        }
    }

    private static class Retry extends Exception {
        Retry(String m) {
            super(m);
        }
    }

    /** Set only by the offline test, so a bad host proves the failure card names the reason. */
    public static String hostOverride = null;

    private static String once(String url, Map<String, String> headers) throws Exception {
        String target = url;
        if (hostOverride != null) {
            try {
                URL u = new URL(url);
                target = new URL(u.getProtocol(), hostOverride, u.getPort(), u.getFile()).toString();
            } catch (Exception ignored) {
            }
        }
        HttpURLConnection c = (HttpURLConnection) new URL(target).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(12000);
        c.setRequestProperty("User-Agent", UA);
        c.setRequestProperty("Accept-Encoding", "gzip");
        c.setRequestProperty("Accept-Language", "ar,en;q=0.8");
        if (headers != null) for (Map.Entry<String, String> e : headers.entrySet()) c.setRequestProperty(e.getKey(), e.getValue());
        try {
            int code = c.getResponseCode();
            if (code == 429 || code == 500 || code == 502 || code == 503 || code == 504) throw new Retry("HTTP " + code);
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            if (in == null) throw new RuntimeException("HTTP " + code);
            String enc = c.getContentEncoding();
            if (enc != null && enc.toLowerCase().contains("gzip")) in = new GZIPInputStream(in);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
            if (code >= 400) throw new RuntimeException("HTTP " + code);
            return new String(bos.toByteArray(), "UTF-8");
        } finally {
            c.disconnect();
        }
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }
}
