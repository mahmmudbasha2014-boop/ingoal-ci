package app.mahmoud.kora;

import android.content.Context;
import android.util.Xml;

import org.json.JSONArray;
import org.json.JSONObject;
import org.xmlpull.v1.XmlPullParser;

import java.io.StringReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;

/** Every feed the app reads, keyless and free. 365scores for matches and tables, RSS for news. */
public final class Api {

    public static final TimeZone CAIRO = TimeZone.getTimeZone("Africa/Cairo");

    // ---- competitions -------------------------------------------------------
    public static final class Comp {
        public final int id;
        public final String name;
        public final String group;
        public final boolean table;

        Comp(int id, String name, String group, boolean table) {
            this.id = id;
            this.name = name;
            this.group = group;
            this.table = table;
        }
    }

    public static final Comp[] COMPS = {
            new Comp(552, "الدوري المصري", "مصري", true),
            new Comp(553, "كأس مصر", "مصري", false),
            new Comp(5595, "السوبر المصري", "مصري", true),
            new Comp(7808, "كأس الرابطة المصرية", "مصري", true),
            new Comp(624, "دوري أبطال أفريقيا", "أفريقي", true),
            new Comp(627, "الكونفدرالية الأفريقية", "أفريقي", true),
            new Comp(572, "دوري أبطال أوروبا", "أوروبي", true),
            new Comp(573, "الدوري الأوروبي", "أوروبي", true),
            new Comp(7685, "دوري المؤتمر", "أوروبي", true),
            new Comp(7, "الدوري الإنجليزي", "أوروبي", true),
            new Comp(11, "الدوري الإسباني", "أوروبي", true),
            new Comp(17, "الدوري الإيطالي", "أوروبي", true),
            new Comp(25, "الدوري الألماني", "أوروبي", true),
            new Comp(35, "الدوري الفرنسي", "أوروبي", true),
            new Comp(73, "الدوري البرتغالي", "أوروبي", true),
            new Comp(57, "الدوري الهولندي", "أوروبي", true),
            new Comp(78, "الدوري التركي", "أوروبي", true),
            new Comp(649, "الدوري السعودي", "عربي", true),
            new Comp(623, "أبطال آسيا", "عربي", true),
            new Comp(5096, "كأس العالم للأندية", "عالمي", true)
    };

    public static Comp comp(int id) {
        for (Comp c : COMPS) if (c.id == id) return c;
        return null;
    }

    public static String compName(int id) {
        Comp c = comp(id);
        return c == null ? "" : c.name;
    }

    // ---- models -------------------------------------------------------------
    public static final class Match {
        public long id;
        public int compId;
        public String compName = "";
        public String round = "";
        public long kickoff;
        public int hs = -1, as = -1;
        public String home = "", away = "";
        public String homeSlug = "", awaySlug = "";
        public String homeColor = "#6B3FA0", awayColor = "#6B3FA0";
        public int homeId, awayId;
        public int statusGroup = 2;
        public String status = "";
        public String minute = "";
        public boolean live, finished;

        public boolean hasScore() {
            return hs >= 0 && as >= 0;
        }
    }

    public static final class Ev {
        public String minute = "";
        public String type = "";
        public String player = "";
        public int compSide; // 0 home, 1 away
        public boolean major;
        public String icon = "";
    }

    public static final class Player {
        public String id = "";
        public String name = "";
        public String number = "";
        public boolean home;
    }

    /** One team's confirmed XI, as ESPN publishes it in the hour before kickoff. */
    public static final class Side {
        public String team = "", teamId = "", formation = "";
        public List<Player> starters = new ArrayList<>();
        public List<Player> bench = new ArrayList<>();
    }

    public static final class Lineups {
        public Side home = new Side(), away = new Side();
    }

    public static final class Detail {
        public Match m;
        public String venue = "", referee = "", round = "", tv = "", attendance = "";
        public List<Ev> events = new ArrayList<>();
        public List<Player> homeSquad = new ArrayList<>();
        public List<Player> awaySquad = new ArrayList<>();
        public List<String[]> stats = new ArrayList<>(); // label, home, away
        public String lineupNote = "";
    }

    public static final class Row {
        public int pos;
        public String team = "", slug = "", color = "#6B3FA0";
        public int played, win, draw, loss, gd;
        public int points;
        public String form = "";
        public int teamId;
    }

    public static final class Table {
        public int compId;
        public String name = "";
        public List<Row> rows = new ArrayList<>();
    }

    public static final class Video {
        public String id = "", title = "";

        public String thumb() {
            return "https://i.ytimg.com/vi/" + id + "/hqdefault.jpg";
        }
    }

    /**
     * The channel's public videos page. No sign-in and no API key: the page ships its own JSON
     * (ytInitialData), so the list is read the same way a browser reads it.
     */
    private static final String CHANNEL_VIDEOS = "https://www.youtube.com/@KoraBulletin/videos";

    public static List<Video> videos(boolean force) throws Exception {
        String body = force ? Net.get(CHANNEL_VIDEOS) : Net.cached(CHANNEL_VIDEOS, 30 * 60_000L);
        if (body == null) body = Net.get(CHANNEL_VIDEOS);
        String marker = "var ytInitialData = ";
        int i = body.indexOf(marker);
        if (i < 0) throw new Exception("صفحة القناة مبعتتش بيانات الفيديوهات");
        int from = i + marker.length();
        while (from < body.length() && Character.isWhitespace(body.charAt(from))) from++;
        // The mobile page does not ship a bare object: it ships the whole thing as one JS string
        // whose braces and quotes are \x7b / \x22. A phone user agent gets that page, so read the
        // string first and turn it back into JSON before looking for the object form.
        if (from < body.length() && (body.charAt(from) == '\'' || body.charAt(from) == '"')) {
            char q = body.charAt(from);
            StringBuilder sb = new StringBuilder();
            int k = from + 1;
            while (k < body.length() && body.charAt(k) != q) {
                char ch = body.charAt(k);
                if (ch == '\\' && k + 1 < body.length()) {
                    sb.append(ch).append(body.charAt(k + 1));
                    k += 2;
                } else {
                    sb.append(ch);
                    k++;
                }
            }
            try {
                return videosFrom(new JSONObject(jsToJson(sb.toString())));
            } catch (Exception e) {
                throw new Exception("بيانات الفيديوهات مش مقروءة");
            }
        }
        while (from < body.length() && body.charAt(from) != '{') from++;
        int depth = 0, end = -1;
        boolean inStr = false, esc = false;
        for (int k = from; k < body.length(); k++) {
            char ch = body.charAt(k);
            if (inStr) {
                if (esc) esc = false;
                else if (ch == '\\') esc = true;
                else if (ch == '"') inStr = false;
            } else {
                if (ch == '"') inStr = true;
                else if (ch == '{') depth++;
                else if (ch == '}') {
                    depth--;
                    if (depth == 0) {
                        end = k + 1;
                        break;
                    }
                }
            }
        }
        if (end <= from) throw new Exception("بيانات الفيديوهات مقطوعة");
        String raw = body.substring(from, end);
        JSONObject root = null;
        try {
            root = new JSONObject(raw);
        } catch (Exception first) {
            // the mobile page ships the same object inside an escaped string
            try {
                root = new JSONObject(raw.replace("\\\"", "\""));
            } catch (Exception second) {
                throw new Exception("بيانات الفيديوهات مش مقروءة");
            }
        }
        return videosFrom(root);
    }

    private static List<Video> videosFrom(JSONObject root) throws Exception {
        List<Video> out = new ArrayList<>();
        collectVideos(root, out, 0);
        if (out.isEmpty()) throw new Exception("مفيش فيديوهات في الصفحة");
        return out;
    }

