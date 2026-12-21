package app.mahmoud.kora;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Goal alerts for the teams you follow: poll the live feed, compare, notify once per goal. */
public final class Alerts {

    private static final String CHANNEL = "goals";
    private static final int ALARM_ID = 4201;

    public static void schedule(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(c, AlertReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, ALARM_ID, i,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
                        : PendingIntent.FLAG_UPDATE_CURRENT);
        if (!Store.alerts(c)) {
            am.cancel(pi);
            return;
        }
        am.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + 15 * 60_000L,
                15 * 60_000L, pi);
    }

    public static void check(Context c) {
        if (!Store.alerts(c)) return;
        Set<String> favs = Store.favourites(c);
        if (favs.isEmpty()) return;
        try {
            List<Api.Match> live = Api.liveNow(true);
            for (Api.Match m : live) {
                boolean mine = false;
                for (String f : favs) {
                    String n = Store.favName(f);
                    if (n.equals(m.home) || n.equals(m.away)) mine = true;
                }
                if (!mine || !m.hasScore()) continue;
                String key = "score_" + m.id;
                String now = m.hs + "-" + m.as;
                String before = c.getSharedPreferences("kora", Context.MODE_PRIVATE).getString(key, null);
                if (before == null) {
                    c.getSharedPreferences("kora", Context.MODE_PRIVATE).edit().putString(key, now).apply();
                    continue;
                }
                if (!before.equals(now)) {
                    c.getSharedPreferences("kora", Context.MODE_PRIVATE).edit().putString(key, now).apply();
                    notifyGoal(c, m);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static void notifyGoal(Context c, Api.Match m) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "أهداف فرقك", NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("تنبيه أول ما فريقك يسجل");
            nm.createNotificationChannel(ch);
        }
        Intent open = new Intent(c, MatchActivity.class);
        open.putExtra("gameId", m.id);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(c, (int) m.id, open,
                Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT
                        : PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, CHANNEL)
                : new Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_matches)
                .setContentTitle("هدف! " + m.home + " " + m.hs + " - " + m.as + " " + m.away)
                .setContentText(m.compName + (m.minute != null && m.minute.length() > 0 ? " · " + m.minute : ""))
                .setAutoCancel(true)
                .setContentIntent(pi);
        nm.notify((int) m.id, b.build());
    }
}
