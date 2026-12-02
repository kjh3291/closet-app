package kr.ac.chungbuk.closet.ui;

import android.content.SharedPreferences;

import org.json.JSONException;
import org.json.JSONObject;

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
        String stored = storage.getString(key, null);
        if (stored != null) {
            try {
                JSONObject pending = new JSONObject(stored);
                if (content.equals(pending.optString("content")) && !pending.optString("request_id").isEmpty()) {
                    return pending.getString("request_id");
                }
            } catch (JSONException ignored) {
                // A damaged entry is replaced below.
            }
        }
        String id = UUID.randomUUID().toString();
        String entry;
        try {
            entry = new JSONObject().put("request_id", id).put("content", content).toString();
        } catch (JSONException e) {
            throw new IOException("Could not record the request id", e);
        }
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
