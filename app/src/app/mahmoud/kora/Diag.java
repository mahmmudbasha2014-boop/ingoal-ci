package app.mahmoud.kora;

import android.content.Context;

import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Network diagnostics. When a feed fails on a real phone there is no log to read, so the app
 * reports which host failed and why, and can send that report in one tap.
 */
public final class Diag {

    public static final class Probe {
        public final String label;
        public final String url;
        public String result = "…";
        public boolean ok;
        public long ms;
        public String detail = "";
        boolean viaApp;

        Probe(String label, String url) {
            this.label = label;
            this.url = url;
        }
    }

    public static List<Probe> probes() {
        List<Probe> list = new ArrayList<>();
        String d = Api.dayKey(0).substring(8, 10) + "/" + Api.dayKey(0).substring(5, 7) + "/" + Api.dayKey(0).substring(0, 4);
        list.add(new Probe("365scores (الماتشات)",
                "https://webws.365scores.com/web/games/allscores/?appTypeId=5&langId=27&timezoneName=Africa/Cairo&sports=1&startDate=" + d + "&endDate=" + d + "&showOdds=false"));
        list.add(new Probe("365scores (الترتيب)",
                "https://webws.365scores.com/web/standings/?appTypeId=5&langId=27&competitions=552"));
        Probe youm7 = new Probe("اليوم السابع (أخبار)", "https://www.youm7.com/rss/SectionRss?SectionID=298");
        youm7.viaApp = true;
        list.add(youm7);
        list.add(new Probe("Google News (أخبار)", "https://news.google.com/rss/search?q=%D9%83%D8%B1%D8%A9&hl=ar&gl=EG&ceid=EG:ar"));
        list.add(new Probe("ESPN (احتياطي)", "https://site.api.espn.com/apis/site/v2/sports/soccer/eng.1/scoreboard"));
        list.add(new Probe("صور اليوم السابع", "https://img.youm7.com/large/20261218071508158_77.jpg"));
        list.add(new Probe("شعارات ESPN", "https://a.espncdn.com/i/teamlogos/soccer/500/363.png"));
        return list;
    }

