package app.mahmoud.kora;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Background work off the main thread, results back on it. */
public final class Bg {

    private static final ExecutorService POOL = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static void run(Runnable r) {
        POOL.execute(r);
    }

    public static void ui(Runnable r) {
        MAIN.post(r);
    }

    public static void ui(Runnable r, long delayMs) {
        MAIN.postDelayed(r, delayMs);
    }

    public static void io(Runnable r) {
        POOL.execute(r);
    }
}
