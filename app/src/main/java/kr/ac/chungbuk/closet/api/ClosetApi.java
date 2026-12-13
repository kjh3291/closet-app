package kr.ac.chungbuk.closet.api;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class ClosetApi {
    public static final class ApiFailure extends IOException {
        public final int status;
        public final String code;

        ApiFailure(int status, String code) {
            super("HTTP " + status + " " + code);
            this.status = status;
            this.code = code;
        }

        public boolean retryable() {
            return status < 400 || status == 408 || status == 429 || status >= 500;
        }
    }

    private final String baseUrl;

    public ClosetApi(String baseUrl) {
        this.baseUrl = baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    public JSONObject createUser() throws IOException, JSONException {
        return request("POST", "/v1/users", null, null, 201);
    }

    public JSONObject updateProfile(String token, JSONObject profile) throws IOException, JSONException {
        return request("PUT", "/v1/me/profile", token, profile.toString(), 200);
    }

    public JSONObject getProfile(String token) throws IOException, JSONException {
        return request("GET", "/v1/me", token, null, 200);
    }

    public JSONObject createCollection(String token, String payload) throws IOException, JSONException {
        return request("POST", "/v1/collections", token, payload, 201);
    }

    /** A4. lat and lng are sent together or not at all. */
    public JSONObject getRecommendation(String token, Double lat, Double lng) throws IOException, JSONException {
        String query = lat != null && lng != null
                ? String.format(Locale.US, "?lat=%.6f&lng=%.6f", lat, lng) : "";
        return request("GET", "/v1/recommendation" + query, token, null, 200);
    }

    /** A5 */
    public JSONObject getMap(String token) throws IOException, JSONException {
        return request("GET", "/v1/map", token, null, 200);
    }

    /** A7. Body: feel, band, feel_temp_c. */
    public JSONObject createFeedback(String token, JSONObject feedback) throws IOException, JSONException {
        return request("POST", "/v1/feedback", token, feedback.toString(), 200);
    }

    /** A8 */
    public JSONObject getCloset(String token) throws IOException, JSONException {
        return request("GET", "/v1/closet", token, null, 200);
    }

    /** A9. Body: slot, item_id (null clears the slot). */
    public JSONObject putWearing(String token, JSONObject wearing) throws IOException, JSONException {
        return request("PUT", "/v1/closet/wearing", token, wearing.toString(), 200);
    }

    /** A10 */
    public JSONObject listPoints(String token, int limit) throws IOException, JSONException {
        return request("GET", "/v1/points?limit=" + limit, token, null, 200);
    }

    /** A11 */
    public JSONObject listRewards(String token) throws IOException, JSONException {
        return request("GET", "/v1/rewards", token, null, 200);
    }

    /** A12. Body: request_id, reward_id. Retries must reuse the same request_id. */
    public JSONObject createRedemption(String token, JSONObject redemption) throws IOException, JSONException {
        return request("POST", "/v1/redemptions", token, redemption.toString(), 201);
    }

    /** A13 */
    public JSONObject listCoupons(String token) throws IOException, JSONException {
        return request("GET", "/v1/coupons", token, null, 200);
    }

    /** A14. Body: request_id, request_type, optional message. Retries must reuse the same request_id. */
    public JSONObject createRequest(String token, JSONObject customRequest) throws IOException, JSONException {
        return request("POST", "/v1/requests", token, customRequest.toString(), 201);
    }

    /** A15 */
    public JSONObject listRequests(String token) throws IOException, JSONException {
        return request("GET", "/v1/requests", token, null, 200);
    }

    /**
     * A16. Registers the student id with its login PIN (sending it again changes the PIN). A null student
     * id clears both and sends no PIN. 409 STUDENT_ID_TAKEN when another account has the student id.
     */
    public JSONObject updateStudentId(String token, String studentId, String pin) throws IOException, JSONException {
        return request("PUT", "/v1/me/student-id", token, studentIdBody(studentId, pin), 200);
    }

    /**
     * A17. No token: returns user_id and a new token for that account. A wrong student id or PIN is 401,
     * which here means a failed login, not an expired session. 429 LOGIN_LOCKED after 5 wrong PINs.
     */
    public JSONObject studentLogin(String studentId, String pin) throws IOException, JSONException {
        return request("POST", "/v1/auth/student-login", null, studentIdBody(studentId, pin), 200);
    }

    /**
     * A18. Replaces the 자주 가는 곳 with these sensor ids (an empty list clears them) and returns the
     * stored list. 400 INVALID_FIELD for a bad id, a duplicate or more than 64; 404 for an unknown,
     * inactive or test sensor, and also from a server without A18.
     */
    public JSONObject updateFavoritePlaces(String token, List<String> sensorIds) throws IOException, JSONException {
        String body = new JSONObject().put("favorite_sensor_ids", new JSONArray(sensorIds)).toString();
        return request("PUT", "/v1/me/places", token, body, 200);
    }

    /**
     * {@code favorite_sensor_ids} of an A3 (or A18) response. Null when the field is missing or not an
     * array: the server does not know 자주 가는 곳 (older or rolled back), so the app must not ask for them.
     * Entries that are not strings are skipped.
     */
    public static List<String> favoriteSensorIds(JSONObject response) {
        JSONArray values = response == null ? null : response.optJSONArray("favorite_sensor_ids");
        if (values == null) {
            return null;
        }
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < values.length(); i++) {
            Object value = values.opt(i);
            if (value instanceof String && !ids.contains(value)) {
                ids.add((String) value);
            }
        }
        return Collections.unmodifiableList(ids);
    }

    private static String studentIdBody(String studentId, String pin) throws JSONException {
        JSONObject body = new JSONObject().put("student_id", studentId == null ? JSONObject.NULL : studentId);
        if (studentId != null) {
            body.put("pin", pin);
        }
        return body.toString();
    }

    private JSONObject request(String method, String path, String token, String payload, int expected)
            throws IOException, JSONException {
        if (baseUrl.isEmpty()) {
            throw new ApiFailure(0, "SERVER_UNCONFIGURED");
        }

        HttpURLConnection connection = (HttpURLConnection) new URL(baseUrl + path).openConnection();
        try {
            connection.setRequestMethod(method);
            connection.setInstanceFollowRedirects(false);
            connection.setConnectTimeout(3000);
            connection.setReadTimeout(4000);
            connection.setRequestProperty("Accept", "application/json");
            if (token != null) {
                connection.setRequestProperty("Authorization", "Bearer " + token);
            }
            if (payload != null) {
                byte[] encoded = payload.getBytes(StandardCharsets.UTF_8);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                connection.setFixedLengthStreamingMode(encoded.length);
                try (OutputStream output = connection.getOutputStream()) {
                    output.write(encoded);
                }
            } else if (method.equals("POST")) {
                connection.setFixedLengthStreamingMode(0);
                connection.setDoOutput(true);
                connection.getOutputStream().close();
            }

            int status = connection.getResponseCode();
            if (status != expected) {
                String code = "";
                try {
                    JSONObject error = readJson(connection.getErrorStream()).optJSONObject("error");
                    if (error != null) {
                        code = error.optString("code");
                    }
                } catch (JSONException | IOException ignored) {
                    // Keep the status code even when the server returns a non-JSON error.
                }
                throw new ApiFailure(status, code);
            }
            return readJson(connection.getInputStream());
        } finally {
            connection.disconnect();
        }
    }

    private static JSONObject readJson(InputStream stream) throws IOException, JSONException {
        if (stream == null) {
            return new JSONObject();
        }
        try (InputStream input = stream; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (Thread.currentThread().isInterrupted()) {
                    throw new InterruptedIOException("Request was cancelled");
                }
                if (output.size() + count > 1024 * 1024) {
                    throw new IOException("Response exceeds 1 MiB");
                }
                output.write(buffer, 0, count);
            }
            return new JSONObject(new String(output.toByteArray(), StandardCharsets.UTF_8));
        }
    }
}
