package kr.ac.chungbuk.closet.ui;

import android.app.Activity;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Runs network work off the main thread and delivers the result while the screen is alive. */
public final class Async {
    private static final ExecutorService NETWORK = Executors.newFixedThreadPool(3);

    public interface Work<T> {
        T run() throws Exception;
    }

    public interface Done<T> {
        void accept(T value);
    }

    private Async() {}

    public static <T> void run(Activity activity, Work<T> work, Done<T> success, Done<Exception> failure) {
        NETWORK.execute(() -> {
            T value = null;
            Exception error = null;
            try {
                value = work.run();
            } catch (Exception e) {
                error = e;
            }
            T result = value;
            Exception failed = error;
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) {
                    return;
                }
                if (failed == null) {
                    success.accept(result);
                } else {
                    failure.accept(failed);
                }
            });
        });
    }
}
