package app.mahmoud.kora;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.LinkedHashSet;
import java.util.Set;

/** Preferences: favourite teams, alerts, and when the app last synced. */
public final class Store {

    private static SharedPreferences p(Context c) {
        return c.getSharedPreferences("kora", Context.MODE_PRIVATE);
    }

    /** The new list lives under its own key, so the old single-string format can never be misread. */
    private static final String FAVS = "favs2", FAVS_OLD = "favs";
    private static final String COMPS = "comps2", COMPS_OLD = "comps";

    public static Set<String> favourites(Context c) {
        Set<String> out = new LinkedHashSet<>();
        String fresh = p(c).getString(FAVS, null);
        if (fresh != null) {
            for (String s : fresh.split("\n")) if (s.trim().length() > 0) out.add(s.trim());
            return out;
        }
        String raw = p(c).getString(FAVS_OLD, "");
        if (raw == null || raw.length() == 0) return out;
        // older builds joined every field with "|", so rebuild the name|slug|color triples
        String[] f = raw.split("\\|");
        for (int i = 0; i + 2 < f.length; i += 3) out.add(f[i] + "|" + f[i + 1] + "|" + f[i + 2]);
        // anything left over is kept as it was rather than dropped
        int rest = f.length % 3;
        if (rest > 0) {
            StringBuilder tail = new StringBuilder();
            for (int i = f.length - rest; i < f.length; i++) {
                if (tail.length() > 0) tail.append('|');
                tail.append(f[i]);
            }
            if (tail.toString().trim().length() > 0) out.add(tail.toString().trim());
        }
        return out;
    }