    /** JS string escapes back to JSON text, so the object can be parsed as JSON. */
    private static String jsToJson(String s) {
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch != '\\' || i + 1 >= s.length()) {
                out.append(ch);
                continue;
            }
            char c = s.charAt(i + 1);
            if (c == 'x' && i + 3 < s.length()) {
                try {
                    out.append((char) Integer.parseInt(s.substring(i + 2, i + 4), 16));
                    i += 3;
                    continue;
                } catch (Exception ignored) {
                }
            } else if (c == 'u' && i + 5 < s.length()) {
                try {
                    out.append((char) Integer.parseInt(s.substring(i + 2, i + 6), 16));
                    i += 5;
                    continue;
                } catch (Exception ignored) {
                }
            } else if (c == '\\') {
                out.append('\\');
                i += 1;
                continue;
            } else if (c == '"') {
                out.append("\\\"");
                i += 1;
                continue;
            } else if (c == '/') {
                out.append('/');
                i += 1;
                continue;
            } else if (c == 'b' || c == 'f' || c == 'n' || c == 'r' || c == 't') {
                out.append('\\').append(c);
                i += 1;
                continue;
            }
            out.append(c);
            i += 1;
        }
        return out.toString();
    }

    private static String videoTitle(JSONObject t) {
        if (t == null) return "";
        JSONArray runs = t.optJSONArray("runs");
        StringBuilder sb = new StringBuilder();
        for (int k = 0; runs != null && k < runs.length(); k++) {
            JSONObject r = runs.optJSONObject(k);
            if (r != null) sb.append(r.optString("text"));
        }
        return sb.length() > 0 ? sb.toString() : t.optString("simpleText");
    }

    private static boolean hasVideo(List<Video> out, String id) {
        for (int k = 0; k < out.size(); k++) if (out.get(k).id.equals(id)) return true;
        return false;
    }

    private static void collectVideos(Object o, List<Video> out, int depth) {
        if (o == null || out.size() >= 12 || depth > 40) return;
        if (o instanceof JSONObject) {
            JSONObject j = (JSONObject) o;
            JSONObject lv = j.optJSONObject("lockupViewModel");
            if (lv != null) {
                Video v = new Video();
                v.id = lv.optString("contentId");
                JSONObject md = lv.optJSONObject("metadata");
                JSONObject meta = md == null ? null : md.optJSONObject("lockupMetadataViewModel");
                JSONObject title = meta == null ? null : meta.optJSONObject("title");
                if (title != null) v.title = title.optString("content");
                if (v.id.length() > 3 && v.title.length() > 0 && !hasVideo(out, v.id)) out.add(v);
            }
            JSONObject vr = j.optJSONObject("videoRenderer");
            if (vr == null) vr = j.optJSONObject("compactVideoRenderer");
            if (vr != null) {
                Video v = new Video();
                v.id = vr.optString("videoId");
                v.title = videoTitle(vr.optJSONObject("title"));
                if (v.id.length() > 3 && v.title.length() > 0 && !hasVideo(out, v.id)) out.add(v);
            }
            java.util.Iterator<String> keys = j.keys();
            while (keys.hasNext() && out.size() < 12) collectVideos(j.opt(keys.next()), out, depth + 1);
        } else if (o instanceof JSONArray) {
            JSONArray a = (JSONArray) o;
            for (int k = 0; k < a.length() && out.size() < 12; k++) collectVideos(a.opt(k), out, depth + 1);
        }
    }

    public static final class News {
        public String title = "", link = "", image = "", source = "";
        public long time;
        public boolean local;
    }

    public static final class Transfer {
        public String player = "", from = "", to = "", fee = "";
        public long time;
    }

    // ---- helpers ------------------------------------------------------------
    public static String dayKey(int offset) {
        Calendar c = Calendar.getInstance(CAIRO);
        c.add(Calendar.DAY_OF_MONTH, offset);
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        f.setTimeZone(CAIRO);
        return f.format(c.getTime());
    }

    public static long dayStart(int offset) {
        Calendar c = Calendar.getInstance(CAIRO);
        c.add(Calendar.DAY_OF_MONTH, offset);
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        return c.getTimeInMillis();
    }

    private static String dmy(String yyyyMmDd) {
        return yyyyMmDd.substring(8, 10) + "/" + yyyyMmDd.substring(5, 7) + "/" + yyyyMmDd.substring(0, 4);
    }

    private static long iso(String s) {
        if (s == null) return 0;
        String t = s.trim();
        if (t.length() < 16) return 0;
        try {
            if (t.length() > 19 && (t.charAt(19) == '+' || t.charAt(19) == '-')) {
                SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US);
                f.setTimeZone(TimeZone.getTimeZone("UTC"));
                return f.parse(t).getTime();
            }
            if (t.endsWith("Z")) t = t.substring(0, t.length() - 1);
            if (t.length() > 19) t = t.substring(0, 19);
            SimpleDateFormat f = new SimpleDateFormat(t.length() >= 19 ? "yyyy-MM-dd'T'HH:mm:ss" : "yyyy-MM-dd'T'HH:mm", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            return f.parse(t).getTime();
        } catch (Exception e) {
            return 0;
        }
    }

    // ---- matches ------------------------------------------------------------
    private static final String ALL_SCORES =
            "https://webws.365scores.com/web/games/allscores/?appTypeId=5&langId=27&timezoneName=Africa/Cairo&sports=1&startDate=%s&endDate=%s&showOdds=false";

    /** Every match of one day: one bulk request, then per-competition, then ESPN. */
    /** Which source failed and why, newest attempt last. Shown on the failure card. */
    public static final java.util.List<String> MATCH_ERRORS = new java.util.ArrayList<>();
    public static final java.util.List<String> NEWS_ERRORS = new java.util.ArrayList<>();

    public static String shortReason(Exception e) {
        if (e == null) return "مفيش بيانات";
        String m = String.valueOf(e.getMessage());
        if (e instanceof java.net.UnknownHostException) return "DNS";
        if (e instanceof java.net.SocketTimeoutException) return "انتهت المدة";
        if (e instanceof javax.net.ssl.SSLException) return "SSL";
        if (e instanceof java.net.ConnectException) return "مفيش اتصال";
        if (m.contains("HTTP 403")) return "403";
        if (m.contains("HTTP 429")) return "429";
        if (m.startsWith("HTTP ")) return m.replace("HTTP ", "").trim();
        return e.getClass().getSimpleName();
    }

    private static void note(java.util.List<String> into, String source, Exception e) {
        into.add(source + ": " + shortReason(e));
    }

    /** True when the list on screen came from the bundled file, not from a live source. */
    public static volatile boolean snapshotUsed = false;
    public static String snapshotLabel = "";

    public static List<Match> matches(int dayOffset, boolean force) throws Exception {
        String key = dayKey(dayOffset);
        snapshotUsed = false;
        MATCH_ERRORS.clear();
        Exception first = null;
        try {
            List<Match> out = allScores(key, force);
            if (!out.isEmpty()) return out;
        } catch (Exception e) {
            first = e;
            note(MATCH_ERRORS, "365scores", e);
            android.util.Log.w("Kora", "allscores failed: " + e);
        }
        // A DNS failure means the network is blocking these hosts outright: asking 20 competitions one
        // by one would only keep the screen on a skeleton. Show the bundled day and stop.
        if (first instanceof java.net.UnknownHostException && dayOffset == 0) {
            List<Match> snap = snapshot();
            if (!snap.isEmpty()) return snap;
        }
        try {
            List<Match> out = perCompetition(key, force);
            android.util.Log.i("Kora", "per-competition fallback: " + out.size());
            if (!out.isEmpty()) return out;
        } catch (Exception e) {
            note(MATCH_ERRORS, "بطولة بطولة", e);
            android.util.Log.w("Kora", "per-competition failed: " + e);
        }
        try {
            List<Match> out = espn(key);
            android.util.Log.i("Kora", "espn fallback: " + out.size());
            if (!out.isEmpty()) return out;
        } catch (Exception e) {
            note(MATCH_ERRORS, "ESPN", e);
            android.util.Log.w("Kora", "espn failed: " + e);
        }
        if (dayOffset == 0) {
            List<Match> snap = snapshot();
            if (!snap.isEmpty()) return snap;
        }
        if (first != null) throw first;
        return new ArrayList<>();
    }

    /**
     * One day of fixtures shipped inside the APK. Every source above can be blocked at once; when that
     * happens the app shows this file with its date on screen instead of an empty screen.
     */
    private static List<Match> snapshot() {
        try {
            java.io.InputStream in = Net.ctx().getAssets().open("snapshot.json");
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            in.close();
            JSONObject root = new JSONObject(new String(bos.toByteArray(), "UTF-8"));
            String label = root.optString("label");
            JSONArray arr = root.optJSONArray("games");
            List<Match> out = new ArrayList<>();
            for (int i = 0; arr != null && i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Match m = new Match();
                m.id = o.optLong("id");
                m.compId = o.optInt("compId");
                m.compName = o.optString("comp");
                m.round = o.optString("round");
                m.kickoff = o.optLong("kickoff");
                m.hs = o.optInt("hs", -1);
                m.as = o.optInt("as", -1);
                m.home = o.optString("home");
                m.away = o.optString("away");
                m.homeId = o.optInt("homeId");
                m.awayId = o.optInt("awayId");
                m.homeColor = o.optString("homeColor", "#6B3FA0");
                m.awayColor = o.optString("awayColor", "#6B3FA0");
                m.statusGroup = o.optInt("statusGroup", 2);
                m.status = o.optString("status");
                m.live = m.statusGroup == 3;
                m.finished = m.statusGroup == 4 || m.statusGroup == 5;
                out.add(m);
            }
            if (!out.isEmpty()) {
                snapshotLabel = label;
                snapshotUsed = true;
                android.util.Log.i("Kora", "snapshot served: " + label + " games=" + out.size());
                note(MATCH_ERRORS, "بيانات محفوظة", new Exception("كل المصادر فشلت"));
            }
            return out;
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }

    private static final String GAMES_BY_COMP =
            "https://webws.365scores.com/web/games/?appTypeId=5&langId=27&timezoneName=Africa/Cairo&competitions=%d&startDate=%s&endDate=%s";

    /** Slower path: ask competition by competition, so one blocked bulk endpoint does not blank the app. */
    private static List<Match> perCompetition(String dayKey, boolean force) {
        List<Match> out = new ArrayList<>();
        String d = dmy(dayKey);
        for (Comp comp : COMPS) {
            try {
                String url = String.format(Locale.US, GAMES_BY_COMP, comp.id, d, d);
                String body = force ? Net.get(url) : Net.cached(url, 90_000L);
                if (body == null) body = Net.get(url);
                out.addAll(parseGames(new JSONObject(body).optJSONArray("games"), comp.id));
            } catch (Exception e) {
                android.util.Log.w("Kora", "comp " + comp.id + " failed: " + e);
            }
        }
        sort(out);
        return out;
    }

    private static final String[][] ESPN_LEAGUES = {
            {"eng.1", "الدوري الإنجليزي"}, {"esp.1", "الدوري الإسباني"}, {"ita.1", "الدوري الإيطالي"},
            {"ger.1", "الدوري الألماني"}, {"fra.1", "الدوري الفرنسي"}, {"uefa.champions", "دوري أبطال أوروبا"}};

    /** Last resort: ESPN public scoreboard, English names but real numbers. */
    private static List<Match> espn(String dayKey) {
        List<Match> out = new ArrayList<>();
        String dates = dayKey.replace("-", "");
        for (String[] lg : ESPN_LEAGUES) {
            try {
                String url = "https://site.api.espn.com/apis/site/v2/sports/soccer/" + lg[0] + "/scoreboard?dates=" + dates;
                String body = Net.cached(url, 120_000L);
                if (body == null) body = Net.get(url);
                JSONArray events = new JSONObject(body).optJSONArray("events");
                if (events == null) continue;
                for (int i = 0; i < events.length(); i++) {
                    JSONObject e = events.optJSONObject(i);
                    if (e == null) continue;
                    JSONObject comp = e.optJSONArray("competitions") != null ? e.optJSONArray("competitions").optJSONObject(0) : null;
                    if (comp == null) continue;
                    JSONArray cs = comp.optJSONArray("competitors");
                    if (cs == null || cs.length() < 2) continue;
                    Match m = new Match();
                    m.id = e.optLong("id");
                    m.compName = lg[1];
                    m.kickoff = iso(e.optString("date"));
                    for (int k = 0; k < 2; k++) {
                        JSONObject team = cs.optJSONObject(k);
                        JSONObject t = team.optJSONObject("team");
                        String name = t != null ? t.optString("displayName") : "";
                        int score = team.optInt("score", -1);
                        if ("home".equals(team.optString("homeAway"))) {
                            m.home = name;
                            m.hs = score;
                        } else {
                            m.away = name;
                            m.as = score;
                        }
                    }
                    JSONObject st = comp.optJSONObject("status");
                    String state = st != null && st.optJSONObject("type") != null ? st.optJSONObject("type").optString("state") : "";
                    m.statusGroup = "in".equals(state) ? 3 : ("post".equals(state) ? 4 : 2);
                    m.live = m.statusGroup == 3;
                    m.finished = m.statusGroup == 4;
                    m.status = m.live ? "مباشر" : (m.finished ? "انتهت" : "لم تبدأ");
                    if (m.home.length() > 0 && m.away.length() > 0) out.add(m);
                }
            } catch (Exception e) {
                android.util.Log.w("Kora", "espn " + lg[0] + " failed: " + e);
            }
        }
        return out;
    }

    private static List<Match> parseGames(JSONArray games, int compId) {
        List<Match> out = new ArrayList<>();
        if (games == null) return out;
        for (int i = 0; i < games.length(); i++) {
            JSONObject g = games.optJSONObject(i);
            if (g == null) continue;
            JSONObject h = g.optJSONObject("homeCompetitor");
            JSONObject a = g.optJSONObject("awayCompetitor");
            if (h == null || a == null) continue;
            Match m = new Match();
            m.id = g.optLong("id");
            m.compId = compId;
            m.compName = compName(compId);
            m.round = g.optString("roundName", "");
            m.kickoff = iso(g.optString("startTime"));
            m.home = h.optString("name");
            m.away = a.optString("name");
            m.homeSlug = h.optString("nameForURL", "");
            m.awaySlug = a.optString("nameForURL", "");
            m.homeColor = safeColor(h.optString("color", ""));
            m.awayColor = safeColor(a.optString("color", ""));
            m.homeId = h.optInt("id", 0);
            m.awayId = a.optInt("id", 0);
            double hsd = h.optDouble("score", -1), asd = a.optDouble("score", -1);
            if (hsd >= 0) m.hs = (int) hsd;
            if (asd >= 0) m.as = (int) asd;
            m.statusGroup = g.optInt("statusGroup", 2);
            m.status = g.optString("statusText", "");
            m.live = m.statusGroup == 3;
            m.finished = m.statusGroup == 4 || m.statusGroup == 5;
            double gt = g.optDouble("gameTime", -1);
            if (m.live) m.minute = gt >= 0 ? ((int) gt) + "'" : "";
            if (m.live && m.status.contains("استراحة")) m.minute = "استراحة";
            out.add(m);
        }
        return out;
    }

    private static void sort(List<Match> out) {
        Collections.sort(out, new Comparator<Match>() {
            public int compare(Match a, Match b) {
                int la = compOrder(a.compId), lb = compOrder(b.compId);
                if (la != lb) return la - lb;
                return Long.compare(a.kickoff, b.kickoff);
            }
        });
    }

    /** Every match of one day in the competitions the app covers. One request, not twenty. */
    private static List<Match> allScores(String key, boolean force) throws Exception {
        String url = String.format(Locale.US, ALL_SCORES, dmy(key), dmy(key));
        String body = force ? Net.get(url) : Net.cached(url, 90_000L);
        if (body == null) body = Net.get(url);
        JSONObject root = new JSONObject(body);
        JSONArray games = root.optJSONArray("games");
        List<Match> out = new ArrayList<>();
        if (games == null) return out;
        for (int i = 0; i < games.length(); i++) {
            JSONObject g = games.optJSONObject(i);
            if (g == null) continue;
            int cid = g.optInt("competitionId", 0);
            JSONObject h = g.optJSONObject("homeCompetitor");
            JSONObject a = g.optJSONObject("awayCompetitor");
            if (h == null || a == null) continue;
            Match m = new Match();
            m.id = g.optLong("id");
            m.compId = cid;
            m.compName = compName(cid);
            if (m.compName == null || m.compName.length() == 0) {
                m.compName = g.optString("competitionDisplayName", "دوري");
            }
            m.round = g.optString("roundName", "");
            m.kickoff = iso(g.optString("startTime"));
            m.home = h.optString("name");
            m.away = a.optString("name");
            m.homeSlug = h.optString("nameForURL", "");
            m.awaySlug = a.optString("nameForURL", "");
            m.homeColor = safeColor(h.optString("color", ""));
            m.awayColor = safeColor(a.optString("color", ""));
            m.homeId = h.optInt("id", 0);
            m.awayId = a.optInt("id", 0);
            double hsd = h.optDouble("score", -1), asd = a.optDouble("score", -1);
            if (hsd >= 0) m.hs = (int) hsd;
            if (asd >= 0) m.as = (int) asd;
            m.statusGroup = g.optInt("statusGroup", 2);
            m.status = g.optString("statusText", "");
            double gt = g.optDouble("gameTime", -1);
            m.live = m.statusGroup == 3;
            m.finished = m.statusGroup == 4 || m.statusGroup == 5;
            if (m.live) m.minute = gt >= 0 ? ((int) gt) + "'" : "";
            if (m.live && m.status.contains("استراحة")) m.minute = "استراحة";
            out.add(m);
        }
        Collections.sort(out, new Comparator<Match>() {
            public int compare(Match a, Match b) {
                int la = compOrder(a.compId), lb = compOrder(b.compId);
                if (la != lb) return la - lb;
                return Long.compare(a.kickoff, b.kickoff);
            }
        });
        return out;
    }

    private static int compOrder(int id) {
        for (int i = 0; i < COMPS.length; i++) if (COMPS[i].id == id) return i;
        return 99;
    }

    /** One team, even when the feed lists several clubs under the same Arabic name. */
    public static boolean isSide(Match m, String name, String slug, int id) {
        if (id > 0) return m.homeId == id || m.awayId == id;
        boolean hasSlug = slug != null && slug.length() > 0;
        if (hasSlug && (slug.equals(m.homeSlug) || slug.equals(m.awaySlug))) return true;
        boolean bothSlugs = m.homeSlug != null && m.homeSlug.length() > 0
                && m.awaySlug != null && m.awaySlug.length() > 0;
        if (hasSlug && bothSlugs) return false;
        return name != null && (name.equals(m.home) || name.equals(m.away));
    }

    private static String safeColor(String s) {
        if (s != null && s.matches("#[0-9a-fA-F]{6}")) return s;
        return "#6B3FA0";
    }

    /** Live matches right now across every covered competition. */
    public static List<Match> liveNow(boolean force) throws Exception {
        List<Match> today = matches(0, force);
        List<Match> out = new ArrayList<>();
        for (Match m : today) if (m.live) out.add(m);
        return out;
    }

    // ---- one match ----------------------------------------------------------
    private static final String GAME =
            "https://webws.365scores.com/web/game/?appTypeId=5&langId=27&timezoneName=Africa/Cairo&gameId=";

    public static Detail detail(long gameId, boolean force) throws Exception {
        String url = GAME + gameId;
        String body = force ? Net.get(url) : Net.cached(url, 45_000L);
        if (body == null) body = Net.get(url);
        JSONObject root = new JSONObject(body);
        JSONObject g = root.optJSONObject("game");
        if (g == null) throw new RuntimeException("no game");
        Detail d = new Detail();
        Match m = new Match();
        m.id = g.optLong("id");
        m.compId = g.optInt("competitionId");
        m.compName = compName(m.compId);
        if (m.compName.length() == 0) m.compName = g.optString("competitionDisplayName");
        m.round = g.optString("roundName", "");
        m.kickoff = iso(g.optString("startTime"));
        JSONObject h = g.optJSONObject("homeCompetitor"), a = g.optJSONObject("awayCompetitor");
        if (h != null) {
            m.home = h.optString("name");
            m.homeSlug = h.optString("nameForURL");
            m.homeColor = safeColor(h.optString("color", ""));
            m.homeId = h.optInt("id");
            double s = h.optDouble("score", -1);
            if (s >= 0) m.hs = (int) s;
        }
        if (a != null) {
            m.away = a.optString("name");
            m.awaySlug = a.optString("nameForURL");
            m.awayColor = safeColor(a.optString("color", ""));
            m.awayId = a.optInt("id");
            double s = a.optDouble("score", -1);
            if (s >= 0) m.as = (int) s;
        }
        m.statusGroup = g.optInt("statusGroup", 2);
        m.status = g.optString("statusText", "");
        m.live = m.statusGroup == 3;
        m.finished = m.statusGroup == 4 || m.statusGroup == 5;
        double gt = g.optDouble("gameTime", -1);
        if (m.live) m.minute = gt >= 0 ? ((int) gt) + "'" : "";
        if (m.live && m.status.contains("استراحة")) m.minute = "استراحة";
        d.m = m;

        JSONObject venue = g.optJSONObject("venue");
        if (venue != null) {
            d.venue = venue.optString("name", "");
            int att = venue.optInt("attendance", 0);
            if (att > 0) d.attendance = String.valueOf(att);
        }
        JSONArray officials = g.optJSONArray("officials");
        if (officials != null && officials.length() > 0) {
            JSONObject o = officials.optJSONObject(0);
            if (o != null) d.referee = o.optString("name", "");
        }
        JSONArray tv = g.optJSONArray("tvNetworks");
        if (tv != null && tv.length() > 0) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < tv.length(); i++) {
                JSONObject t = tv.optJSONObject(i);
                if (t == null) continue;
                if (sb.length() > 0) sb.append(" · ");
                sb.append(t.optString("name", ""));
            }
            d.tv = sb.toString();
        }
        d.lineupNote = g.optString("lineupsStatusText", "");

        // players, keyed by id so events can name them
        Map<Long, String> byId = new HashMap<>();
        JSONArray members = g.optJSONArray("members");
        if (members != null) {
            for (int i = 0; i < members.length(); i++) {
                JSONObject mb = members.optJSONObject(i);
                if (mb == null) continue;
                Player p = new Player();
                p.name = mb.optString("shortName", mb.optString("name", ""));
                p.number = mb.optString("jerseyNumber", "");
                p.home = mb.optInt("competitorId", 0) == m.homeId;
                if (p.name.length() == 0) continue;
                byId.put(mb.optLong("id"), p.name);
                if (p.home) d.homeSquad.add(p);
                else d.awaySquad.add(p);
            }
        }
        JSONArray events = g.optJSONArray("events");
        if (events != null) {
            for (int i = 0; i < events.length(); i++) {
                JSONObject e = events.optJSONObject(i);
                if (e == null) continue;
                JSONObject et = e.optJSONObject("eventType");
                if (et == null) continue;
                String name = et.optString("name", "");
                if (name.length() == 0) continue;
                Ev ev = new Ev();
                ev.type = name;
                ev.minute = e.optString("gameTimeDisplay", "");
                long pid = e.optLong("playerId", 0);
                ev.player = byId.containsKey(pid) ? byId.get(pid) : "";
                ev.compSide = e.optInt("competitorId", 0) == m.homeId ? 0 : 1;
                ev.major = e.optBoolean("isMajor", false);
                ev.icon = iconFor(name);
                if (!name.equals("تبديل") && !name.equals("تسلل") || ev.major) d.events.add(ev);
            }
        }
        Collections.sort(d.events, new Comparator<Ev>() {
            public int compare(Ev a, Ev b) {
                return Integer.compare(num(a.minute), num(b.minute));
            }
        });
        JSONArray stats = g.optJSONArray("stats");
        if (stats != null) {
            for (int i = 0; i < stats.length(); i++) {
                JSONObject s = stats.optJSONObject(i);
                if (s == null) continue;
                String label = s.optString("name", "");
                String hv = s.optString("home", ""), av = s.optString("away", "");
                if (label.length() > 0 && (hv.length() > 0 || av.length() > 0))
                    d.stats.add(new String[]{label, hv, av});
            }
        }
        return d;
    }

    private static int num(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (Character.isDigit(c)) sb.append(c);
            else if (sb.length() > 0) break;
        }
        try {
            return sb.length() == 0 ? 0 : Integer.parseInt(sb.toString());
        } catch (Exception e) {
            return 0;
        }
    }

    private static String iconFor(String name) {
        if (name.contains("هدف")) return "goal";
        if (name.contains("بطاقة") && name.contains("حمر")) return "red";
        if (name.contains("بطاقة")) return "yellow";
        if (name.contains("تبديل")) return "sub";
        if (name.contains("تسلل")) return "offside";
        if (name.contains("ركلة جزاء") || name.contains("ضربة جزاء")) return "pen";
        if (name.contains("ركنية")) return "corner";
        return "dot";
    }

    // ---- standings ----------------------------------------------------------
    private static final String TABLE = "https://webws.365scores.com/web/standings/?appTypeId=5&langId=27&competitions=";

    public static Table table(int compId, boolean force) throws Exception {
        String url = TABLE + compId;
        String body = force ? Net.get(url) : Net.cached(url, 10 * 60_000L);
        if (body == null) body = Net.get(url);
        JSONObject root = new JSONObject(body);
        JSONArray arr = root.optJSONArray("standings");
        if (arr == null || arr.length() == 0) throw new RuntimeException("no table");
        Table t = new Table();
        t.compId = compId;
        JSONObject st = null;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject s = arr.optJSONObject(i);
            if (s != null && s.optBoolean("isCurrentStage", false)) {
                st = s;
                break;
            }
        }
        if (st == null) st = arr.optJSONObject(0);
        t.name = st.optString("displayName", compName(compId));
        JSONArray rows = st.optJSONArray("rows");
        if (rows != null) {
            for (int i = 0; i < rows.length(); i++) {
                JSONObject r = rows.optJSONObject(i);
                if (r == null) continue;
                JSONObject comp = r.optJSONObject("competitor");
                if (comp == null) continue;
                Row row = new Row();
                row.team = comp.optString("name", "");
                row.slug = comp.optString("nameForURL", "");
                row.color = safeColor(comp.optString("color", ""));
                row.teamId = comp.optInt("id", 0);
                row.pos = r.optInt("position", i + 1);
                row.played = r.optInt("gamePlayed", 0);
                row.win = r.optInt("gamesWon", 0);
                row.draw = r.optInt("gamesEven", 0);
                row.loss = r.optInt("gamesLost", 0);
                row.gd = (int) r.optDouble("ratio", 0);
                row.points = (int) r.optDouble("points", 0);
                JSONArray form = r.optJSONArray("detailedRecentForm");
                StringBuilder sb = new StringBuilder();
                if (form != null) {
                    int start = Math.max(0, form.length() - 5);
                    for (int k = start; k < form.length(); k++) {
                        JSONObject fg = form.optJSONObject(k);
                        if (fg == null) continue;
                        int outcome = -1;
                        JSONObject fh = fg.optJSONObject("homeCompetitor");
                        JSONObject fa = fg.optJSONObject("awayCompetitor");
                        if (fh != null && fh.optInt("id") == row.teamId) outcome = fh.optInt("outcome", -1);
                        else if (fa != null && fa.optInt("id") == row.teamId) outcome = fa.optInt("outcome", -1);
                        if (outcome == 1) sb.append('W');
                        else if (outcome == 2) sb.append('D');
                        else if (outcome == 3) sb.append('L');
                    }
                }
                row.form = sb.toString();
                t.rows.add(row);
            }
        }
        if (t.rows.isEmpty()) throw new RuntimeException("empty table");
        return t;
    }

    // ---- news ---------------------------------------------------------------
    private static final String YOUM7 = "https://www.youm7.com/rss/SectionRss?SectionID=298";
    private static final String CNN_SPORT = "https://arabic.cnn.com/api/v1/rss/sport/rss.xml";
    private static final String GNEWS = "https://news.google.com/rss/search?q=";

    private static final String[] LOCAL_Q = {
            "الأهلي كرة القدم", "الزمالك كرة القدم", "الدوري المصري", "منتخب مصر كرة القدم"
    };
    private static final String WORLD_Q =
            "دوري أبطال أوروبا OR الدوري الإنجليزي OR ريال مدريد OR برشلونة OR ليفربول OR كرة القدم العالمية";

    /** Youm7 answers a phone user-agent with its mobile site (HTML), so ask as a desktop client. */
    public static final String DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/121.0.0.0 Safari/537.36";

    public static List<News> localNews(boolean force) throws Exception {
        NEWS_ERRORS.clear();
        List<News> out = new ArrayList<>();
        List<News> fromYoum7 = new ArrayList<>();
        java.util.Map<String, String> desk = new HashMap<>();
        desk.put("User-Agent", DESKTOP_UA);
        try {
            String youm7 = force ? Net.get(YOUM7, desk) : Net.cached(YOUM7, 4 * 60_000L);
            if (youm7 == null) youm7 = Net.get(YOUM7, desk);
            fromYoum7.addAll(parseRss(youm7, true));
            android.util.Log.i("Kora", "youm7 bytes=" + (youm7 == null ? -1 : youm7.length()) + " items=" + fromYoum7.size());
        } catch (Exception e) {
            note(NEWS_ERRORS, "اليوم السابع", e);
        }
        // A second source that actually carries pictures, so the page is not one domain away from
        // losing every image. CNN عربية publishes a sport feed with media:content on each item.
        try {
            String cnn = force ? Net.get(CNN_SPORT, desk) : Net.cached(CNN_SPORT, 4 * 60_000L);
            if (cnn == null) cnn = Net.get(CNN_SPORT, desk);
            List<News> part = parseRss(cnn, true);
            int withImg = 0;
            for (News n : part) {
                if (n.source == null || n.source.length() == 0 || n.source.equals("أخبار")) n.source = "CNN عربية";
                if (n.image != null && n.image.length() > 0) withImg++;
            }
            out.addAll(part);
            android.util.Log.i("Kora", "cnn items=" + part.size() + " withImage=" + withImg);
        } catch (Exception e) {
            note(NEWS_ERRORS, "CNN عربية", e);
        }
        out.addAll(fromYoum7);
        for (String q : LOCAL_Q) {
            try {
                String u = gnewsUrl(q);
                String body = force ? Net.get(u) : Net.cached(u, 4 * 60_000L);
                if (body == null) body = Net.get(u);
                List<News> part = parseRss(body, true);
                out.addAll(part);
            } catch (Exception e) {
                note(NEWS_ERRORS, "Google News", e);
            }
        }
        List<News> merged = dedupe(out);
        if (merged.isEmpty() && !NEWS_ERRORS.isEmpty()) throw new RuntimeException(NEWS_ERRORS.get(0));
        int withImg = 0;
        for (News n : merged) if (n.image != null && n.image.length() > 0) withImg++;
        android.util.Log.i("Kora", "news items=" + merged.size() + " withImage=" + withImg);
        List<News> ordered = new ArrayList<>();
        for (News n : merged) if (n.image != null && n.image.length() > 0) ordered.add(n);
        for (News n : merged) if (n.image == null || n.image.length() == 0) ordered.add(n);
        return ordered;
    }

    public static List<News> worldNews(boolean force) throws Exception {
        String u = gnewsUrl(WORLD_Q);
        String body;
        try {
            body = force ? Net.get(u) : Net.cached(u, 4 * 60_000L);
            if (body == null) body = Net.get(u);
        } catch (Exception e) {
            NEWS_ERRORS.add("Google News: " + shortReason(e));
            throw e;
        }
        return dedupe(parseRss(body, false));
    }

    private static String gnewsUrl(String q) throws Exception {
        return GNEWS + java.net.URLEncoder.encode(q, "UTF-8") + "&hl=ar&gl=EG&ceid=EG:ar";
    }

    private static List<News> dedupe(List<News> items) {
        Map<String, News> seen = new LinkedHashMap<>();
        for (News n : items) {
            String k = n.title.length() > 48 ? n.title.substring(0, 48) : n.title;
            k = k.replaceAll("\\s+", " ").trim();
            if (!seen.containsKey(k)) seen.put(k, n);
        }
        List<News> out = new ArrayList<>(seen.values());
        Collections.sort(out, new Comparator<News>() {
            public int compare(News a, News b) {
                return Long.compare(b.time, a.time);
            }
        });
        return out;
    }

    private static final java.util.regex.Pattern ITEM =
            java.util.regex.Pattern.compile("<item>(.*?)</item>", java.util.regex.Pattern.DOTALL);
    private static final java.util.regex.Pattern P_TITLE =
            java.util.regex.Pattern.compile("<title>(?:<!\\[CDATA\\[)?(.*?)(?:\\]\\]>)?</title>", java.util.regex.Pattern.DOTALL);
    private static final java.util.regex.Pattern P_LINK =
            java.util.regex.Pattern.compile("<link>(?:<!\\[CDATA\\[)?(.*?)(?:\\]\\]>)?</link>", java.util.regex.Pattern.DOTALL);
    private static final java.util.regex.Pattern P_PUB =
            java.util.regex.Pattern.compile("<pubDate>(.*?)</pubDate>", java.util.regex.Pattern.DOTALL);
    private static final java.util.regex.Pattern P_ENCL =
            java.util.regex.Pattern.compile("<enclosure[^>]*\\burl=\"([^\"]+)\"");
    private static final java.util.regex.Pattern P_MEDIA =
            java.util.regex.Pattern.compile("<media:content[^>]*\\burl=\"([^\"]+)\"");
    private static final java.util.regex.Pattern P_IMG =
            java.util.regex.Pattern.compile("<img[^>]*\\bsrc=\"([^\"]+)\"");

    /**
     * RSS items read with regexes. A pull parser silently lost the &lt;enclosure&gt; picture on the
     * emulator (372 items, 0 pictures), and the picture is the first thing anyone sees.
     */
    private static List<News> parseRss(String xml, boolean local) {
        List<News> out = new ArrayList<>();
        if (xml == null) return out;
        java.util.regex.Matcher m = ITEM.matcher(xml);
        while (m.find()) {
            String block = m.group(1);
            News n = new News();
            java.util.regex.Matcher t = P_TITLE.matcher(block);
            if (!t.find()) continue;
            n.title = t.group(1).replace("<![CDATA[", "").replace("]]>", "").trim();
            java.util.regex.Matcher l = P_LINK.matcher(block);
            if (l.find()) n.link = l.group(1).replace("<![CDATA[", "").replace("]]>", "").trim();
            java.util.regex.Matcher pb = P_PUB.matcher(block);
            if (pb.find()) n.time = parseDate(pb.group(1).trim(), local);
            String image = firstGroup(P_ENCL, block);
            if (image == null) image = firstGroup(P_MEDIA, block);
            if (image == null) image = firstGroup(P_IMG, block);
            if (image != null) n.image = image;
            if (n.title.length() < 5 || !n.link.startsWith("http")) continue;
            if (!local) {
                if (n.source.length() == 0) n.source = tailSource(n.title);
                n.title = stripTail(n.title);
            } else if (n.source.length() == 0) {
                n.source = n.link.contains("youm7") ? "اليوم السابع" : "أخبار";
            }
            n.local = local;
            out.add(n);
        }
        return out;
    }

    private static String firstGroup(java.util.regex.Pattern p, String text) {
        java.util.regex.Matcher m = p.matcher(text);
        return m.find() ? m.group(1).trim() : null;
    }

    private static String tailSource(String t) {
        int i = t.lastIndexOf(" - ");
        return i > 0 ? t.substring(i + 3).trim() : "أخبار";
    }

    private static String stripTail(String t) {
        int i = t.lastIndexOf(" - ");
        if (i > 8 && t.length() - i < 45) return t.substring(0, i).trim();
        return t;
    }

    private static final String[] MONTHS = {"يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"};

    private static long parseDate(String raw, boolean local) {
        try {
            if (!local) {
                SimpleDateFormat f = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.ENGLISH);
                return f.parse(raw).getTime();
            }
            String s = arabicDigits(raw).replace(",", " ").replace("،", " ");
            String[] parts = s.trim().split("\\s+");
            int day = 0, month = -1, year = 0, hour = 0, minute = 0;
            boolean pm = false, am = false;
            for (String w : parts) {
                if (w.matches("\\d+")) {
                    int v = Integer.parseInt(w);
                    if (v > 1900) year = v;
                    else if (day == 0) day = v;
                    else if (w.length() == 2 && minute == 0 && v < 60 && hour > 0) minute = v;
                    else if (hour == 0) hour = v;
                } else {
                    for (int m = 0; m < MONTHS.length; m++) if (w.contains(MONTHS[m])) month = m;
                    if (w.equals("م") || w.contains("مساء")) pm = true;
                    if (w.equals("ص") || w.contains("صباح")) am = true;
                }
            }
            if (pm && hour < 12) hour += 12;
            if (am && hour == 12) hour = 0;
            Calendar c = Calendar.getInstance(CAIRO, Locale.US);
            if (year > 0) c.set(Calendar.YEAR, year);
            if (month >= 0) c.set(Calendar.MONTH, month);
            if (day > 0) c.set(Calendar.DAY_OF_MONTH, day);
            c.set(Calendar.HOUR_OF_DAY, hour);
            c.set(Calendar.MINUTE, minute);
            c.set(Calendar.SECOND, 0);
            long t = c.getTimeInMillis();
            return t > System.currentTimeMillis() ? System.currentTimeMillis() : t;
        } catch (Exception e) {
            return System.currentTimeMillis();
        }
    }

    private static String arabicDigits(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= 0x0660 && ch <= 0x0669) sb.append((char) ('0' + (ch - 0x0660)));
            else if (ch >= 0x06F0 && ch <= 0x06F9) sb.append((char) ('0' + (ch - 0x06F0)));
            else sb.append(ch);
        }
        return sb.toString();
    }

    /** The article's own preview image, read from the page head and cached for a day. */
    /**
     * The transfer news that the app's own feeds already carry. No new source: the same headlines,
     * kept only when the title is about a move.
     */
    private static final String[] MERCATO_WORDS = {
            "انتقال", "انتقالات", "صفقة", "صفقات", "تعاقد", "تعاقدات", "ينتقل", "ميركاتو",
            "إعارة", "اعارة", "يفاوض", "ضم", "رسمي", "بيع", "عرض"
    };

    public static List<News> mercatoNews(boolean force) {
        List<News> all = new ArrayList<>();
        try {
            all.addAll(localNews(force));
        } catch (Exception e) {
            android.util.Log.w("Kora", "mercato local failed: " + e);
        }
        try {
            all.addAll(worldNews(force));
        } catch (Exception e) {
            android.util.Log.w("Kora", "mercato world failed: " + e);
        }
        List<News> out = new ArrayList<>();
        for (News n : all) {
            if (n.title == null) continue;
            for (String w : MERCATO_WORDS) {
                if (n.title.contains(w)) {
                    out.add(n);
                    break;
                }
            }
            if (out.size() == 7) break;
        }
        return dedupe(out);
    }

    public static String ogImage(String articleUrl) {
        if (articleUrl == null || !articleUrl.startsWith("http")) return null;
        String key = "og:" + articleUrl;
        String hit = Net.cached(key, 24 * 3600_000L);
        if (hit != null) return hit.length() == 0 ? null : hit;
        String found = null;
        try {
            String html = Net.getLimited(articleUrl, 140_000);
            found = firstMatch(html, "property=[\"']og:image[\"'][^>]{0,200}?content=[\"']([^\"']+)");
            if (found == null) found = firstMatch(html, "content=[\"']([^\"']+)[\"'][^>]{0,200}?property=[\"']og:image");
            if (found == null) found = firstMatch(html, "name=[\"']twitter:image[\"'][^>]{0,200}?content=[\"']([^\"']+)");
        } catch (Exception ignored) {
        }
        Net.put(key, found == null ? "" : found);
        return found;
    }

    private static String firstMatch(String html, String regex) {
        try {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(regex).matcher(html);
            if (m.find()) return m.group(1);
        } catch (Exception ignored) {
        }
        return null;
    }

    // ---- transfers ----------------------------------------------------------
    private static final String TRANSFERS =
            "https://webws.365scores.com/web/transfers/?appTypeId=5&langId=27&competitions=552,7,11,649,572";

    private static HashMap<Long, String> idNames(JSONArray arr) {
        HashMap<Long, String> map = new HashMap<>();
        if (arr == null) return map;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            String name = o.optString("name", "");
            if (name.length() > 0) map.put(o.optLong("id"), name);
        }
        return map;
    }


    // ---- FilGoal match page: the TV channel per match -----------------------
    private static final String FG_MATCHES = "https://www.filgoal.com/matches?date=%s";

    /** Arabic team names come from two different feeds, so both sides are folded to one shape before matching. */
    public static String foldName(String v) {
        if (v == null) return "";
        String s = v.trim();
        s = s.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
             .replace('ى', 'ي').replace('ة', 'ه').replace('ؤ', 'و').replace('ئ', 'ي');
        s = s.replaceAll("[\\s\\u0640\\p{Punct}]+", "");
        return s;
    }

    /**
     * FilGoal lists the broadcaster for every match on its day page. It is the only source we found that
     * names the Arabic channels, so the channel row is filled from here and left out when it is missing.
     */
    public static java.util.Map<String, String> channels(String dayKey, boolean force) {
        java.util.Map<String, String> out = new java.util.HashMap<>();
        try {
            String url = String.format(Locale.US, FG_MATCHES, dayKey);
            String body = force ? Net.get(url, desktopHeaders()) : Net.cached(url, 30 * 60_000L);
            if (body == null) body = Net.get(url, desktopHeaders());
            if (body == null) return out;
            java.util.regex.Matcher aux = java.util.regex.Pattern
                    .compile("<div class=\"match-aux\">(.*?)</div>", java.util.regex.Pattern.DOTALL)
                    .matcher(body);
            while (aux.find()) {
                String block = aux.group(1);
                int at = aux.start();
                String before = body.substring(Math.max(0, at - 4000), at);
                java.util.regex.Matcher names = java.util.regex.Pattern
                        .compile("<strong>([^<]+)</strong>").matcher(before);
                java.util.List<String> teams = new ArrayList<>();
                while (names.find()) teams.add(names.group(1));
                if (teams.size() < 2) continue;
                String home = teams.get(teams.size() - 2), away = teams.get(teams.size() - 1);
                java.util.regex.Matcher spans = java.util.regex.Pattern
                        .compile("<span[^>]*>(.*?)</span>", java.util.regex.Pattern.DOTALL).matcher(block);
                while (spans.find()) {
                    String raw = spans.group(1);
                    if (!raw.contains("#fb_screen")) continue;
                    String channel = raw.replaceAll("<[^>]+>", " ").replace("&nbsp;", " ").trim();
                    channel = channel.replaceAll("\\s{2,}", " ");
                    if (channel.length() > 1) out.put(foldName(home) + "|" + foldName(away), channel);
                    break;
                }
            }
        } catch (Exception e) {
            android.util.Log.w("Kora", "filgoal channels failed: " + e);
        }
        return out;
    }

    /** Two feeds spell the same club differently ("أتلتيك بلباو" / "أتليتك بلباو"), so the pair is matched by distance. */
    public static String channelFor(java.util.Map<String, String> map, String home, String away) {
        if (map == null || map.isEmpty()) return null;
        String h = foldName(home), a = foldName(away);
        String exact = map.get(h + "|" + a);
        if (exact != null) return exact;
        String swapped = map.get(a + "|" + h);
        if (swapped != null) return swapped;
        for (java.util.Map.Entry<String, String> e : map.entrySet()) {
            String[] parts = e.getKey().split("\\|");
            if (parts.length != 2) continue;
            if (close(parts[0], h) && close(parts[1], a)) return e.getValue();
        }
        return null;
    }

    private static boolean close(String x, String y) {
        if (x == null || y == null) return false;
        if (x.equals(y)) return true;
        if (Math.abs(x.length() - y.length()) > 3) return false;
        int[] prev = new int[y.length() + 1], cur = new int[y.length() + 1];
        for (int j = 0; j <= y.length(); j++) prev[j] = j;
        for (int i = 1; i <= x.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= y.length(); j++) {
                int cost = x.charAt(i - 1) == y.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] t = prev; prev = cur; cur = t;
        }
        return prev[y.length()] <= 2;
    }


    // ---- FilGoal match page: coach, stadium, referee, formation --------------
    public static final class Extra {
        public String stadium = "", referee = "", coachHome = "", coachAway = "";
        public String formationHome = "", formationAway = "";
        public List<Meeting> meetings = new ArrayList<>();
    }

    /** One earlier meeting between the same two clubs, as the listing page carries it. */
    public static final class Meeting {
        public String home = "", away = "", comp = "";
        public int hs = -1, as = -1;
    }

    /** The listing page links each match; the link's page carries the coach and, later, the formation. */
    private static String filgoalHref(String day, String home, String away, boolean force) {
        try {
            String url = String.format(Locale.US, FG_MATCHES, day);
            String body = force ? Net.get(url, desktopHeaders()) : Net.cached(url, 30 * 60_000L);
            if (body == null) body = Net.get(url, desktopHeaders());
            if (body == null) return null;
            java.util.regex.Matcher aux = java.util.regex.Pattern
                    .compile("<div class=\"match-aux\">", java.util.regex.Pattern.DOTALL).matcher(body);
            while (aux.find()) {
                int at = aux.start();
                String before = body.substring(Math.max(0, at - 4000), at);
                java.util.regex.Matcher names = java.util.regex.Pattern
                        .compile("<strong>([^<]+)</strong>").matcher(before);
                java.util.List<String> teams = new ArrayList<>();
                while (names.find()) teams.add(names.group(1));
                if (teams.size() < 2) continue;
                String h = teams.get(teams.size() - 2), a = teams.get(teams.size() - 1);
                if (!(close(foldName(h), foldName(home)) && close(foldName(a), foldName(away)))
                        && !(close(foldName(h), foldName(away)) && close(foldName(a), foldName(home)))) continue;
                java.util.regex.Matcher href = java.util.regex.Pattern
                        .compile("href=\"(/matches/[0-9]+/[^\"]+)\"").matcher(before);
                String last = null;
                while (href.find()) last = href.group(1);
                if (last != null) return "https://www.filgoal.com" + last;
            }
        } catch (Exception e) {
            android.util.Log.w("Kora", "filgoal href failed: " + e);
        }
        return null;
    }

    public static Extra filgoalExtra(Match m, boolean force) {
        Extra x = new Extra();
        if (m == null) return x;
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            f.setTimeZone(CAIRO);
            String day = f.format(new Date(m.kickoff));
            String href = filgoalHref(day, m.home, m.away, force);
            if (href == null) return x;
            String page = force ? Net.get(href, desktopHeaders()) : Net.cached(href, 20 * 60_000L);
            if (page == null) page = Net.get(href, desktopHeaders());
            if (page == null) return x;
            // the same page carries the two clubs' earlier meetings under this heading
            int at = page.indexOf("أبرز مواجهات الفريقين");
            if (at > 0) {
                String rest = page.substring(at, Math.min(page.length(), at + 20000));
                java.util.regex.Matcher mb = java.util.regex.Pattern
                        .compile("<div class=\"c-i-hightest[^\"]*\">(.*?)</a>", java.util.regex.Pattern.DOTALL)
                        .matcher(rest);
                while (mb.find() && x.meetings.size() < 6) {
                    String blk = mb.group(1);
                    java.util.List<String> names = new ArrayList<>();
                    java.util.regex.Matcher nm = java.util.regex.Pattern
                            .compile("<strong>([^<]+)</strong>").matcher(blk);
                    while (nm.find()) names.add(nm.group(1).trim());
                    java.util.regex.Matcher sc = java.util.regex.Pattern
                            .compile("<div class=\"m\">\\s*<b>([^<]*)</b>\\s*<h2>([^<]*)</h2>\\s*<b>([^<]*)</b>",
                                    java.util.regex.Pattern.DOTALL)
                            .matcher(blk);
                    if (names.size() < 2 || !sc.find()) continue;
                    Meeting mt = new Meeting();
                    mt.home = names.get(0);
                    mt.away = names.get(names.size() - 1);
                    mt.comp = sc.group(2).trim();
                    try {
                        mt.hs = Integer.parseInt(sc.group(1).trim());
                        mt.as = Integer.parseInt(sc.group(3).trim());
                    } catch (Exception bad) {
                        mt.hs = -1;
                        mt.as = -1;
                    }
                    x.meetings.add(mt);
                }
            }
            java.util.regex.Matcher jm = java.util.regex.Pattern
                    .compile("var viewModelData = (\\{.*?\\});", java.util.regex.Pattern.DOTALL).matcher(page);
            if (!jm.find()) return x;
            JSONObject o = new JSONObject(jm.group(1));
            x.stadium = o.optString("StadiumName", "");
            x.referee = o.optString("RefereeName", "");
            x.coachHome = o.optString("HomeTeamCoachName", "");
            x.coachAway = o.optString("AwayTeamCoachName", "");
            x.formationHome = o.optString("HomeTeamFormationName", "");
            x.formationAway = o.optString("AwayTeamFormationName", "");

        } catch (Exception e) {
            android.util.Log.w("Kora", "filgoal extra failed: " + e);
        }
        return x;
    }

    private static java.util.Map<String, String> desktopHeaders() {
        java.util.Map<String, String> h = new java.util.HashMap<>();
        h.put("User-Agent", DESKTOP_UA);
        return h;
    }


    // ---- confirmed lineups (ESPN publishes them in the hour before kickoff) --
    private static String espnLeague(int compId) {
        switch (compId) {
            case 7: return "eng.1";
            case 11: return "esp.1";
            case 17: return "ita.1";
            case 25: return "ger.1";
            case 35: return "fra.1";
            case 73: return "por.1";
            case 57: return "ned.1";
            case 78: return "tur.1";
            case 572: return "uefa.champions";
            case 573: return "uefa.europa";
            case 7685: return "uefa.europa.conf";
            case 649: return "ksa.1";
            default: return null;
        }
    }

    /**
     * The starting eleven, when the source has published it. ESPN carries European leagues only, so an
     * Egyptian match returns null and the caller leaves the tab out rather than listing names with no
     * idea who starts.
     */
    public static Lineups lineups(Match m, boolean force) {
        String league = espnLeague(m.compId);
        if (league == null || m == null) return null;
        try {
            SimpleDateFormat f = new SimpleDateFormat("yyyyMMdd", Locale.US);
            f.setTimeZone(CAIRO);
            String day = f.format(new Date(m.kickoff));
            String board = String.format(Locale.US,
                    "https://site.api.espn.com/apis/site/v2/sports/soccer/%s/scoreboard?dates=%s", league, day);
            String body = force ? Net.get(board) : Net.cached(board, 5 * 60_000L);
            if (body == null) body = Net.get(board);
            JSONArray events = new JSONObject(body).optJSONArray("events");
            if (events == null) return null;
            String eventId = null;
            // the two feeds name clubs in different languages, so the kickoff time is the reliable key
            int byKickoff = 0;
            String kickoffId = null;
            SimpleDateFormat isoFmt = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm'Z'", Locale.US);
            isoFmt.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            for (int i = 0; i < events.length(); i++) {
                JSONObject e = events.optJSONObject(i);
                if (e == null) continue;
                try {
                    long t = isoFmt.parse(e.optString("date", "")).getTime();
                    if (Math.abs(t - m.kickoff) <= 15 * 60_000L) {
                        byKickoff++;
                        kickoffId = e.optString("id");
                    }
                } catch (Exception ignore) {
                }
            }
            if (byKickoff == 1) eventId = kickoffId;
            if (byKickoff > 1) {
                // two matches can start together in the same league; only take one when a club name agrees,
                // otherwise leave the tab out rather than show another match's eleven
                for (int i = 0; i < events.length(); i++) {
                    JSONObject e = events.optJSONObject(i);
                    if (e == null) continue;
                    try {
                        long t = isoFmt.parse(e.optString("date", "")).getTime();
                        if (Math.abs(t - m.kickoff) > 15 * 60_000L) continue;
                    } catch (Exception ignore) {
                        continue;
                    }
                    JSONObject comp = e.optJSONArray("competitions") != null && e.optJSONArray("competitions").length() > 0
                            ? e.optJSONArray("competitions").optJSONObject(0) : null;
                    if (comp == null) continue;
                    JSONArray cs = comp.optJSONArray("competitors");
                    if (cs == null || cs.length() < 2) continue;
                    JSONObject t0 = cs.optJSONObject(0).optJSONObject("team");
                    JSONObject t1 = cs.optJSONObject(1).optJSONObject("team");
                    String a = t0 == null ? "" : t0.optString("displayName", "");
                    String b = t1 == null ? "" : t1.optString("displayName", "");
                    if (sameTeam(a, m.home) || sameTeam(b, m.home) || sameTeam(a, m.away) || sameTeam(b, m.away)) {
                        eventId = e.optString("id");
                        break;
                    }
                }
            }
            for (int i = 0; eventId == null && i < events.length(); i++) {
                JSONObject e = events.optJSONObject(i);
                if (e == null) continue;
                String name = e.optString("name", "");
                String home = m.home == null ? "" : m.home, away = m.away == null ? "" : m.away;
                if (name.contains(home) || name.contains(away)) { eventId = e.optString("id"); break; }
                JSONObject comp = e.optJSONArray("competitions") != null && e.optJSONArray("competitions").length() > 0
                        ? e.optJSONArray("competitions").optJSONObject(0) : null;
                if (comp == null) continue;
                JSONArray cs = comp.optJSONArray("competitors");
                if (cs == null || cs.length() < 2) continue;
                JSONObject t0 = cs.optJSONObject(0).optJSONObject("team");
                JSONObject t1 = cs.optJSONObject(1).optJSONObject("team");
                String a = t0 == null ? "" : t0.optString("displayName", "");
                String b = t1 == null ? "" : t1.optString("displayName", "");
                if (sameTeam(a, home) || sameTeam(b, home) || sameTeam(a, away) || sameTeam(b, away)) {
                    eventId = e.optString("id");
                    break;
                }
            }
            if (eventId == null) return null;
            String sum = String.format(Locale.US,
                    "https://site.api.espn.com/apis/site/v2/sports/soccer/%s/summary?event=%s", league, eventId);
            String sb = force ? Net.get(sum) : Net.cached(sum, 5 * 60_000L);
            if (sb == null) sb = Net.get(sum);
            JSONArray rosters = new JSONObject(sb).optJSONArray("rosters");
            if (rosters == null || rosters.length() < 2) return null;
            Lineups out = new Lineups();
            // the feed marks each block home or away; the array order is not guaranteed
            JSONObject r0 = rosters.optJSONObject(0), r1 = rosters.optJSONObject(1);
            String side0 = r0 == null ? "" : r0.optString("homeAway", "");
            if ("away".equals(side0)) {
                out.away = side(r0);
                out.home = side(r1);
            } else {
                out.home = side(r0);
                out.away = side(r1);
            }
            if (out.home.starters.isEmpty() && out.away.starters.isEmpty()) return null;
            // every starter has to be on that club's own roster; a list that mixes clubs is not shown
            if (!onRoster(league, out.home, force) || !onRoster(league, out.away, force)) return null;
            return out;
        } catch (Exception e) {
            android.util.Log.w("Kora", "lineups failed: " + e);
            return null;
        }
    }

    /** One call per club: its roster carries every athlete id that belongs to it. */
    private static boolean onRoster(String league, Side side, boolean force) {
        if (side.teamId == null || side.teamId.length() == 0 || side.starters.isEmpty()) return false;
        try {
            String url = String.format(Locale.US,
                    "https://site.api.espn.com/apis/site/v2/sports/soccer/%s/teams/%s/roster", league, side.teamId);
            String body = force ? Net.get(url) : Net.cached(url, 6 * 60 * 60_000L);
            if (body == null) body = Net.get(url);
            JSONArray athletes = new JSONObject(body).optJSONArray("athletes");
            if (athletes == null) return false;
            java.util.HashSet<String> ids = new java.util.HashSet<>();
            for (int i = 0; i < athletes.length(); i++) {
                JSONObject a = athletes.optJSONObject(i);
                if (a != null) ids.add(a.optString("id", ""));
            }
            for (Player p : side.starters) if (!ids.contains(p.id)) return false;
            return true;
        } catch (Exception e) {
            android.util.Log.w("Kora", "roster check failed: " + e);
            return false;
        }
    }

    private static boolean sameTeam(String a, String b) {
        if (a == null || b == null || a.length() == 0 || b.length() == 0) return false;
        String x = foldName(a), y = foldName(b);
        return x.contains(y) || y.contains(x);
    }

    private static Side side(JSONObject r) {
        Side s = new Side();
        if (r == null) return s;
        JSONObject team = r.optJSONObject("team");
        s.team = team != null ? team.optString("displayName", "") : "";
        s.teamId = team != null ? team.optString("id", "") : "";
        s.formation = r.optString("formation", "");
        JSONArray roster = r.optJSONArray("roster");
        if (roster == null) return s;
        for (int i = 0; i < roster.length(); i++) {
            JSONObject o = roster.optJSONObject(i);
            if (o == null) continue;
            Player p = new Player();
            p.name = o.optString("displayName", "");
            JSONObject ath = o.optJSONObject("athlete");
            if (ath != null) {
                if (ath.optString("displayName", "").length() > 0) p.name = ath.optString("displayName");
                p.id = ath.optString("id", "");
            }
            p.number = o.optString("jersey", "");
            if (o.optBoolean("starter", false)) s.starters.add(p); else s.bench.add(p);
        }
        return s;
    }

    public static List<Transfer> transfers(boolean force) throws Exception {
        String body = force ? Net.get(TRANSFERS) : Net.cached(TRANSFERS, 20 * 60_000L);
        if (body == null) body = Net.get(TRANSFERS);
        JSONObject root = new JSONObject(body);
        JSONArray arr = root.optJSONArray("transfers");
        List<Transfer> out = new ArrayList<>();
        if (arr == null) return out;
        HashMap<Long, String> players = idNames(root.optJSONArray("athletes"));
        HashMap<Long, String> clubs = idNames(root.optJSONArray("competitors"));
        for (int i = 0; i < arr.length(); i++) {
            JSONObject t = arr.optJSONObject(i);
            if (t == null) continue;
            Transfer tr = new Transfer();
            String player = players.get(t.optLong("athleteId"));
            tr.player = player != null ? player : t.optString("playerName", "");
            String from = clubs.get(t.optLong("origin"));
            String to = clubs.get(t.optLong("target"));
            tr.from = from != null ? from : "";
            tr.to = to != null ? to : "";
            tr.time = iso(t.optString("time", t.optString("transferDate", t.optString("date", ""))));
            if (tr.player.length() > 0 && (tr.from.length() > 0 || tr.to.length() > 0)) out.add(tr);
        }
        Collections.sort(out, new Comparator<Transfer>() {
            public int compare(Transfer a, Transfer b) {
                return Long.compare(b.time, a.time);
            }
        });
        return out;
    }
}
