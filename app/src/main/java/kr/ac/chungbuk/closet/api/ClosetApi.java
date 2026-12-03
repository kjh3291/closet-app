package kr.ac.chungbuk.closet.api;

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
