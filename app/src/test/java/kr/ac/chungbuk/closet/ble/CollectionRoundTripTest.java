package kr.ac.chungbuk.closet.ble;

import android.content.SharedPreferences;

import kr.ac.chungbuk.closet.api.ClosetApi;
import kr.ac.chungbuk.closet.collect.CollectionUpload;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Proxy;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class CollectionRoundTripTest {
    private static final String PENDING = "pending_collection";
    private static final int BLE_SECONDS = 1796199436;
    private static final String SUCCESS = "{\"collection_id\":\"sample\",\"sensor_name\":\"S15\","
            + "\"temperature_c\":20.12,\"points_earned\":0,\"points_reason\":\"DAILY_CAP\"}";

    private final Map<String, String> stored = new ConcurrentHashMap<>();
    private final List<String> a6Bodies = new CopyOnWriteArrayList<>();
    private final List<String> labQueries = new CopyOnWriteArrayList<>();
    private ServerSocket server;
    private final ExecutorService requests = Executors.newCachedThreadPool();
    private String baseUrl;
    private volatile boolean slowReply;
    private volatile boolean temporaryError;
    private volatile boolean unauthorized;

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
        baseUrl = "http://127.0.0.1:" + server.getLocalPort();
    }

    @After public void stopServer() throws IOException {
        server.close();
        requests.shutdownNow();
    }

    private void handle(Socket client) {
        try (client) {
            DataInputStream input = new DataInputStream(client.getInputStream());
            String request = readLine(input);
            int length = 0;
            String header;
            while (!(header = readLine(input)).isEmpty()) {
                if (header.regionMatches(true, 0, "Content-Length:", 0, 15)) {
                    length = Integer.parseInt(header.substring(15).trim());
                }
            }
            byte[] body = new byte[length];
            input.readFully(body);
            OutputStream output = client.getOutputStream();
            if (request.startsWith("GET /sensor/sensing/?")) {
                labQueries.add(request.substring(request.indexOf('?') + 1, request.lastIndexOf(' ')));
                reply(output, "200 OK", "{\"status\":\"success\"}", false);
                return;
            }
            a6Bodies.add(new String(body, StandardCharsets.UTF_8));
            if (unauthorized) {
                reply(output, "401 Unauthorized", "{\"error\":{\"code\":\"UNAUTHORIZED\"}}", false);
            } else if (temporaryError) {
                reply(output, "503 Service Unavailable", "{\"error\":{\"code\":\"INTERNAL\"}}", false);
            } else {
                reply(output, "201 Created", SUCCESS, slowReply);
            }
        } catch (IOException ignored) {
            // In the slow response test the client cancels while the server is writing.
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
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

    @Test public void sameBleSecondReachesBothDestinationsAndRetryRepeatsOnlyA6() throws Exception {
        temporaryError = true;
        CollectionUpload upload = upload();
        assertThrows(ClosetApi.ApiFailure.class, () -> upload.send("token", advertisement(),
                (packet, timeout) -> LabSensorTransport.send(baseUrl + "/sensor/sensing/", packet, "test", timeout)));
        JSONObject sent = new JSONObject(a6Bodies.get(0));
        Set<String> keys = Set.of("request_id", "sensor_id", "temperature_c", "eco2_ppm",
                "measured_at", "rssi");
        assertEquals(keys.size(), sent.length());
        assertTrue(keys.stream().allMatch(sent::has));
        assertEquals("S15", sent.getString("sensor_id"));
        assertEquals(BLE_SECONDS, Instant.parse(sent.getString("measured_at")).getEpochSecond());
        assertEquals(1, labQueries.size());
        assertTrue(labQueries.get(0).contains("&time=" + BLE_SECONDS + "&"));

        temporaryError = false;
        assertEquals(LabUpload.Status.SENT, upload().send("token", null, null).labStatus);
        assertEquals(a6Bodies.get(0), a6Bodies.get(1));
        assertEquals(1, labQueries.size());
        assertFalse(upload.hasPending());
    }

    @Test public void originalLegacyBodyIsReplayedWithoutRepeatingLab() throws Exception {
        String original = "{\"request_id\":\"a2bdc69e-1e29-4a52-8783-6f3e21deb178\",\"sensor_id\":\"S15\","
                + "\"temperature_c\":20.12,\"eco2_ppm\":662,\"measured_at\":\"2026-12-02T08:17:16Z\","
                + "\"rssi\":-67,\"lab_sent\":true}";
        stored.put(PENDING, new JSONObject().put("request", original)
                .put("lab_status", "SENT").put("lab_retries", 1).toString());

        var result = upload().send("token", null, null);
        assertEquals(List.of(original), a6Bodies);
        assertTrue(labQueries.isEmpty());
        assertEquals(LabUpload.Status.SENT, result.labStatus);
        assertEquals(1, result.labRetries);
        assertFalse(upload().hasPending());
    }

    @Test public void newPacketDoesNotResendOrReplaceAnOlderPendingCollection() throws Exception {
        temporaryError = true;
        CollectionUpload upload = upload();
        assertThrows(ClosetApi.ApiFailure.class, () -> upload.send("token", advertisement(), null));
        String pending = stored.get(PENDING);
        SensorPacket otherSensor = new SensorPacket("S7", null, 10, 400, Instant.now(), -65);

        temporaryError = false;
        assertThrows(CollectionUpload.PendingCollectionException.class,
                () -> upload.send("token", otherSensor, null));
        assertEquals(1, a6Bodies.size());
        assertEquals(pending, stored.get(PENDING));

        upload.send("token", null, null);
        assertEquals(a6Bodies.get(0), a6Bodies.get(1));
        assertFalse(upload.hasPending());
    }

    @Test(timeout = 6500) public void slowStreamingResponseKeepsOriginalPayloadForRetry() throws Exception {
        slowReply = true;
        CollectionUpload upload = upload();
        assertThrows(SocketTimeoutException.class, () -> upload.send("token", advertisement(), null));
        assertTrue(upload.hasPending());
        assertEquals(a6Bodies.get(0), new JSONObject(stored.get(PENDING)).getString("request"));
    }

    /** The old account is gone, so its collection is dropped: the new account collects again. */
    @Test public void unauthorizedDropsThePendingCollection() {
        unauthorized = true;
        CollectionUpload upload = upload();
        ClosetApi.ApiFailure failure = assertThrows(ClosetApi.ApiFailure.class,
                () -> upload.send("token", advertisement(), null));
        assertEquals(401, failure.status);
        assertEquals(1, a6Bodies.size());
        assertFalse(upload.hasPending());
    }

    private static SensorPacket advertisement() {
        byte[] bytes = ByteBuffer.allocate(13).order(ByteOrder.LITTLE_ENDIAN)
                .putShort((short) 2012).putShort((short) 0).put((byte) 0)
                .putShort((short) 0).putShort((short) 662).putInt(BLE_SECONDS).array();
        return CampusAdvertisement.decode("opensrc2", bytes, "01:23:45:67:89:AB", -67);
    }

    private static void reply(OutputStream output, String status, String body, boolean slow)
            throws IOException, InterruptedException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        String header = "HTTP/1.1 " + status + "\r\nContent-Type: application/json\r\n"
                + "Content-Length: " + bytes.length + "\r\nConnection: close\r\n\r\n";
        output.write(header.getBytes(StandardCharsets.US_ASCII));
        if (!slow) {
            output.write(bytes);
        } else {
            for (byte value : bytes) {
                output.write(value);
                output.flush();
                Thread.sleep(650);
            }
        }
    }

    private CollectionUpload upload() {
        SharedPreferences storage = (SharedPreferences) Proxy.newProxyInstance(
                SharedPreferences.class.getClassLoader(), new Class<?>[]{SharedPreferences.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "contains" -> stored.containsKey(args[0]);
                    case "getString" -> stored.getOrDefault(args[0], (String) args[1]);
                    case "edit" -> Proxy.newProxyInstance(SharedPreferences.Editor.class.getClassLoader(),
                            new Class<?>[]{SharedPreferences.Editor.class}, (edit, mutation, values) ->
                                    switch (mutation.getName()) {
                                        case "putString" -> {
                                            stored.put((String) values[0], (String) values[1]);
                                            yield edit;
                                        }
                                        case "remove" -> {
                                            stored.remove(values[0]);
                                            yield edit;
                                        }
                                        case "commit" -> true;
                                        default -> throw new UnsupportedOperationException(mutation.getName());
                                    });
                    default -> throw new UnsupportedOperationException(method.getName());
                });
        return new CollectionUpload(storage, new ClosetApi(baseUrl));
    }
}
