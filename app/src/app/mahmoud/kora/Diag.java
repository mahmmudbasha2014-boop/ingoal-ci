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
        list.add(new Probe("اليوم السابع (أخبار)", "https://www.youm7.com/rss/SectionRss?SectionID=298"));
        list.add(new Probe("Google News (أخبار)", "https://news.google.com/rss/search?q=%D9%83%D8%B1%D8%A9&hl=ar&gl=EG&ceid=EG:ar"));
        list.add(new Probe("ESPN (احتياطي)", "https://site.api.espn.com/apis/site/v2/sports/soccer/eng.1/scoreboard"));
        list.add(new Probe("صور اليوم السابع", "https://img.youm7.com/large/20261218071508158_77.jpg"));
        list.add(new Probe("شعارات ESPN", "https://a.espncdn.com/i/teamlogos/soccer/500/363.png"));
        return list;
    }

    public static void run(List<Probe> probes) {
        for (Probe p : probes) {
            long t0 = System.currentTimeMillis();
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

    public static String report(Context c, List<Probe> probes) {
        StringBuilder sb = new StringBuilder();
        sb.append("IN GOAL 2.0 · تشخيص الشبكة\n");
        sb.append("أندرويد ").append(android.os.Build.VERSION.RELEASE)
                .append(" · ").append(android.os.Build.MANUFACTURER).append(" ").append(android.os.Build.MODEL).append("\n");
        sb.append("الشبكة: ").append(network(c)).append("\n\n");
        for (Probe p : probes) {
            sb.append(p.ok ? "✓ " : "✗ ").append(p.label).append(" — ").append(p.result);
            if (p.ms > 0) sb.append(" · ").append(p.ms).append("ms");
            if (!p.ok && p.detail != null && p.detail.length() > 0) sb.append(" · ").append(p.detail);
            sb.append("\n");
        }
        return sb.toString();
    }

    private static String network(Context c) {
        try {
            android.net.ConnectivityManager cm = (android.net.ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            android.net.NetworkInfo ni = cm.getActiveNetworkInfo();
            if (ni == null || !ni.isConnected()) return "مفيش شبكة";
            return ni.getTypeName() + (ni.getSubtypeName() != null && ni.getSubtypeName().length() > 0 ? " / " + ni.getSubtypeName() : "");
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
