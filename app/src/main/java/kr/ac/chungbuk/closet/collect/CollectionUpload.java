package kr.ac.chungbuk.closet.collect;

import android.content.SharedPreferences;

import kr.ac.chungbuk.closet.api.ClosetApi;
import kr.ac.chungbuk.closet.ble.LabUpload;
import kr.ac.chungbuk.closet.ble.SensorPacket;

import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.SocketTimeoutException;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public final class CollectionUpload {
    /** Storage key of the unfinished A6 request. Session drops it together with the token on a 401. */
    public static final String PENDING = "pending_collection";
    // After the BLE scan (up to 10 s), leave time to render the outcome in the 15 s budget.
    private static final long SERVER_TIMEOUT_SECONDS = 4;
    private final SharedPreferences storage;
    private final ClosetApi api;

    public CollectionUpload(SharedPreferences storage, ClosetApi api) {
        this.storage = storage;
        this.api = api;
    }

    public boolean hasPending() {
        return storage.contains(PENDING);
    }

    public static final class PendingCollectionException extends IOException {
        public PendingCollectionException() {
            super("A collection is already pending");
        }
    }

    /** Send a new packet, or pass null to retry the exact saved request. */
    public CollectResult send(String token, SensorPacket sensor, LabUpload.Transport lab)
            throws JSONException, IOException, InterruptedException {
        String pending = storage.getString(PENDING, null);
        JSONObject envelope;
        FutureTask<LabUpload.Result> labTask = null;
        if (pending != null) {
            if (sensor != null) {
                throw new PendingCollectionException();
            }
            // Replay the exact body so a request already stored by the server can be recognized.
            envelope = new JSONObject(pending);
        } else {
            if (sensor == null) {
                return null;
            }
            JSONObject request = new JSONObject()
                    .put("request_id", UUID.randomUUID().toString())
                    .put("sensor_id", sensor.sensorId)
                    .put("temperature_c", BigDecimal.valueOf(sensor.temperatureC)
                            .setScale(2, RoundingMode.HALF_UP))
                    .put("eco2_ppm", sensor.eco2Ppm)
                    .put("measured_at", sensor.measuredAt.toString())
                    .put("rssi", sensor.rssi);
            LabUpload.Status initialStatus = lab == null
                    ? LabUpload.Status.UNCONFIGURED : LabUpload.Status.UNKNOWN;
            envelope = new JSONObject()
                    .put("request", request.toString())
                    .put("lab_status", initialStatus.name())
                    .put("lab_retries", 0);
            savePending(envelope);
            if (lab != null) {
                labTask = startLabUpload(lab, sensor);
            }
        }

        try {
            JSONObject response;
            try {
                response = sendToServer(token, envelope.getString("request"));
            } finally {
                if (labTask != null) {
                    saveLabResult(envelope, labTask);
                }
            }
            CollectResult result = new CollectResult(envelope, response);
            clearPending();
            return result;
        } catch (ClosetApi.ApiFailure e) {
            if (!e.retryable()) {
                clearPending();
            }
            throw e;
        }
    }

    private JSONObject sendToServer(String token, String request)
            throws IOException, JSONException, InterruptedException {
        FutureTask<JSONObject> task = new FutureTask<>(() -> api.createCollection(token, request));
        Thread worker = new Thread(task, "closet-collection-a6");
        worker.setDaemon(true);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(SERVER_TIMEOUT_SECONDS);
        worker.start();
        try {
            return task.get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
        } catch (TimeoutException e) {
            // The server may already have stored the request. Keep its original body for retry.
            throw new SocketTimeoutException("Collection response deadline exceeded");
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof IOException) {
                throw (IOException) cause;
            }
            if (cause instanceof JSONException) {
                throw (JSONException) cause;
            }
            throw new IOException("Collection request failed", cause);
        } finally {
            task.cancel(true);
        }
    }

    private static FutureTask<LabUpload.Result> startLabUpload(
            LabUpload.Transport lab, SensorPacket sensor) {
        FutureTask<LabUpload.Result> task = new FutureTask<>(() -> LabUpload.send(lab, sensor));
        Thread worker = new Thread(task, "closet-collection-lab");
        worker.setDaemon(true);
        worker.start();
        return task;
    }

    private void saveLabResult(JSONObject envelope, FutureTask<LabUpload.Result> task)
            throws InterruptedException, IOException, JSONException {
        try {
            LabUpload.Result result = task.get();
            envelope.put("lab_status", result.status.name());
            envelope.put("lab_retries", result.retries);
            savePending(envelope);
        } catch (ExecutionException e) {
            // The persisted UNKNOWN status records a lab outcome that could not be confirmed.
        } catch (InterruptedException e) {
            task.cancel(true);
            throw e;
        }
    }

    private void savePending(JSONObject envelope) throws IOException {
        if (!storage.edit().putString(PENDING, envelope.toString()).commit()) {
            throw new IOException("Could not persist the collection request");
        }
    }

    private void clearPending() throws IOException {
        if (!storage.edit().remove(PENDING).commit()) {
            throw new IOException("Could not clear the collection request");
        }
    }
}
