package kr.ac.chungbuk.closet.ui;

import android.content.Context;

import java.util.HashMap;
import java.util.Map;

/**
 * The last response of each tab, kept in memory while the app runs. Tabs are separate screens that are
 * built again on every switch, so a tab shows what it had last time at once and refreshes behind it,
 * instead of an empty half-built screen. Values belong to the account (token) that loaded them: another
 * account never sees them.
 */
public final class ScreenCache {
    public static final String HOME = "home";
    public static final String MAP = "map";
    public static final String CLOSET = "closet";
    public static final String POINTS = "points";

    private static final Map<String, Object> VALUES = new HashMap<>();
    private static String owner = "";

    private ScreenCache() {}

    public static void put(Context context, String key, Object value) {
        put(Session.token(context), key, value);
    }

    /** The value for this screen, or null when there is none or it was loaded with another token. */
    public static <T> T get(Context context, String key, Class<T> type) {
        return get(Session.token(context), key, type);
    }

    static synchronized void put(String token, String key, Object value) {
        if (token == null || token.isEmpty() || value == null) {
            return;
        }
        if (!token.equals(owner)) {
            VALUES.clear();
            owner = token;
        }
        VALUES.put(key, value);
    }

    static synchronized <T> T get(String token, String key, Class<T> type) {
        if (token == null || token.isEmpty() || !token.equals(owner)) {
            return null;
        }
        Object value = VALUES.get(key);
        return type.isInstance(value) ? type.cast(value) : null;
    }

    /** Drops every value, for a logout. */
    public static synchronized void clear() {
        VALUES.clear();
        owner = "";
    }
}
