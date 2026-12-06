package kr.ac.chungbuk.closet.ui;

import android.content.SharedPreferences;

import java.io.IOException;
import java.util.UUID;

/**
 * Keeps the request_id (UUID v4) of an unfinished A12/A14 request. A retry with the same content reuses
 * the stored id so the server returns the first response instead of processing it twice. A request with
 * different content gets a new id, because the same id with another body is 409 REQUEST_ID_CONFLICT.
 */
public final class PendingRequestId {
    public static final String REDEMPTION = "pending_redemption";
    public static final String CUSTOM_REQUEST = "pending_custom_request";

    private PendingRequestId() {}

    /** Call off the main thread: the id is committed before the request is sent. */
    public static String idFor(SharedPreferences storage, String key, String content) throws IOException {
        // Stored as "<request_id>\n<content>"; a UUID never contains a line break.
        String stored = storage.getString(key, null);
        int split = stored == null ? -1 : stored.indexOf('\n');
        if (split > 0 && content.equals(stored.substring(split + 1))) {
            return stored.substring(0, split);
        }
        String id = UUID.randomUUID().toString();
        String entry = id + "\n" + content;
        if (!storage.edit().putString(key, entry).commit()) {
            throw new IOException("Could not persist the request id");
        }
        return id;
    }

    public static void clear(SharedPreferences storage, String key) {
        storage.edit().remove(key).apply();
    }

    /** Clears the stored id unless the failure means the same request should be retried. */
    public static void settle(SharedPreferences storage, String key, Exception failure) {
        if (failure == null || !ErrorText.keepForRetry(failure)) {
            clear(storage, key);
        }
    }
}
