package kr.ac.chungbuk.closet.home;

import android.content.Context;
import android.content.SharedPreferences;

import kr.ac.chungbuk.closet.BuildConfig;

/**
 * When this phone last earned collect points at each sensor, so the map can say how long until the
 * same sensor pays again (A6: one paid collection per sensor per hour). Recorded on U5 when
 * points_earned &gt; 0. The server stays the judge: a collection inside the hour is still saved with
 * 0P (SAME_SENSOR_WITHIN_HOUR); this only words the button. Collections made on another phone are not
 * known here.
 */
public final class PointCooldown {
    public static final long WINDOW_MS = 60 * 60 * 1000L;

    private PointCooldown() {}

    private static SharedPreferences storage(Context context) {
        // Per server like MainActivity's storage, so a mock run does not leak into the real one.
        return context.getSharedPreferences("closet-cooldown-" + Integer.toHexString(BuildConfig.API_URL.hashCode()),
                Context.MODE_PRIVATE);
    }

    public static void recordEarned(Context context, String sensorId, long atMs) {
        if (sensorId == null || sensorId.isEmpty()) {
            return;
        }
        storage(context).edit().putLong(sensorId, atMs).apply();
    }

    /** Forgets every sensor, for a logout: the next account earns on its own clock. */
    public static boolean clear(Context context) {
        return clear(storage(context));
    }

    static boolean clear(SharedPreferences storage) {
        return storage.edit().clear().commit();
    }

    /** Milliseconds until this sensor pays again, or 0. */
    public static long remainingMs(Context context, String sensorId, long nowMs) {
        if (sensorId == null) {
            return 0;
        }
        return remainingMs(storage(context).getLong(sensorId, 0), nowMs);
    }

    static long remainingMs(long earnedAtMs, long nowMs) {
        if (earnedAtMs <= 0) {
            return 0;
        }
        if (nowMs < earnedAtMs) {
            return WINDOW_MS; // the clock moved back: treat it as just earned
        }
        return Math.max(0, earnedAtMs + WINDOW_MS - nowMs);
    }

    /** "32분 후 적립"; under a minute counts as one, so it never says 0분. */
    public static String waitLabel(long remainingMs) {
        long minutes = Math.max(1, (remainingMs + 59_999) / 60_000);
        return minutes + "분 후 적립";
    }
}
