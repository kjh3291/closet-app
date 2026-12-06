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
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;

/** A16·A17 against a local fake server: method, path, token and body (same socket pattern as CollectionRoundTripTest). */
public class StudentIdApiTest {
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

    /** One request with this line and token, and a body with exactly these JSON fields (any key order). */
    private void assertSent(String requestAndToken, String expectedBody) throws Exception {
        assertEquals(1, seen.size());
        String sent = seen.get(0);
        int split = sent.lastIndexOf(" | ");
        assertEquals(requestAndToken, sent.substring(0, split));
        JSONObject expected = new JSONObject(expectedBody);
        JSONObject body = new JSONObject(sent.substring(split + 3));
        assertEquals(expected.length(), body.length());
        for (java.util.Iterator<String> keys = expected.keys(); keys.hasNext(); ) {
            String key = keys.next();
            assertEquals(key, expected.get(key), body.get(key));
        }
    }

    @Test public void registersTheStudentIdAsAStringWithItsPin() throws Exception {
        reply = "{\"student_id\":\"2021040030\"}";
        assertEquals("2021040030", api.updateStudentId("tok", "2021040030", "0123").getString("student_id"));
        assertSent("PUT /v1/me/student-id | Bearer tok", "{\"student_id\":\"2021040030\",\"pin\":\"0123\"}");
    }

    @Test public void nullClearsTheRegistrationWithoutAPin() throws Exception {
        reply = "{\"student_id\":null}";
        api.updateStudentId("tok", null, null);
        assertSent("PUT /v1/me/student-id | Bearer tok", "{\"student_id\":null}");
    }

    @Test public void takenStudentIdKeepsTheServerCode() {
        status = "409 Conflict";
        reply = "{\"error\":{\"code\":\"STUDENT_ID_TAKEN\",\"message\":\"x\"}}";
        ClosetApi.ApiFailure failure = assertThrows(ClosetApi.ApiFailure.class,
                () -> api.updateStudentId("tok", "2021040030", "1234"));
        assertEquals(409, failure.status);
        assertEquals("STUDENT_ID_TAKEN", failure.code);
    }

    @Test public void studentLoginSendsStudentIdAndPinWithoutToken() throws Exception {
        reply = "{\"user_id\":\"u\",\"token\":\"new-token\"}";
        assertEquals("new-token", api.studentLogin("2021040030", "1234").getString("token"));
        assertSent("POST /v1/auth/student-login | -", "{\"student_id\":\"2021040030\",\"pin\":\"1234\"}");
    }

    @Test public void wrongPinAndLockAreNotRetried() {
        status = "401 Unauthorized";
        reply = "{\"error\":{\"code\":\"UNAUTHORIZED\",\"message\":\"x\"}}";
        ClosetApi.ApiFailure wrong = assertThrows(ClosetApi.ApiFailure.class,
                () -> api.studentLogin("2021040030", "0000"));
        assertEquals(401, wrong.status);
        assertFalse(wrong.retryable());

        status = "429 Too Many Requests";
        reply = "{\"error\":{\"code\":\"LOGIN_LOCKED\",\"message\":\"x\"}}";
        ClosetApi.ApiFailure locked = assertThrows(ClosetApi.ApiFailure.class,
                () -> api.studentLogin("2021040030", "1234"));
        assertEquals(429, locked.status);
        assertEquals("LOGIN_LOCKED", locked.code);
    }
}
