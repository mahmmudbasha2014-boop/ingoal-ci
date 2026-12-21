package app.mahmoud.kora;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Wakes up on the alert schedule and checks for goals in the background. */
public class AlertReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        final Context app = context.getApplicationContext();
        Net.init(app);
        final PendingResult pending = goAsync();
        Bg.run(() -> {
            try {
                Alerts.check(app);
            } catch (Exception ignored) {
            } finally {
                pending.finish();
            }
        });
    }
}
