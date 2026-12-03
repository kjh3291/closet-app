package kr.ac.chungbuk.closet.ble;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

final class LabSensorTransport {
    static final String ENDPOINT = "http://203.255.81.72:10021/sensor/sensing/";
    private static final int MAX_RESPONSE_BYTES = 4096;

    private LabSensorTransport() {}

    static boolean send(String endpoint, SensorPacket packet, String sender, int timeoutMillis)
            throws IOException {
        if (packet.labSensorName == null || packet.sensorAddress == null
                || packet.sensorAddress.trim().isEmpty()) {
            return false;
        }
        HttpURLConnection connection = (HttpURLConnection) requestUrl(endpoint, packet, sender).openConnection();
        try {
            connection.setRequestMethod("GET");
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setRequestProperty("Accept", "application/json");
            connection.setConnectTimeout(timeoutMillis);
            connection.setReadTimeout(timeoutMillis);
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                return false;
            }
            try (InputStream input = connection.getInputStream();
                    ByteArrayOutputStream payload = new ByteArrayOutputStream()) {
                byte[] buffer = new byte[512];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    if (payload.size() + read > MAX_RESPONSE_BYTES) {
                        return false;
                    }
                    payload.write(buffer, 0, read);
                }
                JSONObject response = new JSONObject(new String(payload.toByteArray(), StandardCharsets.UTF_8));
                return "success".equals(response.optString("status"));
            } catch (JSONException e) {
                return false;
            }
        } finally {
            connection.disconnect();
        }
    }

    static URL requestUrl(String endpoint, SensorPacket packet, String sender) throws IOException {
        return new URL(endpoint + "?mac=" + encode(packet.sensorAddress)
                + "&sensor=" + encode(packet.labSensorName)
                + "&sender=" + encode(sender)
                + "&mode=mobile"
                + "&temp=" + String.format(Locale.ROOT, "%.2f", packet.temperatureC)
                + "&co2=" + packet.eco2Ppm
                + "&time=" + packet.measuredAt.getEpochSecond()
                + "&rssi=" + packet.rssi);
    }

    private static String encode(String input) throws IOException {
        return URLEncoder.encode(input, StandardCharsets.UTF_8.name());
    }
}