    /** Favourites are stored as "name|slug|color", one per line. */
    public static void setFavourites(Context c, Set<String> favs) {
        StringBuilder sb = new StringBuilder();
        for (String s : favs) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(s);
        }
        p(c).edit().putString(FAVS, sb.toString()).apply();
    }

    public static void addFavourite(Context c, String name, String slug, String color, int id) {
        Set<String> f = favourites(c);
        for (String s : f) if (sameFavourite(s, name, id)) return;
        f.add(name + "|" + slug + "|" + color + "|" + id);
        setFavourites(c, f);
    }

    public static void removeFavourite(Context c, String name, int id) {
        Set<String> out = new LinkedHashSet<>();
        for (String s : favourites(c)) if (!sameFavourite(s, name, id)) out.add(s);
        setFavourites(c, out);
    }

    public static boolean isFavourite(Context c, String name, int id) {
        for (String s : favourites(c)) if (sameFavourite(s, name, id)) return true;
        return false;
    }

    /** A favourite saved before the app knew team ids gets the id the first time we see it. */
    public static void pinFavouriteId(Context c, String name, int id) {
        if (id <= 0) return;
        Set<String> out = new LinkedHashSet<>();
        boolean changed = false;
        for (String s : favourites(c)) {
            if (favId(s) == 0 && favName(s).equals(name)) {
                out.add(name + "|" + favSlug(s) + "|" + favColor(s) + "|" + id);
                changed = true;
            } else {
                out.add(s);
            }
        }
        if (changed) setFavourites(c, out);
    }

    private static boolean sameFavourite(String entry, String name, int id) {
        int fid = favId(entry);
        if (id > 0 && fid > 0) return fid == id;
        return favName(entry).equals(name);
    }

    // ---- saved matches: the star on a match page keeps the match itself, not a team ----------
    private static final String MATCHES = "saved_matches";

    public static Set<String> savedMatches(Context c) {
        Set<String> out = new LinkedHashSet<>();
        String raw = p(c).getString(MATCHES, "");
        if (raw == null || raw.length() == 0) return out;
        for (String s : raw.split("\n")) if (s.trim().length() > 0) out.add(s.trim());
        return out;
    }

    private static void setSavedMatches(Context c, Set<String> m) {
        StringBuilder sb = new StringBuilder();
        for (String s : m) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(s);
        }
        p(c).edit().putString(MATCHES, sb.toString()).apply();
    }

    public static boolean isSavedMatch(Context c, long id) {
        for (String s : savedMatches(c)) if (s.startsWith(id + "|")) return true;
        return false;
    }

    public static void addSavedMatch(Context c, long id, String home, String away, long kickoff) {
        if (id <= 0) return;
        Set<String> m = savedMatches(c);
        for (String s : m) if (s.startsWith(id + "|")) return;
        m.add(id + "|" + home + "|" + away + "|" + kickoff);
        setSavedMatches(c, m);
    }

    public static void removeSavedMatch(Context c, long id) {
        Set<String> out = new LinkedHashSet<>();
        for (String s : savedMatches(c)) if (!s.startsWith(id + "|")) out.add(s);
        setSavedMatches(c, out);
    }

    public static int favId(String entry) {
        String[] p = entry.split("\\|");
        try {
            return p.length > 3 ? Integer.parseInt(p[3].trim()) : 0;
        } catch (Exception e) {
            return 0;
        }
    }

    public static String favName(String entry) {
        int i = entry.indexOf('|');
        return i > 0 ? entry.substring(0, i) : entry;
    }

    public static String favSlug(String entry) {
        String[] p = entry.split("\\|");
        return p.length > 1 ? p[1] : "";
    }

    public static String favColor(String entry) {
        String[] p = entry.split("\\|");
        return p.length > 2 ? p[2] : "#6B3FA0";
    }

    public static boolean alerts(Context c) {
        return p(c).getBoolean("alerts", true);
    }

    public static void setAlerts(Context c, boolean on) {
        p(c).edit().putBoolean("alerts", on).apply();
    }

    public static void markSynced(Context c) {
        p(c).edit().putLong("lastSync", System.currentTimeMillis()).apply();
    }

    public static long lastSync(Context c) {
        return p(c).getLong("lastSync", 0);
    }

    public static String lastSyncText(Context c) {
        long t = lastSync(c);
        if (t == 0) return "لسه محصلش تحديث";
        long min = (System.currentTimeMillis() - t) / 60000L;
        if (min < 1) return "آخر تحديث دلوقتي";
        if (min == 1) return "آخر تحديث من دقيقة";
        if (min < 60) return "آخر تحديث من " + min + " دقيقة";
        long h = min / 60;
        return "آخر تحديث من " + h + " ساعة";
    }

    // ---- followed competitions: stored as "id|name" -------------------------
    public static Set<String> comps(Context c) {
        Set<String> out = new LinkedHashSet<>();
        String fresh = p(c).getString(COMPS, null);
        if (fresh != null) {
            for (String s : fresh.split("\n")) if (s.trim().length() > 0) out.add(s.trim());
            return out;
        }
        String raw = p(c).getString(COMPS_OLD, "");
        if (raw == null || raw.length() == 0) return out;
        String[] f = raw.split("\\|");
        for (int i = 0; i + 1 < f.length; i += 2) out.add(f[i] + "|" + f[i + 1]);
        int rest = f.length % 2;
        if (rest > 0) {
            StringBuilder tail = new StringBuilder();
            for (int i = f.length - rest; i < f.length; i++) {
                if (tail.length() > 0) tail.append('|');
                tail.append(f[i]);
            }
            if (tail.toString().trim().length() > 0) out.add(tail.toString().trim());
        }
        return out;
    }

    private static void setComps(Context c, Set<String> comps) {
        StringBuilder sb = new StringBuilder();
        for (String s : comps) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(s);
        }
        p(c).edit().putString(COMPS, sb.toString()).apply();
    }

    public static void followComp(Context c, int id, String name) {
        Set<String> s = comps(c);
        for (String e : s) if (compId(e) == id) return;
        s.add(id + "|" + name);
        setComps(c, s);
    }

    public static void unfollowComp(Context c, int id) {
        Set<String> out = new LinkedHashSet<>();
        for (String e : comps(c)) if (compId(e) != id) out.add(e);
        setComps(c, out);
    }

    public static boolean isCompFollowed(Context c, int id) {
        for (String e : comps(c)) if (compId(e) == id) return true;
        return false;
    }

    public static int compId(String entry) {
        int i = entry.indexOf('|');
        try { return Integer.parseInt(i > 0 ? entry.substring(0, i) : entry); } catch (Exception e) { return -1; }
    }

    public static String compName(String entry) {
        int i = entry.indexOf('|');
        return i > 0 ? entry.substring(i + 1) : entry;
    }
}
