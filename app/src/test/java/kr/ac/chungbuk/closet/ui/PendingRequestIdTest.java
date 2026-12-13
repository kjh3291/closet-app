package kr.ac.chungbuk.closet.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;

import kr.ac.chungbuk.closet.api.ApiFailures;

import org.junit.Test;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public class PendingRequestIdTest {
    private static final Pattern UUID_V4 =
            Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");
    private static final String KEY = PendingRequestId.CUSTOM_REQUEST;

    @Test public void retryWithSameContentReusesTheId() throws IOException {
        FakePrefs prefs = new FakePrefs();
        String first = PendingRequestId.idFor(prefs, KEY, "COLD_SENSITIVE\n손발이 시려요");
        assertTrue(first, UUID_V4.matcher(first).matches());
        assertEquals(first, PendingRequestId.idFor(prefs, KEY, "COLD_SENSITIVE\n손발이 시려요"));
    }

    @Test public void differentContentGetsANewId() throws IOException {
        FakePrefs prefs = new FakePrefs();
        String first = PendingRequestId.idFor(prefs, KEY, "reward:1");
        assertNotEquals(first, PendingRequestId.idFor(prefs, KEY, "reward:2"));
    }

    @Test public void networkFailureKeepsTheIdForRetry() throws IOException {
        FakePrefs prefs = new FakePrefs();
        String first = PendingRequestId.idFor(prefs, KEY, "reward:1");
        PendingRequestId.settle(prefs, KEY, new IOException("offline"));
        assertEquals(first, PendingRequestId.idFor(prefs, KEY, "reward:1"));
        PendingRequestId.settle(prefs, KEY, ApiFailures.of(500, "INTERNAL"));
        assertEquals(first, PendingRequestId.idFor(prefs, KEY, "reward:1"));
    }

    @Test public void successOrRejectionClearsTheId() throws IOException {
        FakePrefs prefs = new FakePrefs();
        String first = PendingRequestId.idFor(prefs, KEY, "reward:1");
        PendingRequestId.settle(prefs, KEY, null);
        assertFalse(prefs.contains(KEY));
        String second = PendingRequestId.idFor(prefs, KEY, "reward:1");
        assertNotEquals(first, second);
        PendingRequestId.settle(prefs, KEY, ApiFailures.of(409, "INSUFFICIENT_POINTS"));
        assertFalse(prefs.contains(KEY));
    }

    /** In-memory SharedPreferences for JVM tests. */
    public static final class FakePrefs implements SharedPreferences {
        public final Map<String, Object> values = new HashMap<>();

        @Override public Map<String, ?> getAll() { return values; }
        @Override public String getString(String key, String fallback) {
            return values.containsKey(key) ? (String) values.get(key) : fallback;
        }
        @SuppressWarnings("unchecked")
        @Override public Set<String> getStringSet(String key, Set<String> fallback) {
            return values.containsKey(key) ? (Set<String>) values.get(key) : fallback;
        }
        @Override public int getInt(String key, int fallback) {
            return values.containsKey(key) ? (Integer) values.get(key) : fallback;
        }
        @Override public long getLong(String key, long fallback) {
            return values.containsKey(key) ? (Long) values.get(key) : fallback;
        }
        @Override public float getFloat(String key, float fallback) {
            return values.containsKey(key) ? (Float) values.get(key) : fallback;
        }
        @Override public boolean getBoolean(String key, boolean fallback) {
            return values.containsKey(key) ? (Boolean) values.get(key) : fallback;
        }
        @Override public boolean contains(String key) { return values.containsKey(key); }
        @Override public Editor edit() { return new FakeEditor(); }
        @Override public void registerOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) { }
        @Override public void unregisterOnSharedPreferenceChangeListener(OnSharedPreferenceChangeListener l) { }

        final class FakeEditor implements Editor {
            private final Map<String, Object> changes = new HashMap<>();
            private final Set<String> removed = new java.util.HashSet<>();
            private boolean clear;

            @Override public Editor putString(String key, String value) { changes.put(key, value); return this; }
            @Override public Editor putStringSet(String key, Set<String> value) { changes.put(key, value); return this; }
            @Override public Editor putInt(String key, int value) { changes.put(key, value); return this; }
            @Override public Editor putLong(String key, long value) { changes.put(key, value); return this; }
            @Override public Editor putFloat(String key, float value) { changes.put(key, value); return this; }
            @Override public Editor putBoolean(String key, boolean value) { changes.put(key, value); return this; }
            @Override public Editor remove(String key) { removed.add(key); return this; }
            @Override public Editor clear() { clear = true; return this; }
            @Override public boolean commit() {
                if (clear) {
                    values.clear();
                }
                for (String key : removed) {
                    values.remove(key);
                }
                values.putAll(changes);
                return true;
            }
            @Override public void apply() { commit(); }
        }
    }
}
