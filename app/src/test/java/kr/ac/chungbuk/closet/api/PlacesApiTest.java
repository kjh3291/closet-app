package kr.ac.chungbuk.closet.api;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

/** A18 and the A3 favorite_sensor_ids field against a local fake server (same socket pattern as StudentIdApiTest). */
public class PlacesApiTest {
    private final List<String> seen = new CopyOnWriteArrayList<>();
    private final ExecutorService requests = Executors.newCachedThreadPool();
    private ServerSocket server;
    private ClosetApi api;
    private volatile String status = "200 OK";
    private volatile String reply = "{}";

    @Before public void startServer() throws IOException {
        server = new ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"));
        requests.execute(() -> {
            try {
                while (!server.isClosed()) {
                    Socket client = server.accept();
                    requests.execute(() -> handle(client));
                }
            } catch (IOException e) {
                if (!server.isClosed()) {
                    throw new AssertionError(e);
                }
            }
        });
        api = new ClosetApi("http://127.0.0.1:" + server.getLocalPort());
    }

    @After public void stopServer() throws IOException {
        server.close();
        requests.shutdownNow();
    }

    private void handle(Socket client) {
        try (client) {
            DataInputStream input = new DataInputStream(client.getInputStream());
            String request = readLine(input);
            String authorization = "-";
            int length = 0;
            String header;
            while (!(header = readLine(input)).isEmpty()) {
                if (header.regionMatches(true, 0, "Content-Length:", 0, 15)) {
                    length = Integer.parseInt(header.substring(15).trim());
                } else if (header.regionMatches(true, 0, "Authorization:", 0, 14)) {
                    authorization = header.substring(14).trim();
                }
            }
            byte[] body = new byte[length];
            input.readFully(body);
            seen.add(request.substring(0, request.lastIndexOf(' ')) + " | " + authorization + " | "
                    + new String(body, StandardCharsets.UTF_8));
            byte[] out = reply.getBytes(StandardCharsets.UTF_8);
            OutputStream output = client.getOutputStream();
            output.write(("HTTP/1.1 " + status + "\r\nContent-Type: application/json\r\nContent-Length: "
                    + out.length + "\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            output.write(out);
            output.flush();
        } catch (IOException ignored) {
            // The client closed the connection.
        }
    }

    private static String readLine(DataInputStream input) throws IOException {
        StringBuilder line = new StringBuilder();
        int value;
        while ((value = input.readUnsignedByte()) != '\n') {
            if (value != '\r') {
                line.append((char) value);
            }
        }
        return line.toString();
    }

    @Test public void sendsTheChosenSensorsInOrderAndReturnsTheStoredList() throws Exception {
        reply = "{\"favorite_sensor_ids\":[\"S15\",\"S4\",\"S7\"]}";
        JSONObject stored = api.updateFavoritePlaces("tok", Arrays.asList("S15", "S4", "S7"));
        assertEquals(1, seen.size());
        assertEquals("PUT /v1/me/places | Bearer tok | {\"favorite_sensor_ids\":[\"S15\",\"S4\",\"S7\"]}", seen.get(0));
        assertEquals(Arrays.asList("S15", "S4", "S7"), ClosetApi.favoriteSensorIds(stored));
    }

    @Test public void emptyListClearsThePlaces() throws Exception {
        reply = "{\"favorite_sensor_ids\":[]}";
        api.updateFavoritePlaces("tok", Collections.emptyList());
        assertEquals(1, seen.size());
        String sent = seen.get(0);
        assertEquals(0, new JSONObject(sent.substring(sent.lastIndexOf(" | ") + 3))
                .getJSONArray("favorite_sensor_ids").length());
    }

    @Test public void invalidIdKeepsTheServerCode() {
        status = "400 Bad Request";
        reply = "{\"error\":{\"code\":\"INVALID_FIELD\",\"message\":\"x\"}}";
        ClosetApi.ApiFailure failure = assertThrows(ClosetApi.ApiFailure.class,
                () -> api.updateFavoritePlaces("tok", Arrays.asList("S4", "S4")));
        assertEquals(400, failure.status);
        assertEquals("INVALID_FIELD", failure.code);
        assertFalse(failure.retryable());
    }

    @Test public void unknownSensorIs404() {
        status = "404 Not Found";
        reply = "{\"error\":{\"code\":\"UNKNOWN_SENSOR\",\"message\":\"x\"}}";
        ClosetApi.ApiFailure failure = assertThrows(ClosetApi.ApiFailure.class,
                () -> api.updateFavoritePlaces("tok", Collections.singletonList("S901")));
        assertEquals(404, failure.status);
        assertEquals("UNKNOWN_SENSOR", failure.code);
    }

    /** A server without A18 (rolled back) answers with its own HTML 404 page: still an ApiFailure, no crash. */
    @Test public void nonJson404FromAServerWithoutA18IsAnApiFailure() {
        status = "404 Not Found";
        reply = "<!DOCTYPE html><html><body>404: This page could not be found.</body></html>";
        ClosetApi.ApiFailure failure = assertThrows(ClosetApi.ApiFailure.class,
                () -> api.updateFavoritePlaces("tok", Collections.singletonList("S4")));
        assertEquals(404, failure.status);
        assertEquals("", failure.code);
    }

    @Test public void readsFavoriteSensorIdsFromA3() throws Exception {
        reply = "{\"user_id\":\"u\",\"bmi_band\":\"NORMAL\",\"styles\":[\"CASUAL\"],"
                + "\"student_id\":null,\"favorite_sensor_ids\":[\"S4\",\"S7\"]}";
        JSONObject me = api.getProfile("tok");
        assertEquals(Arrays.asList("S4", "S7"), ClosetApi.favoriteSensorIds(me));
        assertEquals(Collections.emptyList(),
                ClosetApi.favoriteSensorIds(new JSONObject("{\"favorite_sensor_ids\":[]}")));
    }

    @Test public void missingFieldMeansTheServerHasNoPlaces() throws Exception {
        assertNull(ClosetApi.favoriteSensorIds(new JSONObject("{\"user_id\":\"u\",\"styles\":[]}")));
        assertNull(ClosetApi.favoriteSensorIds(new JSONObject("{\"favorite_sensor_ids\":null}")));
        assertNull(ClosetApi.favoriteSensorIds(new JSONObject("{\"favorite_sensor_ids\":\"S4\"}")));
        assertNull(ClosetApi.favoriteSensorIds(null));
    }

    @Test public void skipsEntriesThatAreNotSensorIdStrings() throws Exception {
        assertEquals(Arrays.asList("S4", "S7"), ClosetApi.favoriteSensorIds(
                new JSONObject("{\"favorite_sensor_ids\":[\"S4\",4,null,\"S7\",\"S4\"]}")));
    }
}