    public static void run(List<Probe> probes) {
        for (Probe p : probes) {
            long t0 = System.currentTimeMillis();
            if (p.viaApp) {
                try {
                    java.util.Map<String, String> h = new java.util.HashMap<>();
                    h.put("User-Agent", Api.DESKTOP_UA);
                    String body = Net.get(p.url, h);
                    p.ms = System.currentTimeMillis() - t0;
                    p.ok = body != null && body.length() > 0;
                    p.result = p.ok ? "HTTP 200 · " + body.length() + " حرف" : "رد فاضي";
                } catch (Exception e) {
                    p.ms = System.currentTimeMillis() - t0;
                    p.ok = false;
                    p.result = e.getClass().getSimpleName();
                    p.detail = String.valueOf(e.getMessage());
                }
                continue;
            }
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(p.url).openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(10000);
                c.setRequestProperty("User-Agent", p.url.contains("youm7") ? Api.DESKTOP_UA : Net.UA);
                c.setInstanceFollowRedirects(true);
                int code = c.getResponseCode();
                p.ms = System.currentTimeMillis() - t0;
                p.ok = code >= 200 && code < 400;
                p.result = "HTTP " + code;
                if (!p.ok) p.detail = "المضيف رد بـ " + code;
            } catch (Exception e) {
                p.ms = System.currentTimeMillis() - t0;
                p.ok = false;
                p.result = e.getClass().getSimpleName();
                p.detail = String.valueOf(e.getMessage());
            } finally {
                if (c != null) c.disconnect();
            }
        }
    }

    /** True when Android says a network is up, which is what makes "no source answers" suspicious. */
    public static boolean connected(Context c) {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Throwable t) {
            return false;
        }
    }

    /** The MIUI per-app data switch: when every source fails but the phone is online, this is the usual cause. */
    public static final String HINT_LINE = "لو مفيش أي مصدر بيوصل، اتأكد إن استخدام البيانات مش متقفّل للتطبيق";
    public static final String HINT_STEPS = "الإعدادات ← التطبيقات ← IN GOAL ← استخدام البيانات ← فعّل الواي فاي والبيانات";

    public static String report(Context c, List<Probe> probes) {
        StringBuilder sb = new StringBuilder();
        sb.append("IN GOAL ").append(version(c)).append(" · تشخيص الشبكة\n");
        sb.append("أندرويد ").append(android.os.Build.VERSION.RELEASE)
                .append(" (API ").append(android.os.Build.VERSION.SDK_INT).append(")")
                .append(" · ").append(android.os.Build.MANUFACTURER).append(" ").append(android.os.Build.MODEL).append("\n");
        sb.append("MIUI: ").append(miui()).append("\n");
        sb.append("الشبكة: ").append(network(c)).append("\n");
        sb.append("المشغّل: ").append(carrier(c)).append("\n");
        sb.append("VPN: ").append(vpn(c) ? "شغال" : "مقفول").append("\n");
        sb.append("DNS: ").append(dns()).append("\n\n");
        boolean allFailed = !probes.isEmpty();
        for (Probe p : probes) if (p.ok) allFailed = false;
        if (allFailed && connected(c)) {
            sb.append("! ").append(HINT_LINE).append("\n");
            sb.append("  ").append(HINT_STEPS).append("\n\n");
        }
        for (Probe p : probes) {
            sb.append(p.ok ? "✓ " : "✗ ").append(p.label).append(" — ").append(p.result);
            if (p.ms > 0) sb.append(" · ").append(p.ms).append("ms");
            if (!p.ok && p.detail != null && p.detail.length() > 0) sb.append(" · ").append(p.detail);
            sb.append("\n");
        }
        return sb.toString();
    }

    /** One line for the screen: network kind, carrier, VPN. */
    public static String deviceLine(Context c) {
        return "الشبكة: " + network(c) + " · المشغّل: " + carrier(c) + " · VPN: " + (vpn(c) ? "شغال" : "مقفول");
    }

    /** Which IP each host resolves to. Separates a DNS block from an HTTP block. */
    private static String dns() {
        StringBuilder sb = new StringBuilder();
        java.util.LinkedHashSet<String> hosts = new java.util.LinkedHashSet<>();
        for (Probe p : probes()) {
            try {
                hosts.add(new URL(p.url).getHost());
            } catch (Exception ignored) {
            }
        }
        for (String h : hosts) {
            if (sb.length() > 0) sb.append(" · ");
            sb.append(h).append("→");
            try {
                java.net.InetAddress[] all = java.net.InetAddress.getAllByName(h);
                for (int i = 0; i < all.length && i < 2; i++) {
                    if (i > 0) sb.append(",");
                    sb.append(all[i].getHostAddress());
                }
            } catch (Exception e) {
                sb.append(e.getClass().getSimpleName());
            }
        }
        return sb.toString();
    }

    public static String version(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "?";
        }
    }

    private static String miui() {
        try {
            Class<?> c = Class.forName("android.os.SystemProperties");
            Object v = c.getMethod("get", String.class).invoke(null, "ro.miui.ui.version.name");
            String s = String.valueOf(v);
            return s == null || s.length() == 0 || "null".equals(s) ? "مش MIUI" : s;
        } catch (Throwable t) {
            return "مش MIUI";
        }
    }

    private static String carrier(Context c) {
        try {
            android.telephony.TelephonyManager tm = (android.telephony.TelephonyManager) c.getSystemService(Context.TELEPHONY_SERVICE);
            String name = tm.getNetworkOperatorName();
            String op = tm.getNetworkOperator();
            if (name == null || name.length() == 0) name = "مش معروف";
            return name + (op != null && op.length() > 0 ? " (" + op + ")" : "");
        } catch (Throwable t) {
            return "مش معروف";
        }
    }

    private static boolean vpn(Context c) {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.getType() == android.net.ConnectivityManager.TYPE_VPN;
        } catch (Throwable t) {
            return false;
        }
    }

    private static String network(Context c) {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
            if (ni == null || !ni.isConnected()) return "مفيش شبكة";
            String kind = ni.getType() == android.net.ConnectivityManager.TYPE_WIFI ? "واي فاي"
                    : ni.getType() == android.net.ConnectivityManager.TYPE_MOBILE ? "داتا"
                    : ni.getTypeName();
            return kind + (ni.getSubtypeName() != null && ni.getSubtypeName().length() > 0 ? " / " + ni.getSubtypeName() : "");
        } catch (Exception e) {
            return "مش معروف";
        }
    }

    /** A quick yes/no for "is anything reachable", used before blaming the app. */
    public static boolean anyHostReachable() {
        for (Probe p : probes()) {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(p.url).openConnection();
                c.setConnectTimeout(4000);
                c.setReadTimeout(5000);
                c.setRequestProperty("User-Agent", Net.UA);
                int code = c.getResponseCode();
                c.disconnect();
                if (code > 0) return true;
            } catch (Exception ignored) {
            }
        }
        return false;
    }
}
